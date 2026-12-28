package com.agenticreporter.questions;

import com.agenticreporter.agent.Guide;
import com.agenticreporter.agent.ModelHealth;
import com.agenticreporter.answer.Answer;
import com.agenticreporter.conversation.FailureReason;
import com.agenticreporter.conversation.ReusableAnswer;
import com.agenticreporter.conversation.RunCost;
import com.agenticreporter.conversation.RunOutcome;
import com.agenticreporter.conversation.RunRecord;
import com.agenticreporter.conversation.Runs;
import com.agenticreporter.identity.AccessScope;
import com.agenticreporter.identity.BusinessProfile;
import com.agenticreporter.limits.LimitProperties;
import com.agenticreporter.limits.Refusal;
import com.agenticreporter.limits.RequestRates;
import com.agenticreporter.limits.RequestRefused;
import com.agenticreporter.sql.SqlSwitch;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Semaphore;

/**
 * Accepts a question and chooses the cheapest way to answer it: a quick question, an earlier answer, or the assistant. In all
 * three cases there is a run, so the page works in the same way.
 */
@Service
class Questions {

    private static final Logger log = LoggerFactory.getLogger(Questions.class);
    private static final Duration A_MOMENT = Duration.ofSeconds(20);

    private final RunStarter starter;
    private final RunWorker worker;
    private final Runs runs;
    private final QuickQuestions quickQuestions;
    private final StoredAnswers storedAnswers;
    private final RequestRates rates;
    private final ModelHealth modelHealth;
    private final SqlSwitch sqlSwitch;
    private final Guide guide;
    private final JsonMapper json;
    private final String model;
    private final Semaphore places;

    Questions(RunStarter starter, RunWorker worker, Runs runs, QuickQuestions quickQuestions, StoredAnswers storedAnswers, RequestRates rates, ModelHealth modelHealth,
              SqlSwitch sqlSwitch, Guide guide, JsonMapper json, ChatModel chatModel, LimitProperties limits) {
        this.starter = starter;
        this.worker = worker;
        this.runs = runs;
        this.quickQuestions = quickQuestions;
        this.storedAnswers = storedAnswers;
        this.rates = rates;
        this.modelHealth = modelHealth;
        this.sqlSwitch = sqlSwitch;
        this.guide = guide;
        this.json = json;
        this.model = chatModel.getOptions().getModel();
        this.places = new Semaphore(limits.runningPerCopy());
    }

    /** @throws RequestRefused if a limit is reached */
    StartedRun ask(Question question) {
        //prevents the same run from running again
        Optional<StartedRun> known = knownRun(question);
        if (known.isPresent()) {
            return known.get();
        }
        rates.countQuestion(question.scope());
        try {
            return start(question);
        } catch (DuplicateKeyException e) {                                             // a double click, or a second question while the first one runs
            return knownRun(question).orElseThrow(() -> new RequestRefused(Refusal.ALREADY_RUNNING, question.scope().business(), A_MOMENT));
        }
    }

    private Optional<StartedRun> knownRun(Question question) {
        return question.requestKey() == null ? Optional.empty()
                : runs.findByRequestKey(question.requestKey(), question.scope()).map(run -> new StartedRun(run.id(), run.conversationId()));
    }

    private StartedRun start(Question question) {
        AccessScope scope = question.scope();
        Optional<QuickQuestions.QuickQuestion> quick = quickQuestions.find(question.text(), scope);
        if (quick.isPresent()) {
            return answerQuickly(question, quick.get());
        }
        boolean sqlOn = sqlSwitch.isOn(scope.business());
        String guideVersion = guide.version(sqlOn, scope.seesCosts());
        String answerKey = question.isFirst() ? storedAnswers.key(scope, question.text(), model, guideVersion) : null;
        Optional<ReusableAnswer> stored = answerKey == null ? Optional.empty() : storedAnswers.find(answerKey, scope);
        if (stored.isPresent()) {
            StartedRun started = starter.startWithoutModel(question);
            storedAnswers.showAgain(stored.get(), started.runId(), answerKey);
            return started;
        }
        return askTheAssistant(question, sqlOn, guideVersion, answerKey);
    }

    private StartedRun askTheAssistant(Question question, boolean sqlOn, String guideVersion, String answerKey) {
        BusinessProfile business = question.scope().business();
        if (modelHealth.isDown()) {
            throw new RequestRefused(Refusal.MODEL_DOWN, business, ModelHealth.PAUSE);
        }
        if (!places.tryAcquire()) {
            throw new RequestRefused(Refusal.SYSTEM_BUSY, business, A_MOMENT);
        }
        boolean begun = false;
        try {
            StartedRun started = starter.startWithModel(question, model, guideVersion);
            worker.begin(started, question, sqlOn, answerKey, places::release);
            begun = true;
            return started;
        } finally {
            if (!begun) {
                places.release();
            }
        }
    }

    private StartedRun answerQuickly(Question question, QuickQuestions.QuickQuestion quick) {
        StartedRun started = starter.startWithoutModel(question);
        try {
            Optional<QuickQuestions.Reply> reply = quickQuestions.answer(quick, started.runId(), question.scope());
            if (reply.isPresent()) {
                Answer answer = reply.get().answer();
                runs.finish(started.runId(), new RunOutcome(answer.kind(), answer.label(), reply.get().draft(), json.writeValueAsString(answer), null, null), RunCost.NONE);
            } else {
                runs.fail(started.runId(), FailureReason.INTERNAL, null, RunCost.NONE);
            }
        } catch (RuntimeException e) {
            log.error("The quick question {} failed", quick.id(), e);
            runs.fail(started.runId(), FailureReason.INTERNAL, null, RunCost.NONE);
        }
        return started;
    }

    /** @return false if this user has no such run. Stopping a run that is already over changes nothing */
    boolean cancel(UUID runId, AccessScope scope) {
        Optional<RunRecord> run = runs.find(runId, scope);
        if (run.isPresent() && runs.cancel(runId, scope)) {
            worker.interrupt(runId);
        }
        return run.isPresent();
    }
}
