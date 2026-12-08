package com.example.gymmanagement.data.repository;

import com.google.firebase.firestore.*;
import com.google.firebase.functions.FirebaseFunctions;
import com.google.android.gms.tasks.Task;
import java.util.Map;

public final class PackageRepository {
    private final FirebaseFirestore db = FirebaseFirestore.getInstance();
    public Query catalog(boolean activeOnly) {
        CollectionReference packages = db.collection("packages");
        return activeOnly ? packages.whereEqualTo("active", true) : packages;
    }
    public DocumentReference membership(String uid) {
        return db.collection("memberships").document(uid);
    }
    public Task<Void> save(String id, Map<String, Object> fields) {
        CollectionReference packages = db.collection("packages");
        return (id == null ? packages.document() : packages.document(id)).set(fields);
    }
    public Task<?> purchase(Map<String, Object> request) {
        return FirebaseFunctions.getInstance().getHttpsCallable("purchasePackage").call(request);
    }
    public Query trainers() {
        return db.collection("trainers").whereEqualTo("active", true);
    }
}
