package com.agenticreporter.questions;

import com.agenticreporter.conversation.AnswerKind;
import com.agenticreporter.conversation.RunRecord;
import com.agenticreporter.conversation.RunSteps;
import com.agenticreporter.conversation.Runs;
import com.agenticreporter.conversation.StepRecord;
import com.agenticreporter.identity.AccessScope;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.time.Duration;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Sends the progress and the answer of a run. It reads them from the database again and again, so it does not matter which copy
 * of the application works on the question, and a page can come back at any time.
 */
@Component
class RunEvents {

    private static final Logger log = LoggerFactory.getLogger(RunEvents.class);
    private static final Duration PAUSE = Duration.ofMillis(300);
    private static final Duration LONGEST = Duration.ofMinutes(10);
    private static final int PAUSES_BETWEEN_SIGNS_OF_LIFE = 50;
    private static final String PLAN_TOOL = "update_plan";

    private final Runs runs;
    private final RunSteps steps;
    private final RunViews views;
    private final JsonMapper json;
    private final ExecutorService threads = Executors.newVirtualThreadPerTaskExecutor();

    RunEvents(Runs runs, RunSteps steps, RunViews views, JsonMapper json) {
        this.runs = runs;
        this.steps = steps;
        this.views = views;
        this.json = json;
    }

    SseEmitter follow(UUID runId, AccessScope scope) {
        SseEmitter stream = new SseEmitter(LONGEST.toMillis());
        threads.execute(() -> {
            try {
                send(runId, scope, stream);
                stream.complete();
            } catch (IOException | IllegalStateException e) {
                log.debug("The page has left the stream of run {}", runId);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                stream.complete();                                                      // the application stops; the page asks another copy
            } catch (RuntimeException e) {
                log.warn("The stream of run {} broke", runId, e);
                stream.completeWithError(e);
            }
        });
        return stream;
    }

    private void send(UUID runId, AccessScope scope, SseEmitter stream) throws IOException, InterruptedException {
        Map<Integer, String> sent = new HashMap<>();
        for (int pauses = 0; ; pauses++) {
            RunRecord run = runs.find(runId, scope).orElseThrow();                      // first the state and then the steps, so no step gets lost
            for (StepRecord step : steps.of(runId)) {
                if (!step.status().equals(sent.put(step.step(), step.status()))) {
                    sendStep(step, stream);
                }
            }
            switch (run.status()) {
                case DONE -> {
                    JsonNode answer = json.readTree(run.answer());
                    boolean asksBack = AnswerKind.CLARIFICATION.name().equals(answer.path("kind").asString(""));
                    stream.send(SseEmitter.event().name(asksBack ? "clarification" : "answer").data(answer));
                    return;
                }
                case FAILED -> {
                    stream.send(SseEmitter.event().name("failed").data(views.of(run, scope)));
                    return;
                }
                case CANCELLED -> {
                    stream.send(SseEmitter.event().name("cancelled").data(Map.of("runId", runId)));
                    return;
                }
                case RUNNING -> {
                    if (pauses % PAUSES_BETWEEN_SIGNS_OF_LIFE == 0) {
                        stream.send(SseEmitter.event().comment("still working"));      // keeps the connection open and shows whether somebody listens
                    }
                    Thread.sleep(PAUSE);
                }
            }
        }
    }

    private void sendStep(StepRecord step, SseEmitter stream) throws IOException {
        if (step.tool().equals(PLAN_TOOL)) {
            if (step.status().equals("OK")) {
                stream.send(SseEmitter.event().name("plan").data(json.readTree(step.input())));
            }
            return;
        }
        if (step.purpose() == null) {                                                   // nothing that an owner could understand
            return;
        }
        Map<String, Object> event = new LinkedHashMap<>();
        event.put("step", step.step());
        event.put("purpose", step.purpose());
        event.put("status", switch (step.status()) {
            case "RUNNING" -> "running";
            case "OK" -> "done";
            default -> "error";
        });
        if (step.rowCount() != null) {
            event.put("rows", step.rowCount());
        }
        stream.send(SseEmitter.event().name("step").data(event));
    }

    @PreDestroy
    void stop() {
        threads.shutdownNow();
    }
}
