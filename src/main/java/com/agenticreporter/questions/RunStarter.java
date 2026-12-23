package com.agenticreporter.questions;

import com.agenticreporter.conversation.BusinessUsage;
import com.agenticreporter.conversation.Conversations;
import com.agenticreporter.conversation.NewRun;
import com.agenticreporter.conversation.Runs;
import com.agenticreporter.identity.AccessScope;
import com.agenticreporter.identity.BusinessProfile;
import com.agenticreporter.limits.LimitProperties;
import com.agenticreporter.limits.Refusal;
import com.agenticreporter.limits.RequestRefused;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Creates the run of a question. The limits of the business are checked in the same transaction. */
@Component
class RunStarter {

    private static final Duration A_MOMENT = Duration.ofSeconds(20);

    private final JdbcClient database;
    private final Conversations conversations;
    private final Runs runs;
    private final LimitProperties limits;
    private final JsonMapper json;

    RunStarter(JdbcClient database, Conversations conversations, Runs runs, LimitProperties limits, JsonMapper json) {
        this.database = database;
        this.conversations = conversations;
        this.runs = runs;
        this.limits = limits;
        this.json = json;
    }

    /** For a question that the model answers. */
    @Transactional
    public StartedRun startWithModel(Question question, String model, String guideVersion) {
        BusinessProfile business = question.scope().business();
        lock(business);
        BusinessUsage usage = runs.usageOf(business);
        if (usage.questionsToday() >= limits.questionsPerDay() || usage.dollarsToday().compareTo(limits.dollarsPerDay()) >= 0) {
            throw new RequestRefused(Refusal.DAILY_LIMIT, business, tomorrow(business));
        }
        if (usage.running() >= limits.runningPerBusiness()) {
            throw new RequestRefused(Refusal.BUSINESS_BUSY, business, A_MOMENT);
        }
        return start(question, model, guideVersion);
    }

    /** For a quick question or an answer that is shown again. */
    @Transactional
    public StartedRun startWithoutModel(Question question) {
        return start(question, null, null);
    }

    private StartedRun start(Question question, String model, String guideVersion) {
        AccessScope scope = question.scope();
        UUID conversation = question.conversationId();
        if (conversation == null) {
            conversation = conversations.open(scope);
        } else if (!conversations.use(conversation, scope)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        UUID run = runs.start(new NewRun(conversation, scope.business().id(), scope.userId(), question.requestKey(), question.text(), access(scope), guideVersion, model));
        return new StartedRun(run, conversation);
    }

    /** Two questions at the same moment must not both take the last free place. The lock ends with the transaction. */
    private void lock(BusinessProfile business) {
        database.sql("SELECT pg_advisory_xact_lock(hashtextextended('questions of business ' || :business, 0))").param("business", business.id())
                .query((row, n) -> true).single();
    }

    private String access(AccessScope scope) {
        Map<String, Object> access = new LinkedHashMap<>();
        access.put("branches", scope.branches().all() ? "all" : scope.branches().ids());
        access.put("costs", scope.seesCosts());
        access.put("firstVisibleDay", scope.firstVisibleDay().toString());
        return json.writeValueAsString(access);
    }

    private static Instant tomorrow(BusinessProfile business) {
        return LocalDate.now(business.timeZone()).plusDays(1).atStartOfDay(business.timeZone()).toInstant();
    }
}
