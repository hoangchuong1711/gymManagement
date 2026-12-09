package com.example.gymmanagement.data.logic;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;

import com.example.gymmanagement.data.repository.PtBookingRepository;
import java.util.Calendar;
import java.util.TimeZone;
import org.junit.Test;

public final class PtBookingSlotTest {
    @Test
    public void eachSessionHasItsOwnLock() {
        Calendar day = Calendar.getInstance(TimeZone.getTimeZone("Asia/Ho_Chi_Minh"));
        day.set(2026, Calendar.DECEMBER, 10);
        String atSeven = PtBookingRepository.slotId("trainer", day, 7);
        assertNotEquals(atSeven, PtBookingRepository.slotId("trainer", day, 10));
        assertNotEquals(atSeven, PtBookingRepository.slotId("trainer", day, 20));
        assertEquals(atSeven, PtBookingRepository.slotId("trainer", day, 7));
        assertNotEquals(atSeven, PtBookingRepository.slotId("other", day, 7));
    }
}
