package com.example.gymmanagement.data.repository;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.gymmanagement.core.Result;
import com.example.gymmanagement.data.model.Role;
import com.example.gymmanagement.data.model.UserProfile;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.HashMap;
import java.util.Map;

public final class FirebaseAuthRepository implements AuthRepository {
    private final FirebaseAuth auth = FirebaseAuth.getInstance();
    private final FirebaseFirestore db = FirebaseFirestore.getInstance();
    private final MutableLiveData<UserProfile> user = new MutableLiveData<>();

    public LiveData<UserProfile> observeUser() {
        return user;
    }

    public void restore(Result.Callback<UserProfile> callback) {
        if (auth.getCurrentUser() == null) {
            callback.onResult(Result.success(null));
            return;
        }
        loadProfile("", "", callback);
    }

    public void signIn(String email, String password, Result.Callback<UserProfile> callback) {
        auth.signInWithEmailAndPassword(email, password)
                .addOnSuccessListener(result -> loadProfile("", "", callback))
                .addOnFailureListener(e -> callback.onResult(Result.failure("Không thể đăng nhập. Kiểm tra email, mật khẩu và kết nối.")));
    }

    public void register(String name, String phone, String email, String password,
                         Result.Callback<UserProfile> callback) {
        auth.createUserWithEmailAndPassword(email, password)
                .addOnSuccessListener(result -> loadProfile(name, phone, callback))
                .addOnFailureListener(e -> callback.onResult(Result.failure("Không thể tạo tài khoản. Kiểm tra email và kết nối.")));
    }

    // A retry after Auth succeeded can finish creating a missing member profile.
    private void loadProfile(String name, String phone, Result.Callback<UserProfile> callback) {
        FirebaseUser account = auth.getCurrentUser();
        if (account == null) {
            callback.onResult(Result.failure("Vui lòng đăng nhập lại."));
            return;
        }
        String uid = account.getUid();
        String email = account.getEmail();
        DocumentReference ref = db.collection("users").document(uid);
        db.runTransaction(transaction -> {
            DocumentSnapshot doc = transaction.get(ref);
            if (doc.exists()) {
                return new UserProfile(uid, doc.getString("name"), email, doc.getString("phone"),
                        Role.valueOf(doc.getString("role")), !Boolean.FALSE.equals(doc.getBoolean("locked")));
            }
            String displayName = name.isEmpty() ? email : name;
            Map<String, Object> fields = new HashMap<>();
            fields.put("name", displayName);
            fields.put("email", email);
            fields.put("phone", phone);
            fields.put("role", Role.MEMBER.name());
            fields.put("locked", false);
            fields.put("createdAt", FieldValue.serverTimestamp());
            transaction.set(ref, fields);
            return new UserProfile(uid, displayName, email, phone, Role.MEMBER, false);
        }).addOnSuccessListener(profile -> {
            if (profile.locked) {
                signOut();
                callback.onResult(Result.failure("Tài khoản đã bị khóa."));
            } else {
                user.setValue(profile);
                callback.onResult(Result.success(profile));
            }
        }).addOnFailureListener(e -> {
            signOut();
            callback.onResult(Result.failure("Không tải được hồ sơ. Vui lòng đăng nhập lại."));
        });
    }

    public void updateProfile(String name, String phone, Result.Callback<UserProfile> callback) {
        UserProfile current = user.getValue();
        if (current == null) {
            callback.onResult(Result.failure("Vui lòng đăng nhập lại."));
            return;
        }
        db.collection("users").document(current.id).update("name", name, "phone", phone)
                .addOnSuccessListener(unused -> {
                    UserProfile updated = new UserProfile(current.id, name, current.email, phone, current.role, false);
                    user.setValue(updated);
                    callback.onResult(Result.success(updated));
                })
                .addOnFailureListener(e -> callback.onResult(Result.failure("Chưa lưu được hồ sơ.")));
    }

    public void signOut() {
        auth.signOut();
        user.setValue(null);
    }
}
