package com.example.gymmanagement.data.repository;
import androidx.lifecycle.LiveData;
import com.example.gymmanagement.core.Result;
import com.example.gymmanagement.data.model.*;
public interface AuthRepository {
    LiveData<UserProfile> observeUser();
    void signIn(String email, String password, Result.Callback<UserProfile> callback);
    /** Registration must always create MEMBER; never accept an admin role from a client. */
    void register(String name, String email, String password, Result.Callback<UserProfile> callback);
    void signOut();
}
