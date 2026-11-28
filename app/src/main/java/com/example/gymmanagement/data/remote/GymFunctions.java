package com.example.gymmanagement.data.remote;
import com.example.gymmanagement.core.Result;
/**
 * Contract for callable Cloud Functions. Identity/role come from authenticated context.
 * Callbacks must arrive on main thread. Request IDs must be reused on retries.
 * No client price, expiry, PT balance or member ID is accepted as authoritative.
 */
public interface GymFunctions {
    void purchasePackage(String packageId, String trainerId, String requestId, Result.Callback<String> callback);
    void bookPt(String entitlementId, long startsAtMillis, String requestId, Result.Callback<String> callback);
    void issueQr(Result.Callback<QrToken> callback);
    void checkIn(String opaqueToken, String requestId, Result.Callback<String> callback);
    void completePtBooking(String bookingId, String requestId, Result.Callback<String> callback);
    final class QrToken {
        public final String token;
        public final long expiresAtMillis;
        public QrToken(String token, long expiresAtMillis) {
            this.token = token; this.expiresAtMillis = expiresAtMillis;
        }
    }
}
