package com.agenticreporter.questions;

import com.agenticreporter.agent.BusinessPack;
import com.agenticreporter.conversation.RunRecord;
import com.agenticreporter.conversation.RunSteps;
import com.agenticreporter.conversation.Runs;
import com.agenticreporter.conversation.StepRecord;
import com.agenticreporter.identity.AccessScope;
import com.agenticreporter.identity.BusinessProfile;
import com.agenticreporter.identity.CurrentUser;
import com.agenticreporter.results.ExcelFile;
import com.agenticreporter.results.ResultColumn;
import com.agenticreporter.results.ResultStore;
import com.agenticreporter.results.StoredResult;
import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

import java.util.List;
import java.util.UUID;

/** Everything about one question. A run of somebody else answers with 404, so nobody can find out which ids exist. */
@RestController
@RequestMapping("/api/v1/runs/{runId}")
class RunController {

    private static final int PAGE_SIZE = 100;
    private static final MediaType EXCEL = MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");

    record ResultPage(String resultId, String title, List<ResultColumn> columns, int page, int pages, int totalRows, boolean complete, List<List<Object>> rows) {
    }

    /** What an owner may see of a step. For a free query this includes the SQL that ran. */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    record StepView(int step, String tool, String purpose, String status, String error, String executed, String resultId, Integer rows, Integer durationMs) {

        static StepView of(StepRecord step) {
            return new StepView(step.step(), step.tool(), step.purpose(), step.status(), step.errorCode(), step.executed(), step.resultId(), step.rowCount(), step.durationMs());
        }
    }

    record Feedback(@Min(-1) @Max(1) int rating, @Size(max = 1_000) String comment) {
    }

    private final CurrentUser currentUser;
    private final Questions questions;
    private final Runs runs;
    private final RunSteps steps;
    private final RunViews views;
    private final RunEvents events;
    private final ResultStore results;
    private final BusinessPack pack;

    RunController(CurrentUser currentUser, Questions questions, Runs runs, RunSteps steps, RunViews views, RunEvents events, ResultStore results, BusinessPack pack) {
        this.currentUser = currentUser;
        this.questions = questions;
        this.runs = runs;
        this.steps = steps;
        this.views = views;
        this.events = events;
        this.results = results;
        this.pack = pack;
    }

    @GetMapping
    RunView run(@PathVariable UUID runId) {
        AccessScope scope = currentUser.scope();
        return views.of(find(runId, scope), scope);
    }

    @GetMapping(path = "/events", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    SseEmitter events(@PathVariable UUID runId) {
        AccessScope scope = currentUser.scope();
        find(runId, scope);
        return events.follow(runId, scope);
    }

    @PostMapping("/cancel")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void cancel(@PathVariable UUID runId) {
        if (!questions.cancel(runId, currentUser.scope())) {
            throw notFound();
        }
    }

    @GetMapping("/steps")
    List<StepView> steps(@PathVariable UUID runId) {
        find(runId, currentUser.scope());
        return steps.of(runId).stream().map(StepView::of).toList();
    }

    @GetMapping("/results/{resultId:r\\d+}")
    ResultPage result(@PathVariable UUID runId, @PathVariable String resultId, @RequestParam(defaultValue = "0") int page) {
        StoredResult result = result(runId, resultId, currentUser.scope());
        int total = result.rows().size();
        int pages = Math.max(1, (total + PAGE_SIZE - 1) / PAGE_SIZE);
        if (page < 0 || page >= pages) {
            throw notFound();
        }
        return new ResultPage(result.id(), result.title(), result.columns(), page, pages, total, result.complete(),
                result.rows().subList(page * PAGE_SIZE, Math.min(total, (page + 1) * PAGE_SIZE)));
    }

    @GetMapping("/results/{resultId:r\\d+}.xlsx")
    ResponseEntity<StreamingResponseBody> excel(@PathVariable UUID runId, @PathVariable String resultId) {
        AccessScope scope = currentUser.scope();
        StoredResult result = result(runId, resultId, scope);
        BusinessProfile business = scope.business();
        return ResponseEntity.ok().contentType(EXCEL)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename("report-" + resultId + ".xlsx").build().toString())
                .body(out -> ExcelFile.write(result, business, pack.valueTitles(business.locale()), out));
    }

    @PostMapping("/feedback")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void rate(@PathVariable UUID runId, @Valid @RequestBody Feedback feedback) {
        if (feedback.rating() == 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The rating is 1 or -1");
        }
        if (!runs.rate(runId, currentUser.scope(), feedback.rating(), feedback.comment())) {
            throw notFound();
        }
    }

    private RunRecord find(UUID runId, AccessScope scope) {
        return runs.find(runId, scope).orElseThrow(RunController::notFound);
    }

    private StoredResult result(UUID runId, String resultId, AccessScope scope) {
        find(runId, scope);
        return results.find(runId, resultId).orElseThrow(RunController::notFound);
    }

    private static ResponseStatusException notFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND);
    }
}
