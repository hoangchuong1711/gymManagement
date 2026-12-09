package com.example.gymmanagement.data.logic;

import org.junit.Test;
import static org.junit.Assert.*;

public final class PurchaseRulesTest {
    private static final String REQUEST = "12345678-1234-1234-1234-123456789abc";

    @Test public void firstPurchaseStartsToday() {
        assertEquals(1000 + 30 * GymRules.DAY_MILLIS,
                PurchaseRules.expiry(0, 1000, 30));
    }

    @Test public void activePackageAccumulatesDays() {
        assertEquals(5000 + 10 * GymRules.DAY_MILLIS,
                PurchaseRules.expiry(5000, 1000, 10));
    }

    @Test public void expiredPackageRestartsToday() {
        assertEquals(5000 + 10 * GymRules.DAY_MILLIS,
                PurchaseRules.expiry(1000, 5000, 10));
    }

    @Test public void retryKeepsSameDocumentId() {
        assertEquals(PurchaseRules.purchaseId("member", REQUEST),
                PurchaseRules.purchaseId("member", REQUEST));
        assertNotEquals(PurchaseRules.purchaseId("member", REQUEST),
                PurchaseRules.purchaseId("other", REQUEST));
    }
}
