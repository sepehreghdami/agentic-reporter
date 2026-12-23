package com.agenticreporter.limits;

import com.agenticreporter.identity.AccessScope;
import com.agenticreporter.identity.VisibleBranches;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RequestRatesTest {

    private final RequestRates rates = new RequestRates(new LimitProperties(3, 5, 2, 200, BigDecimal.TEN, 20));

    private static AccessScope user(long id) {
        return new AccessScope(id, null, VisibleBranches.everyBranch(), true, LocalDate.EPOCH);
    }

    @Test
    void refusesTheFourthQuestionOfAMinute() {
        for (int i = 0; i < 3; i++) {
            rates.countQuestion(user(1));
        }
        assertThatThrownBy(() -> rates.countQuestion(user(1))).isInstanceOfSatisfying(RequestRefused.class, refused -> {
            assertThat(refused.refusal()).isEqualTo(Refusal.TOO_FAST);
            assertThat(refused.retryAt()).isBetween(Instant.now(), Instant.now().plusSeconds(22));
        });
    }

    @Test
    void countsEveryUserAndEveryKindOnItsOwn() {
        for (int i = 0; i < 3; i++) {
            rates.countQuestion(user(1));
        }
        assertThatNoException().isThrownBy(() -> {
            rates.countQuestion(user(2));
            rates.countReport(user(1));
        });
    }

    @Test
    void doesNotForgetAUserWhoIsStillLimited() {
        for (int i = 0; i < 3; i++) {
            rates.countQuestion(user(1));
        }
        rates.forgetIdleUsers();
        assertThatThrownBy(() -> rates.countQuestion(user(1))).isInstanceOf(RequestRefused.class);
    }
}
