package com.agenticreporter.agent;

import com.agenticreporter.answer.Answer;
import com.agenticreporter.answer.Block;
import com.agenticreporter.conversation.AnswerKind;
import com.agenticreporter.conversation.Conversations;
import com.agenticreporter.conversation.Exchange;
import com.agenticreporter.conversation.NewRun;
import com.agenticreporter.conversation.RunCost;
import com.agenticreporter.conversation.FailureReason;
import com.agenticreporter.conversation.RunSteps;
import com.agenticreporter.conversation.Runs;
import com.agenticreporter.conversation.StepRecord;
import com.agenticreporter.identity.AccessScope;
import com.agenticreporter.identity.AccessScopes;
import com.agenticreporter.reports.Label;
import com.agenticreporter.results.ResultStore;
import com.agenticreporter.support.IntegrationTest;
import com.agenticreporter.support.ScriptedModel;
import com.agenticreporter.support.ScriptedModel.Call;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.tool.ToolCallingChatOptions;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

import static com.agenticreporter.support.ScriptedModel.calls;
import static com.agenticreporter.support.ScriptedModel.fails;
import static com.agenticreporter.support.ScriptedModel.isCut;
import static com.agenticreporter.support.ScriptedModel.lastToolReply;
import static com.agenticreporter.support.ScriptedModel.refuses;
import static com.agenticreporter.support.ScriptedModel.says;
import static com.agenticreporter.support.ScriptedModel.systemText;
import static com.agenticreporter.support.ScriptedModel.toolReplies;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** The loop with a model that follows a script. Everything else is real: the tools, the lock, the database. */
@IntegrationTest
class ReportAgentIT {

