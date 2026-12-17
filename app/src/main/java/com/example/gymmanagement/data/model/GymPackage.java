package com.example.gymmanagement.data.model;
/** Price uses integer VND; a purchase must snapshot the server's price. */
public final class GymPackage {
    public enum Type { GYM, PT, COMBO }
    public final String id, name, description;
    public final Type type;
    public final long priceVnd;
    public final int durationDays, ptSessions;
    public final boolean active;
    public GymPackage(String id, String name, Type type, long priceVnd,
                      int durationDays, int ptSessions, boolean active) {
        this(id, name, "", type, priceVnd, durationDays, ptSessions, active);
    }
    public GymPackage(String id, String name, String description, Type type, long priceVnd,
                      int durationDays, int ptSessions, boolean active) {
        this.id = id; this.name = name; this.description = description;
        this.type = type; this.priceVnd = priceVnd;
        this.durationDays = durationDays; this.ptSessions = ptSessions; this.active = active;
    }
}
