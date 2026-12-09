package com.example.gymmanagement.data.repository;

import com.example.gymmanagement.data.logic.PurchaseRules;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import java.util.HashMap;
import java.util.Map;

/** Atomic, retry-safe simulated purchase. Firestore Rules must validate every write. */
public final class PurchaseService {
    private final FirebaseFirestore db;
    private final FirebaseAuth auth;

    public PurchaseService() {
        this(FirebaseFirestore.getInstance(), FirebaseAuth.getInstance());
    }

    PurchaseService(FirebaseFirestore db, FirebaseAuth auth) {
        this.db = db;
        this.auth = auth;
    }

    public Task<String> purchasePackage(String packageId, String trainerId, String requestId) {
        String uid = auth.getUid();
        if (uid == null || packageId == null || packageId.isBlank()
                || requestId == null || !requestId.matches("[a-fA-F0-9-]{36}")) {
            return Tasks.forException(new IllegalArgumentException("Yêu cầu đăng ký không hợp lệ"));
        }

        String purchaseId = PurchaseRules.purchaseId(uid, requestId);
        DocumentReference userRef = db.collection("users").document(uid);
        DocumentReference packageRef = db.collection("packages").document(packageId);
        DocumentReference purchaseRef = db.collection("purchases").document(purchaseId);
        DocumentReference membershipRef = db.collection("memberships").document(uid);
        DocumentReference trainerRef = trainerId == null ? null
                : db.collection("trainers").document(trainerId);
        DocumentReference entitlementRef = db.collection("ptEntitlements").document(purchaseId);

        return db.runTransaction(transaction -> {
            DocumentSnapshot previous = transaction.get(purchaseRef);
            if (previous.exists()) {
                if (!packageId.equals(previous.getString("packageId"))
                        || !uid.equals(previous.getString("memberId"))
                        || !(trainerId == null ? previous.getString("trainerId") == null
                        : trainerId.equals(previous.getString("trainerId")))) {
                    throw new IllegalStateException("Mã yêu cầu đã dùng cho gói khác");
                }
                return purchaseId;
            }

            DocumentSnapshot user = transaction.get(userRef);
            DocumentSnapshot gymPackage = transaction.get(packageRef);
            if (!user.exists() || Boolean.TRUE.equals(user.getBoolean("locked"))
                    || !"MEMBER".equals(user.getString("role"))) {
                throw new IllegalStateException("Tài khoản không thể đăng ký gói");
            }
            if (!gymPackage.exists() || !Boolean.TRUE.equals(gymPackage.getBoolean("active"))) {
                throw new IllegalStateException("Gói đã ngừng bán");
            }

            String type = gymPackage.getString("type");
            boolean hasGym = !"PT".equals(type);
            boolean hasPt = !"GYM".equals(type);
            if (!("GYM".equals(type) || "PT".equals(type) || "COMBO".equals(type))
                    || (hasPt != (trainerRef != null))) {
                throw new IllegalArgumentException("Chọn PT cho gói này");
            }
            Long price = gymPackage.getLong("priceVnd");
            Long days = gymPackage.getLong("durationDays");
            Long sessions = gymPackage.getLong("ptSessions");
            if (price == null || price <= 0 || days == null || sessions == null
                    || (hasGym && days <= 0) || (hasPt && sessions <= 0)) {
                throw new IllegalStateException("Thông tin gói chưa hợp lệ");
            }

            if (trainerRef != null) {
                DocumentSnapshot trainer = transaction.get(trainerRef);
                if (!trainer.exists() || !Boolean.TRUE.equals(trainer.getBoolean("active"))) {
                    throw new IllegalStateException("PT đã ngừng làm việc");
                }
            }
            DocumentSnapshot membership = hasGym ? transaction.get(membershipRef) : null;
            long now = System.currentTimeMillis();
            Timestamp purchasedAt = new Timestamp(new java.util.Date(now));

            Map<String, Object> purchase = new HashMap<>();
            purchase.put("memberId", uid);
            purchase.put("requestId", requestId);
            purchase.put("packageId", packageId);
            purchase.put("packageName", gymPackage.getString("name"));
            purchase.put("type", type);
            purchase.put("priceVnd", price);
            purchase.put("durationDays", days);
            purchase.put("ptSessions", sessions);
            purchase.put("purchasedAt", purchasedAt);
            if (trainerId != null) purchase.put("trainerId", trainerId);
            transaction.set(purchaseRef, purchase);

            if (hasGym) {
                Timestamp old = membership == null ? null : membership.getTimestamp("expiresAt");
                long current = old == null ? 0 : old.toDate().getTime();
                long expiry = PurchaseRules.expiry(current, now, Math.toIntExact(days));
                Map<String, Object> values = new HashMap<>();
                values.put("memberId", uid);
                values.put("packageId", packageId);
                values.put("packageName", gymPackage.getString("name"));
                values.put("expiresAt", new Timestamp(new java.util.Date(expiry)));
                values.put("updatedAt", purchasedAt);
                values.put("lastPurchaseId", purchaseId);
                transaction.set(membershipRef, values);
            }
            if (hasPt) {
                Map<String, Object> entitlement = new HashMap<>();
                entitlement.put("memberId", uid);
                entitlement.put("trainerId", trainerId);
                entitlement.put("purchaseId", purchaseId);
                entitlement.put("totalSessions", sessions);
                entitlement.put("usedSessions", 0);
                entitlement.put("reservedSessions", 0);
                transaction.set(entitlementRef, entitlement);
            }
            return purchaseId;
        });
    }
}
