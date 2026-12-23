package com.agenticreporter.questions;

import com.agenticreporter.conversation.RunRecord;
import com.agenticreporter.identity.AccessScope;
import org.springframework.context.MessageSource;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

@Component
class RunViews {

    private final MessageSource texts;
    private final JsonMapper json;

    RunViews(MessageSource texts, JsonMapper json) {
        this.texts = texts;
        this.json = json;
    }

    RunView of(RunRecord run, AccessScope scope) {
        String message = run.failure() == null ? null : texts.getMessage("failed." + run.failure(), null, scope.business().locale());
        return new RunView(run.id(), run.conversationId(), run.question(), run.status(), run.answer() == null ? null : json.readTree(run.answer()), run.failure(), message,
                run.startedAt(), run.finishedAt(), run.rating());
    }
}
