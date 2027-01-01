package com.example.gymmanagement.ui.arena;

import org.junit.Test;
import static org.junit.Assert.*;

public class ContestTest {
    private final Contest c = new Contest("test", "Test", "Push", Contest.Mode.REPS,
            60, Contest.day(-1), Contest.day(1), "", "");

    @Test public void approvalIsRequiredAndUsesCorrectedScore() {
        assertTrue(c.submit(56, null, ""));
        assertTrue(c.ranking().isEmpty());
        assertFalse(c.submit(60, null, ""));
        assertFalse(c.review(c.entries.get(0), true, 52, ""));
        assertTrue(c.review(c.entries.get(0), true, 52, "4 lần sai"));
        assertEquals(52, c.ranking().get(0).score, 0);
        assertFalse(c.review(c.entries.get(0), true, 56, ""));
    }

    @Test public void earlierSubmissionWinsTiesAndOnlyBestCounts() {
        assertTrue(c.submit(40, null, ""));
        Contest.Entry other = new Contest.Entry("Minh", 52, null, "");
        c.entries.add(other);
        c.review(c.entries.get(0), true, 40, "");
        assertTrue(c.submit(52, null, ""));
        c.review(c.entries.get(2), true, 52, "");
        c.review(other, true, 52, "");
        assertEquals(2, c.ranking().size());
        assertSame(other, c.ranking().get(0));
        assertSame(c.entries.get(2), c.ranking().get(1));
    }

    @Test public void rejectsInvalidScoresAndLimitsAttempts() {
        assertFalse(c.submit(0, null, ""));
        assertFalse(c.submit(3.5, null, ""));
        for (int i = 0; i < 3; i++) {
            assertTrue(c.submit(50, null, ""));
            assertFalse(c.review(c.entries.get(i), false, 0, ""));
            assertTrue(c.review(c.entries.get(i), false, 0, "Video mờ"));
        }
        assertFalse(c.submit(60, null, ""));
        assertTrue(c.ranking().isEmpty());
    }

    @Test public void demoHasAllPhasesAndRanksMemberOnlyAfterReview() {
        ArenaViewModel arena = new ArenaViewModel();
        assertEquals(5, arena.contests.size());
        assertEquals(Contest.Phase.SOON, arena.find("deadlift").phase());
        assertEquals(Contest.Phase.ENDED, arena.find("squat").phase());
        assertTrue(arena.find("squat").ranking().get(1).isMine());
        assertTrue(arena.find("bench").ranking().get(3).isMine());
        assertEquals(2, arena.find("plank").remaining());
        Contest push = arena.find("push");
        assertEquals(2, push.pendingCount());
        assertEquals(10, push.ranking().size());
        assertTrue(push.submit(55, null, ""));
        assertEquals(10, push.ranking().size());
        assertEquals(3, push.pendingCount());
        Contest.Entry entry = push.entries.get(push.entries.size() - 1);
        assertTrue(push.review(entry, true, 55, ""));
        assertSame(entry, push.ranking().get(4));
        assertEquals(11, push.ranking().size());
        assertTrue(push.canSubmit());
    }

    @Test public void onlyLiveContestsAcceptSubmissions() {
        for (int day : new int[]{-5, 5}) {
            Contest inactive = new Contest("test", "", "", Contest.Mode.WEIGHT,
                    0, Contest.day(day), Contest.day(day + 1), "", "");
            assertFalse(inactive.submit(125.5, null, ""));
        }
        assertEquals("125.5 kg", Contest.Mode.WEIGHT.format(125.5));
        assertEquals("2:05", Contest.Mode.HOLD.format(125));
    }
}
