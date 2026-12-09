package com.example.gymmanagement.data.remote;

import com.example.gymmanagement.data.model.*;

public final class FirestoreGymMapper {
    private FirestoreGymMapper() {}

    public static GymPackage gymPackage(FirestoreDto d) {
        return new GymPackage(d.id(), d.text("name"), d.text("description"), packageType(d.text("type")),
                d.number("priceVnd"), d.count("durationDays"), d.count("ptSessions"), d.flag("active"));
    }
    public static Trainer trainer(FirestoreDto d) {
        return new Trainer(d.id(), d.text("name"), d.text("phone"), d.text("specialty"),
                d.text("description"), d.text("photoUrl"), d.flag("active"));
    }
    public static Membership membership(FirestoreDto d) {
        return new Membership(d.text("memberId"), d.millis("expiresAt"));
    }
    public static Purchase purchase(FirestoreDto d) {
        return new Purchase(d.id(), d.text("memberId"), d.text("packageId"),
                d.text("packageName"), packageType(d.text("type")), d.text("trainerId"),
                d.number("priceVnd"), d.millis("purchasedAt"),
                d.count("durationDays"), d.count("ptSessions"));
    }
    public static PtEntitlement entitlement(FirestoreDto d) {
        return new PtEntitlement(d.id(), d.text("memberId"), d.text("trainerId"),
                d.text("purchaseId"), d.count("totalSessions"),
                d.count("usedSessions"), d.count("reservedSessions"));
    }
    public static PtBooking booking(FirestoreDto d) {
        return new PtBooking(d.id(), d.text("memberId"), d.text("trainerId"),
                d.text("trainerName"), d.millis("startsAt"), d.millis("endsAt"),
                bookingStatus(d.text("status")));
    }
    public static WorkoutPlan plan(FirestoreDto d) {
        return new WorkoutPlan(d.id(), d.text("memberId"), d.text("dateKey"), d.text("title"));
    }
    public static CheckIn checkIn(FirestoreDto d) {
        return new CheckIn(d.id(), d.text("memberId"), d.millis("checkedInAt"));
    }
    public static Announcement announcement(FirestoreDto d) {
        return new Announcement(d.id(), d.text("title"), d.text("body"));
    }
    public static UserProfile user(FirestoreDto d) {
        Role role = "ADMIN".equals(d.text("role")) ? Role.ADMIN : Role.MEMBER;
        return new UserProfile(d.id(), d.text("name"), d.text("email"),
                d.text("phone"), role, d.flag("locked"));
    }
    private static GymPackage.Type packageType(String value) {
        try { return GymPackage.Type.valueOf(value); }
        catch (IllegalArgumentException error) { return GymPackage.Type.GYM; }
    }
    private static PtBooking.Status bookingStatus(String value) {
        try { return PtBooking.Status.valueOf(value); }
        catch (IllegalArgumentException error) { return PtBooking.Status.BOOKED; }
    }
}
