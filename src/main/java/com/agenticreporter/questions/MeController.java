package com.agenticreporter.questions;

import com.agenticreporter.agent.BusinessPack;
import com.agenticreporter.calendar.CalendarSystem;
import com.agenticreporter.identity.AccessScope;
import com.agenticreporter.identity.BusinessProfile;
import com.agenticreporter.identity.CurrentUser;
import org.springframework.context.MessageSource;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/** What a page must know to show dates, amounts and texts in the right way. */
@RestController
class MeController {

    /** @param valueTitles what the owner reads instead of values such as IN_STORE */
    record Me(String business, String locale, CalendarSystem calendar, String amountUnit, boolean seesCosts, Map<String, String> valueTitles) {
    }

    private final CurrentUser currentUser;
    private final BusinessPack pack;
    private final MessageSource texts;

    MeController(CurrentUser currentUser, BusinessPack pack, MessageSource texts) {
        this.currentUser = currentUser;
        this.pack = pack;
        this.texts = texts;
    }

    @GetMapping("/api/v1/me")
    Me me() {
        AccessScope scope = currentUser.scope();
        BusinessProfile business = scope.business();
        String unit = texts.getMessage(Sentence.unitKey(business), null, business.amountUnit(), business.locale());
        return new Me(business.name(), business.locale().toLanguageTag(), business.calendar(), unit, scope.seesCosts(), pack.valueTitles(business.locale()));
    }
}
