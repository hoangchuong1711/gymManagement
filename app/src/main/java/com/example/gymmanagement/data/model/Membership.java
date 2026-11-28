package com.example.gymmanagement.data.model;
public final class Membership {
    public final String memberId;
    public final long expiresAtMillis;
    public Membership(String memberId, long expiresAtMillis) {
        this.memberId = memberId; this.expiresAtMillis = expiresAtMillis;
    }
}
