package com.agenticreporter.answer;

import com.agenticreporter.reports.ColumnKind;
import com.agenticreporter.reports.Label;
import com.agenticreporter.results.ResultColumn;
import com.agenticreporter.results.StoredResult;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

class NumberCheckTest {

    private static final JsonMapper JSON = JsonMapper.builder().enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS).build();

    private static Evidence evidence() {
        Evidence evidence = new Evidence("thousand toman");
        evidence.addRows(new StoredResult("r1", "", Label.CERTIFIED,
                List.of(new ResultColumn("sales", "", ColumnKind.AMOUNT), new ResultColumn("orders", "", ColumnKind.NUMBER), new ResultColumn("sales_change", "", ColumnKind.PERCENT)),
                List.of(row("14123", "159", "-17.8"), row("3572835.5", "3438", "-9.9"), row("2370816", "44", "10.6"), row("816746.5", "991", "0.4")), true), 20);
        evidence.addText("The report covers at most 92 days per call");
        return evidence;
    }

    private static List<Object> row(String... cells) {
        return Stream.of(cells).<Object>map(BigDecimal::new).toList();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "Sales were 14,123 thousand toman.", "فروش ۱۴٬۱۲۳ هزار تومان بود.", "فروش **۱۴٬۱۲۳** هزار تومان بود.", "Sales were 14,123,000 toman.", "14.1 million toman",
            "Sales fell by 17.8%.", "about 10% fewer", "about 18 percent less", "۱۷٫۸٪ کمتر", "۱۷٫۸ درصد",
            "3.57 billion toman", "3,573 million toman", "3,572,835.5", "about 2.37 billion toman", "817 million toman", "۳٫۵۷ میلیارد تومان",
            "159 orders on 21 December 2026, until 09:28", "on December 21, 2026", "from 14 to 20 December", "۲۱ دسامبر ۲۰۲۶", "۱۵ تا ۲۱ دسامبر", "۳۰ آذر ۱۴۰۵", "ساعت ۱۸ تا ۲۲", "2026-12-21",
            "both of the 2 branches", "at most 92 days", "{{table:r17}}", "3438 rows"})
    void acceptsNumbersThatStandInAResult(String answer) {
        assertThat(NumberCheck.unknownNumbers(answer, evidence())).isEmpty();
    }

    @ParameterizedTest
    @CsvSource(delimiter = ';', value = {
            "2 billion toman; rounded by more than 1%",
            "816 million toman; cut, not rounded",
            "14,124 thousand toman; one digit is wrong",
            "14,123 toman; the unit is wrong",
            "14,123 million toman; the unit is wrong",
            "17.9%; no such percentage",
            "159%; a number of orders is no percentage",
            "5 orders; a small number with a unit",
            "۱۵٬۰۰۰ هزار تومان; Persian digits",
            "3440 orders; rounded in no usual way"})
    void findsNumbersThatStandInNoResult(String answer, String reason) {
        assertThat(NumberCheck.unknownNumbers(answer, evidence())).as(reason).hasSize(reason.startsWith("rounded in no") ? 0 : 1);
    }

    /**
     * 26 answers of a real model with the results it had seen. Two numbers must be found: one was cut instead of rounded, and
     * one is a round limit that stands in no result.
     */
    @Test
    void findsTheTwoUnknownNumbersInTheRecordedAnswers() throws IOException {
        List<String> unknown = new ArrayList<>();
        JsonNode runs = JSON.readTree(Files.readString(Path.of("src/test/resources/answer/recorded_answers.json")));
        for (JsonNode run : runs) {
            NumberCheck.unknownNumbers(run.get("answer").asString(), evidenceOf(run)).forEach(number -> unknown.add(run.get("id").asString() + ": " + number));
        }

        assertThat(runs.size()).isEqualTo(26);
        assertThat(unknown).hasSize(2).anyMatch(number -> number.contains("816")).anyMatch(number -> number.contains("800"));
    }

    private static Evidence evidenceOf(JsonNode run) {
        Evidence evidence = new Evidence("thousand toman");
        evidence.addKnown(30);
        for (JsonNode step : run.get("steps")) {
            List<List<Object>> rows = new ArrayList<>();
            for (JsonNode row : step.get("data")) {
                rows.add(row.valueStream().map(cell -> cell.isNumber() ? (Object) cell.decimalValue() : cell.isNull() ? null : cell.asString()).toList());
            }
            if (step.get("tool").asString().equals("calculate")) {
                rows.stream().flatMap(List::stream).filter(BigDecimal.class::isInstance).forEach(value -> evidence.addCalculated((BigDecimal) value));
            } else {
                List<ResultColumn> columns = step.get("columns").valueStream().map(name -> new ResultColumn(name.asString(), "", ColumnKind.NUMBER)).toList();
                evidence.addRows(new StoredResult("r", "", Label.COMPUTED, columns, rows, true), rows.size());
                if (step.get("rows").isNumber()) {
                    evidence.addKnown(step.get("rows").asInt());
                }
            }
            if (step.get("ticket").isNumber()) {
                evidence.addKnown(step.get("ticket").asInt());
            }
            step.get("notes").forEach(note -> evidence.addText(note.asString()));
            List<LocalDate> days = Stream.of("from", "to", "compareFrom", "compareTo").map(step::get).map(day -> day.isNull() ? null : day.asString())
                    .filter(Objects::nonNull).filter(day -> day.startsWith("20")).map(LocalDate::parse).toList();
            days.forEach(first -> days.forEach(last -> evidence.addKnown(ChronoUnit.DAYS.between(first, last) + 1)));
        }
        return evidence;
    }
}
