package com.Pocket_Health.Pocket_Health.service;

import java.util.Locale;
import java.util.Set;

/**
 * Visit type shared by appointments (in-person) and consultations (virtual):
 * "regular" for a new concern, "review" for a follow-up on an earlier visit.
 */
public final class VisitTypes {

    public static final String REGULAR = "regular";
    public static final String REVIEW = "review";
    private static final Set<String> ALLOWED = Set.of(REGULAR, REVIEW);

    private VisitTypes() {}

    /** Returns a valid visit type; missing values default to "regular", unknown values are rejected. */
    public static String normalize(Object raw) {
        if (raw == null || raw.toString().isBlank()) return REGULAR;
        String v = raw.toString().trim().toLowerCase(Locale.ROOT);
        if (!ALLOWED.contains(v)) {
            throw new IllegalArgumentException("visitType must be one of: regular, review");
        }
        return v;
    }
}
