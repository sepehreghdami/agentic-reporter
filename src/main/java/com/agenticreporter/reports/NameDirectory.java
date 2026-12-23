package com.agenticreporter.reports;

import com.agenticreporter.data.SqlQuery;
import com.agenticreporter.identity.AccessScope;
import org.springframework.stereotype.Component;

import java.util.List;

/** The names of products, categories, branches and employees that a user may see, with the other words for them. */
@Component
public class NameDirectory {

    /**
     * @param kind  branch, product and so on, as in the view {@code names}
     * @param alias another word for the name, or null
     */
    public record Entry(String kind, String name, String alias) {

        public boolean isCalled(String word) {
            return NameMatcher.same(name, word) || alias != null && NameMatcher.same(alias, word);
        }
    }

    private static final SqlQuery ALL = new SqlQuery("SELECT kind, name, alias FROM names ORDER BY kind, name, alias", List.of());
    private static final List<Column> COLUMNS = List.of(new Column("kind", ColumnKind.TEXT), new Column("name", ColumnKind.TEXT), new Column("alias", ColumnKind.TEXT));

    private final QueryRunner queryRunner;

    NameDirectory(QueryRunner queryRunner) {
        this.queryRunner = queryRunner;
    }

    public List<Entry> all(AccessScope scope) {
        return queryRunner.run(scope, ALL, COLUMNS).rows().stream()
                .map(row -> new Entry((String) row.get(0), (String) row.get(1), (String) row.get(2)))
                .toList();
    }

    /** The exact name for a word of the caller. An unknown word gives an error with similar names. */
    public String require(AccessScope scope, String kind, String word) {
        List<Entry> entries = all(scope).stream().filter(entry -> entry.kind().equals(kind)).toList();
        List<String> found = entries.stream().filter(entry -> entry.isCalled(word)).map(Entry::name).distinct().toList();
        if (found.size() == 1) {
            return found.getFirst();
        }
        if (found.size() > 1) {
            throw new ReportException(ReportError.UNKNOWN_NAME, "%s \"%s\" can be: %s".formatted(kind, word, String.join(", ", found)));
        }
        List<String> names = entries.stream().map(Entry::name).distinct().toList();
        List<String> close = NameMatcher.close(word, names);
        String help = close.isEmpty() ? "Existing: " + String.join(", ", names) : "Close: " + String.join(", ", close);
        throw new ReportException(ReportError.UNKNOWN_NAME, "There is no %s named \"%s\". %s".formatted(kind, word, help));
    }
}
