package com.example.gymmanagement.data.repository;

import com.google.android.gms.tasks.Task;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import java.util.Map;

public final class TrainerRepository {
    private final CollectionReference trainers = FirebaseFirestore.getInstance().collection("trainers");

    public Query list(boolean activeOnly) {
        return activeOnly ? trainers.whereEqualTo("active", true) : trainers;
    }

    public DocumentReference get(String id) {
        return trainers.document(id);
    }

    public Task<Void> save(String id, Map<String, Object> fields) {
        return (id == null ? trainers.document() : trainers.document(id)).set(fields);
    }
}
