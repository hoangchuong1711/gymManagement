package com.example.gymmanagement.ui.auth;

import android.app.Application;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import com.example.gymmanagement.core.Result;
import com.example.gymmanagement.data.model.UserProfile;
import com.example.gymmanagement.data.repository.FirebaseAuthRepository;
import com.google.firebase.FirebaseApp;

public final class AccountViewModel extends AndroidViewModel {
    private final FirebaseAuthRepository repo;
    private final MutableLiveData<Boolean> busy = new MutableLiveData<>(false);
    private final MutableLiveData<String> message = new MutableLiveData<>();
    private final MutableLiveData<UserProfile> session = new MutableLiveData<>();

    public AccountViewModel(Application app) {
        super(app);
        repo = FirebaseApp.initializeApp(app) == null ? null : new FirebaseAuthRepository();
        if (repo != null) {
            busy.setValue(true);
            repo.restore(this::finish);
        }
    }

    public LiveData<UserProfile> session() { return session; }
    public LiveData<Boolean> busy() { return busy; }
    public LiveData<String> message() { return message; }
    public void clearMessage() { message.setValue(null); }

    public void login(String email, String password) {
        if (begin()) repo.signIn(email, password, this::finish);
    }

    public void register(String name, String phone, String email, String password) {
        if (begin()) repo.register(name, phone, email, password, this::finish);
    }

    public void save(String name, String phone) {
        if (begin()) repo.updateProfile(name, phone, this::finish);
    }

    public void logout() {
        if (repo != null) repo.signOut();
        session.setValue(null);
    }

    private boolean begin() {
        if (repo == null) {
            message.setValue("Ứng dụng chưa được cấu hình Firebase.");
            return false;
        }
        if (Boolean.TRUE.equals(busy.getValue())) return false;
        busy.setValue(true);
        return true;
    }

    private void finish(Result<UserProfile> result) {
        busy.setValue(false);
        if (result.isSuccess()) session.setValue(result.data);
        else message.setValue(result.error);
    }
}
