package com.example.gymmanagement.data.repository;

import com.google.android.gms.tasks.Task;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.*;
import java.util.HashMap;
import java.util.Map;

public final class WorkoutPlanRepository {
    private final FirebaseFirestore db = FirebaseFirestore.getInstance();
    public Query plans(String uid) {
        return db.collection("workoutPlans").whereEqualTo("memberId", uid);
    }
    public Task<Void> save(String id, String date, String title) {
        return save(id, date, title, null);
    }
    public Task<Void> save(String id, String date, String title, Integer startHour) {
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null || title.trim().isEmpty() || title.trim().length() > 200)
            throw new IllegalArgumentException("Vui lòng nhập kế hoạch từ 1 đến 200 ký tự");
        Map<String, Object> values = new HashMap<>();
        values.put("memberId", uid);
        values.put("dateKey", date);
        values.put("title", title.trim());
        if (startHour != null) {
            if (startHour < 7 || startHour > 23 || startHour % 2 != 1)
                throw new IllegalArgumentException("Khung giờ không hợp lệ");
            values.put("startHour", startHour);
        }
        CollectionReference collection = db.collection("workoutPlans");
        return (id == null ? collection.document() : collection.document(id)).set(values);
    }
    public Task<Void> delete(String id) {
        return exercises(id).get().continueWithTask(task -> {
            QuerySnapshot rows = task.getResult();
            java.util.List<Task<Void>> deletes = new java.util.ArrayList<>();
            WriteBatch batch = db.batch();
            int count = 0;
            for (DocumentSnapshot row : rows) {
                batch.delete(row.getReference());
                if (++count % 400 == 0) {
                    deletes.add(batch.commit());
                    batch = db.batch();
                }
            }
            if (count % 400 != 0) deletes.add(batch.commit());
            return com.google.android.gms.tasks.Tasks.whenAll(deletes);
        }).onSuccessTask(unused -> db.collection("workoutPlans").document(id).delete());
    }

    public CollectionReference exercises(String planId) {
        return db.collection("workoutPlans").document(planId).collection("exercises");
    }

    public Task<Void> saveExercise(String planId, String id, String name, int sets, int reps) {
        Map<String, Object> values = new HashMap<>();
        values.put("name", name.trim());
        values.put("sets", sets);
        values.put("reps", reps);
        if (id == null) values.put("createdAt", FieldValue.serverTimestamp());
        DocumentReference reference = id == null ? exercises(planId).document() : exercises(planId).document(id);
        return id == null ? reference.set(values) : reference.update(values);
    }

    public Task<Void> reorderExercises(String planId, java.util.List<String> ids) {
        if (ids.size() > 500) {
            return com.google.android.gms.tasks.Tasks.forException(
                    new IllegalArgumentException("Kế hoạch có quá nhiều bài tập để sắp xếp"));
        }
        WriteBatch batch = db.batch();
        for (int i = 0; i < ids.size(); i++) {
            batch.update(exercises(planId).document(ids.get(i)), "sortOrder", i);
        }
        return batch.commit();
    }
}