    private static final String OWNER = "gadget-shop-owner";
    private static final String MANAGER = "gadget-shop-central";
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 22);
    private static final BudgetProperties BUDGET = new BudgetProperties(Duration.ofMinutes(3), 20, 40, 16_000, Duration.ofSeconds(30));
    private static final String SALES_YESTERDAY = "{\"purpose\": \"Sales yesterday\", \"from\": \"2026-12-21\", \"to\": \"2026-12-21\"}";

    @Autowired
    ReportAgent agent;
    @Autowired
    ScriptedModel model;
    @Autowired
    AccessScopes accessScopes;
    @Autowired
    Conversations conversations;
    @Autowired
    Runs runs;
    @Autowired
    RunSteps steps;
    @Autowired
    ResultStore resultStore;

    private UUID runId;

    private Run run(String login, String question, boolean sql, BudgetProperties budget) {
        AccessScope scope = accessScopes.of(login);
        runId = runs.start(new NewRun(conversations.open(scope), scope.business().id(), scope.userId(), null, question, "{}", "test", "scripted"));
        return new Run(runId, scope, question, TODAY, sql, new Budget(budget), () -> true);
    }

    private Run run(String login, String question) {
        return run(login, question, true, BUDGET);
    }

    @AfterEach
    void endRun() {
        if (runId != null) {
            runs.fail(runId, FailureReason.INTERRUPTED, null, RunCost.NONE);
        }
    }

    private static String sales(JsonNode result) {
        return "Sales were " + result.get("data").get(0).get(0).asString() + " euros from " + result.get("data").get(0).get(1).asString() + " orders.";
    }

    private static String textOf(Answer answer) {
        return answer.blocks().stream().filter(Block.Text.class::isInstance).map(block -> ((Block.Text) block).markdown()).reduce("", (one, other) -> one + other);
    }

    @Test
    void answersASimpleQuestionFromAReport() {
        model.plays(calls("get_sales", SALES_YESTERDAY), says(ReportAgentIT::sales));
        Run run = run(OWNER, "How much did we sell yesterday?");

        Answer answer = agent.answer(run, List.of()).answer();

        assertThat(answer.kind()).isEqualTo(AnswerKind.ANSWER);
        assertThat(answer.label()).isEqualTo(Label.CERTIFIED);
        assertThat(textOf(answer)).startsWith("Sales were ").endsWith(" orders.");
        assertThat(steps.of(run.id())).singleElement().satisfies(step -> {
            assertThat(step.tool()).isEqualTo("get_sales");
            assertThat(step.purpose()).isEqualTo("Sales yesterday");
            assertThat(step.status()).isEqualTo("OK");
            assertThat(step.resultId()).isEqualTo("r1");
        });
        assertThat(resultStore.find(run.id(), "r1")).hasValueSatisfying(result -> {
            assertThat(result.title()).isEqualTo("Sales yesterday");
            assertThat(result.rows()).isEqualTo(run.results().get("r1").rows());
        });
        assertThat(run.periods()).singleElement().satisfies(used -> assertThat(used.state()).contains("/"));
        assertThat(run.budget().modelCalls()).isEqualTo(2);
        assertThat(run.budget().cacheReadTokens()).isEqualTo(10_000);
    }

    @Test
    void asksAgainIfTheAnswerIsInOtherLettersThanTheQuestion() {
        model.plays(calls("get_sales", SALES_YESTERDAY), says(result -> "فروش دیروز خوب بود."), says(ReportAgentIT::sales));
        Run run = run(OWNER, "How much did we sell yesterday?");

        assertThat(textOf(agent.answer(run, List.of()).answer())).startsWith("Sales were ");
        assertThat(run.budget().modelCalls()).isEqualTo(3);
    }

    @Test
    void showsAnAnswerInOtherLettersIfTheSecondOneIsWorse() {
        model.plays(calls("get_sales", SALES_YESTERDAY), says(result -> "فروش دیروز خوب بود."), says("Sales were 987,654 euros."));

        Answer answer = agent.answer(run(OWNER, "How much did we sell yesterday?"), List.of()).answer();

        assertThat(textOf(answer)).isEqualTo("فروش دیروز خوب بود.");
    }

    @Test
    void givesTheModelTheGuideTheBusinessAndTheConversation() {
        model.plays(says("Hello."));
        agent.answer(run(OWNER, "And in North?"), List.of(new Exchange("How much did we sell yesterday?", "9,482.30 euros.")));

        Prompt prompt = model.prompts().getFirst();
        assertThat(systemText(prompt)).contains("write one SELECT with run_sql", "Gross margin: SUM(net)", "Gadget Shop", "| last week | 2026-12-14 | 2026-12-20 |",
                "| the same days of last month | 2026-11-01 | 2026-11-21 |", "The week starts on Monday").doesNotContain("[sql]", "[costs]", "<<", "query_data");
        assertThat(prompt.getInstructions()).extracting(message -> message.getText()).containsSubsequence("How much did we sell yesterday?", "9,482.30 euros.", "And in North?");
        assertThat(toolNames(prompt)).isSorted().contains("get_profit", "run_sql", "lookup", "calculate", "show_chart", "update_plan", "ask_owner", "report_missing_data")
                .doesNotContain("query_data").hasSize(13);
    }

    @Test
    void hidesCostsAndSqlFromThoseWhoMayNotUseThem() {
        model.plays(calls(new Call("get_profit", SALES_YESTERDAY), new Call("run_sql", "{\"purpose\": \"x\", \"sql\": \"SELECT 1\"}")), says("This is not possible."));
        agent.answer(run(MANAGER, "What is our margin?", false, BUDGET), List.of());

        assertThat(toolNames(model.prompts().getFirst())).doesNotContain("get_profit", "run_sql").contains("query_data");
        assertThat(systemText(model.prompts().getFirst())).contains("This user may not see costs and margins", "query_data", "Central")
                .doesNotContain("get_profit", "run_sql", "unit_cost", "Gross margin", "North");
        assertThat(toolReplies(model.prompts().getLast())).extracting(reply -> reply.get("error").asString()).containsExactly("UNKNOWN_TOOL", "UNKNOWN_TOOL");
    }

    @Test
    void describesTheParametersOfATool() {
        model.plays(says("Hello."));
        agent.answer(run(OWNER, "Hi"), List.of());

        assertThat(options(model.prompts().getFirst()).getToolCallbacks()).filteredOn(tool -> tool.getToolDefinition().name().equals("get_sales")).singleElement()
                .satisfies(tool -> {
                    String schema = tool.getToolDefinition().inputSchema();
                    assertThat(schema).contains("\"compare_from\"", "\"group_by\"", "\"order_by\"", "First day, such as").doesNotContain("compareFrom", "\"product\"");
                    assertThat(new JsonMapper().readTree(schema).get("required").values()).extracting(JsonNode::asString).containsExactlyInAnyOrder("purpose", "from", "to");
                });
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "get_sales | {\"purpose\": \"x\", \"from\": \"2026-12-21\", \"to\": \"2026-12-21\", \"group_by\": \"colour\"} | INVALID_INPUT | group_by is one of day",
            "get_sales | {\"purpose\": \"x\", \"from\": \"yesterday\", \"to\": \"2026-12-21\"} | INVALID_INPUT | from must be an existing date",
            "get_sales | {\"purpose\": \"x\", \"from\": \"1405-13-01\", \"to\": \"2026-12-21\"} | INVALID_INPUT | from must be an existing date",
            "get_sales | {\"purpose\": \"x\", \"from\": \"2026-12-21\", \"to\": \"2026-12-21\", \"product\": \"x\"} | INVALID_INPUT | There is no parameter product. The parameters are",
            "get_sales | {\"purpose\": \"x\", \"from\": | INVALID_INPUT | not valid JSON",
            "get_sales | {\"purpose\": \"x\", \"from\": \"2026-12-21\", \"to\": \"2026-12-21\", \"limit\": \"many\"} | INVALID_INPUT | The value of limit",
            "get_sales | {\"purpose\": \"x\", \"from\": \"2026-12-21\", \"to\": \"2026-12-21\", \"branch\": \"Paris\"} | UNKNOWN_NAME | There is no branch",
            "list_orders | {\"purpose\": \"x\", \"from\": \"2025-12-21\", \"to\": \"2026-12-21\"} | RANGE_TOO_LONG | at most 92 days",
            "run_sql | {\"purpose\": \"x\", \"sql\": \"DELETE FROM orders\"} | SQL_NOT_ALLOWED | Only SELECT",
            "run_sql | {\"purpose\": \"x\", \"sql\": \"SELECT colour FROM orders\"} | SQL_ERROR | colour",
            "run_sql | {\"purpose\": \"x\", \"sql\": \"SELECT branch, sum(net) AS total FROM orders GROUP BY branch ORDER BY total - 1\"} | SQL_ERROR | You gave this name with AS",
            "calculate | {\"purpose\": \"x\", \"expression\": \"sum(r7.sales)\"} | INVALID_INPUT | There is no result r7",
            "update_plan | {\"steps\": []} | INVALID_INPUT | A plan has",
            "report_missing_data | {\"topic\": \"love\", \"detail\": \"x\"} | INVALID_INPUT | topic is one of stock",
            "show_chart | {\"purpose\": \"x\", \"result_id\": \"r1\", \"type\": \"bar\", \"x\": \"day\", \"y\": \"sales\", \"title\": \"x\"} | INVALID_INPUT | A chart needs"})
    void explainsAnErrorToTheModel(String tool, String arguments, String code, String message) {
        model.plays(calls(tool, arguments), says("This did not work."));
        Run run = run(OWNER, "A question");
        agent.answer(run, List.of());

        JsonNode reply = lastToolReply(model.prompts().getLast());
        assertThat(reply.get("error").asString()).isEqualTo(code);
        assertThat(reply.get("message").asString()).contains(message);
        assertThat(steps.of(run.id())).extracting(StepRecord::errorCode).containsExactly(code);
    }

    @Test
    void givesTheModelASecondChanceAfterAWrongNumber() {
        model.plays(calls("get_sales", SALES_YESTERDAY), says("Sales were 987,654 euros."), says(ReportAgentIT::sales));

        Answer answer = agent.answer(run(OWNER, "How much did we sell yesterday?"), List.of()).answer();

        assertThat(textOf(answer)).startsWith("Sales were ").doesNotContain("987,654");
        assertThat(model.prompts().getLast().getInstructions().getLast().getText()).contains("stand in no result", "987,654");
        assertThat(toolReplies(model.prompts().getLast())).as("the second call still knows the results").hasSize(1);
    }

    @Test
    void showsOnlyTheTablesAfterTwoWrongNumbers() {
        model.plays(calls("get_sales", SALES_YESTERDAY), says("Sales were 987,654."), says("Sales were 987,655."));

        Answer answer = agent.answer(run(OWNER, "How much did we sell yesterday?"), List.of()).answer();

        assertThat(answer.kind()).isEqualTo(AnswerKind.ANSWER);
        assertThat(textOf(answer)).contains("I could not").doesNotContain("987");
        assertThat(answer.blocks().getLast()).isInstanceOfSatisfying(Block.Table.class, table -> assertThat(table.resultId()).isEqualTo("r1"));
    }

    @Test
    void neverShowsATextThatWasCutOrRefused() {
        model.plays(isCut(), says("We sell gadgets."));
        assertThat(textOf(agent.answer(run(OWNER, "What do we sell?"), List.of()).answer())).isEqualTo("We sell gadgets.");
        endRun();

        model.plays(refuses(), refuses());
        Answer answer = agent.answer(run(OWNER, "What do we sell?"), List.of()).answer();
        assertThat(answer.kind()).isEqualTo(AnswerKind.MESSAGE);
        assertThat(textOf(answer)).contains("I could not");
    }

    @Test
    void asksTheOwnerBackAndEndsTheLoop() {
        String question = "{\"question\": \"Which Sara?\", \"options\": [\"Sara (Central)\", \"Sara (North)\"]}";
        model.plays(calls("ask_owner", question));
        Answer answer = agent.answer(run(OWNER, "How is Sara doing?"), List.of()).answer();
        assertThat(answer.kind()).isEqualTo(AnswerKind.CLARIFICATION);
        assertThat(answer.options()).containsExactly("Sara (Central)", "Sara (North)");
        endRun();

        model.plays(calls(new Call("ask_owner", question), new Call("get_sales", SALES_YESTERDAY)), says("Let us see."));
        assertThat(agent.answer(run(OWNER, "How is Sara doing?"), List.of()).answer().question()).as("together with another tool the loop goes on, but the question counts")
                .isEqualTo("Which Sara?");
    }

    @Test
    void refusesMoreDataWhenTheBudgetIsNearlyUsed() {
        BudgetProperties four = new BudgetProperties(Duration.ofMinutes(3), 20, 4, 16_000, Duration.ofSeconds(30));
        Call call = new Call("get_sales", SALES_YESTERDAY);
        model.plays(calls(call, call, call), says(prompt -> "It is open what happened before."));

        Answer answer = agent.answer(run(OWNER, "Why?", true, four), List.of()).answer();

        assertThat(toolReplies(model.prompts().getLast())).extracting(reply -> reply.path("error").asString("")).containsExactly("", "", "BUDGET_USED");
        assertThat(textOf(answer)).startsWith("It is open");
    }

    @Test
    void stopsAtAHardLimitAndKeepsTheTables() {
        BudgetProperties threeCalls = new BudgetProperties(Duration.ofMinutes(3), 3, 40, 16_000, Duration.ofSeconds(30));
        model.alwaysPlays(calls("get_sales", SALES_YESTERDAY));
        Run run = run(OWNER, "Why?", true, threeCalls);

        assertThatThrownBy(() -> agent.answer(run, List.of())).isInstanceOfSatisfying(RunStopped.class, e -> assertThat(e.reason()).isEqualTo(RunStopped.Reason.LIMIT_REACHED));
        assertThat(model.prompts()).hasSize(3);
        assertThat(ReportAgent.tables(run)).isNotEmpty();
    }

    @Test
    void stopsBeforeTheNextStepWhenTheOwnerWantsIt() {
        AtomicBoolean wanted = new AtomicBoolean(true);
        Run started = run(OWNER, "Why?");
        Run run = new Run(started.id(), started.scope(), "Why?", TODAY, true, new Budget(BUDGET), wanted::get);
        model.alwaysPlays(prompt -> {
            wanted.set(false);
            return calls("get_sales", SALES_YESTERDAY).answer(prompt);
        });

        assertThatThrownBy(() -> agent.answer(run, List.of())).isInstanceOfSatisfying(RunStopped.class, e -> assertThat(e.reason()).isEqualTo(RunStopped.Reason.CANCELLED));
        assertThat(model.prompts()).hasSize(1);
    }

    @Test
    void saysWhenTheProviderIsDown() {
        model.plays(fails());

        assertThatThrownBy(() -> agent.answer(run(OWNER, "How much?"), List.of())).isInstanceOf(ModelUnavailable.class);
    }

    @Test
    void showsALongListWithoutSendingItToTheModel() {
        model.plays(calls("list_orders", "{\"purpose\": \"All orders of this month\", \"from\": \"2026-12-01\", \"to\": \"2026-12-22\"}"), says("Here they are:\n\n{{table:r1}}"));
        Run run = run(OWNER, "Give me all sales of this month");
        Answer answer = agent.answer(run, List.of()).answer();

        JsonNode seen = lastToolReply(model.prompts().getLast());
        int rows = seen.get("rows").asInt();
        assertThat(rows).isGreaterThan(2_000);
        assertThat(seen.get("data").size()).isEqualTo(20);
        assertThat(seen.get("not_shown").asString()).startsWith((rows - 20) + " more rows");
        assertThat(seen.toString().length()).isLessThan(4_000);
        assertThat(seen.get("notes").toString()).contains("is today and not over");
        assertThat(answer.blocks().getLast()).isInstanceOfSatisfying(Block.Table.class, table -> assertThat(table.rows()).isEqualTo(rows));
        assertThat(resultStore.find(run.id(), "r1").orElseThrow().rows()).hasSize(rows);
    }

    @Test
    void runsAQueryOfTheModelAndDrawsAChart() {
        model.plays(
                calls("run_sql", "{\"purpose\": \"Orders per branch\", \"sql\": \"SELECT branch, sum(net) AS sales, count(net) AS n FROM orders WHERE business_date = '2026-12-21' AND employee <> 'x' GROUP BY branch ORDER BY branch -- all\"}"),
                calls(new Call("calculate", "{\"purpose\": \"Share\", \"expression\": \"round(r1.sales[1] / sum(r1.sales) * 100, 1)\"}"),
                        new Call("show_chart", "{\"purpose\": \"Chart\", \"result_id\": \"r1\", \"type\": \"bar\", \"x\": \"branch\", \"y\": [\"sales\"], \"title\": \"Sales\"}")),
                prompt -> says("The first branch made " + toolReplies(prompt).get(1).get("data").get(0).get(0).asString() + "%.\n{{chart:c1}}").answer(prompt));
        Run run = run(OWNER, "Compare the branches");
        Answer answer = agent.answer(run, List.of()).answer();

        assertThat(answer.label()).isEqualTo(Label.COMPUTED);
        assertThat(answer.blocks().getLast()).isInstanceOfSatisfying(Block.Chart.class, chart -> {
            assertThat(chart.data()).hasSize(2);
            assertThat(chart.data().getFirst()).hasSize(2);
        });
        assertThat(steps.of(run.id()).getFirst().executed()).startsWith("SELECT branch").doesNotContain("-- all");
    }

    @Test
    void warnsAboutTypicalMistakesInAQuery() {
        model.plays(calls("run_sql", "{\"purpose\": \"x\", \"sql\": \"SELECT sum(net) AS s FROM order_items WHERE product = 'Wirelss mouse'\"}"), says("Nothing."));
        agent.answer(run(OWNER, "How many mice did we sell?"), List.of());

        assertThat(lastToolReply(model.prompts().getLast()).get("notes").toString()).contains("no date filter", "There is no product named Wirelss mouse", "Wireless mouse");
    }

    @Test
    void asksForAPlanAfterThreeQueries() {
        Call call = new Call("get_sales", SALES_YESTERDAY);
        model.plays(calls(call, call, call), says("Done."));
        agent.answer(run(OWNER, "Why?"), List.of());
        assertThat(lastToolReply(model.prompts().getLast()).get("notes").toString()).contains("Call update_plan now");
        endRun();

        model.plays(calls("update_plan", "{\"steps\": [{\"text\": \"Look\", \"status\": \"in_progress\"}]}"), calls(call, call, call), says("Done."));
        agent.answer(run(OWNER, "Why?"), List.of());
        assertThat(lastToolReply(model.prompts().getLast()).has("notes")).isFalse();
    }

    @Test
    void readsOneViewWithFixedParametersWhenSqlIsOff() {
        model.plays(calls("query_data", """
                {"purpose": "Refunds", "view": "orders", "measures": [{"function": "sum", "column": "net"}, {"function": "count_distinct", "column": "employee"}],
                 "filters": [{"column": "business_date", "operator": ">=", "value": "2026-12-01"}, {"column": "channel", "operator": "in", "value": ["APP", "it's"]}],
                 "group_by": ["branch"], "order_by": "sum_net", "direction": "desc", "limit": 5}"""), says("Done."));
        Run run = run(OWNER, "Sales in the app?", false, BUDGET);
        agent.answer(run, List.of());

        assertThat(lastToolReply(model.prompts().getLast()).get("columns").toString()).isEqualTo("[\"branch\",\"sum_net\",\"count_distinct_employee\"]");
        assertThat(steps.of(run.id()).getFirst().executed()).contains("channel IN ('APP', 'it''s')", "ORDER BY sum_net DESC", "LIMIT 5");
    }

    @Test
    void writesDatesInTheCalendarOfTheBusiness() {
        model.plays(calls(new Call("get_sales", "{\"purpose\": \"x\", \"from\": \"1405-09-29\", \"to\": \"1405-09-30\", \"group_by\": \"day\"}"),
                new Call("lookup", "{\"purpose\": \"x\", \"text\": \"۱۵ آذر\"}")), says("Done."));
        agent.answer(run("bookshop-one-owner", "فروش دو روز آخر آذر؟"), List.of());

        assertThat(systemText(model.prompts().getFirst())).contains("Now: Tuesday 1 Dey 1405 (22 December 2026)", "| last month | 2026-11-22 | 2026-12-21 | Azar 1405, month_label 1405-09 |",
                "| last week | 2026-12-12 | 2026-12-18 | 21 Azar 1405 to 27 Azar 1405 |").doesNotContain("this month, complete days");
        assertThat(toolReplies(model.prompts().getLast()).get(0).get("data").toString()).contains("2026-12-20 (29 Azar 1405)", "2026-12-21 (30 Azar 1405)");
        assertThat(toolReplies(model.prompts().getLast()).get(1).get("day").toString()).contains("2026-12-06", "Sunday", "15 Azar 1405");
    }

    @Test
    void recordsWhatTheSystemDoesNotHave() {
        model.plays(calls("report_missing_data", "{\"topic\": \"stock\", \"detail\": \"How many headphones are left\"}"),
                says(reply -> "I cannot say this. The request was recorded (no. " + reply.get("ticket").asString() + ")."));
        Answer answer = agent.answer(run(OWNER, "How many headphones are left?"), List.of()).answer();

        assertThat(answer.kind()).isEqualTo(AnswerKind.MESSAGE);
        assertThat(answer.label()).isNull();
        assertThat(textOf(answer)).contains("recorded (no. ");
    }

    private static ToolCallingChatOptions options(Prompt prompt) {
        return (ToolCallingChatOptions) prompt.getOptions();
    }

    private static List<String> toolNames(Prompt prompt) {
        return options(prompt).getToolCallbacks().stream().map(tool -> tool.getToolDefinition().name()).toList();
    }
}
