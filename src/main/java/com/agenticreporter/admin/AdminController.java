package com.agenticreporter.admin;

import com.agenticreporter.gaps.GapTickets;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.security.Principal;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

/** For our own staff only: SecurityConfiguration asks for the role STAFF on all paths under /admin. */
@RestController
@RequestMapping("/api/v1/admin")
class AdminController {

    private static final Logger log = LoggerFactory.getLogger(AdminController.class);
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

    /** Questions of an owner are private, so it stays on record who of our staff has read which of them. */
    @GetMapping("/runs")
    Runs runs(Principal staff) {
        Runs shown = new Runs(review.badlyRated(SAMPLE), review.random(SAMPLE));
        log.info("{} has read the runs {}", staff.getName(), Stream.concat(shown.badlyRated().stream(), shown.random().stream()).map(AnswerReview.Entry::runId).distinct().toList());
        return shown;
    }

    @GetMapping("/runs/{runId}")
    AnswerReview.Details run(@PathVariable UUID runId, Principal staff) {
        log.info("{} has read the run {} with its steps", staff.getName(), runId);
        return review.find(runId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }
}
