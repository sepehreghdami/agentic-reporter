package com.agenticreporter.questions;

import com.agenticreporter.conversation.Conversations;
import com.agenticreporter.conversation.Runs;
import com.agenticreporter.identity.AccessScope;
import com.agenticreporter.identity.CurrentUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;

/** Asking questions, and the conversations so far. The user comes from the login token, never from the request. */
@RestController
@RequestMapping("/api/v1")
class QuestionController {

    private static final int MAX_QUESTION = 1_000;
    private static final int MAX_KEY = 100;
    private static final int CONVERSATIONS = 30;

    record Request(UUID conversationId, @NotBlank @Size(max = MAX_QUESTION) String text) {
    }

    record Button(long id, String label) {
    }

    private final CurrentUser currentUser;
    private final Questions questions;
    private final QuickQuestions quickQuestions;
    private final Conversations conversations;
    private final Runs runs;
    private final RunViews views;

    QuestionController(CurrentUser currentUser, Questions questions, QuickQuestions quickQuestions, Conversations conversations, Runs runs, RunViews views) {
        this.currentUser = currentUser;
        this.questions = questions;
        this.quickQuestions = quickQuestions;
        this.conversations = conversations;
        this.runs = runs;
        this.views = views;
    }

    @PostMapping("/questions")
    @ResponseStatus(HttpStatus.ACCEPTED)
    StartedRun ask(@Valid @RequestBody Request request, @RequestHeader(name = "Idempotency-Key", required = false) String key) {
        if (key != null && (key.isBlank() || key.length() > MAX_KEY)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The Idempotency-Key must have 1 to %d characters".formatted(MAX_KEY));
        }
        return questions.ask(new Question(currentUser.scope(), request.conversationId(), request.text().replace("\u0000", "").strip(), key));
    }

    @GetMapping("/quick-questions")
    List<Button> quickQuestions() {
        return quickQuestions.buttons(currentUser.scope()).stream().map(quick -> new Button(quick.id(), quick.label())).toList();
    }

    @GetMapping("/conversations")
    List<Conversations.Summary> conversations() {
        return conversations.latest(currentUser.scope(), CONVERSATIONS);
    }

    @GetMapping("/conversations/{id}")
    List<RunView> conversation(@PathVariable UUID id) {
        AccessScope scope = currentUser.scope();
        List<RunView> found = runs.ofConversation(id, scope).stream().map(run -> views.of(run, scope)).toList();
        if (found.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        return found;
    }
}
