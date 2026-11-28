package com.example.gymmanagement.data.model;
public final class CheckIn {
    public final String id, memberId;
    public final long checkedInAtMillis;
    public CheckIn(String id, String memberId, long checkedInAtMillis) {
        this.id = id; this.memberId = memberId; this.checkedInAtMillis = checkedInAtMillis;
    }
}
