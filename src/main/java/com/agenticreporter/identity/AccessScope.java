package com.agenticreporter.identity;

import java.time.LocalDate;

/**
 * What one user may see. It is made from the login token and the user tables, never from a parameter of a request,
 * and every access to business data needs it.
 */
public record AccessScope(long userId, BusinessProfile business, VisibleBranches branches, boolean seesCosts, LocalDate firstVisibleDay) {
}
