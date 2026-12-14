package com.example.gymmanagement.data.repository;

import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import java.security.SecureRandom;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;

/** Issues short-lived member QR tokens and consumes them atomically at check-in. */
public final class QrCheckInRepository {
    private static final long TOKEN_LIFETIME_MS = 120_000L;
    private static final SecureRandom RANDOM = new SecureRandom();
    private final FirebaseFirestore db;
    private final FirebaseAuth auth;

    public QrCheckInRepository() {
        this(FirebaseFirestore.getInstance(), FirebaseAuth.getInstance());
    }

    QrCheckInRepository(FirebaseFirestore db, FirebaseAuth auth) {
        this.db = db;
        this.auth = auth;
    }

    public Task<QrInfo> issueToken() {
        String uid = auth.getUid();
        if (uid == null) return Tasks.forException(new IllegalStateException("Cần đăng nhập"));
        byte[] bytes = new byte[24];
        RANDOM.nextBytes(bytes);
        String token = android.util.Base64.encodeToString(bytes,
                android.util.Base64.URL_SAFE | android.util.Base64.NO_WRAP | android.util.Base64.NO_PADDING);
        long now = System.currentTimeMillis();
        Timestamp issuedAt = new Timestamp(new Date(now));
        Timestamp expiresAt = new Timestamp(new Date(now + TOKEN_LIFETIME_MS));
        DocumentReference userRef = db.collection("users").document(uid);
        DocumentReference membershipRef = db.collection("memberships").document(uid);
        DocumentReference tokenRef = db.collection("qrTokens").document(uid);

        return db.runTransaction(transaction -> {
            DocumentSnapshot user = transaction.get(userRef);
            DocumentSnapshot membership = transaction.get(membershipRef);
            if (!user.exists() || !"MEMBER".equals(user.getString("role"))
                    || Boolean.TRUE.equals(user.getBoolean("locked"))) {
                throw new IllegalStateException("Tài khoản không thể check-in");
            }
            Timestamp membershipExpiry = membership.getTimestamp("expiresAt");
            if (!membership.exists() || membershipExpiry == null
                    || membershipExpiry.toDate().getTime() <= now) {
                throw new IllegalStateException("Hội viên cần gói GYM còn hạn để check-in");
            }
            Map<String, Object> values = new HashMap<>();
            values.put("memberId", uid);
            values.put("token", token);
            values.put("issuedAt", issuedAt);
            values.put("expiresAt", expiresAt);
            values.put("consumed", false);
            values.put("consumedAt", null);
            values.put("checkInId", null);
            transaction.set(tokenRef, values);
            return new QrInfo(token, user.getString("name"), membership.getString("packageName"),
                    daysRemaining(membershipExpiry, now), now + TOKEN_LIFETIME_MS);
        });
    }

