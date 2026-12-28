package com.agenticreporter.pack.shop.report;

import com.agenticreporter.data.SqlQuery;
import com.agenticreporter.identity.AccessScope;
import com.agenticreporter.reports.Choice;
import com.agenticreporter.reports.Column;
import com.agenticreporter.reports.NameDirectory;
import com.agenticreporter.reports.Period;
import com.agenticreporter.reports.PeriodNotes;
import com.agenticreporter.reports.QueryResult;
import com.agenticreporter.reports.QueryRunner;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import static com.agenticreporter.reports.ColumnKind.AMOUNT;
import static com.agenticreporter.reports.ColumnKind.DATE;
import static com.agenticreporter.reports.ColumnKind.NUMBER;
import static com.agenticreporter.reports.ColumnKind.TEXT;

/** One line per order. */
@Service
public class ListOrdersUseCase {

    private static final int MAX_DAYS = 92;
    private static final List<Column> COMPLETED = List.of(new Column("order_id", TEXT), new Column("business_date", DATE), new Column("hour_of_day", NUMBER),
            new Column("branch", TEXT), new Column("channel", TEXT), new Column("employee", TEXT), new Column("customer_id", TEXT),
            new Column("gross", AMOUNT), new Column("discount", AMOUNT), new Column("net", AMOUNT));
    private static final List<Column> CANCELLED = List.of(new Column("order_id", TEXT), new Column("business_date", DATE), new Column("hour_of_day", NUMBER),
            new Column("branch", TEXT), new Column("channel", TEXT), new Column("employee", TEXT), new Column("cancelled_amount", AMOUNT));

    private enum Status {COMPLETED, CANCELLED}

    private final QueryRunner queryRunner;
    private final NameDirectory names;
    private final PeriodNotes periodNotes;

    ListOrdersUseCase(QueryRunner queryRunner, NameDirectory names, PeriodNotes periodNotes) {
        this.queryRunner = queryRunner;
        this.names = names;
        this.periodNotes = periodNotes;
    }

    public QueryResult execute(OrdersQuery query, AccessScope scope) {
        Period period = new Period(query.from(), query.to()).atMost(MAX_DAYS);
        Status wanted = Choice.of(Status.class, "status", query.status());
        Status status = wanted == null ? Status.COMPLETED : wanted;
        List<Column> columns = status == Status.COMPLETED ? COMPLETED : CANCELLED;

        StringBuilder sql = new StringBuilder("SELECT ").append(columns.stream().map(Column::name).collect(Collectors.joining(", ")))
                .append(" FROM orders WHERE business_date BETWEEN ? AND ? AND status = ?");
        List<Object> parameters = new ArrayList<>(List.of(period.from(), period.to(), status.name()));
        if (isGiven(query.branch())) {
            sql.append(" AND branch = ?");
            parameters.add(names.require(scope, "branch", query.branch()));
        }
        if (isGiven(query.channel())) {
            sql.append(" AND channel = ?");
            parameters.add(Choice.of(Channel.words(), "channel", query.channel()));
        }
        if (isGiven(query.employee())) {
            sql.append(" AND employee = ?");
            parameters.add(names.require(scope, "employee", query.employee()));
        }
        sql.append(" ORDER BY business_date, order_id");

        return queryRunner.run(scope, new SqlQuery(sql.toString(), parameters), columns).withNotes(periodNotes.of(period, scope));
    }

    private static boolean isGiven(String value) {
        return value != null && !value.isBlank();
    }
}
