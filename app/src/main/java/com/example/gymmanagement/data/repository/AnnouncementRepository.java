package com.example.gymmanagement.data.repository;

import com.google.android.gms.tasks.Task;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import java.util.HashMap;
import java.util.Map;

public final class AnnouncementRepository {
    private final FirebaseFirestore db = FirebaseFirestore.getInstance();

    private CollectionReference announcements() {
        return db.collection("announcements");
    }

    public Query activeAnnouncements() {
        return announcements().whereEqualTo("active", true);
    }

    public Query allAnnouncements() {
        return announcements();
    }

    public Query reads(String memberId) {
        return db.collection("announcementReads").whereEqualTo("memberId", memberId);
    }

    public Task<Void> publish(String title, String body, String type) {
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null) throw new IllegalStateException("Cần đăng nhập Admin");
        Map<String, Object> values = new HashMap<>();
        values.put("title", title.trim());
        values.put("body", body.trim());
        values.put("type", type);
        values.put("active", true);
        values.put("createdBy", uid);
        values.put("createdAt", FieldValue.serverTimestamp());
        return announcements().document().set(values);
    }

    public Task<Void> hide(String announcementId) {
        return announcements().document(announcementId).update("active", false);
    }

    public Task<Void> setActive(String announcementId, boolean active) {
        return announcements().document(announcementId).update("active", active);
    }

    public Task<Void> markRead(String memberId, String announcementId) {
        Map<String, Object> values = new HashMap<>();
        values.put("memberId", memberId);
        values.put("announcementId", announcementId);
        values.put("readAt", FieldValue.serverTimestamp());
        com.google.firebase.firestore.DocumentReference ref = db.collection("announcementReads")
                .document(readId(memberId, announcementId));
        return db.runTransaction(transaction -> {
            if (!transaction.get(ref).exists()) transaction.set(ref, values);
            return null;
        });
    }

    public static String readId(String memberId, String announcementId) {
        return memberId + "_" + announcementId;
    }
}
