package com.agenticreporter.reports;

import com.agenticreporter.data.SqlQuery;
import com.agenticreporter.identity.AccessScope;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * A small fingerprint of the data of a period. It differs as soon as an order or a transaction of these days, or any
 * name, is added or changed. So a stored answer is used again only while its data is the same (docs/ARCHITECTURE.md, "Stored answers").
 */
@Component
public class DataState {

    /** The sum and not the latest time: a change that began earlier can become visible later. */
    private static final String CHANGES = """
            SELECT count(*) AS changes, coalesce(sum(extract(epoch FROM updated_at)), 0) AS times FROM changes
            WHERE business_date BETWEEN ? AND ? OR business_date IS NULL""";
    private static final List<Column> COLUMNS = List.of(new Column("changes", ColumnKind.NUMBER), new Column("times", ColumnKind.NUMBER));

    private final QueryRunner queryRunner;

    DataState(QueryRunner queryRunner) {
        this.queryRunner = queryRunner;
    }

    public String of(Period period, AccessScope scope) {
        List<Object> state = queryRunner.run(scope, new SqlQuery(CHANGES, List.of(period.from(), period.to())), COLUMNS).rows().getFirst();
        return state.get(0) + "/" + state.get(1);
    }
}
