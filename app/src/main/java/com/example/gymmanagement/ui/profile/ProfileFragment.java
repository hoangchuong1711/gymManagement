package com.example.gymmanagement.ui.profile;

import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.GridView;
import android.widget.TextView;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import com.example.gymmanagement.R;
import com.example.gymmanagement.data.logic.GymRules;
import com.example.gymmanagement.data.model.Role;
import com.example.gymmanagement.data.model.UserProfile;
import com.example.gymmanagement.data.repository.PackageRepository;
import com.example.gymmanagement.data.repository.MemberRepository;
import com.example.gymmanagement.ui.auth.AccountViewModel;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.ListenerRegistration;
import java.util.HashSet;
import java.util.Set;
import java.util.TimeZone;
import java.text.DateFormat;
import java.util.Calendar;
import java.util.Locale;

public final class ProfileFragment extends Fragment {
    private ListenerRegistration membershipListener;
    private ListenerRegistration checkInListener;
    private TextView dataState;
    private View retry;
    private boolean membershipLoaded, checkInsLoaded, profileDataError;
    private String activeUid;

    public ProfileFragment() { super(R.layout.profile_details); }

    @Override public void onViewCreated(View view, Bundle state) {
        AccountViewModel model = new ViewModelProvider(requireActivity()).get(AccountViewModel.class);
        EditText name = view.findViewById(R.id.name);
        EditText phone = view.findViewById(R.id.phone);
        dataState = view.findViewById(R.id.profile_data_state);
        retry = view.findViewById(R.id.profile_retry);
        View editor = view.findViewById(R.id.editor);
        TextView edit = view.findViewById(R.id.edit);
        editor.setVisibility(View.GONE);
        showCalendar(view, null);
        view.findViewById(R.id.profile_membership_section).setOnClickListener(v ->
                ((com.example.gymmanagement.MainActivity) requireActivity()).openMemberPackages());

        model.session().observe(getViewLifecycleOwner(), user -> {
            if (user == null) return;
            String displayName = user.name == null ? "" : user.name.trim();
            if (displayName.isEmpty() || displayName.equals(user.email)) {
                displayName = user.role == Role.ADMIN ? "GYMCLT Admin" : "Hội viên GYMCLT";
            }
            ((TextView) view.findViewById(R.id.identity)).setText(displayName);
            ((TextView) view.findViewById(R.id.profile_avatar)).setText(initials(displayName));
            ((TextView) view.findViewById(R.id.profile_member_id))
                    .setText(user.role == Role.ADMIN ? "Quản trị viên" :
                            "Mã hội viên · " + user.id.substring(0, Math.min(8, user.id.length())));
            ((TextView) view.findViewById(R.id.profile_account_status))
                    .setText(user.locked ? "Tài khoản bị khóa" : "Đang hoạt động");
            view.findViewById(R.id.profile_account_status).setSelected(user.locked);
            ((TextView) view.findViewById(R.id.contact))
                    .setText(user.email);
            ((TextView) view.findViewById(R.id.profile_phone_value))
                    .setText(user.phone == null || user.phone.trim().isEmpty() ? "Chưa cập nhật" : user.phone);
            boolean member = user.role == Role.MEMBER;
            view.findViewById(R.id.profile_membership_section)
                    .setVisibility(member ? View.VISIBLE : View.GONE);
            view.findViewById(R.id.profile_progress_section)
                    .setVisibility(member ? View.VISIBLE : View.GONE);
            if (membershipListener != null) membershipListener.remove();
            if (checkInListener != null) {
                checkInListener.remove();
                checkInListener = null;
            }
            if (member) {
                activeUid = user.id;
                loadMemberData(view, user.id);
            } else {
                dataState.setVisibility(View.GONE);
                retry.setVisibility(View.GONE);
            }
            editor.setVisibility(View.GONE);
            edit.setText("Sửa hồ sơ");
        });
        edit.setOnClickListener(v -> {
            UserProfile user = model.session().getValue();
            if (user == null) return;
            if (editor.getVisibility() == View.GONE) {
                name.setText(user.name);
                phone.setText(user.phone);
                editor.setVisibility(View.VISIBLE);
                edit.setText("Lưu thay đổi");
                name.requestFocus();
                view.post(() -> {
                    if (getView() == view) ((android.widget.ScrollView) view).smoothScrollTo(0, editor.getTop());
                });
            } else if (ContactFields.validContact(name, phone)) {
                model.save(name.getText().toString().trim(), phone.getText().toString().trim());
            }
        });
        view.findViewById(R.id.logout).setOnClickListener(v ->
                new com.google.android.material.dialog.MaterialAlertDialogBuilder(
                        requireContext(), R.style.LogoutDialog)
                .setMessage("Đăng xuất khỏi tài khoản?")
                .setNegativeButton("Ở lại", null)
                .setPositiveButton("Đăng xuất", (dialog, which) -> model.logout()).show());
        model.busy().observe(getViewLifecycleOwner(), busy -> {
            edit.setEnabled(!busy);
            view.findViewById(R.id.logout).setEnabled(!busy);
            if (Boolean.TRUE.equals(busy)) dataState.setText("Đang xử lý...");
            else if (!profileDataError && membershipLoaded && checkInsLoaded) dataState.setVisibility(View.GONE);
        });
        retry.setOnClickListener(v -> {
            if (activeUid != null) loadMemberData(view, activeUid);
        });
    }

