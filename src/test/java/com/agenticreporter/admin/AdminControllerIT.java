package com.agenticreporter.admin;

import com.agenticreporter.conversation.AnswerKind;
import com.agenticreporter.conversation.Conversations;
import com.agenticreporter.conversation.NewRun;
import com.agenticreporter.conversation.RunCost;
import com.agenticreporter.conversation.RunOutcome;
import com.agenticreporter.conversation.Runs;
import com.agenticreporter.gaps.GapKind;
import com.agenticreporter.gaps.GapTickets;
import com.agenticreporter.identity.AccessScope;
import com.agenticreporter.identity.AccessScopes;
import com.agenticreporter.support.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

@IntegrationTest
class AdminControllerIT {

    @Autowired
    MockMvcTester http;
    @Autowired
    GapTickets tickets;
    @Autowired
    Runs runs;
    @Autowired
    Conversations conversations;
    @Autowired
    AccessScopes accessScopes;

    private MvcTestResult asStaff(HttpMethod method, String path, String body) {
        return http.method(method).uri("/api/v1/admin" + path).with(jwt().jwt(token -> token.subject("staff")).authorities(new SimpleGrantedAuthority("ROLE_STAFF")))
                .contentType(MediaType.APPLICATION_JSON).content(body).exchange();
    }

    @Test
    void showsWhatIsMissingAndWhatWasBad() {
        AccessScope owner = accessScopes.of("twin-outlets-owner");
        UUID run = runs.start(new NewRun(conversations.open(owner), owner.business().id(), owner.userId(), null, "How much flour is left?", "{}", "test", "scripted"));
        long ticket = tickets.record(GapKind.MISSING_DATA, "admin_test", "Missing data: admin_test", "inventory", run);
        runs.finish(run, new RunOutcome(AnswerKind.MESSAGE, null, "I do not know", "{}", null, null), RunCost.NONE);
        runs.rate(run, owner, -1, "Not helpful");

        assertThat(asStaff(HttpMethod.GET, "/gaps", "")).hasStatusOk().bodyJson().extractingPath("$[?(@.id == %d)].team".formatted(ticket)).asArray().containsExactly("inventory");
        assertThat(asStaff(HttpMethod.GET, "/runs", "")).hasStatusOk().bodyJson().extractingPath("$.badlyRated[*].ratingComment").asArray().contains("Not helpful");
        assertThat(asStaff(HttpMethod.GET, "/runs/" + run, "")).hasStatusOk().bodyJson().extractingPath("$.run.question").isEqualTo("How much flour is left?");
        assertThat(asStaff(HttpMethod.GET, "/runs/" + UUID.randomUUID(), "")).hasStatus(404);

        assertThat(asStaff(HttpMethod.PATCH, "/gaps/" + ticket, "{\"status\": \"SOMETIME\"}")).hasStatus(400);
        assertThat(asStaff(HttpMethod.PATCH, "/gaps/" + ticket, "{\"status\": \"REJECTED\"}")).hasStatus(204);
        assertThat(asStaff(HttpMethod.GET, "/gaps", "")).bodyJson().extractingPath("$[?(@.id == %d)]".formatted(ticket)).asArray().isEmpty();
    }

    @Test
    void isClosedForOwners() {
        for (String path : new String[]{"/gaps", "/runs"}) {
            assertThat(http.get().uri("/api/v1/admin" + path).with(jwt().jwt(token -> token.subject("twin-outlets-owner")))).hasStatus(403);
        }
    }
}
