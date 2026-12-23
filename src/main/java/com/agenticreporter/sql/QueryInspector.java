package com.agenticreporter.sql;

import com.agenticreporter.reports.ReportError;
import com.agenticreporter.reports.ReportException;
import com.agenticreporter.sql.CheckedQuery.NameCondition;
import net.sf.jsqlparser.expression.AnalyticExpression;
import net.sf.jsqlparser.expression.CastExpression;
import net.sf.jsqlparser.expression.Expression;
import net.sf.jsqlparser.expression.Function;
import net.sf.jsqlparser.expression.StringValue;
import net.sf.jsqlparser.expression.operators.relational.EqualsTo;
import net.sf.jsqlparser.expression.operators.relational.ExpressionList;
import net.sf.jsqlparser.expression.operators.relational.InExpression;
import net.sf.jsqlparser.schema.Column;
import net.sf.jsqlparser.schema.Table;
import net.sf.jsqlparser.statement.select.AllColumns;
import net.sf.jsqlparser.statement.select.AllTableColumns;
import net.sf.jsqlparser.statement.select.GroupByElement;
import net.sf.jsqlparser.statement.select.Join;
import net.sf.jsqlparser.statement.select.PlainSelect;
import net.sf.jsqlparser.statement.select.Select;
import net.sf.jsqlparser.statement.select.SelectItem;
import net.sf.jsqlparser.statement.select.TableFunction;
import net.sf.jsqlparser.statement.select.WithItem;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Walks through every part of a parsed query. It follows the fields of the parser's objects instead of using a visitor, so
 * no part can be forgotten: a kind of object that is not on the list below is refused.
 */
final class QueryInspector {

    private static final Set<String> FUNCTIONS = Set.of(
            "count", "sum", "avg", "min", "max", "stddev", "stddev_samp", "stddev_pop", "variance", "corr", "bool_and", "bool_or", "string_agg",
            "percentile_cont", "percentile_disc", "mode", "grouping",
            "row_number", "rank", "dense_rank", "ntile", "lag", "lead", "first_value", "last_value",
            "round", "abs", "ceil", "floor", "greatest", "least", "power", "sqrt", "sign", "mod",
            "date_trunc", "extract", "to_char", "make_date", "generate_series",
            "lower", "upper", "trim", "length", "concat", "left", "right", "substring", "position",
            "coalesce", "nullif", "cast");

    private static final Set<String> TYPES = Set.of("int", "integer", "bigint", "smallint", "int4", "int8", "numeric", "decimal", "real", "float", "float8",
            "double precision", "text", "varchar", "char", "date", "timestamp", "timestamptz", "time", "boolean", "bool", "interval");

    /** Words that look like columns to the parser. For PostgreSQL they are functions or hidden columns. */
    private static final Set<String> SYSTEM_WORDS = Set.of("user", "current_user", "session_user", "system_user", "current_role", "current_catalog", "current_schema",
            "ctid", "xmin", "xmax", "cmin", "cmax", "tableoid");

    /** The kinds of objects of the parser that a query may consist of. */
    private static final Set<String> PARTS = Set.of(
            // the query
            "PlainSelect", "ParenthesedSelect", "SetOperationList", "UnionOp", "ExceptOp", "IntersectOp", "SetOperation", "WithItem", "SelectItem", "Distinct", "Join",
            "GroupByElement", "OrderByElement", "Limit", "Offset", "Fetch", "Values", "LateralSubSelect", "ParenthesedFromItem", "TableFunction",
            // names
            "Table", "Column", "Alias", "AliasColumn", "AllColumns", "AllTableColumns", "Database",
            // values and operators
            "StringValue", "LongValue", "DoubleValue", "NullValue", "BooleanValue", "DateValue", "DateTimeLiteralExpression", "TimeValue", "TimestampValue", "IntervalExpression", "IntervalQualifier",
            "SignedExpression", "NotExpression", "Parenthesis", "ExpressionList", "ParenthesedExpressionList", "RowConstructor", "NamedExpressionList",
            "Addition", "Subtraction", "Multiplication", "Division", "Modulo", "Concat", "AndExpression", "OrExpression",
            "EqualsTo", "NotEqualsTo", "GreaterThan", "GreaterThanEquals", "MinorThan", "MinorThanEquals", "Between", "InExpression", "LikeExpression", "IsNullExpression",
            "IsBooleanExpression", "IsDistinctExpression", "ExistsExpression", "AnyComparisonExpression", "CaseExpression", "WhenClause",
            // functions
            "Function", "AnalyticExpression", "ExtractExpression", "CastExpression", "TrimFunction", "WindowDefinition", "WindowElement", "WindowOffset", "WindowRange",
            "PartitionByClause", "OrderByClause", "ColDataType", "FilterOverImpl", "TimezoneExpression");

    private final ViewCatalog catalog;
    private final boolean seesCosts;
    private final int maxNesting;
    private final Set<Object> seen = Collections.newSetFromMap(new IdentityHashMap<>());
    private final Set<String> namedQueries = new HashSet<>();
    private final Set<String> views = new TreeSet<>();
    private final Set<String> measures = new TreeSet<>();
    private final Set<String> groups = new TreeSet<>();
    private final Set<String> filters = new TreeSet<>();
    private final List<NameCondition> names = new ArrayList<>();

