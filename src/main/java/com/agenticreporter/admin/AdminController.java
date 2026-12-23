package com.agenticreporter.admin;

import com.agenticreporter.gaps.GapTickets;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;

/** For our own staff only: SecurityConfiguration asks for the role STAFF on all paths under /admin. */
@RestController
@RequestMapping("/api/v1/admin")
class AdminController {

    private static final int SAMPLE = 20;

    record NewStatus(@NotNull @Pattern(regexp = "OPEN|PLANNED|DONE|REJECTED") String status) {
    }

    record Runs(List<AnswerReview.Entry> badlyRated, List<AnswerReview.Entry> random) {
    }

    private final GapTickets tickets;
    private final AnswerReview review;

    AdminController(GapTickets tickets, AnswerReview review) {
        this.tickets = tickets;
        this.review = review;
    }

    @GetMapping("/gaps")
    List<GapTickets.Ticket> gaps() {
        return tickets.open();
    }

    @PatchMapping("/gaps/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void changeStatus(@PathVariable long id, @Valid @RequestBody NewStatus change) {
        if (!tickets.setStatus(id, change.status())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
    }

    @GetMapping("/runs")
    Runs runs() {
        return new Runs(review.badlyRated(SAMPLE), review.random(SAMPLE));
    }

    @GetMapping("/runs/{runId}")
    AnswerReview.Details run(@PathVariable UUID runId) {
        return review.find(runId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }
}
