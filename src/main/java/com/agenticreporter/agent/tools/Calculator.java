package com.agenticreporter.agent.tools;

import com.agenticreporter.reports.Label;
import com.agenticreporter.reports.ReportError;
import com.agenticreporter.reports.ReportException;
import com.agenticreporter.results.StoredResult;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Calculates expressions such as {@code (r1.sales[1] - r1.sales[2]) / r1.sales[2] * 100} or {@code sum(r2.sales)}. It knows
 * numbers, cells and columns of results, the four operations and a few functions, and nothing else.
 */
final class Calculator {

    private static final Pattern TOKEN = Pattern.compile("\\s*(?:(\\d+(?:\\.\\d+)?)|(r\\d+)\\s*\\.\\s*([\\p{L}_][\\p{L}\\p{N}_]*)(?:\\s*\\[\\s*(\\d+)\\s*])?|([a-z]+)(?=\\s*\\()|([-+*/(),]))");
    private static final MathContext PRECISION = MathContext.DECIMAL64;
    private static final int DECIMALS = 4;
    private static final int MAX_LENGTH = 1_000;

    record Result(BigDecimal value, Label label) {
    }

    private record Token(BigDecimal number, String result, String column, Integer row, String function, String sign) {
    }

    private final Map<String, StoredResult> results;
    private final List<Token> tokens = new ArrayList<>();
    private int next;
    private boolean computed;

    private Calculator(Map<String, StoredResult> results) {
        this.results = results;
    }

    static Result calculate(String expression, Map<String, StoredResult> results) {
        if (expression == null || expression.isBlank() || expression.length() > MAX_LENGTH) {
            throw invalid("The expression is empty or longer than %d characters".formatted(MAX_LENGTH));
        }
        Calculator calculator = new Calculator(results);
        calculator.split(expression);
        BigDecimal value = calculator.sum();
        if (calculator.next < calculator.tokens.size()) {
            throw invalid("The expression has something left over after a complete calculation");
        }
        return new Result(value.setScale(Math.min(DECIMALS, Math.max(0, value.scale())), RoundingMode.HALF_UP), calculator.computed ? Label.COMPUTED : Label.CERTIFIED);
    }

    private void split(String expression) {
        Matcher token = TOKEN.matcher(expression.strip());
        int position = 0;
        while (position < token.regionEnd()) {
            if (!token.find(position) || token.start() != position) {
                throw invalid("Cannot read the expression from here: " + expression.strip().substring(position));
            }
            tokens.add(new Token(token.group(1) == null ? null : new BigDecimal(token.group(1)), token.group(2), token.group(3),
                    token.group(4) == null ? null : Integer.valueOf(token.group(4)), token.group(5), token.group(6)));
            position = token.end();
        }
    }

    private BigDecimal sum() {
        BigDecimal value = product();
        while (true) {
            if (take("+")) {
                value = value.add(product(), PRECISION);
            } else if (take("-")) {
                value = value.subtract(product(), PRECISION);
            } else {
                return value;
            }
        }
    }

    private BigDecimal product() {
        BigDecimal value = factor();
        while (true) {
            if (take("*")) {
                value = value.multiply(factor(), PRECISION);
            } else if (take("/")) {
                BigDecimal divisor = factor();
                if (divisor.signum() == 0) {
                    throw invalid("Division by zero");
                }
                value = value.divide(divisor, PRECISION);
            } else {
                return value;
            }
        }
    }

    private BigDecimal factor() {
        if (take("-")) {
            return factor().negate();
        }
        if (take("(")) {
            BigDecimal value = sum();
            expect(")");
            return value;
        }
        if (next == tokens.size()) {
            throw invalid("The expression ends too early");
        }
        Token token = tokens.get(next++);
        if (token.number() != null) {
            return token.number();
        }
        if (token.result() != null) {
            if (token.row() == null) {
                throw invalid("%s.%s is a column. Name a row, such as %1$s.%2$s[1], or use a function, such as sum(%1$s.%2$s)".formatted(token.result(), token.column()));
            }
            return cell(token);
        }
        if (token.function() != null) {
            return function(token.function());
        }
        throw invalid("A number, a cell or a function is missing before " + token.sign());
    }

