package com.agenticreporter.pack.shop.report;

import com.agenticreporter.support.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

@IntegrationTest
class ReportControllerIT {

    private static final String DECEMBER = "?from=2026-12-01&to=2026-12-21";

    @Autowired
    private MockMvcTester http;

    @Test
    void answersWithColumnsAndRows() {
        MvcTestResult answer = get("gadget-shop-owner", "/sales" + DECEMBER + "&groupBy=branch");

        assertThat(answer).hasStatusOk();
        assertThat(answer).bodyJson().extractingPath("$.label").isEqualTo("CERTIFIED");
        assertThat(answer).bodyJson().extractingPath("$.columns[1]").asMap().containsEntry("name", "sales").containsEntry("kind", "AMOUNT");
        assertThat(answer).bodyJson().extractingPath("$.rows").asArray().hasSize(2);
    }

    @Test
    void hasAnEndpointForEveryReport() {
        for (String report : new String[]{"products", "margins", "cancellations", "transactions", "orders"}) {
            assertThat(get("twin-outlets-owner", "/" + report + DECEMBER)).hasStatusOk().bodyJson().extractingPath("$.rows").asArray().isNotEmpty();
        }
    }

    @Test
    void explainsErrors() {
        MvcTestResult answer = get("gadget-shop-owner", "/sales" + DECEMBER + "&groupBy=moon");

        assertThat(answer).hasStatus(400);
        assertThat(answer).bodyJson().extractingPath("$.code").isEqualTo("INVALID_INPUT");
        assertThat(answer).bodyJson().extractingPath("$.detail").asString().startsWith("group_by is one of day");
        assertThat(get("gadget-shop-central", "/margins" + DECEMBER)).hasStatus(403);
        assertThat(get("gadget-shop-owner", "/sales?from=yesterday&to=2026-12-21")).hasStatus(400);
    }

    @Test
    void needsAUserWithABusiness() {
        assertThat(http.get().uri("/api/v1/reports/sales" + DECEMBER)).hasStatus(401);
        assertThat(get("staff", "/sales" + DECEMBER)).hasStatus(403);
    }

    private MvcTestResult get(String login, String path) {
        return http.get().uri("/api/v1/reports" + path).with(jwt().jwt(token -> token.subject(login))).exchange();
    }
}
