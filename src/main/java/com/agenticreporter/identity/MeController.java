package com.agenticreporter.identity;

import com.agenticreporter.calendar.CalendarSystem;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** What a page must know to show dates, amounts and texts in the right way. */
@RestController
class MeController {

    record Me(String business, String locale, CalendarSystem calendar, String amountUnit, boolean seesCosts) {
    }

    private final CurrentUser currentUser;

    MeController(CurrentUser currentUser) {
        this.currentUser = currentUser;
    }

    @GetMapping("/api/v1/me")
    Me me() {
        AccessScope scope = currentUser.scope();
        BusinessProfile business = scope.business();
        return new Me(business.name(), business.locale().toLanguageTag(), business.calendar(), business.amountUnit(), scope.seesCosts());
    }
}
