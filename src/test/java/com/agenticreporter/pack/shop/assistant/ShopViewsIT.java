package com.agenticreporter.pack.shop.assistant;

import com.agenticreporter.sql.ViewCatalog;
import com.agenticreporter.support.IntegrationTest;
import com.agenticreporter.support.TestDatabase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The same columns are written down three times: in the database, in the {@link ViewCatalog} for the guard, and in the guide for
 * the model. This test fails as soon as one of them changes alone.
 */
@IntegrationTest
class ShopViewsIT {

    private static final Set<String> NOT_FOR_THE_MODEL = Set.of("names", "changes");

    @Autowired
    private ViewCatalog catalog;
    @Autowired
    private ShopPack pack;

    private final JdbcClient database = TestDatabase.as("postgres");

    @Test
    void theCatalogHasTheColumnsOfTheDatabase() {
        assertThat(sorted(catalog.views())).isEqualTo(sorted(columnsWhere("true")));
    }

    @Test
    void theGuideNamesEveryViewAndEveryColumn() {
        catalog.views().forEach((view, columns) -> {
            assertThat(pack.dataGuide()).containsPattern("(?m)^(\\[[a-z ]+] )?" + view + ":");
            assertThat(columns).allSatisfy(column -> assertThat(pack.dataGuide()).containsPattern("\\b" + column + "\\b"));
        });
    }

    @Test
    void theColumnsOfCostsAreThoseThatTheDatabaseHides() {
        Set<String> hidden = columnsWhere("NOT has_column_privilege('reporter_ai_basic', 'ai.' || table_name, column_name, 'SELECT')").values().stream()
                .flatMap(List::stream).collect(Collectors.toSet());

        assertThat(hidden).isEqualTo(catalog.costColumns());
    }

    private Map<String, List<String>> columnsWhere(String condition) {
        record ViewColumn(String view, String column) {
        }
        return database.sql("SELECT table_name, column_name FROM information_schema.columns WHERE table_schema = 'ai' AND " + condition)
                .query((row, number) -> new ViewColumn(row.getString(1), row.getString(2))).list().stream()
                .filter(found -> !NOT_FOR_THE_MODEL.contains(found.view()))
                .collect(Collectors.groupingBy(ViewColumn::view, Collectors.mapping(ViewColumn::column, Collectors.toList())));
    }

    private static Map<String, List<String>> sorted(Map<String, List<String>> views) {
        Map<String, List<String>> sorted = new TreeMap<>();
        views.forEach((view, columns) -> sorted.put(view, columns.stream().sorted().toList()));
        return sorted;
    }
}
