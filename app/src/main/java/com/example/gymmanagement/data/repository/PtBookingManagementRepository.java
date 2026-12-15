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
            Long used = entitlement.getLong("usedSessions");
            Long reserved = entitlement.getLong("reservedSessions");
            boolean sessionCharged = Boolean.TRUE.equals(booking.getBoolean("sessionCharged"));
            if (!entitlement.exists() || used == null || reserved == null || !slot.exists()
                    || sessionCharged && used <= 0 || !sessionCharged && reserved <= 0) {
                throw new IllegalStateException("Không thể hoàn lại buổi PT cho lịch này");
            }
            transaction.update(bookingRef, "status", "CANCELLED");
            if (sessionCharged) {
                transaction.update(entitlementRef, "usedSessions", used - 1,
                        "lastBookingId", bookingId);
            } else {
                transaction.update(entitlementRef, "reservedSessions", reserved - 1,
                        "lastBookingId", bookingId);
            }
            transaction.delete(slotRef);
            return null;
        });
    }

}
