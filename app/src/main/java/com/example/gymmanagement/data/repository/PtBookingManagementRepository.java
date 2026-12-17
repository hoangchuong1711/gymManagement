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
            String slotId = booking.getString("slotId");
            // Old reservations used their slot ID as the booking ID.
            DocumentReference slotRef = db.collection("ptSlots")
                    .document(slotId == null ? bookingId : slotId);
            DocumentReference memberSlotRef = db.collection("ptMemberSlots").document(uid)
                    .collection("slots").document(PtBookingRepository.memberSlotId(startsAt));
            DocumentSnapshot entitlement = transaction.get(entitlementRef);
            DocumentSnapshot slot = transaction.get(slotRef);
            DocumentSnapshot memberSlot = transaction.get(memberSlotRef);
            Long used = entitlement.getLong("usedSessions");
            Long reserved = entitlement.getLong("reservedSessions");
            boolean sessionCharged = Boolean.TRUE.equals(booking.getBoolean("sessionCharged"));
            if (!entitlement.exists() || used == null || reserved == null || !slot.exists()
                    || !bookingId.equals(slot.getString("bookingId"))
                    || (memberSlot.exists() && !bookingId.equals(memberSlot.getString("bookingId")))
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
            if (memberSlot.exists()) transaction.delete(memberSlotRef);
            return null;
        });
    }

}
