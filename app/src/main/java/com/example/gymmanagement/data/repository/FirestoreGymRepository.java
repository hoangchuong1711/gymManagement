package com.example.gymmanagement.data.repository;

import androidx.lifecycle.LiveData;
import com.example.gymmanagement.core.Result;
import com.example.gymmanagement.data.model.*;
import com.example.gymmanagement.data.remote.FirestoreDto;
import com.example.gymmanagement.data.remote.FirestoreGymMapper;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.*;
import java.util.*;
import java.util.function.Function;

/** Lifecycle-aware Firestore streams; listeners detach when observers stop. */
public final class FirestoreGymRepository implements GymRepository {
    private final FirebaseFirestore db = FirebaseFirestore.getInstance();

    public LiveData<List<GymPackage>> packages() { return packages(true); }
    public LiveData<List<GymPackage>> packages(boolean activeOnly) {
        Query query = db.collection("packages");
        if (activeOnly) query = query.whereEqualTo("active", true);
        return observe(query, FirestoreGymMapper::gymPackage);
    }
    public LiveData<List<Trainer>> trainers() { return trainers(true); }
    public LiveData<List<Trainer>> trainers(boolean activeOnly) {
        Query query = db.collection("trainers");
        if (activeOnly) query = query.whereEqualTo("active", true);
        return observe(query, FirestoreGymMapper::trainer);
    }
    public LiveData<Membership> membership() {
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null) return new LiveData<Membership>() {};
        DocumentReference ref = db.collection("memberships").document(uid);
        return new LiveData<Membership>() {
            private ListenerRegistration listener;
            @Override protected void onActive() {
                listener = ref.addSnapshotListener((doc, error) ->
                        setValue(error == null && doc != null && doc.exists()
                                ? FirestoreGymMapper.membership(new FirestoreDto(doc)) : null));
            }
            @Override protected void onInactive() {
                if (listener != null) listener.remove();
            }
        };
    }
    public LiveData<List<Announcement>> announcements() {
        return observe(db.collection("announcements"), FirestoreGymMapper::announcement);
    }
    public LiveData<List<WorkoutPlan>> plans() {
        return observe(owned("workoutPlans"), FirestoreGymMapper::plan);
    }
    public LiveData<List<PtBooking>> bookings() {
        return observe(owned("ptBookings"), FirestoreGymMapper::booking);
    }
    public LiveData<List<CheckIn>> checkIns() {
        return observe(owned("checkIns"), FirestoreGymMapper::checkIn);
    }
    public void addPlan(String dateKey, String title, Result.Callback<Void> callback) {
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null) { callback.onResult(Result.failure("Cần đăng nhập")); return; }
        Map<String, Object> fields = new HashMap<>();
        fields.put("memberId", uid);
        fields.put("dateKey", dateKey);
        fields.put("title", title);
        db.collection("workoutPlans").add(fields).addOnCompleteListener(task ->
                callback.onResult(task.isSuccessful() ? Result.success(null) : Result.failure("Không lưu được lịch tập")));
    }
    public void removePlan(String id, Result.Callback<Void> callback) {
        db.collection("workoutPlans").document(id).delete().addOnCompleteListener(task ->
                callback.onResult(task.isSuccessful() ? Result.success(null) : Result.failure("Không xóa được lịch tập")));
    }
    private Query owned(String collection) {
        String uid = FirebaseAuth.getInstance().getUid();
        return db.collection(collection).whereEqualTo("memberId", uid == null ? "" : uid);
    }
    private <T> LiveData<List<T>> observe(Query query, Function<FirestoreDto, T> mapper) {
        return new LiveData<List<T>>() {
            private ListenerRegistration listener;
            @Override protected void onActive() {
                listener = query.addSnapshotListener((snapshot, error) -> {
                    if (error != null || snapshot == null) { setValue(Collections.emptyList()); return; }
                    List<T> values = new ArrayList<>();
                    for (DocumentSnapshot doc : snapshot.getDocuments())
                        values.add(mapper.apply(new FirestoreDto(doc)));
                    setValue(values);
                });
            }
            @Override protected void onInactive() {
                if (listener != null) listener.remove();
            }
        };
    }
}
