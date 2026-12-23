package com.agenticreporter.identity;

import java.util.Collection;
import java.util.List;

/** All branches of the business, or only some of them. A user without any branch has no scope at all. */
public record VisibleBranches(boolean all, List<Long> ids) {

    public VisibleBranches {
        ids = ids.stream().sorted().distinct().toList();
        if (all != ids.isEmpty()) {
            throw new IllegalArgumentException("Either all branches or a list with at least one branch");
        }
    }

    public static VisibleBranches everyBranch() {
        return new VisibleBranches(true, List.of());
    }

    public static VisibleBranches only(Collection<Long> ids) {
        return new VisibleBranches(false, List.copyOf(ids));
    }
}
