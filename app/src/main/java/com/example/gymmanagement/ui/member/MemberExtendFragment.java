package com.example.gymmanagement.ui.member;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;
import androidx.fragment.app.Fragment;
import androidx.navigation.fragment.NavHostFragment;
import com.example.gymmanagement.R;
import com.example.gymmanagement.data.logic.GymRules;
import com.example.gymmanagement.data.repository.MemberRepository;
import com.google.firebase.Timestamp;
import java.text.DateFormat;
import java.util.Date;
import java.util.Locale;

public final class MemberExtendFragment extends Fragment {
    private final MemberRepository repository = new MemberRepository();
    private String memberId;
    private long currentExpiry;
    private EditText daysInput;
    private EditText reasonInput;
    private TextView preview;

    public MemberExtendFragment() {
        super(R.layout.member_extend);
    }

    @Override
    public void onViewCreated(View view, Bundle state) {
        memberId = requireArguments().getString("memberId");
        daysInput = view.findViewById(R.id.extension_days);
        reasonInput = view.findViewById(R.id.extension_reason);
        preview = view.findViewById(R.id.extension_preview);
        view.findViewById(R.id.extension_back).setOnClickListener(v ->
                NavHostFragment.findNavController(this).popBackStack());
        daysInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                updatePreview();
            }
            @Override public void afterTextChanged(Editable s) {}
        });
        View confirm = view.findViewById(R.id.extension_confirm);
        confirm.setOnClickListener(v -> save(confirm));
        confirm.setEnabled(false);
        load(view, confirm);
    }

    private void load(View page, View confirm) {
        repository.member(memberId).get().addOnSuccessListener(member -> {
            if (getView() != page || !member.exists()) return;
            String name = member.getString("name");
            setText(page, R.id.extension_name, name);
            setText(page, R.id.extension_avatar, initials(name));
        });
        repository.membership(memberId).get().addOnSuccessListener(membership -> {
            if (getView() != page) return;
            Timestamp expiry = membership.getTimestamp("expiresAt");
            if (!membership.exists() || expiry == null) {
                preview.setText("Hội viên chưa có gói tập");
                return;
            }
            currentExpiry = expiry.toDate().getTime();
            long days = GymRules.remainingDays(currentExpiry, System.currentTimeMillis());
            setText(page, R.id.extension_package, membership.getString("packageName")
                    + " · " + (days == 0 ? "Hết hạn" : "Còn " + days + " ngày"));
            setText(page, R.id.extension_current, "Hạn hiện tại: " + date(currentExpiry));
            confirm.setEnabled(true);
            updatePreview();
        }).addOnFailureListener(error -> {
            if (getView() == page) preview.setText("Không tải được gói tập");
        });
    }

    private void updatePreview() {
        if (currentExpiry == 0) return;
        try {
            int days = Integer.parseInt(daysInput.getText().toString().trim());
            preview.setText(days > 0 && days <= 3650 ? date(GymRules.extendedExpiry(
                    currentExpiry, System.currentTimeMillis(), days)) : "Nhập số ngày hợp lệ");
        } catch (NumberFormatException error) {
            preview.setText("Nhập số ngày để xem hạn mới");
        }
    }

    private void save(View button) {
        int days;
        try {
            days = Integer.parseInt(daysInput.getText().toString().trim());
        } catch (NumberFormatException error) {
            daysInput.setError("Nhập số ngày hợp lệ");
            return;
        }
        String reason = reasonInput.getText().toString().trim();
        if (days <= 0 || days > 3650) {
            daysInput.setError("Số ngày phải từ 1 đến 3650");
            return;
        }
        if (reason.isEmpty() || reason.length() > 500) {
            reasonInput.setError("Nhập lý do (tối đa 500 ký tự)");
            return;
        }
        button.setEnabled(false);
        repository.extendMembership(memberId, days, reason).addOnCompleteListener(task -> {
            if (!isAdded()) return;
            if (task.isSuccessful()) {
                Toast.makeText(requireContext(), "Đã gia hạn gói tập", Toast.LENGTH_SHORT).show();
                NavHostFragment.findNavController(this).popBackStack();
            } else {
                button.setEnabled(true);
                Toast.makeText(requireContext(), "Không gia hạn được gói tập", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private String date(long millis) {
        return DateFormat.getDateInstance(DateFormat.SHORT,
                Locale.forLanguageTag("vi-VN")).format(new Date(millis));
    }

    private void setText(View page, int id, String value) {
        ((TextView) page.findViewById(id)).setText(value == null ? "" : value);
    }

    private String initials(String name) {
        if (name == null || name.trim().isEmpty()) return "HV";
        String[] words = name.trim().split("\\s+");
        return (words[0].substring(0, 1) + (words.length > 1
                ? words[words.length - 1].substring(0, 1) : "")).toUpperCase(Locale.ROOT);
    }
}