    QueryInspector(ViewCatalog catalog, boolean seesCosts, int maxNesting) {
        this.catalog = catalog;
        this.seesCosts = seesCosts;
        this.maxNesting = maxNesting;
    }

    void inspect(Select select) {
        collectNamedQueries(select, 0);
        seen.clear();
        walk(select, 0);
    }

    boolean hasDateFilter() {
        return filters.stream().anyMatch(catalog.dateColumns()::contains);
    }

    List<NameCondition> names() {
        return names;
    }

    String pattern() {
        return Stream.of(views, measures, groups, filters).map(part -> String.join(",", part)).collect(Collectors.joining(" | "));
    }

    // ------------------------------------------------------------------------------------------------ the walk

    private void walk(Object node, int depth) {
        switch (node) {
            case null -> {
            }
            case Collection<?> parts -> {
                if (!(node instanceof ExpressionList<?>) || seen.add(node)) {
                    checkIfPart(node, depth);
                    parts.forEach(part -> walk(part, depth));
                }
            }
            case Map<?, ?> parts -> parts.values().forEach(part -> walk(part, depth));
            case Object[] parts -> Stream.of(parts).forEach(part -> walk(part, depth));
            default -> {
                if (isPart(node.getClass()) && seen.add(node)) {
                    checkIfPart(node, depth);
                    if (!namesATable(node)) {
                        fields(node).forEach(value -> walk(value, depth + 1));
                    }
                }
            }
        }
    }

    private void checkIfPart(Object node, int depth) {
        if (!isPart(node.getClass())) {
            return;
        }
        if (depth > maxNesting) {
            throw SqlGuard.refused("The query is nested too deeply");
        }
        String kind = node.getClass().getSimpleName();
        if (!PARTS.contains(kind)) {
            throw SqlGuard.refused(kind + " is not allowed");
        }
        switch (node) {
            case PlainSelect select -> check(select);
            case Select select -> checkLock(select);
            case WithItem<?> with when with.isRecursive() -> throw SqlGuard.refused("WITH RECURSIVE is not allowed");
            case Table table -> check(table);
            case Column column -> check(column);
            case AllTableColumns all -> checkPrefix(all.getTable());
            case TableFunction from when from.getFunction() != null || from.getRowsFromFunctions() != null -> {
                // FROM generate_series(...): only a cover without a name. The walk goes on to the function inside and checks it
            }
            case Function function -> check(function);
            case AnalyticExpression function -> checkFunction(function.getName(), function.getExpression());
            case CastExpression cast -> check(cast);
            case StringValue text when text.getPrefix() != null -> throw SqlGuard.refused("Write texts in plain quotes, without a letter before them");
            case EqualsTo condition -> addName(condition.getLeftExpression(), List.of(condition.getRightExpression()));
            case InExpression in when in.getRightExpression() instanceof ExpressionList<?> values -> addName(in.getLeftExpression(), values);
            case GroupByElement group -> columnsIn(group).forEach(groups::add);
            default -> {
            }
        }
    }

    private void check(PlainSelect select) {
        checkLock(select);
        if (select.getIntoTables() != null && !select.getIntoTables().isEmpty() || select.getIntoTempTable() != null) {
            throw SqlGuard.refused("SELECT INTO is not allowed");
        }
        if (!seesCosts && select.getSelectItems().stream().map(SelectItem::getExpression).anyMatch(AllColumns.class::isInstance) && readsViewWithCosts(select)) {
            throw noCosts("SELECT * would also read costs. Name the columns that you need");
        }
        Stream.of(select.getWhere(), select.getHaving()).forEach(condition -> filters.addAll(columnsIn(condition)));
        if (select.getJoins() != null) {
            select.getJoins().forEach(join -> join.getOnExpressions().forEach(condition -> filters.addAll(columnsIn(condition))));
        }
    }

    private static void checkLock(Select select) {
        if (select.getForMode() != null || select.getForClause() != null) {
            throw SqlGuard.refused("FOR UPDATE is not allowed");
        }
    }

    private boolean readsViewWithCosts(PlainSelect select) {
        Stream<Object> joined = select.getJoins() == null ? Stream.of() : select.getJoins().stream().map(Join::getFromItem);
        return Stream.concat(Stream.of(select.getFromItem()).filter(java.util.Objects::nonNull), joined)
                .anyMatch(from -> from instanceof Table table && isView(plain(table.getName())) && catalog.showsCosts(plain(table.getName())));
    }

    private void check(Table table) {
        String name = plain(table.getName());
        if (table.getSchemaName() != null || table.getDatabase() != null && table.getDatabase().getDatabaseName() != null) {
            throw SqlGuard.refused("Write the name of a view without a schema");
        }
        if (isView(name)) {
            views.add(name);
        } else if (!namedQueries.contains(name)) {
            throw SqlGuard.refused("There is no view " + name + ". The views are " + String.join(", ", new TreeSet<>(catalog.views().keySet())));
        }
    }

