package com.example.gymmanagement.data.repository;
import androidx.lifecycle.LiveData;
import com.example.gymmanagement.core.Result;
import com.example.gymmanagement.data.model.*;
public interface AuthRepository {
    LiveData<UserProfile> observeUser();
    void signIn(String email, String password, Result.Callback<UserProfile> callback);
    /** Registration must always create MEMBER; never accept an admin role from a client. */
    default void register(String name, String email, String password, Result.Callback<UserProfile> callback) {
        register(name, "", email, password, callback);
    }
    void register(String name, String phone, String email, String password, Result.Callback<UserProfile> callback);
    void updateProfile(String name, String phone, Result.Callback<UserProfile> callback);
    void signOut();
}
