package com.example.gymmanagement.data.model;
/** Staff entity only. A trainer does not have an authentication account. */
public final class Trainer {
    public final String id, name, specialty;
    public final boolean active;
    public Trainer(String id, String name, String specialty, boolean active) {
        this.id = id; this.name = name; this.specialty = specialty; this.active = active;
    }
}
