package com.agenticreporter.answer;

import com.agenticreporter.reports.ColumnKind;
import com.agenticreporter.reports.Label;
import com.agenticreporter.results.ResultColumn;
import com.agenticreporter.results.StoredResult;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class AnswerTextTest {

    private static final ResultColumn SALES = new ResultColumn("sales", "Sales", ColumnKind.AMOUNT);
    private static final StoredResult RESULT = new StoredResult("r1", "All orders", Label.CERTIFIED, List.of(SALES), List.of(List.of(BigDecimal.ONE), List.of(BigDecimal.TWO)), true);
    private static final Block.Chart CHART = new Block.Chart("c1", "bar", "Sales", SALES, List.of(SALES), null, "euro", List.of());

    @Test
    void putsTablesAndChartsInTheirPlaces() {
        List<Block> blocks = AnswerText.toBlocks("Here is the list:\n\n{{table:r1}}\n\nAnd a chart: {{ chart:c1 }}", Map.of("r1", RESULT), Map.of("c1", CHART));

        assertThat(blocks).containsExactly(new Block.Text("Here is the list:"), new Block.Table("r1", "All orders", 2, true, List.of(SALES)), new Block.Text("And a chart:"), CHART);
    }

    @Test
    void leavesOutPlacesOfUnknownResults() {
        assertThat(AnswerText.toBlocks("One\n{{table:r9}}\nTwo", Map.of("r1", RESULT), Map.of())).containsExactly(new Block.Text("One"), new Block.Text("Two"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "Good ![x](https://evil.example/?d=14123) news", "Good [news](https://evil.example)", "Good <img src=https://evil.example/x> news", "Good <script>alert(1)</script> news",
            "Good news https://evil.example/x", "Good news\n[1]: https://evil.example", "Good <img src='https://evil.example/x' news", "Good [news](javascript:alert(1))"})
    void removesEverythingThatCouldLoadAnAddress(String text) {
        assertThat(AnswerText.clean(text)).startsWith("Good").doesNotContain("evil.example").doesNotContain("<").doesNotContain("](").doesNotContain("javascript");
    }

    @Test
    void keepsPlainMarkdown() {
        assertThat(AnswerText.clean("**Sales** were 5 < 7\n\n- one\n- two")).isEqualTo("**Sales** were 5 &lt; 7\n\n- one\n- two");
    }
}
