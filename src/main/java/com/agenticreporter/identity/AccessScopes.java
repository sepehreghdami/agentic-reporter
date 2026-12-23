package com.agenticreporter.identity;

import com.agenticreporter.calendar.CalendarSystem;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Locale;

/** Finds out what a user may see. The only input is the login from the token. */
@Service
public class AccessScopes {

    private static final String FIND_USER = """
            SELECT u.id AS user_id, u.role, u.sees_costs, t.id, t.name, t.amount_unit, t.time_zone, t.locale, t.calendar, t.week_start, t.history_days,
                   coalesce((SELECT max(b.day_cutoff) FROM branch b WHERE b.tenant_id = t.id), time '00:00') AS day_cutoff
            FROM app_user u JOIN tenant t ON t.id = u.tenant_id
            WHERE u.login = :login AND u.active""";
    private static final String FIND_BRANCHES = "SELECT branch_id FROM user_branch_access WHERE user_id = :userId ORDER BY branch_id";

    private final JdbcClient applicationDatabase;
    private final Clock clock;

    AccessScopes(JdbcClient applicationDatabase, Clock clock) {
        this.applicationDatabase = applicationDatabase;
        this.clock = clock;
    }

    public AccessScope of(String login) {
        return applicationDatabase.sql(FIND_USER).param("login", login).query(this::scope).optional()
                .orElseThrow(() -> new AccessDeniedException("This user has no access to any business"));
    }

    private AccessScope scope(ResultSet row, int number) throws SQLException {
        BusinessProfile business = new BusinessProfile(row.getLong("id"), row.getString("name"), row.getString("amount_unit"),
                ZoneId.of(row.getString("time_zone")), Locale.forLanguageTag(row.getString("locale")), CalendarSystem.valueOf(row.getString("calendar")),
                DayOfWeek.of(row.getInt("week_start")), row.getObject("day_cutoff", LocalTime.class), row.getInt("history_days"));
        long userId = row.getLong("user_id");
        return new AccessScope(userId, business, branches(userId, row.getString("role")), row.getBoolean("sees_costs"),
                business.dayAt(clock.instant()).minusDays(business.historyDays()));
    }

    private VisibleBranches branches(long userId, String role) {
        if (role.equals("OWNER")) {
            return VisibleBranches.everyBranch();
        }
        List<Long> ids = applicationDatabase.sql(FIND_BRANCHES).param("userId", userId).query(Long.class).list();
        if (ids.isEmpty()) {
            throw new AccessDeniedException("This user has no access to any branch");
        }
        return VisibleBranches.only(ids);
    }
}
