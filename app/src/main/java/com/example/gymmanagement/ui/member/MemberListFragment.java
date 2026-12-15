package com.example.gymmanagement.ui.member;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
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
import com.google.android.material.chip.ChipGroup;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.ListenerRegistration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class MemberListFragment extends Fragment {
    private final MemberRepository repository = new MemberRepository();
    private final List<DocumentSnapshot> members = new ArrayList<>();
    private final Map<String, DocumentSnapshot> memberships = new HashMap<>();
    private final MemberAdapter adapter = new MemberAdapter();
    private ListenerRegistration memberListener;
    private ListenerRegistration membershipListener;
    private TextView notice;
    private TextView retry;
    private String search = "";
    private int filter = R.id.member_filter_all;
    private boolean membershipLoaded;
    private boolean membershipError;
    private boolean membersError;

    public MemberListFragment() {
        super(R.layout.member_list);
    }

    @Override
    public void onViewCreated(View view, Bundle state) {
        notice = view.findViewById(R.id.member_notice);
        view.findViewById(R.id.member_back).setOnClickListener(v ->
                ((com.example.gymmanagement.MainActivity) requireActivity()).openAdminHome());
        retry = view.findViewById(R.id.member_retry);
        retry.setOnClickListener(v -> loadMembers());
        RecyclerView list = view.findViewById(R.id.member_list);
        list.setLayoutManager(new LinearLayoutManager(requireContext()));
        list.setAdapter(adapter);
        EditText searchField = view.findViewById(R.id.member_search);
        ChipGroup filters = view.findViewById(R.id.member_filters);
        filters.setOnCheckedStateChangeListener((group, checkedIds) -> {
            filter = checkedIds.isEmpty() ? R.id.member_filter_all : checkedIds.get(0);
            adapter.refresh();
        });
        searchField.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                search = s.toString().trim().toLowerCase(Locale.ROOT);
                adapter.refresh();
            }
            @Override public void afterTextChanged(Editable s) {}
        });
    }

    @Override
    public void onStart() {
        super.onStart();
        loadMembers();
    }

    private void loadMembers() {
        if (memberListener != null) memberListener.remove();
        if (membershipListener != null) membershipListener.remove();
        membershipLoaded = false;
        membershipError = false;
        membersError = false;
        retry.setVisibility(View.GONE);
        notice.setText("Đang tải hội viên...");
        memberListener = repository.members().addSnapshotListener((result, error) -> {
            if (getView() == null) return;
            if (error != null || result == null) {
                membersError = true;
                notice.setText("Không tải được danh sách hội viên");
                retry.setVisibility(View.VISIBLE);
                return;
            }
            membersError = false;
            members.clear();
            members.addAll(result.getDocuments());
            adapter.refresh();
        });
        membershipListener = repository.memberships().addSnapshotListener((result, error) -> {
            if (getView() == null) return;
            membershipLoaded = true;
            membershipError = error != null || result == null;
            if (membershipError) {
                adapter.refresh();
                retry.setVisibility(View.VISIBLE);
                return;
            }
            retry.setVisibility(View.GONE);
            memberships.clear();
            for (DocumentSnapshot document : result.getDocuments()) {
                memberships.put(document.getId(), document);
            }
            adapter.refresh();
        });
    }

    @Override
    public void onStop() {
        if (memberListener != null) memberListener.remove();
        if (membershipListener != null) membershipListener.remove();
        super.onStop();
    }

    private final class MemberAdapter extends RecyclerView.Adapter<MemberRow> {
        private final List<DocumentSnapshot> visible = new ArrayList<>();

        void refresh() {
            visible.clear();
            for (DocumentSnapshot member : members) {
                String name = member.getString("name");
                String email = member.getString("email");
                DocumentSnapshot membership = memberships.get(member.getId());
                Timestamp expiry = membership == null ? null : membership.getTimestamp("expiresAt");
                if ((search.isEmpty() || matches(name) || matches(email))
                        && matchesFilter(member, expiry)) visible.add(member);
            }
            if (notice != null) {
                notice.setText(membersError ? "Không tải được hội viên"
                        : membershipError ? "Không tải được gói hội viên"
                        : visible.isEmpty() ? "Chưa có hội viên phù hợp"
                        : String.format(Locale.forLanguageTag("vi-VN"), "%,d HỘI VIÊN", visible.size()));
            }
            notifyDataSetChanged();
        }

        private boolean matches(String value) {
            return value != null && value.toLowerCase(Locale.ROOT).contains(search);
        }

        private boolean matchesFilter(DocumentSnapshot member, Timestamp expiry) {
            boolean locked = Boolean.TRUE.equals(member.getBoolean("locked"));
            if (filter == R.id.member_filter_active) return !locked;
            if (filter == R.id.member_filter_locked) return locked;
            if (filter == R.id.member_filter_expiring) {
                if (expiry == null || locked) return false;
                long days = GymRules.remainingDays(expiry.toDate().getTime(), System.currentTimeMillis());
                return days > 0 && days <= 7;
            }
            return true;
        }

        @Override
        public MemberRow onCreateViewHolder(ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.member_item, parent, false);
            return new MemberRow(view);
        }

        @Override public int getItemCount() { return visible.size(); }

        @Override
        public void onBindViewHolder(MemberRow row, int position) {
            DocumentSnapshot member = visible.get(position);
            DocumentSnapshot membership = memberships.get(member.getId());
            Timestamp expiry = membership == null ? null : membership.getTimestamp("expiresAt");
            boolean locked = Boolean.TRUE.equals(member.getBoolean("locked"));
            String name = member.getString("name");
            row.name.setText(name);
            row.avatar.setText(initials(name));
            row.packageName.setText(membershipError ? "Không tải được gói tập"
                    : !membershipLoaded ? "Đang tải gói tập..."
                    : membership == null ? "Chưa có gói tập"
                    : membership.getString("packageName") + " · " + remaining(expiry));
            row.status.setText(locked ? "Đã khóa" : "Hoạt động");
            row.status.setBackgroundResource(locked ? R.drawable.member_status_locked
                    : R.drawable.member_status_active);
            row.status.setTextColor(requireContext().getColor(locked
                    ? R.color.account_red : R.color.member_green));
            row.lock.setText(locked ? "Mở khóa" : "Khóa");
            row.lock.setBackgroundResource(locked ? R.drawable.member_action_unlock
                    : R.drawable.member_action_lock);
            row.lock.setTextColor(requireContext().getColor(locked
                    ? R.color.account_orange : R.color.account_red));
            View.OnClickListener openDetail = v -> {
                Bundle args = new Bundle();
                args.putString("memberId", member.getId());
                NavHostFragment.findNavController(MemberListFragment.this)
                        .navigate(R.id.member_detail_screen, args);
            };
            row.itemView.setOnClickListener(openDetail);
            row.view.setOnClickListener(openDetail);
            row.extend.setOnClickListener(v -> {
                Bundle args = new Bundle();
                args.putString("memberId", member.getId());
                NavHostFragment.findNavController(MemberListFragment.this)
                        .navigate(R.id.member_extend_screen, args);
            });
            row.lock.setOnClickListener(v -> confirmLock(member.getId(), !locked));
        }
    }

    private void confirmLock(String memberId, boolean locked) {
        new AlertDialog.Builder(requireContext())
                .setMessage(locked ? "Khóa tài khoản hội viên này?"
                        : "Mở khóa tài khoản hội viên này?")
                .setNegativeButton("Hủy", null)
                .setPositiveButton("Xác nhận", (dialog, which) ->
                        repository.setLocked(memberId, locked).addOnFailureListener(error -> {
                            if (isAdded()) Toast.makeText(requireContext(),
                                    "Không cập nhật được tài khoản", Toast.LENGTH_SHORT).show();
                        }))
                .show();
    }

    private String remaining(Timestamp expiry) {
        if (expiry == null) return "Chưa có hạn";
        long days = GymRules.remainingDays(expiry.toDate().getTime(), System.currentTimeMillis());
        return days == 0 ? "Hết hạn" : "Còn " + days + " ngày";
    }

    private String initials(String name) {
        if (name == null || name.trim().isEmpty()) return "HV";
        String[] words = name.trim().split("\\s+");
        return (words[0].substring(0, 1) + (words.length > 1
                ? words[words.length - 1].substring(0, 1) : "")).toUpperCase(Locale.ROOT);
    }

    private static final class MemberRow extends RecyclerView.ViewHolder {
        final TextView avatar, name, packageName, status, view, extend, lock;

        MemberRow(View view) {
            super(view);
            avatar = view.findViewById(R.id.member_item_avatar);
            name = view.findViewById(R.id.member_item_name);
            packageName = view.findViewById(R.id.member_item_package);
            status = view.findViewById(R.id.member_item_status);
            this.view = view.findViewById(R.id.member_item_view);
            extend = view.findViewById(R.id.member_item_extend);
            lock = view.findViewById(R.id.member_item_lock);
        }
    }
}
