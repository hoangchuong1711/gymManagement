package com.example.gymmanagement.data.repository;

import com.google.android.gms.tasks.Task;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

public final class PtBookingManagementRepository {
    private final FirebaseFirestore db = FirebaseFirestore.getInstance();

    public Task<Void> cancel(String bookingId) {
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null) throw new IllegalStateException("Cần đăng nhập");
        DocumentReference bookingRef = db.collection("ptBookings").document(bookingId);
        return db.runTransaction(transaction -> {
            DocumentSnapshot booking = transaction.get(bookingRef);
            if (!booking.exists() || !uid.equals(booking.getString("memberId"))) {
                throw new IllegalStateException("Không tìm thấy lịch PT của bạn");
            }
            if (!"BOOKED".equals(booking.getString("status"))) {
                throw new IllegalStateException("Lịch này đã được xử lý");
            }
            long startsAt = booking.getTimestamp("startsAt").toDate().getTime();
            if (startsAt <= System.currentTimeMillis() + 24L * 60 * 60 * 1_000) {
                throw new IllegalStateException("Chỉ hủy lịch trước giờ tập ít nhất 24 giờ");
            }
            DocumentReference entitlementRef = db.collection("ptEntitlements")
                    .document(booking.getString("entitlementId"));
            DocumentReference slotRef = db.collection("ptSlots").document(bookingId);
            DocumentSnapshot entitlement = transaction.get(entitlementRef);
            DocumentSnapshot slot = transaction.get(slotRef);
            Long reserved = entitlement.getLong("reservedSessions");
            if (!entitlement.exists() || reserved == null || reserved <= 0 || !slot.exists()) {
                throw new IllegalStateException("Không thể hoàn lại buổi PT cho lịch này");
            }
            transaction.update(bookingRef, "status", "CANCELLED");
            transaction.update(entitlementRef, "reservedSessions", reserved - 1,
                    "lastBookingId", bookingId);
            transaction.delete(slotRef);
            return null;
        });
    }

    public Task<Void> complete(String bookingId) {
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null) throw new IllegalStateException("Cần đăng nhập Admin");
        DocumentReference adminRef = db.collection("users").document(uid);
        DocumentReference bookingRef = db.collection("ptBookings").document(bookingId);
        return db.runTransaction(transaction -> {
            DocumentSnapshot admin = transaction.get(adminRef);
            DocumentSnapshot booking = transaction.get(bookingRef);
            if (!admin.exists() || !"ADMIN".equals(admin.getString("role"))
                    || Boolean.TRUE.equals(admin.getBoolean("locked"))) {
                throw new IllegalStateException("Chỉ Admin mới xác nhận buổi tập");
            }
            if (!booking.exists() || !"BOOKED".equals(booking.getString("status"))) {
                throw new IllegalStateException("Lịch này đã được xử lý");
            }
            if (booking.getTimestamp("endsAt").toDate().getTime() > System.currentTimeMillis()) {
                throw new IllegalStateException("Chỉ xác nhận sau khi buổi tập kết thúc");
            }
            DocumentReference entitlementRef = db.collection("ptEntitlements")
                    .document(booking.getString("entitlementId"));
            DocumentReference slotRef = db.collection("ptSlots").document(bookingId);
            DocumentSnapshot entitlement = transaction.get(entitlementRef);
            DocumentSnapshot slot = transaction.get(slotRef);
            Long used = entitlement.getLong("usedSessions");
            Long reserved = entitlement.getLong("reservedSessions");
            if (!entitlement.exists() || used == null || reserved == null || reserved <= 0 || !slot.exists()) {
                throw new IllegalStateException("Không thể cập nhật lượt PT cho lịch này");
            }
            transaction.update(bookingRef, "status", "COMPLETED");
            transaction.update(entitlementRef, "usedSessions", used + 1,
                    "reservedSessions", reserved - 1, "lastBookingId", bookingId);
            transaction.delete(slotRef);
            return null;
        });
    }
}
