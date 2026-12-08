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
import com.example.gymmanagement.ui.auth.AccountViewModel;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.ListenerRegistration;
import java.text.DateFormat;
import java.util.Calendar;
import java.util.Locale;

public final class ProfileFragment extends Fragment {
    private ListenerRegistration membershipListener;

    public ProfileFragment() { super(R.layout.profile_details); }

    @Override public void onViewCreated(View view, Bundle state) {
        AccountViewModel model = new ViewModelProvider(requireActivity()).get(AccountViewModel.class);
        EditText name = view.findViewById(R.id.name);
        EditText phone = view.findViewById(R.id.phone);
        View editor = view.findViewById(R.id.editor);
        TextView edit = view.findViewById(R.id.edit);
        editor.setVisibility(View.GONE);
        showCalendar(view);

        model.session().observe(getViewLifecycleOwner(), user -> {
            if (user == null) return;
            ((TextView) view.findViewById(R.id.identity)).setText(user.name);
            ((TextView) view.findViewById(R.id.profile_avatar)).setText(initials(user.name));
            ((TextView) view.findViewById(R.id.profile_member_id))
                    .setText("Mã hội viên · " + user.id.substring(0, Math.min(8, user.id.length())));
            ((TextView) view.findViewById(R.id.profile_account_status))
                    .setText(user.locked ? "Tài khoản bị khóa" : "Đang hoạt động");
            ((TextView) view.findViewById(R.id.contact))
                    .setText("Email                         " + user.email
                            + "\nSố điện thoại             " + user.phone);
            boolean member = user.role == Role.MEMBER;
            view.findViewById(R.id.profile_membership_section)
                    .setVisibility(member ? View.VISIBLE : View.GONE);
            view.findViewById(R.id.profile_progress_section)
                    .setVisibility(member ? View.VISIBLE : View.GONE);
            if (membershipListener != null) membershipListener.remove();
            if (member) observeMembership(view, user.id);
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
            } else if (ContactFields.validContact(name, phone)) {
                model.save(name.getText().toString().trim(), phone.getText().toString().trim());
            }
        });
        view.findViewById(R.id.logout).setOnClickListener(v -> new AlertDialog.Builder(requireContext())
                .setMessage("Đăng xuất khỏi tài khoản?")
                .setNegativeButton("Ở lại", null)
                .setPositiveButton("Đăng xuất", (dialog, which) -> model.logout()).show());
        model.busy().observe(getViewLifecycleOwner(), busy -> {
            edit.setEnabled(!busy);
            view.findViewById(R.id.logout).setEnabled(!busy);
        });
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
                    android.widget.ProgressBar progress = view.findViewById(R.id.profile_membership_progress);
                    if (error != null || document == null || !document.exists()) {
                        title.setText(error == null ? "Chưa có gói tập" : "Chưa tải được gói tập");
                        expiry.setText(error == null ? "Đăng ký gói để bắt đầu tập luyện" : "Thử lại sau");
                        progress.setProgress(0);
                        return;
                    }
                    Timestamp end = document.getTimestamp("expiresAt");
                    String packageName = document.getString("packageName");
                    title.setText(packageName == null ? "Gói đang sử dụng" : packageName);
                    if (end == null) {
                        expiry.setText("Chưa có ngày hết hạn");
                        progress.setProgress(0);
                        return;
                    }
                    long days = GymRules.remainingDays(end.toDate().getTime(), System.currentTimeMillis());
                    expiry.setText("Hết hạn " + DateFormat.getDateInstance(DateFormat.SHORT)
                            .format(end.toDate()) + " · Còn " + days + " ngày");
                    Long duration = document.getLong("durationDays");
                    progress.setProgress(duration == null || duration <= 0 ? 0
                            : (int) Math.min(100, days * 100 / duration));
                });
    }

    private void showCalendar(View view) {
        Calendar today = Calendar.getInstance();
        int month = today.get(Calendar.MONTH) + 1;
        int year = today.get(Calendar.YEAR);
        int count = today.getActualMaximum(Calendar.DAY_OF_MONTH);
        ((TextView) view.findViewById(R.id.profile_progress_month))
                .setText("Tháng " + month + "/" + year);
        ((TextView) view.findViewById(R.id.profile_progress_count))
                .setText("Chưa có dữ liệu điểm danh tháng này");
        GridView grid = view.findViewById(R.id.profile_calendar);
        grid.setAdapter(new BaseAdapter() {
            public int getCount() { return count; }
            public Object getItem(int position) { return position + 1; }
            public long getItemId(int position) { return position + 1; }
            public View getView(int position, View convertView, ViewGroup parent) {
                TextView day = (TextView) (convertView == null
                        ? getLayoutInflater().inflate(R.layout.item_profile_day, parent, false) : convertView);
                day.setText(String.format(Locale.ROOT, "%02d", position + 1));
                return day;
            }
        });
    }

    @Override public void onDestroyView() {
        if (membershipListener != null) {
            membershipListener.remove();
            membershipListener = null;
        }
        super.onDestroyView();
    }
}
