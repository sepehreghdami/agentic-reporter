package com.agenticreporter.questions;

import com.agenticreporter.agent.ModelHealth;
import com.agenticreporter.support.IntegrationTest;
import com.agenticreporter.support.ScriptedModel;
import com.agenticreporter.support.TestDatabase;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;

import static com.agenticreporter.support.ScriptedModel.calls;
import static com.agenticreporter.support.ScriptedModel.fails;
import static com.agenticreporter.support.ScriptedModel.says;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

/** The whole way of a question through the API, with a model that follows a script. */
@IntegrationTest
class QuestionsIT {

    private static final String OWNER = "gadget-shop-owner";
    private static final String MANAGER = "gadget-shop-central";
    private static final String STRANGER = "green-basket-owner";
    private static final String NOVEMBER = "{\"purpose\": \"Sales in November\", \"from\": \"2026-11-01\", \"to\": \"2026-11-30\"}";
    private static final ScriptedModel.Turn TELLS_SALES = says(result -> "Sales were " + result.get("data").get(0).get(0).asString() + ".");

    @Autowired
    MockMvcTester http;
    @Autowired
    ScriptedModel model;
    @Autowired
    ModelHealth modelHealth;
    @Autowired
    JsonMapper json;

    private final JdbcClient admin = TestDatabase.as("postgres");

    @BeforeEach
    @AfterEach
    void noRunningQuestions() {
        modelHealth.reset();
        await().atMost(Duration.ofSeconds(10)).until(() -> admin.sql("SELECT count(*) FROM run WHERE status = 'RUNNING'").query(Integer.class).single() == 0);
        admin.sql("UPDATE run SET answer_key = NULL").update();
    }

    // ------------------------------------------------------------------------------------------------ helpers