    public Task<CheckInOutcome> checkIn(String value) {
        String[] parts = value == null ? new String[0] : value.split(":", -1);
        if (parts.length != 3 || !"GYMCLT".equals(parts[0])
                || !parts[1].matches("[A-Za-z0-9_-]{1,128}")
                || !parts[2].matches("[A-Za-z0-9_-]{32,64}")) {
            return Tasks.forResult(CheckInOutcome.rejected("QR không hợp lệ", "QR_INVALID"));
        }
        String memberId = parts[1];
        String scannedToken = parts[2];
        String adminId = auth.getUid();
        if (adminId == null) return Tasks.forException(new IllegalStateException("Cần đăng nhập"));

        DocumentReference adminRef = db.collection("users").document(adminId);
        DocumentReference userRef = db.collection("users").document(memberId);
        DocumentReference membershipRef = db.collection("memberships").document(memberId);
        DocumentReference tokenRef = db.collection("qrTokens").document(memberId);
        long now = System.currentTimeMillis();
        String dayKey = dayKey(now);
        DocumentReference firstCheckIn = db.collection("checkIns").document(memberId + "_" + dayKey + "_1");
        DocumentReference secondCheckIn = db.collection("checkIns").document(memberId + "_" + dayKey + "_2");

        return db.runTransaction(transaction -> {
            DocumentSnapshot admin = transaction.get(adminRef);
            DocumentSnapshot user = transaction.get(userRef);
            DocumentSnapshot membership = transaction.get(membershipRef);
            DocumentSnapshot token = transaction.get(tokenRef);
            DocumentSnapshot first = transaction.get(firstCheckIn);
            DocumentSnapshot second = transaction.get(secondCheckIn);
            if (!admin.exists() || !"ADMIN".equals(admin.getString("role"))
                    || Boolean.TRUE.equals(admin.getBoolean("locked"))) {
                throw new IllegalStateException("Chỉ Admin mới được quét QR");
            }
            String name = user.getString("name");
            String packageName = membership.getString("packageName");
            Timestamp expiry = membership.getTimestamp("expiresAt");
            int count = (first.exists() ? 1 : 0) + (second.exists() ? 1 : 0);
            if (!token.exists()) {
                return CheckInOutcome.rejected("QR chưa được đồng bộ. Mở lại mã trên Member rồi quét lại.",
                        "QR_INVALID");
            }
            if (!memberId.equals(token.getString("memberId"))
                    || !scannedToken.equals(token.getString("token"))) {
                return CheckInOutcome.rejected("Mã QR cũ không khớp với mã hiện tại. Làm mới QR rồi quét lại.",
                        "QR_INVALID");
            }
            Timestamp tokenExpiry = token.getTimestamp("expiresAt");
            if (Boolean.TRUE.equals(token.getBoolean("consumed"))) {
                return CheckInOutcome.rejected("QR này đã được sử dụng. Hãy làm mới mã.", "QR_USED");
            }
            if (tokenExpiry == null || tokenExpiry.toDate().getTime() <= now) {
                return CheckInOutcome.rejected("QR đã hết hạn, hãy tạo mã mới", "QR_EXPIRED");
            }
            if (!user.exists() || Boolean.TRUE.equals(user.getBoolean("locked"))) {
                return CheckInOutcome.rejected("Tài khoản hội viên đã bị khóa", "ACCOUNT_LOCKED");
            }
            if (!membership.exists() || expiry == null || expiry.toDate().getTime() <= now) {
                return CheckInOutcome.rejected("Hội viên không có gói GYM còn hạn", "PACKAGE_EXPIRED");
            }
            if (count >= 2) {
                return CheckInOutcome.rejected("Hội viên đã đủ 2 lượt check-in hôm nay", "DAILY_LIMIT");
            }

            DocumentReference checkInRef = first.exists() ? secondCheckIn : firstCheckIn;
            Timestamp checkedInAt = new Timestamp(new Date(now));
            transaction.update(tokenRef, "consumed", true,
                    "consumedAt", checkedInAt,
                    "checkInId", checkInRef.getId());
            Map<String, Object> values = new HashMap<>();
            values.put("memberId", memberId);
            values.put("checkedInAt", checkedInAt);
            values.put("dayKey", dayKey);
            values.put("memberName", name == null ? "Hội viên" : name);
            values.put("packageName", packageName == null ? "Gói tập" : packageName);
            values.put("remainingDays", daysRemaining(expiry, now));
            transaction.set(checkInRef, values);
            return CheckInOutcome.accepted(name, packageName, daysRemaining(expiry, now), count + 1);
        });
    }

    public static String qrValue(String uid, String token) {
        return "GYMCLT:" + uid + ":" + token;
    }

    private static long daysRemaining(Timestamp expiry, long now) {
        return Math.max(0, (long) Math.ceil((expiry.toDate().getTime() - now) / 86_400_000d));
    }

    private static String dayKey(long millis) {
        SimpleDateFormat formatter = new SimpleDateFormat("yyyyMMdd", Locale.ROOT);
        formatter.setTimeZone(TimeZone.getTimeZone("Asia/Ho_Chi_Minh"));
        return formatter.format(new Date(millis));
    }

    public static final class QrInfo {
        public final String token, memberName, packageName;
        public final long remainingDays, expiresAtMillis;
        QrInfo(String token, String memberName, String packageName, long remainingDays, long expiresAtMillis) {
            this.token = token;
            this.memberName = memberName == null ? "Hội viên" : memberName;
            this.packageName = packageName == null ? "Gói tập" : packageName;
            this.remainingDays = remainingDays;
            this.expiresAtMillis = expiresAtMillis;
        }
    }

    public static final class CheckInOutcome {
        public final boolean valid;
        public final String reason, reasonCode, memberName, packageName;
        public final long remainingDays;
        public final int todayCount;

        private CheckInOutcome(boolean valid, String reason, String reasonCode, String memberName,
                               String packageName, long remainingDays, int todayCount) {
            this.valid = valid;
            this.reason = reason;
            this.reasonCode = reasonCode;
            this.memberName = memberName;
            this.packageName = packageName;
            this.remainingDays = remainingDays;
            this.todayCount = todayCount;
        }

        static CheckInOutcome rejected(String message, String code) {
            return new CheckInOutcome(false, message, code, "", "", 0, 0);
        }

        static CheckInOutcome accepted(String name, String packageName, long days, int count) {
            return new CheckInOutcome(true, "", "", name == null ? "Hội viên" : name,
                    packageName == null ? "Gói tập" : packageName, days, count);
        }
    }
}
