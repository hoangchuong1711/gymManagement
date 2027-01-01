package com.example.gymmanagement;

import android.os.Bundle;
import android.content.res.ColorStateList;
import android.view.Menu;
import android.view.View;
import androidx.lifecycle.ViewModelProvider;
import com.example.gymmanagement.data.model.Role;
import com.example.gymmanagement.data.model.UserProfile;
import com.example.gymmanagement.ui.auth.AccountViewModel;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.snackbar.Snackbar;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

public class MainActivity extends AppCompatActivity {
    private static final int HOME = R.id.nav_home, PROFILE = R.id.nav_profile;
    private BottomNavigationView navigation;
    private Role currentRole;
    private boolean keyboardVisible;
    private androidx.navigation.NavController nav;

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
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            keyboardVisible = insets.isVisible(WindowInsetsCompat.Type.ime());
            if (navigation != null && currentRole != null)
                navigation.setVisibility(keyboardVisible ? View.GONE : View.VISIBLE);
            return insets;
        });
        navigation = findViewById(R.id.account_navigation);
        // The root already applies the system bar insets.
        ViewCompat.setOnApplyWindowInsetsListener(navigation, (view, insets) -> insets);
        navigation.setItemActiveIndicatorEnabled(false);
        int[][] states = {{android.R.attr.state_checked}, {}};
        int[] colors = {getColor(R.color.gym_rust), getColor(R.color.gym_muted)};
        ColorStateList navigationColors = new ColorStateList(states, colors);
        navigation.setItemIconTintList(navigationColors);
        navigation.setItemTextColor(navigationColors);
        nav = ((androidx.navigation.fragment.NavHostFragment) getSupportFragmentManager()
                .findFragmentById(R.id.account_content)).getNavController();
        nav.addOnDestinationChangedListener((controller, destination, arguments) ->
                syncNavigation(destination.getId()));
        AccountViewModel model = new ViewModelProvider(this).get(AccountViewModel.class);
        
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
            open(R.id.auth_screen);
            return;
        }
        if (currentRole == user.role) return;
        currentRole = user.role;
        boolean admin = currentRole == Role.ADMIN;
        Menu menu = navigation.getMenu();
        menu.clear();
        getMenuInflater().inflate(admin ? R.menu.admin_navigation : R.menu.member_navigation, menu);
        View qrItem = navigation.findViewById(R.id.nav_qr);
        if (qrItem != null) qrItem.setBackgroundResource(R.drawable.gym_nav_qr);
        navigation.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            open(id == PROFILE ? R.id.profile_screen
                    : id == R.id.nav_schedule ? R.id.workout_calendar_screen
                    : id == R.id.nav_packages ? R.id.package_screen
                    : id == R.id.nav_qr ? (admin ? R.id.admin_qr_scan_screen : R.id.member_qr_screen)
                    : admin ? R.id.admin_home : R.id.member_home);
            return true;
        });
        navigation.setVisibility(keyboardVisible ? View.GONE : View.VISIBLE);
        int screen = nav.getCurrentDestination().getId();
        if (screen == R.id.auth_screen) {
            open(admin ? R.id.admin_home : R.id.member_home);
        }
        syncNavigation(nav.getCurrentDestination().getId());
    }

    public void openPackages() {
        if (currentRole == Role.ADMIN) open(R.id.package_screen);
        else navigation.setSelectedItemId(R.id.nav_packages);
    }

    public void openProfile() {
        navigation.setSelectedItemId(PROFILE);
    }

    public void openMemberPackages() {
        if (currentRole == Role.MEMBER) open(R.id.member_packages_screen);
    }

    public void openTrainers() {
        if (currentRole == Role.ADMIN) open(R.id.pt_list_screen);
    }

    public void openMembers() {
        if (currentRole == Role.ADMIN) open(R.id.member_list_screen);
    }

    public void openHistory() {
        if (currentRole == Role.MEMBER) open(R.id.checkin_history_screen);
    }

    public void openMemberQr() {
        if (currentRole == Role.MEMBER) open(R.id.member_qr_screen);
    }

    public void openAdminQr() {
        if (currentRole == Role.ADMIN) open(R.id.admin_qr_scan_screen);
    }

    public void openTodayCheckIns() {
        if (currentRole == Role.ADMIN) open(R.id.checkin_today_screen);
    }

    public void openPtSchedule() {
        if (currentRole == Role.ADMIN) open(R.id.pt_schedule_screen);
    }

    public void openPtBooking() {
        if (currentRole == Role.MEMBER) open(R.id.pt_booking_screen);
    }

    public void openMyPtBookings() {
        if (currentRole == Role.MEMBER) open(R.id.workout_calendar_screen);
    }

    public void openAdminAnnouncements() {
        if (currentRole == Role.ADMIN) open(R.id.admin_announcements_screen);
    }

    public void openMemberAnnouncements() {
        if (currentRole == Role.MEMBER) open(R.id.member_announcements_screen);
    }

    public void openMemberHome() {
        if (currentRole == Role.MEMBER) open(R.id.member_home);
    }

    public void openAdminHome() {
        if (currentRole == Role.ADMIN) open(R.id.admin_home);
    }

    private void syncNavigation(int screen) {
        // Keep the selected tab in sync even while the login keyboard hides the nav.
        if (currentRole == null) return;
        int item = screen == R.id.profile_screen ? PROFILE
                : screen == R.id.workout_calendar_screen || screen == R.id.workout_day_screen || screen == R.id.member_pt_bookings_screen || screen == R.id.exercise_library_screen ? R.id.nav_schedule
                : screen == R.id.admin_qr_scan_screen || screen == R.id.member_qr_screen
                || (currentRole == Role.ADMIN && screen == R.id.checkin_result_screen)
                ? R.id.nav_qr
                : currentRole == Role.MEMBER
                && (screen == R.id.package_screen || screen == R.id.package_form_screen
                || screen == R.id.package_purchase_screen)
                ? R.id.nav_packages : HOME;
        Menu menu = navigation.getMenu();
        if (menu.findItem(item) != null) menu.findItem(item).setChecked(true);
    }

    private void open(int screen) {
        androidx.navigation.NavDestination current = nav.getCurrentDestination();
        if (current != null && current.getId() == screen) return;
        nav.navigate(screen, null, new androidx.navigation.NavOptions.Builder()
                .setEnterAnim(R.anim.gym_enter)
                .setExitAnim(android.R.anim.fade_out)
                .setPopUpTo(R.id.main_graph, false).build());
    }
}
