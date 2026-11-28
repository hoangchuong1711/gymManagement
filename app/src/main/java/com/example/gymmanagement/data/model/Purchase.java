package com.example.gymmanagement.data.model;
/** Immutable transaction snapshot supplied by the server, independent of future catalog edits. */
public final class Purchase {
    public final String id, memberId, packageId, packageName, trainerId;
    public final GymPackage.Type packageType;
    public final long priceVnd, purchasedAtMillis;
    public final int durationDays, ptSessions;
    public Purchase(String id, String memberId, String packageId, String packageName,
                    GymPackage.Type packageType, String trainerId, long priceVnd,
                    long purchasedAtMillis, int durationDays, int ptSessions) {
        this.id = id; this.memberId = memberId; this.packageId = packageId; this.packageName = packageName;
        this.packageType = packageType; this.trainerId = trainerId; this.priceVnd = priceVnd;
        this.purchasedAtMillis = purchasedAtMillis; this.durationDays = durationDays; this.ptSessions = ptSessions;
    }
}
