package com.example.gymmanagement.data.remote;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentSnapshot;

/** Firestore boundary: null and legacy fields never reach domain constructors. */
public final class FirestoreDto {
    private final DocumentSnapshot document;

    public FirestoreDto(DocumentSnapshot document) { this.document = document; }
    public String id() { return document.getId(); }
    public String text(String field) {
        String value = document.getString(field);
        return value == null ? "" : value;
    }
    public long number(String field) {
        Long value = document.getLong(field);
        return value == null ? 0 : value;
    }
    public int count(String field) { return Math.toIntExact(number(field)); }
    public boolean flag(String field) { return Boolean.TRUE.equals(document.getBoolean(field)); }
    public long millis(String field) {
        Timestamp value = document.getTimestamp(field);
        return value == null ? 0 : value.toDate().getTime();
    }
}
