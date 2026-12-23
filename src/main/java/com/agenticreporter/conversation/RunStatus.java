package com.agenticreporter.conversation;

/** A run leaves the state RUNNING exactly once. */
public enum RunStatus {
    RUNNING, DONE, FAILED, CANCELLED
}
