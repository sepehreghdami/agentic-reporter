package com.agenticreporter.identity;

import com.agenticreporter.support.IntegrationTest;
import com.agenticreporter.support.TestDatabase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDate;

import static com.agenticreporter.calendar.CalendarSystem.GREGORIAN;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@IntegrationTest
class AccessScopesIT {

    @Autowired
    private AccessScopes accessScopes;

    @Test
    void anOwnerSeesEveryBranchAndTheCosts() {
        AccessScope scope = accessScopes.of("restaurant-two-owner");

        assertThat(scope.business().name()).isEqualTo("رستوران دو");
        assertThat(scope.business().calendar()).isEqualTo(GREGORIAN);
        assertThat(scope.branches()).isEqualTo(VisibleBranches.everyBranch());
        assertThat(scope.seesCosts()).isTrue();
        assertThat(scope.firstVisibleDay()).isEqualTo(LocalDate.of(2024, 10, 13));
    }

    @Test
    void aManagerSeesTheOwnBranchAndNoCosts() {
        AccessScope scope = accessScopes.of("restaurant-two-central");

        assertThat(scope.branches().ids()).containsExactly(3L);
        assertThat(scope.branches().all()).isFalse();
        assertThat(scope.seesCosts()).isFalse();
    }

    @Test
    void nobodyElseGetsAScope() {
        TestDatabase.as("erp_app").sql("""
                INSERT INTO app_user (id, tenant_id, login, role, active) VALUES (801, 1, 'inactive-owner', 'OWNER', false), (802, 1, 'manager-without-branch', 'MANAGER', true)
                ON CONFLICT DO NOTHING""").update();

        for (String login : new String[]{"nobody", "inactive-owner", "manager-without-branch"}) {
            assertThatThrownBy(() -> accessScopes.of(login)).isInstanceOf(AccessDeniedException.class);
        }
    }
}
