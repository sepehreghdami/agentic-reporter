package com.agenticreporter.identity;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/** The user of the current request, from the login token. */
@Component
public class CurrentUser {

    private final AccessScopes accessScopes;

    CurrentUser(AccessScopes accessScopes) {
        this.accessScopes = accessScopes;
    }

    public AccessScope scope() {
        Authentication login = SecurityContextHolder.getContext().getAuthentication();
        return accessScopes.of(login.getName());
    }
}
