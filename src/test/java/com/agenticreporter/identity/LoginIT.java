package com.agenticreporter.identity;

import com.agenticreporter.support.IntegrationTest;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import static org.assertj.core.api.Assertions.assertThat;

@IntegrationTest
class LoginIT {

    @Autowired
    private MockMvcTester http;

    @Test
    void needsAToken() {
        assertThat(http.get().uri("/api/v1/anything")).hasStatus(401);
        assertThat(http.get().uri("/api/v1/anything").header(HttpHeaders.AUTHORIZATION, "Bearer invented")).hasStatus(401);
    }

    @Test
    void acceptsATokenOfTheDevelopmentLogin() {
        assertThat(http.get().uri("/api/v1/anything").header(HttpHeaders.AUTHORIZATION, "Bearer " + token("restaurant-two-owner"))).hasStatus(404);
    }

    @Test
    void letsOnlyOurStaffSeeTheAdminPages() {
        assertThat(http.get().uri("/api/v1/admin/anything").header(HttpHeaders.AUTHORIZATION, "Bearer " + token("restaurant-two-owner"))).hasStatus(403);
        assertThat(http.get().uri("/api/v1/admin/anything").header(HttpHeaders.AUTHORIZATION, "Bearer " + token("staff"))).hasStatus(404);
    }

    @Test
    void hidesEverythingThatIsNotMeantForTheWeb() {
        assertThat(http.get().uri("/application-dev.yml").header(HttpHeaders.AUTHORIZATION, "Bearer " + token("staff"))).hasStatus(403);
    }

    private String token(String login) {
        var answer = http.post().uri("/api/v1/dev/token").contentType(MediaType.APPLICATION_JSON).content("{\"login\":\"" + login + "\"}").exchange();
        return JsonPath.read(new String(answer.getResponse().getContentAsByteArray()), "$.token");
    }
}
