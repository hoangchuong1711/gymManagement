package com.example.gymmanagement.data.logic;

/** Deterministic parts of a purchase, shared by retries and transaction logic. */
public final class PurchaseRules {
    private PurchaseRules() {}

    public static String purchaseId(String uid, String requestId) {
        if (uid == null || uid.isBlank() || requestId == null
                || !requestId.matches("[a-fA-F0-9-]{36}")) {
            throw new IllegalArgumentException("Invalid purchase request");
        }
        return uid + "_" + requestId;
    }

    public static long expiry(long currentExpiry, long purchasedAt, int durationDays) {
        return GymRules.extendedExpiry(currentExpiry, purchasedAt, durationDays);
    }
}
