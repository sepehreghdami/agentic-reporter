package com.agenticreporter.agent.tools;

import com.agenticreporter.reports.ColumnKind;
import com.agenticreporter.reports.Label;
import com.agenticreporter.reports.ReportException;
import com.agenticreporter.results.ResultColumn;
import com.agenticreporter.results.StoredResult;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CalculatorTest {

    private static final Map<String, StoredResult> RESULTS = Map.of(
            "r1", result("r1", Label.CERTIFIED, true, "120", "100", null, "80"),
            "r2", result("r2", Label.COMPUTED, true, "50"),
            "r3", result("r3", Label.CERTIFIED, false, "1", "2"));

    private static StoredResult result(String id, Label label, boolean complete, String... sales) {
        List<List<Object>> rows = Arrays.stream(sales).map(value -> Arrays.<Object>asList("Latte", value == null ? null : new BigDecimal(value))).toList();
        return new StoredResult(id, null, label, List.of(new ResultColumn("product", "Product", ColumnKind.TEXT), new ResultColumn("sales", "Sales", ColumnKind.AMOUNT)), rows, complete);
    }

    @ParameterizedTest
    @CsvSource({
            "1 + 2 * 3, 7", "(1 + 2) * 3, 9", "10 - 4 - 3, 3", "100 / 8, 12.5", "2 / 3, 0.6667", "-2 * -3, 6", "- (4 - 6), 2",
            "'(r1.sales[1] - r1.sales[2]) / r1.sales[2] * 100', 20", "sum(r1.sales), 300", "avg(r1.sales), 100", "count(r1.sales), 3", "'min(r1.sales) + max(r1.sales)', 200",
            "'round(2 / 3, 2)', 0.67", "round(12.5), 13", "abs(3 - 10), 7", "'round(r1.sales[1] / sum(r1.sales) * 100, 1)', 40"})
    void calculates(String expression, BigDecimal expected) {
        assertThat(Calculator.calculate(expression, RESULTS).value()).isEqualByComparingTo(expected);
    }

    @ParameterizedTest
    @CsvSource({
            "1 / 0, Division by zero", "r9.sales[1], There is no result r9", "r1.price[1], r1 has no column price. It has: product, sales", "r1.sales[5], r1 has the rows 1 to 4",
            "r1.sales[0], r1 has the rows 1 to 4", "r1.sales[3], is empty", "r1.product[1], holds no numbers", "r1.sales * 2, is a column", "sum(r3.sales), was cut", "1 + , ends too early",
            "(1 + 2, A ) is missing", "1 2, left over", "sqrt(4), There is no function sqrt", "1; drop, Cannot read", "sum(4), take one column"})
    void explainsWhatIsWrong(String expression, String message) {
        assertThatThrownBy(() -> Calculator.calculate(expression, RESULTS)).isInstanceOf(ReportException.class).hasMessageContaining(message);
    }

    @Test
    void isCertifiedOnlyIfAllItsFiguresAre() {
        assertThat(Calculator.calculate("r1.sales[1] * 2", RESULTS).label()).isEqualTo(Label.CERTIFIED);
        assertThat(Calculator.calculate("r1.sales[1] - r2.sales[1]", RESULTS).label()).isEqualTo(Label.COMPUTED);
    }
}