    private MvcTestResult post(String login, String path, Object body) {
        return http.post().uri("/api/v1" + path).with(jwt().jwt(token -> token.subject(login))).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body)).exchange();
    }

    private MvcTestResult get(String login, String path) {
        return http.get().uri("/api/v1" + path).with(jwt().jwt(token -> token.subject(login))).exchange();
    }

    private JsonNode body(MvcTestResult result) {
        return json.readTree(result.getResponse().getContentAsByteArray());
    }

    private MvcTestResult tryToAsk(String login, String text) {
        return post(login, "/questions", Map.of("text", text));
    }

    private JsonNode ask(String login, String text) {
        MvcTestResult accepted = tryToAsk(login, text);
        assertThat(accepted).hasStatus(202);
        return body(accepted);
    }

    private JsonNode finished(String login, JsonNode started) {
        String path = "/runs/" + started.get("runId").asString();
        await().atMost(Duration.ofSeconds(15)).pollInterval(Duration.ofMillis(50)).until(() -> !body(get(login, path)).get("status").asString().equals("RUNNING"));
        return body(get(login, path));
    }

    private static String text(JsonNode run) {
        return run.get("answer").get("blocks").get(0).get("markdown").asString();
    }

    // ------------------------------------------------------------------------------------------------ the normal way

    @Test
    void answersInTheBackgroundAndTellsTheProgress() {
        model.plays(calls("update_plan", "{\"steps\": [{\"text\": \"Look at November\", \"status\": \"in_progress\"}]}"), calls("get_sales", NOVEMBER), TELLS_SALES);

        JsonNode started = ask(OWNER, "How was November?");
        String events = new String(get(OWNER, "/runs/" + started.get("runId").asString() + "/events").getResponse().getContentAsByteArray(), StandardCharsets.UTF_8);

        assertThat(events).containsSubsequence("event:plan", "Look at November", "event:step", "\"purpose\":\"Sales in November\"", "\"status\":\"done\"", "event:answer",
                "\"label\":\"CERTIFIED\"").doesNotContain("event:failed");
        JsonNode run = finished(OWNER, started);
        assertThat(run.get("status").asString()).isEqualTo("DONE");
        assertThat(text(run)).startsWith("Sales were ");
        assertThat(admin.sql("SELECT cost_usd > 0 AND model = 'scripted' AND guide_version IS NOT NULL FROM run WHERE id = :id")
                .param("id", UUID.fromString(run.get("runId").asString())).query(Boolean.class).single()).isTrue();
    }

    @Test
    void remembersTheConversation() {
        model.plays(says("Hello."), says("In North as well."));
        JsonNode first = ask(OWNER, "Hi");
        finished(OWNER, first);
        String conversation = first.get("conversationId").asString();

        JsonNode second = body(post(OWNER, "/questions", Map.of("text", "And in North?", "conversationId", conversation)));
        finished(OWNER, second);

        assertThat(second.get("conversationId").asString()).isEqualTo(conversation);
        assertThat(model.prompts().getLast().getInstructions()).extracting(message -> message.getText()).containsSubsequence("Hi", "Hello.", "And in North?");
        assertThat(body(get(OWNER, "/conversations/" + conversation)).size()).isEqualTo(2);
        assertThat(body(get(OWNER, "/conversations")).get(0).get("firstQuestion").asString()).isEqualTo("Hi");
    }

    @Test
    void showsStepsAndResultsOnlyToTheUserOfTheRun() throws IOException {
        model.plays(calls("list_orders", "{\"purpose\": \"All orders\", \"from\": \"2026-12-01\", \"to\": \"2026-12-20\"}"), says("Here:\n{{table:r1}}"));
        JsonNode run = finished(OWNER, ask(OWNER, "All orders of December"));
        String path = "/runs/" + run.get("runId").asString();

        JsonNode last = body(get(OWNER, path + "/results/r1?page=1"));
        assertThat(last.get("rows").size()).isEqualTo(100);
        assertThat(last.get("totalRows").asInt()).isEqualTo(run.get("answer").get("blocks").get(1).get("rows").asInt()).isGreaterThan(2_000);
        assertThat(get(OWNER, path + "/results/r1?page=" + last.get("pages").asInt())).hasStatus(404);
        assertThat(body(get(OWNER, path + "/steps")).get(0).get("tool").asString()).isEqualTo("list_orders");
        try (XSSFWorkbook excel = new XSSFWorkbook(new ByteArrayInputStream(get(OWNER, path + "/results/r1.xlsx").getResponse().getContentAsByteArray()))) {
            assertThat(excel.getSheetAt(0).getLastRowNum()).isEqualTo(last.get("totalRows").asInt());
            assertThat(excel.getSheetAt(0).isRightToLeft()).isFalse();
        }

        for (String foreign : List.of("", "/events", "/steps", "/results/r1", "/results/r1.xlsx")) {
            assertThat(get(STRANGER, path + foreign)).as(foreign).hasStatus(404);
            assertThat(get(MANAGER, path + foreign)).as(foreign).hasStatus(404);
        }
        assertThat(post(STRANGER, path + "/cancel", Map.of())).hasStatus(404);
        assertThat(post(STRANGER, path + "/feedback", Map.of("rating", 1))).hasStatus(404);
        assertThat(post(OWNER, path + "/feedback", Map.of("rating", 1, "comment", "Good"))).hasStatus(204);
        assertThat(get(STRANGER, "/conversations/" + run.get("conversationId").asString())).hasStatus(404);
        assertThat(post(STRANGER, "/questions", Map.of("text", "And?", "conversationId", run.get("conversationId").asString()))).hasStatus(404);
    }

    @Test
    void writesAnExcelFileFromRightToLeftForAPersianShop() throws IOException {
        model.plays(calls("get_sales", NOVEMBER), says("{{table:r1}}"));
        JsonNode run = finished("bookshop-one-owner", ask("bookshop-one-owner", "فروش نوامبر"));

        try (XSSFWorkbook excel = new XSSFWorkbook(new ByteArrayInputStream(
                get("bookshop-one-owner", "/runs/" + run.get("runId").asString() + "/results/r1.xlsx").getResponse().getContentAsByteArray()))) {
            assertThat(excel.getSheetAt(0).isRightToLeft()).isTrue();
        }
    }

    @Test
    void checksTheRequest() {
        assertThat(tryToAsk(OWNER, " ")).hasStatus(400);
        assertThat(tryToAsk(OWNER, "x".repeat(1_001))).hasStatus(400);
        assertThat(tryToAsk("staff", "Hi")).hasStatus(403);
        assertThat(http.post().uri("/api/v1/questions").contentType(MediaType.APPLICATION_JSON).content("{\"text\": \"Hi\"}")).hasStatus(401);
    }

    // ------------------------------------------------------------------------------------------------ failures

    @Test
    void saysWhenTheProviderIsDownAndThenStopsAskingIt() {
        model.alwaysPlays(fails());
        for (int i = 0; i < 5; i++) {
            JsonNode run = finished(OWNER, ask(OWNER, "Question " + i));
            assertThat(run.get("status").asString()).isEqualTo("FAILED");
            assertThat(run.get("reason").asString()).isEqualTo("MODEL_UNAVAILABLE");
            assertThat(run.get("message").asString()).contains("assistant");
        }

        MvcTestResult refused = tryToAsk(OWNER, "One more");
        assertThat(refused).hasStatus(503).bodyJson().extractingPath("$.code").isEqualTo("MODEL_DOWN");
        assertThat(refused).headers().containsHeader("Retry-After");
        assertThat(finished(OWNER, ask(OWNER, "فروش دیروز")).get("status").asString()).as("quick questions still work").isEqualTo("DONE");
    }

    @Test
    void stopsWhenTheOwnerWantsIt() throws InterruptedException {
        CountDownLatch thinking = new CountDownLatch(1);
        model.plays(prompt -> {
            thinking.countDown();
            try {
                Thread.sleep(Duration.ofSeconds(30));
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            throw new IllegalStateException("interrupted");
        });
        JsonNode started = ask(OWNER, "Why?");
        thinking.await();

        assertThat(tryToAsk(OWNER, "Another question")).hasStatus(409).bodyJson().extractingPath("$.code").isEqualTo("ALREADY_RUNNING");
        assertThat(post(OWNER, "/runs/" + started.get("runId").asString() + "/cancel", Map.of())).hasStatus(204);
        assertThat(finished(OWNER, started).get("status").asString()).isEqualTo("CANCELLED");
        assertThat(new String(get(OWNER, "/runs/" + started.get("runId").asString() + "/events").getResponse().getContentAsByteArray(), StandardCharsets.UTF_8)).contains("event:cancelled");
        UUID run = UUID.fromString(started.get("runId").asString());
        await().atMost(Duration.ofSeconds(5)).until(() -> admin.sql("SELECT model_calls FROM run WHERE id = :id").param("id", run).query(Integer.class).single() == 1);
    }

    // ------------------------------------------------------------------------------------------------ limits

    @Test
    void startsOneRunForADoubleClick() throws Exception {
        model.alwaysPlays(says("Hello."));
        String key = UUID.randomUUID().toString();
        List<Future<String>> clicks;
        try (ExecutorService threads = Executors.newVirtualThreadPerTaskExecutor()) {
            Callable<String> click = () -> body(http.post().uri("/api/v1/questions").with(jwt().jwt(token -> token.subject(OWNER))).header("Idempotency-Key", key)
                    .contentType(MediaType.APPLICATION_JSON).content("{\"text\": \"Hi\"}").exchange()).get("runId").asString();
            clicks = threads.invokeAll(IntStream.range(0, 5).mapToObj(i -> click).toList());
        }
        String first = clicks.getFirst().get();
        for (Future<String> click : clicks) {
            assertThat(click.get()).isEqualTo(first);
        }
    }

    @Test
    void startsAtMostTwoQuestionsOfABusiness() throws Exception {
        List<String> logins = IntStream.range(0, 8).mapToObj(i -> "crowd-" + i).toList();
        logins.forEach(login -> admin.sql("INSERT INTO app_user (tenant_id, login, role) VALUES (5, :login, 'OWNER') ON CONFLICT DO NOTHING").param("login", login).update());
        CountDownLatch open = new CountDownLatch(1);
        model.alwaysPlays(prompt -> {
            try {
                open.await();
            } catch (InterruptedException e) {
                throw new IllegalStateException(e);
            }
            return says("Hello.").answer(prompt);
        });
        try (ExecutorService threads = Executors.newVirtualThreadPerTaskExecutor()) {
            List<Integer> answers = threads.invokeAll(logins.stream().map(login -> (Callable<Integer>) () -> tryToAsk(login, "Hi").getResponse().getStatus()).toList())
                    .stream().map(Future::resultNow).sorted().toList();
            assertThat(answers).containsExactly(202, 202, 429, 429, 429, 429, 429, 429);
        } finally {
            open.countDown();
        }
    }

    @Test
    void stopsAtTheDailyLimitButNotForQuickQuestions() {
        admin.sql("""
                WITH c AS (INSERT INTO conversation (tenant_id, user_id) SELECT tenant_id, id FROM app_user WHERE login = 'night-shop-owner' RETURNING *)
                INSERT INTO run (conversation_id, tenant_id, user_id, question, access, status, model) SELECT id, tenant_id, user_id, 'x', '{}', 'DONE', 'm' FROM c, generate_series(1, 200)""").update();
        try {
            MvcTestResult refused = tryToAsk("night-shop-owner", "How are things?");
            assertThat(refused).hasStatus(429).bodyJson().extractingPath("$.code").isEqualTo("DAILY_LIMIT");
            assertThat(refused).bodyJson().extractingPath("$.detail").asString().contains("سهم سؤال‌های امروز");
            assertThat(refused).bodyJson().extractingPath("$.retryAt").asString().contains("T00:00");
            assertThat(tryToAsk("night-shop-owner", "فروش دیروز")).hasStatus(202);
        } finally {
            admin.sql("DELETE FROM run WHERE question = 'x'").update();
        }
    }

    // ------------------------------------------------------------------------------------------------ repeated questions

    @Test
    void answersQuickQuestionsWithoutAModel() {
        model.plays();
        JsonNode buttons = body(get(OWNER, "/quick-questions"));
        assertThat(buttons.size()).isEqualTo(10);
        assertThat(body(get(MANAGER, "/quick-questions")).size()).as("without the one about margins").isEqualTo(9);

        for (String login : List.of(OWNER, "bookshop-one-owner", STRANGER)) {
            for (JsonNode button : body(get(login, "/quick-questions"))) {
                JsonNode run = finished(login, ask(login, button.get("label").asString()));
                assertThat(run.get("status").asString()).as(button.get("label").asString()).isEqualTo("DONE");
                assertThat(run.get("answer").get("label").asString()).isEqualTo("CERTIFIED");
                assertThat(text(run)).doesNotContain("{", "null");
            }
        }
        assertThat(text(finished(OWNER, ask(OWNER, "How much did we sell yesterday?")))).startsWith("Sales yesterday (Monday 21 December) were **").contains("euro", "%");
        assertThat(text(finished(OWNER, ask(OWNER, "دیروز چقدر فروختیم؟")))).startsWith("فروش دیروز (دوشنبه ۲۱ دسامبر) **").contains("یورو", "٪");
        assertThat(text(finished("bookshop-one-owner", ask("bookshop-one-owner", "فروش دیروز")))).startsWith("فروش دیروز (دوشنبه ۳۰ آذر) **");
        assertThat(model.prompts()).isEmpty();
    }

    /** README.md and README.fa.md promise that these questions work without a key. */
    @ParameterizedTest
    @CsvSource({OWNER + ", What were the top 3 selling products last month?", OWNER + ", How much did we sell last week?",
            "bookshop-one-owner, سه محصول پرفروش ماه گذشته کدام بودند؟", "bookshop-one-owner, دیروز چقدر فروختیم؟", "bookshop-one-owner, هفته گذشته چقدر فروختیم؟"})
    void answersTheQuestionsOfTheReadmeWithoutAModel(String login, String question) {
        model.plays();

        assertThat(finished(login, ask(login, question)).at("/answer/label").asString()).isEqualTo("CERTIFIED");
        assertThat(model.prompts()).isEmpty();
    }

    @Test
    void showsAnAnswerAgainWhileNothingHasChanged() {
        model.plays(calls("get_sales", NOVEMBER), TELLS_SALES);
        JsonNode first = finished(OWNER, ask(OWNER, "What was our revenue in the last month, please?"));

        JsonNode again = finished(OWNER, ask(OWNER, "what was our revenue in the last month please"));
        assertThat(model.prompts()).as("no more calls of the model").hasSize(2);
        assertThat(again.get("runId").asString()).isNotEqualTo(first.get("runId").asString()).isEqualTo(again.get("answer").get("runId").asString());
        assertThat(text(again)).isEqualTo(text(first));
        assertThat(again.get("answer").get("answeredOn").asString()).isEqualTo("2026-12-22");
        assertThat(get(OWNER, "/runs/" + again.get("runId").asString() + "/results/r1")).hasStatusOk();

        model.plays(calls("get_sales", NOVEMBER), TELLS_SALES);
        finished(MANAGER, ask(MANAGER, "What was our revenue in the last month, please?"));
        assertThat(model.prompts()).as("another user with other rights").hasSize(2);

        admin.sql("UPDATE sales_order SET updated_at = updated_at + interval '1 second' WHERE id = (SELECT min(id) FROM sales_order WHERE tenant_id = 2 AND business_date = '2026-11-10')").update();
        model.plays(calls("get_sales", NOVEMBER), TELLS_SALES);
        JsonNode anew = finished(OWNER, ask(OWNER, "What was our revenue in the last month, please?"));
        assertThat(model.prompts()).as("after a correction in November").hasSize(2);

        assertThat(post(OWNER, "/runs/" + anew.get("runId").asString() + "/feedback", Map.of("rating", -1))).hasStatus(204);
        model.plays(calls("get_sales", NOVEMBER), TELLS_SALES);
        finished(OWNER, ask(OWNER, "What was our revenue in the last month, please?"));
        assertThat(model.prompts()).as("after a bad rating").hasSize(2);
    }

    @Test
    void tellsThePageAboutTheBusiness() {
        assertThat(get("bookshop-one-owner", "/me")).bodyJson().extractingPath("$.calendar").isEqualTo("PERSIAN");
        assertThat(get("bookshop-one-owner", "/me")).bodyJson().extractingPath("$.locale").isEqualTo("fa-IR");
    }
}
