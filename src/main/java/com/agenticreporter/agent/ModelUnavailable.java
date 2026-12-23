package com.agenticreporter.agent;

/** The provider of the model did not answer, also not after the retries of the client. */
public class ModelUnavailable extends RuntimeException {

    ModelUnavailable(Throwable cause) {
        super(cause);
    }
}
