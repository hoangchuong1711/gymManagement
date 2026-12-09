package com.example.gymmanagement.data.model;
/** Staff entity only. A trainer does not have an authentication account. */
public final class Trainer {
    public final String id, name, phone, specialty, description, photoUrl;
    public final boolean active;
    public Trainer(String id, String name, String specialty, boolean active) {
        this(id, name, "", specialty, "", "", active);
    }
    public Trainer(String id, String name, String phone, String specialty,
                   String description, String photoUrl, boolean active) {
        this.id = id; this.name = name; this.phone = phone;
        this.specialty = specialty; this.description = description;
        this.photoUrl = photoUrl; this.active = active;
    }
}
