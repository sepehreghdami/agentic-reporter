package com.agenticreporter.limits;

import org.springframework.context.MessageSource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Locale;

/** Explains a refusal in the language of the business, in the standard form of RFC 9457. */
@RestControllerAdvice
class RequestRefusedHandler {

    private final MessageSource texts;

    RequestRefusedHandler(MessageSource texts) {
        this.texts = texts;
    }

    @ExceptionHandler
    ResponseEntity<ProblemDetail> refused(RequestRefused e) {
        String name = e.refusal().name();
        Locale locale = e.business().locale();
        long seconds = Duration.between(Instant.now(), e.retryAt()).toSeconds() + 1;
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(e.refusal().status(), texts.getMessage("refused." + name, null, locale));
        problem.setTitle(name.charAt(0) + name.substring(1).toLowerCase(Locale.ROOT).replace('_', ' '));
        problem.setProperty("code", name);
        problem.setProperty("retryAt", e.retryAt().truncatedTo(ChronoUnit.SECONDS).atZone(e.business().timeZone()).toOffsetDateTime().toString());
        return ResponseEntity.status(e.refusal().status()).header(HttpHeaders.RETRY_AFTER, String.valueOf(seconds)).body(problem);
    }
}
