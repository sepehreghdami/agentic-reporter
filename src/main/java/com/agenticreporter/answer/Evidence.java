package com.agenticreporter.answer;

import com.agenticreporter.reports.ColumnKind;
import com.agenticreporter.results.ResultColumn;
import com.agenticreporter.results.StoredResult;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/** All numbers that the model may write in its answer: the cells that it has seen, and a few other known numbers. */
public final class Evidence {

    /** In a query of the model only the name of a column can tell that it holds percentages. */
    private static final Pattern PERCENT_NAME = Pattern.compile("pct|perc|rate|share|ratio|margin_p|change_p|درصد|سهم", Pattern.CASE_INSENSITIVE);

    record Cell(BigDecimal value, ColumnKind kind) {
    }

    private final AmountUnit unit;
    private final List<Cell> figures = new ArrayList<>();
    private final List<BigDecimal> percentages = new ArrayList<>();
    private final Set<BigDecimal> known = new HashSet<>();

    public Evidence(String amountUnit) {
        this.unit = AmountUnit.of(amountUnit);
    }

    public static boolean isPercentName(String column) {
        return PERCENT_NAME.matcher(column).find();
    }

    /** The rows of a result that the model has seen, and the number of all its rows. */
    public void addRows(StoredResult result, int visibleRows) {
        result.rows().stream().limit(visibleRows).forEach(row -> {
            for (int i = 0; i < row.size(); i++) {
                if (row.get(i) instanceof BigDecimal number) {
                    add(number, result.columns().get(i));
                }
            }
        });
        addKnown(result.rows().size());
    }

    private void add(BigDecimal number, ResultColumn column) {
        BigDecimal value = number.abs();
        figures.add(new Cell(value, column.kind()));
        if (column.kind() == ColumnKind.PERCENT || isPercentName(column.name())) {
            percentages.add(value);
        }
        if (value.compareTo(BigDecimal.ONE) <= 0 && value.stripTrailingZeros().scale() > 0) {
            percentages.add(value.movePointRight(2));                                       // a share of 0.123 may be written as 12.3%
        }
    }

    /** The model has calculated it with a tool. It may be anything: an amount, a count or a percentage. */
    public void addCalculated(BigDecimal number) {
        figures.add(new Cell(number.abs(), ColumnKind.NUMBER));
        percentages.add(number.abs());
    }

    public void addKnown(long number) {
        known.add(BigDecimal.valueOf(number));
    }

    /** Numbers in a text that the model has read: the question, an earlier answer, a note, an error message. */
    public void addText(String text) {
        NumberReader.numbersOf(text).forEach(number -> known.add(Numbers.withoutZeros(number.value())));
    }

    AmountUnit unit() {
        return unit;
    }

    List<Cell> figures() {
        return figures;
    }

    List<BigDecimal> percentages() {
        return percentages;
    }

    boolean knows(BigDecimal number) {
        return known.contains(Numbers.withoutZeros(number));
    }
}
