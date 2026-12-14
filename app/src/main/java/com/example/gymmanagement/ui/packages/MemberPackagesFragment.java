package com.example.gymmanagement.ui.packages;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.example.gymmanagement.R;
import com.example.gymmanagement.data.repository.MemberRepository;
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

public final class MemberPackagesFragment extends Fragment {
    private final List<DocumentSnapshot> purchases = new ArrayList<>();
    private ListenerRegistration listener;
    private PurchaseAdapter adapter;
    private TextView notice;

    public MemberPackagesFragment() { super(R.layout.member_packages); }

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        view.findViewById(R.id.member_packages_back).setOnClickListener(v ->
                androidx.navigation.fragment.NavHostFragment.findNavController(this).popBackStack());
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
    }

    @Override public void onStop() {
        if (listener != null) listener.remove();
        super.onStop();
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
        }
    }

    private static final class PurchaseRow extends RecyclerView.ViewHolder {
        final TextView name, type, price, benefits, date;
        PurchaseRow(View view) {
            super(view);
            name = view.findViewById(R.id.member_package_name);
            type = view.findViewById(R.id.member_package_type);
            price = view.findViewById(R.id.member_package_price);
            benefits = view.findViewById(R.id.member_package_benefits);
            date = view.findViewById(R.id.member_package_date);
        }
    }
}
