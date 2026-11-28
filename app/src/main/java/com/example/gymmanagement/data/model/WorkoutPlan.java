package com.example.gymmanagement.data.model;
/** Independent of PT bookings; dateKey is yyyy-MM-dd in the gym timezone. */
public final class WorkoutPlan {
    public final String id, memberId, dateKey, title;
    public WorkoutPlan(String id, String memberId, String dateKey, String title) {
        this.id = id; this.memberId = memberId; this.dateKey = dateKey; this.title = title;
    }
}
