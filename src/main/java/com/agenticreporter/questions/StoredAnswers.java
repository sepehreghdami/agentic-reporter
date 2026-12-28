package com.agenticreporter.questions;

import com.agenticreporter.agent.AgentProperties;
import com.agenticreporter.agent.DatesTable;
import com.agenticreporter.agent.UsedPeriod;
import com.agenticreporter.answer.Answer;
import com.agenticreporter.conversation.ReusableAnswer;
import com.agenticreporter.conversation.RunCost;
import com.agenticreporter.conversation.RunOutcome;
import com.agenticreporter.conversation.RunSteps;
import com.agenticreporter.conversation.Runs;
import com.agenticreporter.identity.AccessScope;
import com.agenticreporter.identity.BusinessProfile;
import com.agenticreporter.reports.DataState;
import com.agenticreporter.reports.DataTime;
import com.agenticreporter.reports.Period;
import com.agenticreporter.results.ResultStore;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Shows an earlier answer again if nobody could tell the difference: the same question with the same rights, about the same
 * days, from the same data (docs/ARCHITECTURE.md, "Stored answers").
 */
@Component
class StoredAnswers {

    /** The day of the first answer and the periods of its reports. The words are those of the dates table that had exactly these days. */
    record Basis(LocalDate answeredOn, List<Used> used) {

        record Used(LocalDate from, LocalDate to, List<String> words, String state) {
        }
    }

    private final Runs runs;
    private final RunSteps steps;
    private final ResultStore resultStore;
    private final DataState dataState;
    private final DataTime dataTime;
    private final AgentProperties properties;
    private final JsonMapper json;

    StoredAnswers(Runs runs, RunSteps steps, ResultStore resultStore, DataState dataState, DataTime dataTime, AgentProperties properties, JsonMapper json) {
        this.runs = runs;
        this.steps = steps;
        this.resultStore = resultStore;
        this.dataState = dataState;
        this.dataTime = dataTime;
        this.properties = properties;
        this.json = json;
    }

    /** Everything that can change an answer, except the days and the data. */
    String key(AccessScope scope, String question, String model, String guideVersion) {
        String all = String.join("\n", scope.business().toString(), scope.branches().toString(), String.valueOf(scope.seesCosts()), model, guideVersion,
                String.valueOf(properties.answerVersion()), QuestionText.normalize(question));
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(all.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /** What must be the same later, as JSON. */
    String basisOf(List<UsedPeriod> periods, AccessScope scope, LocalDate today) {
        DatesTable dates = DatesTable.of(scope.business(), today);
        return json.writeValueAsString(new Basis(today, periods.stream().distinct()
                .map(used -> new Basis.Used(used.period().from(), used.period().to(), dates.wordsFor(used.period()), used.state())).toList()));
    }

    Optional<ReusableAnswer> find(String key, AccessScope scope) {
        return runs.findReusable(key).filter(answer -> {
            Basis basis = json.readValue(answer.periods(), Basis.class);
            return meansTheSameDays(basis, scope.business(), dataTime.today(scope.business()))
                    && basis.used().stream().allMatch(used -> used.state().equals(dataState.of(new Period(used.from(), used.to()), scope)));
        });
    }

    /** "Last month" in a question of 3 December still means November on 4 December, but not on 2 January. */
    static boolean meansTheSameDays(Basis basis, BusinessProfile business, LocalDate today) {
        if (basis.answeredOn().equals(today)) {
            return true;
        }
        DatesTable dates = DatesTable.of(business, today);
        return basis.used().stream().allMatch(used -> used.to().isBefore(basis.answeredOn().minusDays(1)) && !used.words().isEmpty()
                && used.words().stream().allMatch(words -> dates.periodFor(words).equals(Optional.of(new Period(used.from(), used.to())))));
    }

    /** The new run gets its own copy, so tables, Excel files and steps work as always. */
    @Transactional
    public void showAgain(ReusableAnswer stored, UUID newRun, String key) {
        Answer answer = json.readValue(stored.answer(), Answer.class).shownAgain(newRun, json.readValue(stored.periods(), Basis.class).answeredOn());
        steps.copy(stored.runId(), newRun);
        resultStore.copy(stored.runId(), newRun);
        runs.finish(newRun, new RunOutcome(answer.kind(), answer.label(), stored.draft(), json.writeValueAsString(answer), key, stored.periods()), RunCost.NONE);
    }
}
