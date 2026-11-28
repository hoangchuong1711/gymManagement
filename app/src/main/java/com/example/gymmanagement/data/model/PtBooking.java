package com.example.gymmanagement.data.model;
public final class PtBooking {
    public enum Status { BOOKED, COMPLETED, CANCELLED }
    public final String id, memberId, trainerId, trainerName;
    public final long startsAtMillis, endsAtMillis;
    public final Status status;
    public PtBooking(String id, String memberId, String trainerId, String trainerName,
                     long startsAtMillis, long endsAtMillis, Status status) {
        this.id = id; this.memberId = memberId; this.trainerId = trainerId;
        this.trainerName = trainerName; this.startsAtMillis = startsAtMillis;
        this.endsAtMillis = endsAtMillis; this.status = status;
    }
}
