package com.example.gymmanagement.data.logic;
/** UI previews only. Cloud Functions must revalidate against authoritative data. */
public final class GymRules {
    public static final int PT_DURATION_MINUTES = 90;
    public static final long DAY_MILLIS = 86_400_000L;
    private GymRules() {}
    public static boolean isValidPtStart(int minuteOfDay) {
        return minuteOfDay >= 6 * 60 && minuteOfDay <= 23 * 60 - PT_DURATION_MINUTES;
    }
    /** Half-open intervals allow adjacent appointments. */
    public static boolean overlaps(long startA, long endA, long startB, long endB) {
        return startA < endB && startB < endA;
    }
    public static long remainingDays(long expiresAt, long now) {
        long remaining = expiresAt - now;
        return remaining <= 0 ? 0 : 1 + (remaining - 1) / DAY_MILLIS;
    }
    public static long extendedExpiry(long currentExpiry, long now, int days) {
        if (days <= 0) throw new IllegalArgumentException("Days must be positive");
        return Math.addExact(Math.max(currentExpiry, now), Math.multiplyExact((long) days, DAY_MILLIS));
    }
}
