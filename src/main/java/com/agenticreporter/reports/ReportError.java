package com.agenticreporter.reports;

/** Why a report gives no result. The model reads the names, so they say what is wrong. */
public enum ReportError {
    INVALID_INPUT,
    RANGE_TOO_LONG,
    UNKNOWN_NAME,
    NOT_ALLOWED,
    SQL_NOT_ALLOWED,
    SQL_ERROR,
    TIMEOUT,
    TEMPORARILY_UNAVAILABLE
}
