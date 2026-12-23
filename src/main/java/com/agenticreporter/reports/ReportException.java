package com.agenticreporter.reports;

/** A report gives no result. The message is meant for the caller, a person or the model, and says what to change. */
public class ReportException extends RuntimeException {

    private final ReportError error;

    public ReportException(ReportError error, String message) {
        super(message);
        this.error = error;
    }

    public ReportException(ReportError error, String message, Throwable cause) {
        super(message, cause);
        this.error = error;
    }

    public ReportError error() {
        return error;
    }
}
