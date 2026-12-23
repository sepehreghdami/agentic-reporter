package com.agenticreporter.results;

import com.agenticreporter.reports.ColumnKind;

/** @param title the name that the owner reads, in the language of the business */
public record ResultColumn(String name, String title, ColumnKind kind) {
}
