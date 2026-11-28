package com.example.gymmanagement.core;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;
public final class GymDates {
    public static final String TIME_ZONE = "Asia/Ho_Chi_Minh";
    private GymDates() {}
    public static Calendar calendar() { return Calendar.getInstance(TimeZone.getTimeZone(TIME_ZONE)); }
    public static String format(long millis, String pattern) {
        SimpleDateFormat format = new SimpleDateFormat(pattern, new Locale("vi", "VN"));
        format.setTimeZone(TimeZone.getTimeZone(TIME_ZONE));
        return format.format(new Date(millis));
    }
    public static long weekStart(long now, int offset) {
        Calendar c = calendar(); c.setTimeInMillis(now);
        int daysSinceMonday = (c.get(Calendar.DAY_OF_WEEK) + 5) % 7;
        c.add(Calendar.DAY_OF_MONTH, -daysSinceMonday + offset * 7);
        c.set(Calendar.HOUR_OF_DAY, 0); c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }
}
