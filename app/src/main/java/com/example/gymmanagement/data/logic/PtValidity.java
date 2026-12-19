package com.example.gymmanagement.data.logic;

/** Null expiry identifies a previously purchased, unlimited-duration PT entitlement. */
public final class PtValidity {
    private PtValidity() {}

    public static boolean active(Long expiry, long now) {
        return expiry == null || expiry > now;
    }

    public static boolean covers(Long expiry, long now, long startsAt) {
        return active(expiry, now) && (expiry == null
                || startsAt + GymRules.PT_DURATION_MINUTES * 60_000L <= expiry);
    }
}
