package com.example.gymmanagement.data.logic;

import org.junit.Test;
import static org.junit.Assert.*;

public class PtValidityTest {
    private static final long SESSION = 90 * 60_000L;

    @Test public void legacyPurchaseRemainsUsable() {
        assertTrue(PtValidity.covers(null, 100, Long.MAX_VALUE - SESSION));
    }
    @Test public void expiredPurchaseCannotBook() {
        assertFalse(PtValidity.covers(100L, 100, 200));
    }
    @Test public void sessionMayEndExactlyAtExpiry() {
        assertTrue(PtValidity.covers(1000L + SESSION, 100, 1000));
    }
    @Test public void sessionMustFinishBeforeExpiry() {
        assertFalse(PtValidity.covers(1000L + SESSION - 1, 100, 1000));
    }
    @Test public void futureExpiryIsActive() {
        assertTrue(PtValidity.active(101L, 100));
        assertFalse(PtValidity.active(99L, 100));
    }
}