    private BigDecimal function(String name) {
        expect("(");
        BigDecimal value = switch (name) {
            case "sum", "avg", "min", "max", "count" -> total(name, column());
            case "abs" -> sum().abs();
            case "round" -> {
                BigDecimal number = sum();
                int decimals = take(",") ? sum().intValue() : 0;
                if (decimals < 0 || decimals > 10) {
                    throw invalid("round takes 0 to 10 decimals");
                }
                yield number.setScale(decimals, RoundingMode.HALF_UP);
            }
            default -> throw invalid("There is no function %s. The functions are sum, avg, min, max, count, round, abs".formatted(name));
        };
        expect(")");
        return value;
    }

    private static BigDecimal total(String function, List<BigDecimal> values) {
        if (function.equals("count")) {
            return BigDecimal.valueOf(values.size());
        }
        if (values.isEmpty()) {
            throw invalid("The column has no numbers");
        }
        BigDecimal sum = values.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        return switch (function) {
            case "sum" -> sum;
            case "avg" -> sum.divide(BigDecimal.valueOf(values.size()), PRECISION);
            case "min" -> values.stream().min(BigDecimal::compareTo).orElseThrow();
            default -> values.stream().max(BigDecimal::compareTo).orElseThrow();
        };
    }

    /** All stored rows count, also those that the model does not see. */
    private List<BigDecimal> column() {
        Token token = next < tokens.size() ? tokens.get(next++) : null;
        if (token == null || token.result() == null || token.row() != null) {
            throw invalid("sum, avg, min, max and count take one column, such as sum(r1.sales)");
        }
        StoredResult result = result(token.result());
        if (!result.complete()) {
            throw invalid("%s was cut and does not have all rows. Use SQL or a report for this total".formatted(result.id()));
        }
        int column = column(result, token.column());
        return result.rows().stream().map(row -> row.get(column)).filter(Objects::nonNull).map(value -> number(value, token)).toList();
    }

    private BigDecimal cell(Token token) {
        StoredResult result = result(token.result());
        int column = column(result, token.column());
        if (token.row() < 1 || token.row() > result.rows().size()) {
            throw invalid("%s has the rows 1 to %d".formatted(result.id(), result.rows().size()));
        }
        Object value = result.rows().get(token.row() - 1).get(column);
        if (value == null) {
            throw invalid("%s.%s[%d] is empty".formatted(token.result(), token.column(), token.row()));
        }
        return number(value, token);
    }

    private StoredResult result(String id) {
        StoredResult result = results.get(id);
        if (result == null) {
            throw invalid("There is no result %s. Results of earlier questions are gone: run the report again".formatted(id));
        }
        computed |= result.label() == Label.COMPUTED;
        return result;
    }

    private static int column(StoredResult result, String name) {
        int column = result.indexOf(name);
        if (column < 0) {
            throw invalid("%s has no column %s. It has: %s".formatted(result.id(), name, String.join(", ", result.columnNames())));
        }
        return column;
    }

    private static BigDecimal number(Object value, Token token) {
        if (value instanceof BigDecimal number) {
            return number;
        }
        throw invalid("%s.%s holds no numbers".formatted(token.result(), token.column()));
    }

    private boolean take(String sign) {
        if (next < tokens.size() && sign.equals(tokens.get(next).sign())) {
            next++;
            return true;
        }
        return false;
    }

    private void expect(String sign) {
        if (!take(sign)) {
            throw invalid("A %s is missing".formatted(sign));
        }
    }

    private static ReportException invalid(String message) {
        return new ReportException(ReportError.INVALID_INPUT, message);
    }
}
