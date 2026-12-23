package com.agenticreporter;

import com.agenticreporter.support.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import static org.assertj.core.api.Assertions.assertThat;

@IntegrationTest
class WebPageIT {

    @Autowired
    private MockMvcTester http;

    @ParameterizedTest
    @ValueSource(strings = {"/index.html", "/app/main.js", "/app/app.css", "/webjars/echarts/6.1.0/dist/echarts.min.js"})
    void thePageAndItsFilesNeedNoLogin(String path) {
        assertThat(http.get().uri(path)).hasStatusOk();
    }

    @Test
    void thePageMayTalkOnlyToThisServer() {
        assertThat(http.get().uri("/index.html")).headers()
                .hasHeaderSatisfying("Content-Security-Policy", values -> assertThat(values.getFirst())
                        .contains("default-src 'none'", "script-src 'self'", "connect-src 'self'")
                        .doesNotContain("unsafe", "*"));
    }

    @Test
    void nothingElseIsOpen() {
        assertThat(http.get().uri("/api/v1/me")).hasStatus(401);
        assertThat(http.get().uri("/application.yml")).hasStatus(401);
    }
}
