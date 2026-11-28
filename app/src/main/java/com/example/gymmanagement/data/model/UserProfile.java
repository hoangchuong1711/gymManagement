package com.example.gymmanagement.data.model;
public final class UserProfile {
    public final String id, name, email;
    public final Role role;
    public final boolean locked;
    public UserProfile(String id, String name, String email, Role role, boolean locked) {
        this.id = id; this.name = name; this.email = email; this.role = role; this.locked = locked;
    }
}
