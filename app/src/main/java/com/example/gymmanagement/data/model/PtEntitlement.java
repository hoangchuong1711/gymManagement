package com.example.gymmanagement.data.model;
/** Server-owned balance. Booking reserves a session; completion consumes it exactly once. */
public final class PtEntitlement {
    public final String id, memberId, trainerId, purchaseId;
    public final int totalSessions, usedSessions, reservedSessions;
    public PtEntitlement(String id, String memberId, String trainerId, String purchaseId,
                         int totalSessions, int usedSessions, int reservedSessions) {
        this.id = id; this.memberId = memberId; this.trainerId = trainerId; this.purchaseId = purchaseId;
        this.totalSessions = totalSessions; this.usedSessions = usedSessions; this.reservedSessions = reservedSessions;
    }
}
