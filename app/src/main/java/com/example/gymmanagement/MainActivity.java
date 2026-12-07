package com.example.gymmanagement;

import android.os.Bundle;
import android.content.res.ColorStateList;
import android.view.Menu;
import android.view.View;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import com.example.gymmanagement.data.model.Role;
import com.example.gymmanagement.data.model.UserProfile;
import com.example.gymmanagement.ui.auth.AccountViewModel;
import com.example.gymmanagement.ui.auth.AuthFragment;
import com.example.gymmanagement.ui.home.HomeFragment;
import com.example.gymmanagement.ui.profile.ProfileFragment;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.snackbar.Snackbar;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

public class MainActivity extends AppCompatActivity {
    private static final int HOME = 1, PROFILE = 5;
    private BottomNavigationView navigation;
    private Role currentRole;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        setTheme(R.style.AccountSurface);
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_main);
        WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView())
                .setAppearanceLightStatusBars(true);
        WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView())
                .setAppearanceLightNavigationBars(true);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.ime());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });
        navigation = findViewById(R.id.account_navigation);
        int[][] states = {{android.R.attr.state_checked}, {}};
        int[] colors = {getColor(R.color.account_orange), getColor(R.color.account_ink)};
        ColorStateList navigationColors = new ColorStateList(states, colors);
        navigation.setItemIconTintList(navigationColors);
        navigation.setItemTextColor(navigationColors);
        AccountViewModel model = new ViewModelProvider(this).get(AccountViewModel.class);
        if (model.session().getValue() == null) show(AuthFragment.class);
        model.session().observe(this, this::route);
        model.message().observe(this, message -> {
            if (message != null) {
                Snackbar.make(findViewById(R.id.main), message, Snackbar.LENGTH_LONG).show();
                model.clearMessage();
            }
        });
    }

    private void route(UserProfile user) {
        if (user == null) {
            currentRole = null;
            navigation.setVisibility(View.GONE);
            show(AuthFragment.class);
            return;
        }
        if (currentRole == user.role) return;
        currentRole = user.role;
        boolean admin = currentRole == Role.ADMIN;
        Menu menu = navigation.getMenu();
        menu.clear();
        menu.add(0, HOME, 0, admin ? "Tổng quan" : "Trang chủ").setIcon(R.drawable.ic_account_home);
        menu.add(0, 2, 1, admin ? "Hội viên" : "Lịch tập")
                .setIcon(admin ? R.drawable.ic_account_profile : R.drawable.ic_account_calendar)
                .setEnabled(false);
        menu.add(0, 3, 2, admin ? "Quét QR" : "QR")
                .setIcon(R.drawable.ic_account_qr).setEnabled(false);
        if (!admin) menu.add(0, 4, 3, "Gói tập")
                .setIcon(R.drawable.ic_account_package).setEnabled(false);
        menu.add(0, PROFILE, 4, "Cá nhân").setIcon(R.drawable.ic_account_profile);
        navigation.setOnItemSelectedListener(item -> {
            show(item.getItemId() == PROFILE ? ProfileFragment.class : HomeFragment.class);
            return true;
        });
        navigation.setVisibility(View.VISIBLE);
        Fragment current = getSupportFragmentManager().findFragmentById(R.id.account_content);
        navigation.setSelectedItemId(current instanceof ProfileFragment ? PROFILE : HOME);
    }

    private void show(Class<? extends Fragment> screen) {
        Fragment current = getSupportFragmentManager().findFragmentById(R.id.account_content);
        if (screen.isInstance(current)) return;
        getSupportFragmentManager().beginTransaction()
                .replace(R.id.account_content, screen, null)
                .commitNow();
    }
}
