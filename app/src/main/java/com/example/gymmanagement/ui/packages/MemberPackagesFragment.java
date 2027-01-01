package com.example.gymmanagement.ui.packages;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.activity.OnBackPressedCallback;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.example.gymmanagement.R;
import com.example.gymmanagement.MainActivity;
import com.example.gymmanagement.data.logic.GymRules;
import com.example.gymmanagement.data.repository.MemberRepository;
import com.example.gymmanagement.data.repository.PtBookingRepository;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.ListenerRegistration;
import java.text.DateFormat;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.HashMap;
import java.util.Map;

public final class MemberPackagesFragment extends Fragment {
    private final List<DocumentSnapshot> purchases = new ArrayList<>();
    private ListenerRegistration listener, membershipListener, entitlementListener;
    private PurchaseAdapter adapter;
    private TextView notice;
    private String activeMembershipPurchaseId;
    private long membershipExpiryMillis;
    private boolean membershipLoaded, entitlementLoaded;
    private final Map<String, Long> remainingPtSessions = new HashMap<>();
    private final Map<String, Long> ptExpiries = new HashMap<>();

    public MemberPackagesFragment() { super(R.layout.member_packages); }

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        view.findViewById(R.id.member_packages_back).setOnClickListener(v -> goHome());
        requireActivity().getOnBackPressedDispatcher().addCallback(getViewLifecycleOwner(),
                new OnBackPressedCallback(true) {
                    @Override public void handleOnBackPressed() { goHome(); }
                });
        notice = view.findViewById(R.id.member_packages_notice);
        RecyclerView list = view.findViewById(R.id.member_packages_list);
        list.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new PurchaseAdapter();
        list.setAdapter(adapter);
    }

    @Override public void onStart() {
        super.onStart();
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null) return;
        listener = new MemberRepository().purchases(uid).addSnapshotListener((result, error) -> {
            if (getView() == null) return;
            purchases.clear();
            if (result != null) purchases.addAll(result.getDocuments());
            purchases.sort(Comparator.comparingLong((DocumentSnapshot item) -> {
                Timestamp time = item.getTimestamp("purchasedAt");
                return time == null ? 0 : time.toDate().getTime();
            }).reversed());
            adapter.notifyDataSetChanged();
            notice.setText(error != null ? "Không tải được danh sách gói đã mua"
                    : purchases.isEmpty() ? "Bạn chưa mua gói tập nào"
                    : "Các gói bạn đã mua · " + purchases.size());
        });
        MemberRepository repository = new MemberRepository();
        membershipListener = repository.membership(uid).addSnapshotListener((document, error) -> {
            if (getView() == null) return;
            membershipLoaded = error == null;
            activeMembershipPurchaseId = document == null || !document.exists()
                    ? null : document.getString("lastPurchaseId");
            Timestamp expiry = document == null || !document.exists()
                    ? null : document.getTimestamp("expiresAt");
            membershipExpiryMillis = expiry == null ? 0 : expiry.toDate().getTime();
            adapter.notifyDataSetChanged();
        });
        entitlementListener = new PtBookingRepository().entitlements(uid)
                .addSnapshotListener((result, error) -> {
                    if (getView() == null) return;
                    entitlementLoaded = error == null;
                    remainingPtSessions.clear();
                    ptExpiries.clear();
                    if (result != null) for (DocumentSnapshot entitlement : result.getDocuments()) {
                        Timestamp expiry = entitlement.getTimestamp("expiresAt");
                        if (expiry != null) ptExpiries.put(entitlement.getId(), expiry.toDate().getTime());
                        Long total = entitlement.getLong("totalSessions");
                        Long used = entitlement.getLong("usedSessions");
                        Long reserved = entitlement.getLong("reservedSessions");
                        if (total != null && used != null && reserved != null) {
                            remainingPtSessions.put(entitlement.getId(), Math.max(0, total - used - reserved));
                        }
                    }
                    adapter.notifyDataSetChanged();
                });
    }

    @Override public void onStop() {
        if (listener != null) listener.remove();
        if (membershipListener != null) membershipListener.remove();
        if (entitlementListener != null) entitlementListener.remove();
        super.onStop();
    }

    private void goHome() {
        ((MainActivity) requireActivity()).openMemberHome();
    }

    private final class PurchaseAdapter extends RecyclerView.Adapter<PurchaseRow> {
        @NonNull @Override public PurchaseRow onCreateViewHolder(@NonNull ViewGroup parent, int type) {
            View row = LayoutInflater.from(parent.getContext()).inflate(R.layout.member_package_item, parent, false);
            return new PurchaseRow(row);
        }
        @Override public int getItemCount() { return purchases.size(); }
        @Override public void onBindViewHolder(@NonNull PurchaseRow row, int position) {
            DocumentSnapshot item = purchases.get(position);
            String type = item.getString("type");
            String name = item.getString("packageName");
            row.name.setText(name == null ? "Gói tập" : name);
            row.type.setText(type == null ? "GYM" : type);
            Long price = item.getLong("priceVnd");
            row.price.setText(NumberFormat.getNumberInstance(Locale.forLanguageTag("vi-VN"))
                    .format(price == null ? 0 : price) + " ₫");
            Long days = item.getLong("durationDays");
            Long sessions = item.getLong("ptSessions");
            List<String> benefits = new ArrayList<>();
            if (days != null && days > 0) benefits.add(days + " ngày tập");
            if (sessions != null && sessions > 0) benefits.add(sessions + " buổi PT");
            row.benefits.setText(benefits.isEmpty() ? "Gói hội viên" : String.join(" · ", benefits));
            Timestamp time = item.getTimestamp("purchasedAt");
            row.date.setText(time == null ? "" : "Đã mua " + DateFormat.getDateInstance(
                    DateFormat.MEDIUM, Locale.forLanguageTag("vi-VN")).format(time.toDate()));
            row.status.setText(packageStatus(item, type));
        }
    }

    private String packageStatus(DocumentSnapshot purchase, String type) {
        List<String> states = new ArrayList<>();
        if (!"PT".equals(type)) {
            if (!membershipLoaded) states.add("Đang kiểm tra hiệu lực gói GYM");
            else if (membershipExpiryMillis > System.currentTimeMillis()) {
                long days = GymRules.remainingDays(membershipExpiryMillis, System.currentTimeMillis());
                states.add(purchase.getId().equals(activeMembershipPurchaseId)
                        ? "Đang hiệu lực · còn " + days + " ngày"
                        : "Đã mua · hạn được cộng dồn vào gói hiện tại");
            } else states.add("Gói GYM đã hết hiệu lực");
        }
        if (!"GYM".equals(type)) {
            if (!entitlementLoaded) states.add("Đang kiểm tra buổi PT");
            else {
                long sessions = remainingPtSessions.getOrDefault(purchase.getId(), 0L);
                Long expiry = ptExpiries.get(purchase.getId());
                if (expiry != null && expiry <= System.currentTimeMillis()) {
                    states.add("Gói PT đã hết hạn · " + sessions + " buổi chưa dùng hết hiệu lực");
                } else {
                    states.add(sessions > 0 ? "Còn " + sessions + " buổi PT" : "Đã dùng hết buổi PT");
                    if (expiry != null) {
                        java.text.SimpleDateFormat date = new java.text.SimpleDateFormat("dd/MM/yyyy",
                                Locale.forLanguageTag("vi-VN"));
                        date.setTimeZone(java.util.TimeZone.getTimeZone("Asia/Ho_Chi_Minh"));
                        states.add("Hạn PT " + date.format(new java.util.Date(expiry)));
                    }
                }
            }
        }
        return String.join(" · ", states);
    }

    private static final class PurchaseRow extends RecyclerView.ViewHolder {
        final TextView name, type, price, benefits, date, status;
        PurchaseRow(View view) {
            super(view);
            name = view.findViewById(R.id.member_package_name);
            type = view.findViewById(R.id.member_package_type);
            price = view.findViewById(R.id.member_package_price);
            benefits = view.findViewById(R.id.member_package_benefits);
            date = view.findViewById(R.id.member_package_date);
            status = view.findViewById(R.id.member_package_status);
        }
    }
}
