package com.example.gymmanagement.ui.checkin;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import androidx.fragment.app.Fragment;
import androidx.navigation.fragment.NavHostFragment;
import com.example.gymmanagement.R;

/** B navigates here with the scan outcome in fragment arguments. */
public final class CheckInResultFragment extends Fragment {
    public CheckInResultFragment() {
        super(R.layout.checkin_scan_result);
    }

    @Override
    public void onViewCreated(View view, Bundle state) {
        Bundle result = getArguments();
        boolean valid = result != null && result.getBoolean("valid");
        view.findViewById(valid ? R.id.checkin_valid_card : R.id.checkin_rejected_card)
                .setVisibility(View.VISIBLE);
        if (valid) {
            setText(view, R.id.checkin_member, "Hội viên: " + value(result, "memberName"));
            setText(view, R.id.checkin_package, "Gói: " + value(result, "packageName"));
            setText(view, R.id.checkin_remaining,
                    "Còn " + result.getLong("remainingDays") + " ngày");
            setText(view, R.id.checkin_count,
                    "Lượt hôm nay: " + result.getInt("todayCount"));
        } else {
            setText(view, R.id.checkin_reason, reason(result));
        }
        view.findViewById(R.id.checkin_scan_again).setOnClickListener(v ->
                NavHostFragment.findNavController(this).popBackStack());
    }

    private String value(Bundle data, String key) {
        String value = data.getString(key);
        return value == null ? "" : value;
    }

    private String reason(Bundle result) {
        if (result == null) return "Không có kết quả quét";
        String reason = value(result, "reason");
        if (!reason.isEmpty()) return reason;
        String code = value(result, "reasonCode");
        switch (code) {
            case "QR_EXPIRED": return "QR đã hết hạn";
            case "QR_USED": return "QR này đã được sử dụng. Hãy làm mới mã.";
            case "ACCOUNT_LOCKED": return "Tài khoản đã bị khóa";
            case "PACKAGE_EXPIRED": return "Gói tập đã hết hạn";
            case "DAILY_LIMIT": return "Đã đủ lượt check-in hôm nay";
            default: return "QR không hợp lệ hoặc không thể kiểm tra";
        }
    }

    private void setText(View view, int id, String value) {
        ((TextView) view.findViewById(id)).setText(value);
    }
}
