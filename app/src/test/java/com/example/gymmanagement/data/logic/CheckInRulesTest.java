package com.example.gymmanagement.data.logic;

import org.junit.Test;
import static org.junit.Assert.*;

public class CheckInRulesTest {
    private static final long NOW = 1_000_000L;
    private static final long LATER = NOW + 60_000L;

    @Test public void acceptsValidCheckInWithinDailyLimit() {
        assertNull(CheckInRules.rejectionCode(true, true, true, false, LATER,
                true, false, true, LATER, 1, NOW));
    }

    @Test public void rejectsMissingOrMismatchedQr() {
        assertEquals("QR_INVALID", CheckInRules.rejectionCode(false, false, false, false,
                LATER, true, false, true, LATER, 0, NOW));
        assertEquals("QR_INVALID", CheckInRules.rejectionCode(true, true, false, false,
                LATER, true, false, true, LATER, 0, NOW));
    }

    @Test public void rejectsQrAlreadyUsedOrExpired() {
        assertEquals("QR_USED", CheckInRules.rejectionCode(true, true, true, true,
                LATER, true, false, true, LATER, 0, NOW));
        assertEquals("QR_EXPIRED", CheckInRules.rejectionCode(true, true, true, false,
                NOW, true, false, true, LATER, 0, NOW));
    }

    @Test public void rejectsLockedMemberOrExpiredMembership() {
        assertEquals("ACCOUNT_LOCKED", CheckInRules.rejectionCode(true, true, true, false,
                LATER, true, true, true, LATER, 0, NOW));
        assertEquals("PACKAGE_EXPIRED", CheckInRules.rejectionCode(true, true, true, false,
                LATER, true, false, true, NOW, 0, NOW));
    }

    @Test public void rejectsMoreThanTwoDailyCheckIns() {
        assertEquals("DAILY_LIMIT", CheckInRules.rejectionCode(true, true, true, false,
                LATER, true, false, true, LATER, 2, NOW));
    }
}
