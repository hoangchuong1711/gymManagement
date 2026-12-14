package com.example.gymmanagement.data.repository;

import com.example.gymmanagement.data.logic.GymRules;
import com.google.android.gms.tasks.Task;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

public final class MemberRepository {
    private final FirebaseFirestore db = FirebaseFirestore.getInstance();

    public Query members() {
        return db.collection("users").whereEqualTo("role", "MEMBER");
    }

    public DocumentReference member(String uid) {
        return db.collection("users").document(uid);
    }

    public DocumentReference membership(String uid) {
        return db.collection("memberships").document(uid);
    }

    public Query memberships() {
        return db.collection("memberships");
    }

    public Query purchases(String uid) {
        return db.collection("purchases").whereEqualTo("memberId", uid);
    }

    public Query checkIns(String uid) {
        return db.collection("checkIns").whereEqualTo("memberId", uid);
    }

    public Query checkInsBetween(Timestamp start, Timestamp end) {
        return db.collection("checkIns")
                .whereGreaterThanOrEqualTo("checkedInAt", start)
                .whereLessThan("checkedInAt", end);
    }

    public Query checkInsBetween(String uid, Timestamp start, Timestamp end) {
        return db.collection("checkIns")
                .whereEqualTo("memberId", uid)
                .whereGreaterThanOrEqualTo("checkedInAt", start)
                .whereLessThan("checkedInAt", end);
    }

    public Query ptBookings() {
        return db.collection("ptBookings");
    }

    public Task<Void> setLocked(String uid, boolean locked) {
        return member(uid).update("locked", locked);
    }

    public Task<Void> removeMembership(String uid) {
        return membership(uid).delete();
    }

    public Task<Void> extendMembership(String uid, int days, String reason) {
        if (days <= 0 || days > 3650 || reason == null || reason.trim().isEmpty()
                || reason.trim().length() > 500) {
            throw new IllegalArgumentException("Số ngày hoặc lý do không hợp lệ");
        }
        String adminId = FirebaseAuth.getInstance().getUid();
        if (adminId == null) {
            throw new IllegalStateException("Cần đăng nhập Admin");
        }
        DocumentReference membership = membership(uid);
        CollectionReference extensions = db.collection("membershipExtensions");
        DocumentReference extension = extensions.document();
        return db.runTransaction(transaction -> {
            DocumentSnapshot current = transaction.get(membership);
            if (!current.exists() || current.getTimestamp("expiresAt") == null) {
                throw new IllegalStateException("Hội viên chưa có gói tập để gia hạn");
            }
            long now = System.currentTimeMillis();
            long previous = current.getTimestamp("expiresAt").toDate().getTime();
            long next = GymRules.extendedExpiry(previous, now, days);
            Map<String, Object> audit = new HashMap<>();
            audit.put("memberId", uid);
            audit.put("adminId", adminId);
            audit.put("days", days);
            audit.put("reason", reason.trim());
            audit.put("previousExpiry", new Timestamp(new Date(previous)));
            audit.put("newExpiry", new Timestamp(new Date(next)));
            audit.put("createdAt", new Timestamp(new Date(now)));
            transaction.update(membership, "expiresAt", new Timestamp(new Date(next)),
                    "updatedAt", new Timestamp(new Date(now)));
            transaction.set(extension, audit);
            return null;
        });
    }
}
