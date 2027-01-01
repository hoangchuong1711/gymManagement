package com.example.gymmanagement.ui.arena;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Comparator;
import java.util.Date;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TimeZone;

/** Local demo only. The anonymous participant is independent of the signed-in account. */
final class Contest {
    static final String ME = "Bạn";
    static final int MAX_ATTEMPTS = 3;
    static final TimeZone ZONE = TimeZone.getTimeZone("Asia/Ho_Chi_Minh");

    enum Mode {
        REPS("Số lần trong thời gian giới hạn", "lần"),
        WEIGHT("Mức tạ lớn nhất", "kg"),
        HOLD("Thời gian duy trì", "giây");

        final String label, unit;
        Mode(String label, String unit) {
            this.label = label;
            this.unit = unit;
        }

        String format(double score) {
            if (this == HOLD) {
                int seconds = (int) score;
                return String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60);
            }
            return new DecimalFormat("0.##", DecimalFormatSymbols.getInstance(Locale.ROOT))
                    .format(score) + " " + unit;
        }
    }

    enum Phase {
        LIVE("Đang diễn ra"), SOON("Sắp tới"), ENDED("Đã kết thúc");
        final String label;
        Phase(String label) { this.label = label; }
    }

    enum Status {
        PENDING("Chờ duyệt"), APPROVED("Đã duyệt"), REJECTED("Bị từ chối");
        final String label;
        Status(String label) { this.label = label; }
    }

    static final class Entry {
        final String member, videoUri, note;
        final double claimed;
        Status status = Status.PENDING;
        double score;
        String feedback = "";

        Entry(String member, double claimed, String videoUri, String note) {
            this.member = member;
            this.claimed = claimed;
            this.videoUri = videoUri;
            this.note = note;
        }

        boolean isMine() { return ME.equals(member); }
    }

    final String id, title, exercise, rules, prize;
    final Mode mode;
    final int seconds;
    final long start, end;
    final List<Entry> entries = new ArrayList<>();
    boolean finalized;

    Contest(String id, String title, String exercise, Mode mode, int seconds, long start, long end,
            String rules, String prize) {
        this.id = id;
        this.title = title;
        this.exercise = exercise;
        this.mode = mode;
        this.seconds = seconds;
        this.start = start;
        this.end = end;
        this.rules = rules;
        this.prize = prize;
    }

    static long day(int offset) {
        Calendar c = Calendar.getInstance(ZONE);
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        c.add(Calendar.DATE, offset);
        return c.getTimeInMillis();
    }

    static String date(long time) {
        SimpleDateFormat format = new SimpleDateFormat("dd/MM/yyyy", Locale.ROOT);
        format.setTimeZone(ZONE);
        return format.format(new Date(time));
    }

    Phase phase() {
        long today = day(0);
        return today < start ? Phase.SOON : today > end ? Phase.ENDED : Phase.LIVE;
    }

    String timing() {
        if (phase() == Phase.SOON) return "Mở " + date(start).substring(0, 5);
        if (phase() == Phase.ENDED) return finalized ? "Đã chốt" : date(end).substring(0, 5);
        long days = (end - day(0)) / 86_400_000L;
        return days == 0 ? "Ngày cuối" : "Còn " + days + " ngày";
    }

    String event() {
        return exercise + "  ·  " + (mode == Mode.REPS ? seconds + " giây"
                : mode == Mode.HOLD ? "Giữ lâu nhất" : "Tạ nặng nhất");
    }

    int participants() {
        Set<String> names = new HashSet<>();
        for (Entry e : entries) names.add(e.member);
        return names.size();
    }

    int pendingCount() {
        int count = 0;
        for (Entry e : entries) if (e.status == Status.PENDING) count++;
        return count;
    }

    int remaining() {
        int left = MAX_ATTEMPTS;
        for (Entry e : entries) if (e.isMine()) left--;
        return left;
    }

    boolean canSubmit() {
        if (phase() != Phase.LIVE || remaining() <= 0 || finalized) return false;
        for (Entry e : entries) if (e.isMine() && e.status == Status.PENDING) return false;
        return true;
    }

    boolean submit(double score, String video, String note) {
        if (!canSubmit() || !validScore(score)) return false;
        entries.add(new Entry(ME, score, video, note));
        return true;
    }

    boolean validScore(double score) {
        return score > 0 && score <= 99999 && (mode == Mode.WEIGHT || score == Math.floor(score));
    }

    boolean review(Entry entry, boolean approve, double score, String feedback) {
        if (finalized || entry.status != Status.PENDING || !entries.contains(entry)) return false;
        if (approve && !validScore(score)) return false;
        if ((!approve || score != entry.claimed) && feedback.trim().isEmpty()) return false;
        entry.status = approve ? Status.APPROVED : Status.REJECTED;
        entry.score = approve ? score : 0;
        entry.feedback = feedback.trim();
        return true;
    }

    // Stable sort keeps the earlier submission ahead on a tie, even if reviewed later.
    List<Entry> ranking() {
        List<Entry> approved = new ArrayList<>();
        for (Entry e : entries) if (e.status == Status.APPROVED) approved.add(e);
        approved.sort(Comparator.comparingDouble((Entry e) -> e.score).reversed());
        Map<String, Entry> best = new LinkedHashMap<>();
        for (Entry e : approved) best.putIfAbsent(e.member, e);
        return new ArrayList<>(best.values());
    }
}
