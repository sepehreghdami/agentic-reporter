package com.agenticreporter.conversation;

import com.agenticreporter.identity.AccessScope;
import com.agenticreporter.identity.AccessScopes;
import com.agenticreporter.support.IntegrationTest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@IntegrationTest
class RunsIT {

    private static final RunCost COST = new RunCost(3, 1_000, 5_000, 200, new BigDecimal("0.0123"));

    @Autowired
    Runs runs;
    @Autowired
    Conversations conversations;
    @Autowired
    AccessScopes accessScopes;
    @Autowired
    JdbcClient database;

    private AccessScope owner;
    private AccessScope stranger;
    private UUID conversation;
    private UUID run;

    @BeforeEach
    void start() {
        owner = accessScopes.of("night-grill-owner");
        stranger = accessScopes.of("restaurant-two-owner");
        conversation = conversations.open(owner);
        run = start("key-" + UUID.randomUUID());
    }

    @AfterEach
    void end() {
        runs.cancel(run, owner);
    }

    private UUID start(String key) {
        return runs.start(new NewRun(conversation, owner.business().id(), owner.userId(), key, "How much?", "{}", "test", "scripted"));
    }

    private static RunOutcome outcome(String draft) {
        return new RunOutcome(AnswerKind.MESSAGE, null, draft, "{\"kind\": \"MESSAGE\"}", null, null);
    }

    @Test
    void allowsOneRunningQuestionPerUser() {
        assertThatThrownBy(() -> start(null)).isInstanceOf(DuplicateKeyException.class);

        runs.finish(run, outcome("Hello"), COST);
        run = start(null);
        assertThat(runs.isRunning(run)).isTrue();
    }

    @Test
    void endsOnlyOnce() {
        assertThat(runs.cancel(run, owner)).isTrue();
        assertThat(runs.finish(run, outcome("Too late"), COST)).isFalse();
        assertThat(runs.fail(run, FailureReason.INTERNAL, null, COST)).isFalse();
        assertThat(runs.cancel(run, owner)).isFalse();
        assertThat(runs.find(run, owner)).hasValueSatisfying(stored -> {
            assertThat(stored.status()).isEqualTo(RunStatus.CANCELLED);
            assertThat(stored.answer()).isNull();
        });
    }

    @Test
    void hidesARunFromEverybodyElse() {
        assertThat(runs.find(run, stranger)).isEmpty();
        assertThat(runs.cancel(run, stranger)).isFalse();
        assertThat(runs.ofConversation(conversation, stranger)).isEmpty();
        assertThat(conversations.use(conversation, stranger)).isFalse();
        assertThat(runs.isRunning(run)).isTrue();

        runs.finish(run, outcome("Hello"), COST);
        assertThat(runs.rate(run, stranger, 1, null)).isFalse();
        assertThat(runs.rate(run, owner, -1, "Wrong month")).isTrue();
    }

    @Test
    void remembersTheLastAnsweredQuestions() {
        for (int i = 1; i <= 4; i++) {
            runs.finish(run, outcome("Answer " + i), COST);
            run = start(null);
        }
        assertThat(conversations.history(conversation, 3)).extracting(Exchange::answer).containsExactly("Answer 2", "Answer 3", "Answer 4");
        assertThat(conversations.latest(owner, 5)).first().satisfies(latest -> assertThat(latest.firstQuestion()).isEqualTo("How much?"));
    }

    @Test
    void endsRunsThatNobodyWorksOnAnyMore() {
        runs.failAbandoned(Duration.ofMinutes(5));
        assertThat(runs.isRunning(run)).isTrue();

        runs.failAbandoned(Duration.ZERO);
        assertThat(runs.find(run, owner)).hasValueSatisfying(stored -> assertThat(stored.failure()).isEqualTo(FailureReason.INTERRUPTED));
    }

    @Test
    void forgetsConversationsThatNobodyHasUsedForAYear() {
        runs.finish(run, outcome("Hello"), COST);
        UUID recent = conversations.open(owner);
        UUID old = conversation;
        database.sql("UPDATE conversation SET last_used_at = now() - interval '366 days' WHERE id = :id").param("id", old).update();

        conversations.deleteExpired();

        assertThat(runs.find(run, owner)).isEmpty();
        assertThat(conversations.use(old, owner)).isFalse();
        assertThat(conversations.use(recent, owner)).isTrue();
    }
}
