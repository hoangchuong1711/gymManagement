package com.example.gymmanagement.core;
import org.junit.Test;
import java.util.Calendar;
import static org.junit.Assert.*;
public class GymDatesTest {
    @Test public void sundayBelongsToPreviousMonday() {
        Calendar sunday = GymDates.calendar();
        sunday.set(2026, Calendar.NOVEMBER, 22, 23, 59, 0);
        long start = GymDates.weekStart(sunday.getTimeInMillis(), 0);
        assertEquals("2026-11-16 00:00", GymDates.format(start, "yyyy-MM-dd HH:mm"));
        assertEquals("2026-11-23", GymDates.format(GymDates.weekStart(sunday.getTimeInMillis(), 1), "yyyy-MM-dd"));
    }
    @Test public void weekCanCrossYearBoundary() {
        Calendar day = GymDates.calendar();
        day.set(2027, Calendar.JANUARY, 1, 12, 0, 0);
        assertEquals("2026-12-28", GymDates.format(GymDates.weekStart(day.getTimeInMillis(), 0), "yyyy-MM-dd"));
    }
}
