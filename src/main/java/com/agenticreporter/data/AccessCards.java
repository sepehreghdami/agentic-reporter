package com.agenticreporter.data;

import com.agenticreporter.identity.AccessScope;
import com.agenticreporter.identity.VisibleBranches;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import java.util.stream.Collectors;

/** Gets signed access cards from PostgreSQL. Only the database user of the application may ask for one (V2__lock.sql). */
@Component
class AccessCards {

    private final JdbcClient applicationDatabase;

    AccessCards(JdbcClient applicationDatabase) {
        this.applicationDatabase = applicationDatabase;
    }

    /** A card that is valid for one minute. It is made of numbers and a date only. */
    String issue(AccessScope scope) {
        String content = "%d:%s:%s".formatted(scope.business().id(), branches(scope.branches()), scope.firstVisibleDay());
        return applicationDatabase.sql("SELECT card.issue(:content)")
                .param("content", content)
                .query(String.class)
                .optional()
                .orElseThrow(() -> new IllegalStateException("PostgreSQL gave no access card for " + content));
    }

    private static String branches(VisibleBranches branches) {
        return branches.all() ? "*" : branches.ids().stream().map(String::valueOf).collect(Collectors.joining(","));
    }
}
