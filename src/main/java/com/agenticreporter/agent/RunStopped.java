package com.agenticreporter.agent;

/** The run ends before it has an answer. */
public class RunStopped extends RuntimeException {

    public enum Reason {
        /** The owner has stopped it, or another part of the application has ended it. */
        CANCELLED,
        LIMIT_REACHED
    }

    private final Reason reason;

    RunStopped(Reason reason) {
        super(reason.name());
        this.reason = reason;
    }

    public Reason reason() {
        return reason;
    }
}
