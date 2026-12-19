package com.example.gymmanagement.data.repository;

import com.example.gymmanagement.data.logic.GymRules;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;

/** A slot document is the unique lock for one PT and one non-overlapping time group. */
public final class PtBookingRepository {
    public static final int[] HOURS = {7, 10, 13, 17, 20};
    private static final TimeZone GYM_ZONE = TimeZone.getTimeZone("Asia/Ho_Chi_Minh");
    private final FirebaseFirestore db = FirebaseFirestore.getInstance();

    public Query entitlements(String uid) {
        return db.collection("ptEntitlements").whereEqualTo("memberId", uid);
    }

    public Query memberBookings(String uid) {
        return db.collection("ptBookings").whereEqualTo("memberId", uid);
    }

    public Query trainers() {
        return db.collection("trainers").whereEqualTo("active", true);
    }

    public Query slotsBetween(Calendar firstDay, Calendar lastDay) {
        Timestamp from = new Timestamp(new Date(startMillis(firstDay, 7)));
        Timestamp to = new Timestamp(new Date(startMillis(lastDay, 7) + GymRules.DAY_MILLIS));
        return db.collection("ptSlots").whereGreaterThanOrEqualTo("startsAt", from)
                .whereLessThan("startsAt", to);
    }

    public static long startMillis(Calendar day, int hour) {
        Calendar start = Calendar.getInstance(GYM_ZONE);
        start.setTime(day.getTime());
        start.set(Calendar.HOUR_OF_DAY, hour);
        start.set(Calendar.MINUTE, 0);
        start.set(Calendar.SECOND, 0);
        start.set(Calendar.MILLISECOND, 0);
        return start.getTimeInMillis();
    }

    public static String group(int hour) {
        return String.format(Locale.ROOT, "%02d", hour);
    }

    public static String slotId(String trainerId, Calendar day, int hour) {
        return trainerId + "_" + startMillis(day, 7) + "_" + group(hour);
    }

    public static String memberSlotId(long startMillis) {
        Calendar day = Calendar.getInstance(GYM_ZONE);
        day.setTimeInMillis(startMillis);
        return startMillis(day, 7) + "_" + group(day.get(Calendar.HOUR_OF_DAY));
    }

    public Task<String> book(String entitlementId, String trainerId, Calendar day, int hour) {
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null || entitlementId == null || trainerId == null
                || !GymRules.isValidPtStart(hour * 60) || !containsHour(hour)) {
            return Tasks.forException(new IllegalArgumentException("Ca tập không hợp lệ"));
        }
        String slotId = slotId(trainerId, day, hour);
        long start = startMillis(day, hour);
        if (start <= System.currentTimeMillis()) {
            return Tasks.forException(new IllegalArgumentException("Hãy chọn ca trong tương lai"));
        }
        DocumentReference slotRef = db.collection("ptSlots").document(slotId);
        // Each reservation has its own history, even when a cancelled slot is booked again.
        DocumentReference bookingRef = db.collection("ptBookings").document();
        String bookingId = bookingRef.getId();
        DocumentReference memberSlotRef = db.collection("ptMemberSlots").document(uid)
                .collection("slots").document(memberSlotId(start));
        DocumentReference entitlementRef = db.collection("ptEntitlements").document(entitlementId);
        DocumentReference trainerRef = db.collection("trainers").document(trainerId);
        return db.runTransaction(tx -> {
            DocumentSnapshot slot = tx.get(slotRef);
            DocumentSnapshot memberSlot = tx.get(memberSlotRef);
            DocumentSnapshot entitlement = tx.get(entitlementRef);
            DocumentSnapshot trainer = tx.get(trainerRef);
            if (slot.exists()) throw new IllegalStateException("Ca này vừa có người đặt");
            if (memberSlot.exists()) throw new IllegalStateException("Bạn đã có lịch PT vào giờ này");
            if (!trainer.exists() || !Boolean.TRUE.equals(trainer.getBoolean("active"))) {
                throw new IllegalStateException("PT không còn nhận lịch");
            }
            if (!entitlement.exists() || !uid.equals(entitlement.getString("memberId"))) {
                throw new IllegalStateException("Không tìm thấy gói PT đã mua");
            }
            Long total = entitlement.getLong("totalSessions");
            Timestamp expiry = entitlement.getTimestamp("expiresAt");
            if (!com.example.gymmanagement.data.logic.PtValidity.covers(
                    expiry == null ? null : expiry.toDate().getTime(), System.currentTimeMillis(), start)) {
                throw new IllegalStateException("Ca tập vượt thời hạn sử dụng gói PT");
            }
            Long used = entitlement.getLong("usedSessions");
            Long reserved = entitlement.getLong("reservedSessions");
            if (total == null || used == null || reserved == null || used + reserved >= total) {
                throw new IllegalStateException("Gói PT đã hết lượt đặt");
            }
            Timestamp startsAt = new Timestamp(new Date(start));
            Timestamp endsAt = new Timestamp(new Date(start + GymRules.PT_DURATION_MINUTES * 60_000L));
            Map<String, Object> booking = new HashMap<>();
            booking.put("memberId", uid);
            booking.put("trainerId", trainerId);
            booking.put("trainerName", trainer.getString("name"));
            booking.put("entitlementId", entitlementId);
            booking.put("slotGroup", group(hour));
            booking.put("startsAt", startsAt);
            booking.put("endsAt", endsAt);
            booking.put("status", "BOOKED");
            booking.put("sessionCharged", true);
            booking.put("slotId", slotId);
            Map<String, Object> lock = new HashMap<>();
            lock.put("trainerId", trainerId);
            lock.put("slotGroup", group(hour));
            lock.put("bookingId", bookingId);
            lock.put("startsAt", startsAt);
            Map<String, Object> memberLock = new HashMap<>();
            memberLock.put("bookingId", bookingId);
            memberLock.put("startsAt", startsAt);
            tx.set(bookingRef, booking);
            tx.set(slotRef, lock);
            tx.set(memberSlotRef, memberLock);
            tx.update(entitlementRef, "usedSessions", used + 1,
                    "lastBookingId", bookingId);
            return bookingId;
        });
    }

    private static boolean containsHour(int hour) {
        for (int allowed : HOURS) if (allowed == hour) return true;
        return false;
    }
}
