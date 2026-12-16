package com.example.gymmanagement.data.logic;

/** Pure validation rules for check-in; Firestore transactions still enforce the final write. */
public final class CheckInRules {
    private CheckInRules() {}

    /** Returns a rejection code, or null when the check-in can proceed. */
    public static String rejectionCode(boolean tokenExists, boolean tokenOwnerMatches,
                                       boolean tokenMatches, boolean tokenConsumed,
                                       long tokenExpiresAt, boolean memberExists,
                                       boolean memberLocked, boolean membershipExists,
                                       long membershipExpiresAt, int checkInsToday, long now) {
        if (!tokenExists || !tokenOwnerMatches || !tokenMatches) return "QR_INVALID";
        if (tokenConsumed) return "QR_USED";
        if (tokenExpiresAt <= now) return "QR_EXPIRED";
        if (!memberExists || memberLocked) return "ACCOUNT_LOCKED";
        if (!membershipExists || membershipExpiresAt <= now) return "PACKAGE_EXPIRED";
        if (checkInsToday >= 2) return "DAILY_LIMIT";
        return null;
    }
}
