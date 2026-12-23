package com.agenticreporter.agent;

import java.util.List;

/** What the assistant asks the owner back. */
public record OwnerQuestion(String question, List<String> options) {
}