    /** In o.net and o.* the parser also makes a table of the letter o. It is not a table that is read. */
    private static boolean namesATable(Object node) {
        return node instanceof Column || node instanceof AllTableColumns;
    }

    private static void checkPrefix(Table prefix) {
        if (prefix != null && prefix.getSchemaName() != null) {
            throw SqlGuard.refused("Write the name of a column without a schema");
        }
    }

    private void check(Column column) {
        checkPrefix(column.getTable());
        if (SYSTEM_WORDS.contains(plain(column.getColumnName()))) {
            throw SqlGuard.refused(column.getColumnName() + " is not allowed");
        }
        if (!seesCosts && catalog.costColumns().contains(plain(column.getColumnName()))) {
            throw noCosts("This user may not see costs and margins");
        }
    }

    private void check(Function function) {
        if (function.getName() == null) {
            throw SqlGuard.refused("A function without a plain name is not allowed");
        }
        if (function.getName().contains(".")) {
            throw SqlGuard.refused("Write the name of a function without a schema");
        }
        Object first = function.getParameters() == null || function.getParameters().isEmpty() ? null : function.getParameters().getFirst();
        checkFunction(function.getName(), first);
    }

    private void checkFunction(String written, Object argument) {
        String name = plain(written);
        if (!FUNCTIONS.contains(name)) {
            throw SqlGuard.refused("The function " + name + " is not allowed");
        }
        if (Set.of("count", "sum", "avg", "min", "max").contains(name)) {
            measures.add(name + "(" + String.join(",", columnsIn(argument)) + ")");
        }
    }

    private static void check(CastExpression cast) {
        String type = cast.getColDataType() == null ? "" : cast.getColDataType().getDataType().toLowerCase(Locale.ROOT).replaceAll("\\s*\\(.*", "").strip();
        if (!TYPES.contains(type)) {
            throw SqlGuard.refused("The type " + type + " is not allowed");
        }
    }

    // ------------------------------------------------------------------------------------------------ helpers

    private void collectNamedQueries(Object node, int depth) {
        if (depth > maxNesting * 2) {
            throw SqlGuard.refused("The query is nested too deeply");
        }
        if (node instanceof Collection<?> parts) {
            parts.forEach(part -> collectNamedQueries(part, depth + 1));
        } else if (node != null && isPart(node.getClass()) && seen.add(node)) {
            if (node instanceof WithItem<?> with) {
                namedQueries.add(plain(with.getAliasName()));
            }
            fields(node).forEach(value -> collectNamedQueries(value, depth + 1));
        }
    }

    private void addName(Expression left, Collection<?> values) {
        if (left instanceof Column column && catalog.nameColumns().contains(plain(column.getColumnName()))) {
            values.stream().filter(StringValue.class::isInstance).map(value -> ((StringValue) value).getNotExcapedValue())
                    .forEach(value -> names.add(new NameCondition(plain(column.getColumnName()), value)));
        }
    }

    /** The columns of the views inside a part of the query. Columns that the query itself has named do not count. */
    private Set<String> columnsIn(Object part) {
        Set<String> found = new TreeSet<>();
        collectColumns(part, found, Collections.newSetFromMap(new IdentityHashMap<>()));
        found.removeIf(name -> catalog.views().values().stream().noneMatch(columns -> columns.contains(name)));
        return found;
    }

    private void collectColumns(Object node, Set<String> found, Set<Object> visited) {
        if (node instanceof Collection<?> parts) {
            parts.forEach(part -> collectColumns(part, found, visited));
        } else if (node != null && isPart(node.getClass()) && !(node instanceof Select) && visited.add(node)) {
            if (node instanceof Column column) {
                found.add(plain(column.getColumnName()));
            }
            fields(node).forEach(value -> collectColumns(value, found, visited));
        }
    }

    private boolean isView(String name) {
        return catalog.views().containsKey(name);
    }

    private static ReportException noCosts(String message) {
        return new ReportException(ReportError.NOT_ALLOWED, message);
    }

    private static String plain(String name) {
        return name.replace("\"", "").toLowerCase(Locale.ROOT);
    }

    private static boolean isPart(Class<?> type) {
        return type.getName().startsWith("net.sf.jsqlparser.") && !type.isEnum() && !SqlGuard.isPosition(type);
    }

    private static List<Object> fields(Object node) {
        List<Object> values = new ArrayList<>();
        for (Class<?> type = node.getClass(); type != null && type.getName().startsWith("net.sf.jsqlparser."); type = type.getSuperclass()) {
            for (Field field : type.getDeclaredFields()) {
                if (Modifier.isStatic(field.getModifiers()) || field.getType().isPrimitive() || SqlGuard.isPosition(field.getType())) {
                    continue;
                }
                try {
                    field.setAccessible(true);
                    values.add(field.get(node));
                } catch (IllegalAccessException e) {
                    throw new IllegalStateException("The parsed query cannot be read", e);
                }
            }
        }
        return values;
    }
}
