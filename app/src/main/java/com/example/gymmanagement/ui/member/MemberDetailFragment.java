package com.example.gymmanagement.ui.member;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.navigation.fragment.NavHostFragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.example.gymmanagement.R;
import com.example.gymmanagement.data.logic.GymRules;
import com.example.gymmanagement.data.repository.MemberRepository;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.ListenerRegistration;
import java.text.DateFormat;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public final class MemberDetailFragment extends Fragment {
    private final MemberRepository repository = new MemberRepository();
    private final HistoryAdapter purchases = new HistoryAdapter(true);
    private final HistoryAdapter checkIns = new HistoryAdapter(false);
    private ListenerRegistration memberListener;
    private ListenerRegistration membershipListener;
    private ListenerRegistration purchaseListener;
    private ListenerRegistration checkInListener;
    private String memberId;
    private boolean locked;

    public MemberDetailFragment() {
        super(R.layout.member_detail);
    }

    @Override
    public void onViewCreated(View view, Bundle state) {
        memberId = requireArguments().getString("memberId");
        view.findViewById(R.id.member_back).setOnClickListener(v ->
                NavHostFragment.findNavController(this).popBackStack());
        setupList(view, R.id.member_purchases, purchases);
        setupList(view, R.id.member_checkins, checkIns);
        view.findViewById(R.id.member_lock).setOnClickListener(v -> confirmLock(view));
        view.findViewById(R.id.member_extend).setOnClickListener(v -> {
            Bundle args = new Bundle();
            args.putString("memberId", memberId);
            NavHostFragment.findNavController(this).navigate(R.id.member_extend_screen, args);
        });
        view.findViewById(R.id.member_remove_package).setOnClickListener(v -> confirmRemoveMembership(view));
    }

    private void setupList(View page, int id, HistoryAdapter adapter) {
        RecyclerView list = page.findViewById(id);
        list.setLayoutManager(new LinearLayoutManager(requireContext()));
        list.setAdapter(adapter);
    }

    @Override
    public void onStart() {
        super.onStart();
        View page = requireView();
        memberListener = repository.member(memberId).addSnapshotListener((doc, error) -> {
            if (getView() != page || error != null || doc == null || !doc.exists()) return;
            locked = Boolean.TRUE.equals(doc.getBoolean("locked"));
            setText(page, R.id.member_name, doc.getString("name"));
            setText(page, R.id.member_avatar, initials(doc.getString("name")));
            setText(page, R.id.member_email, doc.getString("email"));
            setText(page, R.id.member_phone, "SĐT: " + doc.getString("phone"));
            setText(page, R.id.member_account_status, locked ? "Đã khóa" : "Hoạt động");
            TextView badge = page.findViewById(R.id.member_account_status);
            badge.setBackgroundResource(locked ? R.drawable.member_status_locked
                    : R.drawable.member_status_active);
            badge.setTextColor(requireContext().getColor(locked
                    ? R.color.account_red : R.color.member_green));
            setText(page, R.id.member_lock, locked ? "Mở khóa tài khoản" : "Khóa tài khoản");
        });
        membershipListener = repository.membership(memberId).addSnapshotListener((doc, error) -> {
            if (getView() != page) return;
            if (error != null || doc == null || !doc.exists()) {
                setText(page, R.id.member_membership,
                        error == null ? "Chưa có gói tập" : "Không tải được gói tập");
                setText(page, R.id.member_package_type, "GÓI ĐANG SỬ DỤNG");
                setText(page, R.id.member_expiry, "");
                page.findViewById(R.id.member_extend).setEnabled(false);
                page.findViewById(R.id.member_remove_package).setVisibility(View.GONE);
                return;
            }
            page.findViewById(R.id.member_remove_package).setVisibility(View.VISIBLE);
            Timestamp expiry = doc.getTimestamp("expiresAt");
            String date = expiry == null ? "Chưa có hạn"
                    : DateFormat.getDateInstance(DateFormat.SHORT).format(expiry.toDate());
            long days = expiry == null ? 0 : GymRules.remainingDays(
                    expiry.toDate().getTime(), System.currentTimeMillis());
            setText(page, R.id.member_package_type, doc.getString("packageName"));
            setText(page, R.id.member_membership,
                    days == 0 ? "Hết hạn" : "Còn " + days + " ngày");
            setText(page, R.id.member_expiry, "Hết hạn: " + date);
            page.findViewById(R.id.member_extend).setEnabled(expiry != null);
        });
        purchaseListener = repository.purchases(memberId).addSnapshotListener((result, error) -> {
            if (getView() != page) return;
            purchases.setRows(error == null && result != null ? result.getDocuments() : new ArrayList<>());
            setText(page, R.id.member_purchases_empty,
                    error == null ? "Chưa có giao dịch" : "Không tải được lịch sử mua gói");
            page.findViewById(R.id.member_purchases_empty)
                    .setVisibility(purchases.getItemCount() == 0 ? View.VISIBLE : View.GONE);
        });
        checkInListener = repository.checkIns(memberId).addSnapshotListener((result, error) -> {
            if (getView() != page) return;
            checkIns.setRows(error == null && result != null ? result.getDocuments() : new ArrayList<>());
            setText(page, R.id.member_checkins_empty,
                    error == null ? "Chưa có lượt check-in" : "Không tải được lịch sử check-in");
            page.findViewById(R.id.member_checkins_empty)
                    .setVisibility(checkIns.getItemCount() == 0 ? View.VISIBLE : View.GONE);
        });
    }

    @Override
    public void onStop() {
        if (memberListener != null) memberListener.remove();
        if (membershipListener != null) membershipListener.remove();
        if (purchaseListener != null) purchaseListener.remove();
        if (checkInListener != null) checkInListener.remove();
        super.onStop();
    }

    private void confirmLock(View page) {
        boolean next = !locked;
        new AlertDialog.Builder(requireContext())
                .setMessage(next ? "Khóa tài khoản hội viên này?" : "Mở khóa tài khoản hội viên này?")
                .setNegativeButton("Hủy", null)
                .setPositiveButton("Xác nhận", (dialog, which) -> {
                    View button = page.findViewById(R.id.member_lock);
                    button.setEnabled(false);
                    repository.setLocked(memberId, next).addOnCompleteListener(task -> {
                        if (getView() != page) return;
                        button.setEnabled(true);
                        if (!task.isSuccessful()) toast("Không cập nhật được tài khoản");
                    });
                }).show();
    }

    private void confirmRemoveMembership(View page) {
        new AlertDialog.Builder(requireContext())
                .setTitle("Gỡ gói đang dùng?")
                .setMessage("Hội viên sẽ không thể check-in bằng gói này nữa. Lịch sử mua gói vẫn được giữ.")
                .setNegativeButton("Hủy", null)
                .setPositiveButton("Gỡ gói", (dialog, which) -> {
                    View button = page.findViewById(R.id.member_remove_package);
                    button.setEnabled(false);
                    repository.removeMembership(memberId).addOnCompleteListener(task -> {
                        if (getView() != page) return;
                        button.setEnabled(true);
                        if (!task.isSuccessful()) toast("Không gỡ được gói. Vui lòng thử lại.");
                    });
                }).show();
    }

    private void toast(String message) {
        if (isAdded()) Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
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

    private static final class HistoryAdapter extends RecyclerView.Adapter<HistoryRow> {
        private final List<DocumentSnapshot> rows = new ArrayList<>();
        private final boolean purchase;

        HistoryAdapter(boolean purchase) {
            this.purchase = purchase;
        }

        void setRows(List<DocumentSnapshot> documents) {
            rows.clear();
            rows.addAll(documents);
            String field = purchase ? "purchasedAt" : "checkedInAt";
            rows.sort(Comparator.comparingLong((DocumentSnapshot doc) -> {
                Timestamp time = doc.getTimestamp(field);
                return time == null ? 0 : time.toDate().getTime();
            }).reversed());
            notifyDataSetChanged();
        }

        @Override
        public HistoryRow onCreateViewHolder(ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.member_detail_history_item, parent, false);
            return new HistoryRow(view);
        }

        @Override public int getItemCount() { return rows.size(); }

        @Override
        public void onBindViewHolder(HistoryRow row, int position) {
            DocumentSnapshot doc = rows.get(position);
            Timestamp time = doc.getTimestamp(purchase ? "purchasedAt" : "checkedInAt");
            String date = time == null ? "Chưa có thời gian"
                    : DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT,
                    Locale.forLanguageTag("vi-VN")).format(time.toDate());
            row.title.setText(purchase ? doc.getString("packageName") : "Check-in · " + date);
            Long price = purchase ? doc.getLong("priceVnd") : null;
            row.subtitle.setText(purchase ? date + " · Đã thanh toán" : date);
            row.trailing.setText(purchase && price != null ? NumberFormat.getInstance(
                    Locale.forLanguageTag("vi-VN")).format(price) + "đ" : "Hợp lệ");
        }
    }

    private static final class HistoryRow extends RecyclerView.ViewHolder {
        final TextView title, subtitle, trailing;

        HistoryRow(View view) {
            super(view);
            title = view.findViewById(R.id.history_title);
            subtitle = view.findViewById(R.id.history_subtitle);
            trailing = view.findViewById(R.id.history_trailing);
        }
    }
}