    private void loadMemberData(View view, String uid) {
        if (membershipListener != null) membershipListener.remove();
        if (checkInListener != null) checkInListener.remove();
        membershipLoaded = false;
        checkInsLoaded = false;
        profileDataError = false;
        dataState.setVisibility(View.VISIBLE);
        dataState.setText("Đang tải dữ liệu hồ sơ...");
        retry.setVisibility(View.GONE);
        observeMembership(view, uid);
        observeCheckIns(view, uid);
    }

    private void updateDataState() {
        if (profileDataError) {
            dataState.setVisibility(View.VISIBLE);
            dataState.setText("Không tải được một số dữ liệu hồ sơ.");
            retry.setVisibility(View.VISIBLE);
        } else if (membershipLoaded && checkInsLoaded) {
            dataState.setVisibility(View.GONE);
            retry.setVisibility(View.GONE);
        }
    }

    private static String initials(String name) {
        String[] words = name.trim().split("\\s+");
        if (words.length == 0 || words[0].isEmpty()) return "HV";
        return words.length == 1 ? words[0].substring(0, 1).toUpperCase(Locale.ROOT)
                : (words[0].substring(0, 1) + words[words.length - 1].substring(0, 1))
                .toUpperCase(Locale.ROOT);
    }

    private void observeMembership(View view, String uid) {
        membershipListener = new PackageRepository().membership(uid)
                .addSnapshotListener((document, error) -> {
                    if (getView() != view) return;
                    TextView title = view.findViewById(R.id.profile_membership_name);
                    TextView expiry = view.findViewById(R.id.profile_membership_expiry);
                    TextView remaining = view.findViewById(R.id.profile_remaining_days);
                    remaining.setVisibility(View.GONE);
                    android.widget.ProgressBar progress = view.findViewById(R.id.profile_membership_progress);
                    if (error != null || document == null || !document.exists()) {
                        title.setText(error == null ? "Chưa có gói tập" : "Chưa tải được gói tập");
                        expiry.setText(error == null ? "Đăng ký gói để bắt đầu tập luyện" : "Thử lại sau");
                        progress.setProgress(0);
                        membershipLoaded = true;
                        profileDataError |= error != null;
                        updateDataState();
                        return;
                    }
                    Timestamp end = document.getTimestamp("expiresAt");
                    String packageName = document.getString("packageName");
                    title.setText(packageName == null ? "Gói đang sử dụng" : packageName);
                    if (end == null) {
                        expiry.setText("Chưa có ngày hết hạn");
                        progress.setProgress(0);
                        membershipLoaded = true;
                        updateDataState();
                        return;
                    }
                    long days = GymRules.remainingDays(end.toDate().getTime(), System.currentTimeMillis());
                    expiry.setText("Hết hạn " + android.text.format.DateFormat.format("dd/MM/yyyy", end.toDate()));
                    remaining.setText(days > 0 ? "Còn " + days + " ngày" : "Hết hạn");
                    remaining.setVisibility(View.VISIBLE);
                    Long duration = document.getLong("durationDays");
                    Timestamp updated = document.getTimestamp("updatedAt");
                    if ((duration == null || duration <= 0) && updated != null) {
                        duration = GymRules.remainingDays(end.toDate().getTime(), updated.toDate().getTime());
                    }
                    progress.setProgress(duration == null || duration <= 0 ? 0
                            : (int) Math.min(100, days * 100 / duration));
                    membershipLoaded = true;
                    updateDataState();
                });
    }

