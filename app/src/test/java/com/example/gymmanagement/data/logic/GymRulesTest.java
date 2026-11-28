package com.example.gymmanagement.data.logic;
import org.junit.Test;
import static org.junit.Assert.*;
public class GymRulesTest {
    @Test public void ptMustFitEntirelyInsideOperatingHours() {
        assertFalse(GymRules.isValidPtStart(359));
        assertTrue(GymRules.isValidPtStart(360));
        assertTrue(GymRules.isValidPtStart(21 * 60 + 30));
        assertFalse(GymRules.isValidPtStart(21 * 60 + 31));
        assertFalse(GymRules.isValidPtStart(23 * 60));
        assertFalse(GymRules.isValidPtStart(-1));
        assertFalse(GymRules.isValidPtStart(Integer.MAX_VALUE));
    }
    @Test public void adjacentBookingsDoNotOverlap() {
        assertFalse(GymRules.overlaps(100, 190, 190, 280));
        assertFalse(GymRules.overlaps(190, 280, 100, 190));
    }
    @Test public void partialAndContainedBookingsOverlap() {
        assertTrue(GymRules.overlaps(100, 190, 189, 279));
        assertTrue(GymRules.overlaps(100, 300, 150, 240));
        assertTrue(GymRules.overlaps(100, 190, 100, 190));
    }
    @Test public void expiredMembershipHasNoDaysLeft() {
        assertEquals(0, GymRules.remainingDays(1000, 1000));
        assertEquals(0, GymRules.remainingDays(999, 1000));
    }
    @Test public void partialDayRoundsUpForDisplayOnly() {
        assertEquals(1, GymRules.remainingDays(1001, 1000));
        assertEquals(1, GymRules.remainingDays(1000 + GymRules.DAY_MILLIS, 1000));
        assertEquals(2, GymRules.remainingDays(1001 + GymRules.DAY_MILLIS, 1000));
    }
    @Test public void activePackageExtendsFromExistingExpiry() {
        assertEquals(5000 + 30 * GymRules.DAY_MILLIS, GymRules.extendedExpiry(5000, 1000, 30));
    }
    @Test public void expiredPackageExtendsFromNow() {
        assertEquals(5000 + 30 * GymRules.DAY_MILLIS, GymRules.extendedExpiry(1000, 5000, 30));
    }
    @Test(expected = IllegalArgumentException.class) public void rejectsZeroDuration() {
        GymRules.extendedExpiry(1000, 1000, 0);
    }
    @Test(expected = IllegalArgumentException.class) public void rejectsNegativeDuration() {
        GymRules.extendedExpiry(1000, 1000, -1);
    }
}
