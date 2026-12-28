package com.agenticreporter.gaps;

import com.agenticreporter.conversation.Conversations;
import com.agenticreporter.conversation.FailureReason;
import com.agenticreporter.conversation.NewRun;
import com.agenticreporter.conversation.RunCost;
import com.agenticreporter.conversation.Runs;
import com.agenticreporter.identity.AccessScope;
import com.agenticreporter.identity.AccessScopes;
import com.agenticreporter.support.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@IntegrationTest
class GapTicketsIT {

    @Autowired
    GapTickets tickets;
    @Autowired
    Runs runs;
    @Autowired
    Conversations conversations;
    @Autowired
    AccessScopes accessScopes;

    private UUID endedRun(String login) {
        AccessScope scope = accessScopes.of(login);
        UUID run = runs.start(new NewRun(conversations.open(scope), scope.business().id(), scope.userId(), null, "A question", "{}", "test", "scripted"));
        runs.fail(run, FailureReason.INTERNAL, null, RunCost.NONE);
        return run;
    }

    @Test
    void countsEveryQuestionOnce() {
        UUID run = endedRun("green-basket-owner");
        long ticket = tickets.record(GapKind.MISSING_DATA, "test_topic", "Missing data: test_topic", "inventory", run);
        assertThat(tickets.record(GapKind.MISSING_DATA, "test_topic", "Missing data: test_topic", "inventory", run)).isEqualTo(ticket);
        assertThat(tickets.record(GapKind.MISSING_DATA, "test_topic", "Missing data: test_topic", "inventory", endedRun("twin-outlets-owner"))).isEqualTo(ticket);

        assertThat(tickets.open()).filteredOn(open -> open.id() == ticket).singleElement().satisfies(open -> {
            assertThat(open.questions()).isEqualTo(2);
            assertThat(open.businesses()).isEqualTo(2);
            assertThat(open.team()).isEqualTo("inventory");
        });

        assertThat(tickets.setStatus(ticket, "DONE")).isTrue();
        assertThat(tickets.open()).noneMatch(open -> open.id() == ticket);
        assertThat(tickets.setStatus(-1, "DONE")).isFalse();
    }

    @Test
    void showsAMissingReportOnlyWhenManyQuestionsNeededIt() {
        for (int i = 1; i <= 5; i++) {
            long ticket = tickets.record(GapKind.MISSING_REPORT, "test pattern", "Often asked", "reporting", endedRun("green-basket-owner"));
            assertThat(tickets.open().stream().anyMatch(open -> open.id() == ticket)).as("after %d questions", i).isEqualTo(i == 5);
        }
    }
}