    private void showCalendar(View view, Set<Integer> checkedDays) {
        Calendar today = Calendar.getInstance(TimeZone.getTimeZone("Asia/Ho_Chi_Minh"));
        int month = today.get(Calendar.MONTH) + 1;
        int year = today.get(Calendar.YEAR);
        int todayOfMonth = today.get(Calendar.DAY_OF_MONTH);
        int count = today.getActualMaximum(Calendar.DAY_OF_MONTH);
        today.set(Calendar.DAY_OF_MONTH, 1);
        int offset = (today.get(Calendar.DAY_OF_WEEK) + 5) % 7;
        ((TextView) view.findViewById(R.id.profile_checked_count)).setText(
                checkedDays == null ? "" : checkedDays.size() + " ngày đã tập");
        ((TextView) view.findViewById(R.id.profile_progress_month))
                .setText("Tháng " + month + "/" + year);
        GridView grid = view.findViewById(R.id.profile_calendar);
        // Use full weeks so the month always starts under its actual weekday.
        int weeks = (count + offset + 6) / 7;
        grid.getLayoutParams().height = weeks * getResources().getDimensionPixelSize(R.dimen.profile_day_height)
                + (weeks - 1) * grid.getVerticalSpacing();
        grid.setAdapter(new BaseAdapter() {
            public int getCount() { return count + offset; }
            public Object getItem(int position) { return position < offset ? null : position + 1 - offset; }
            public long getItemId(int position) { return position + 1; }
            public View getView(int position, View convertView, ViewGroup parent) {
                View dayView = convertView == null
                        ? getLayoutInflater().inflate(R.layout.item_profile_day, parent, false) : convertView;
                TextView day = dayView.findViewById(R.id.profile_day_label);
                View marker = dayView.findViewById(R.id.profile_day_today_marker);
                int dayNumber = position + 1 - offset;
                dayView.setVisibility(dayNumber < 1 ? View.INVISIBLE : View.VISIBLE);
                if (dayNumber < 1) return dayView;
                day.setText(String.valueOf(dayNumber));
                boolean checkedIn = checkedDays != null && checkedDays.contains(dayNumber);
                boolean isToday = dayNumber == todayOfMonth;
                day.setContentDescription(dayNumber + "/" + month + (checkedIn ? ", đã tập" : "")
                        + (isToday ? ", hôm nay" : ""));
                day.setBackgroundResource(checkedIn ? R.drawable.profile_day_checked : R.drawable.profile_day_empty);
                day.setTextColor(requireContext().getColor(checkedIn
                        ? R.color.account_white : isToday ? R.color.account_blue : R.color.account_ink));
                marker.setVisibility(isToday ? View.VISIBLE : View.GONE);
                return dayView;
            }
        });
    }

    private void observeCheckIns(View view, String uid) {
        checkInListener = new MemberRepository().checkIns(uid)
                .addSnapshotListener((snapshots, error) -> {
                    if (getView() != view) return;
                    if (error != null) {
                        checkInsLoaded = true;
                        profileDataError = true;
                        updateDataState();
                        return;
                    }
                    Set<Integer> days = new HashSet<>();
                    Calendar currentMonth = Calendar.getInstance(TimeZone.getTimeZone("Asia/Ho_Chi_Minh"));
                    if (snapshots != null) for (com.google.firebase.firestore.DocumentSnapshot item
                            : snapshots.getDocuments()) {
                        Timestamp checkedInAt = item.getTimestamp("checkedInAt");
                        if (checkedInAt == null) continue;
                        Calendar localDay = Calendar.getInstance(TimeZone.getTimeZone("Asia/Ho_Chi_Minh"));
                        localDay.setTime(checkedInAt.toDate());
                        if (localDay.get(Calendar.YEAR) == currentMonth.get(Calendar.YEAR)
                                && localDay.get(Calendar.MONTH) == currentMonth.get(Calendar.MONTH)) {
                            days.add(localDay.get(Calendar.DAY_OF_MONTH));
                        }
                    }
                    showCalendar(view, days);
                    checkInsLoaded = true;
                    updateDataState();
                });
    }

    @Override public void onDestroyView() {
        if (membershipListener != null) {
            membershipListener.remove();
            membershipListener = null;
        }
        if (checkInListener != null) {
            checkInListener.remove();
            checkInListener = null;
        }
        super.onDestroyView();
    }
}
