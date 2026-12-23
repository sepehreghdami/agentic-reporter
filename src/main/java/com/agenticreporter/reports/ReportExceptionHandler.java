package com.agenticreporter.reports;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Errors of the reports in the standard form of RFC 9457. */
@RestControllerAdvice
class ReportExceptionHandler {

    @ExceptionHandler
    ProblemDetail reportFailed(ReportException e) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status(e.error()), e.getMessage());
        problem.setTitle("No report");
        problem.setProperty("code", e.error());
        return problem;
    }

    private static HttpStatus status(ReportError error) {
        return switch (error) {
            case INVALID_INPUT, RANGE_TOO_LONG, UNKNOWN_NAME, SQL_NOT_ALLOWED, SQL_ERROR -> HttpStatus.BAD_REQUEST;
            case NOT_ALLOWED -> HttpStatus.FORBIDDEN;
            case TIMEOUT, TEMPORARILY_UNAVAILABLE -> HttpStatus.SERVICE_UNAVAILABLE;
        };
    }
}
