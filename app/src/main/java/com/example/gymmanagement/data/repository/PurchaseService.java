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

    public Task<String> purchasePackage(String packageId, String requestId) {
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
        DocumentReference entitlementRef = db.collection("ptEntitlements").document(purchaseId);

        return db.runTransaction(transaction -> {
            DocumentSnapshot previous = transaction.get(purchaseRef);
            if (previous.exists()) {
                if (!packageId.equals(previous.getString("packageId"))
                        || !uid.equals(previous.getString("memberId"))) {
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
            boolean hasGym = "GYM".equals(type);
            boolean hasPt = "PT".equals(type) || "COMBO".equals(type);
            boolean hasDuration = hasGym || "COMBO".equals(type);
            if (!hasDuration && !hasPt) {
                throw new IllegalArgumentException("Loại gói không còn được hỗ trợ");
            }
            Long price = gymPackage.getLong("priceVnd");
            Long days = gymPackage.getLong("durationDays");
            Long sessions = gymPackage.getLong("ptSessions");
            if (price == null || price <= 0 || days == null || sessions == null
                    || days <= 0 || days > 3650
                    || (hasPt && sessions <= 0) || (!hasPt && sessions != 0)) {
                throw new IllegalStateException("Thông tin gói chưa hợp lệ");
            }

            DocumentSnapshot membership = hasDuration ? transaction.get(membershipRef) : null;
            long now = System.currentTimeMillis();
            Timestamp purchasedAt = new Timestamp(new java.util.Date(now));
            Timestamp currentExpiry = membership == null ? null : membership.getTimestamp("expiresAt");
            long expiry = PurchaseRules.expiry(currentExpiry == null ? 0 : currentExpiry.toDate().getTime(),
                    now, Math.toIntExact(days));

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
            transaction.set(purchaseRef, purchase);

            if (hasDuration) {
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
                entitlement.put("purchaseId", purchaseId);
                entitlement.put("totalSessions", sessions);
                entitlement.put("usedSessions", 0);
                entitlement.put("reservedSessions", 0);
                entitlement.put("expiresAt", new Timestamp(new java.util.Date(expiry)));
                transaction.set(entitlementRef, entitlement);
            }
            return purchaseId;
        });
    }
}
