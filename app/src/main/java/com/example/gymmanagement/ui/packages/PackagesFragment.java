package com.example.gymmanagement.ui.packages;

import android.os.Bundle;
import android.view.*;
import android.widget.*;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.*;
import com.example.gymmanagement.R;
import com.example.gymmanagement.data.logic.GymRules;
import com.example.gymmanagement.data.model.Role;
import com.example.gymmanagement.data.repository.PackageRepository;
import com.example.gymmanagement.ui.auth.AccountViewModel;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.*;
import java.util.*;

public final class PackagesFragment extends Fragment {
    private final PackageRepository repo = new PackageRepository();
    private final List<DocumentSnapshot> rows = new ArrayList<>();
    private final List<DocumentSnapshot> source = new ArrayList<>();
    private final CatalogAdapter adapter = new CatalogAdapter();
    private ListenerRegistration listener;
    private boolean admin;
    private int filterIndex;
    private String search = "";
    private TextView notice;
    private View retry;
    private String pendingKey, pendingId;
    private boolean submitting;

    @Override public View onCreateView(LayoutInflater inflater, ViewGroup parent, Bundle state) {
        var profile = new ViewModelProvider(requireActivity()).get(AccountViewModel.class).session().getValue();
        admin = profile != null && profile.role == Role.ADMIN;
        if (state != null) {
            filterIndex = state.getInt("filter");
            search = state.getString("search", "");
            pendingKey = state.getString("key");
            pendingId = state.getString("request");
        }
        View page = inflater.inflate(R.layout.package_list, parent, false);
        ((TextView) page.findViewById(R.id.package_list_title))
                .setText(admin ? "‹  Quản lý gói tập" : "Gói tập");
        if (admin) page.findViewById(R.id.package_list_title).setOnClickListener(v ->
                ((com.example.gymmanagement.MainActivity) requireActivity()).openAdminHome());
        page.findViewById(R.id.package_admin_controls)
                .setVisibility(admin ? View.VISIBLE : View.GONE);
        page.findViewById(R.id.package_add)
                .setVisibility(admin ? View.VISIBLE : View.GONE);
        notice = page.findViewById(R.id.package_notice);
        retry = page.findViewById(R.id.package_retry);
        retry.setOnClickListener(v -> listen());
        RecyclerView list = page.findViewById(R.id.package_list);
        list.setLayoutManager(new LinearLayoutManager(requireContext()));
        list.setAdapter(adapter);
        if (admin) {
            EditText searchField = page.findViewById(R.id.package_search);
            searchField.setText(search);
            searchField.addTextChangedListener(new android.text.TextWatcher() {
                public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
                public void onTextChanged(CharSequence s, int start, int before, int count) {
                    search = s.toString().trim();
                    applyFilter();
                }
                public void afterTextChanged(android.text.Editable s) {}
            });
            com.google.android.material.chip.ChipGroup filters = page.findViewById(R.id.package_filters);
            int[] ids = {R.id.filter_all, R.id.filter_active, R.id.filter_hidden};
            filters.check(ids[filterIndex]);
            for (int i = 0; i < ids.length; i++) {
                final int selected = i;
                page.findViewById(ids[i]).setOnClickListener(v -> {
                    filterIndex = selected;
                    applyFilter();
                });
            }
            page.findViewById(R.id.package_add).setOnClickListener(v -> edit(null));
        }
        return page;
    }

    @Override public void onStart() { super.onStart(); listen(); }
    @Override public void onStop() {
        if (listener != null) listener.remove();
        super.onStop();
    }
    @Override public void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putInt("filter", filterIndex);
        state.putString("search", search);
        state.putString("key", pendingKey);
        state.putString("request", pendingId);
    }

    private void listen() {
        if (listener != null) listener.remove();
        notice.setText("Đang tải danh sách gói...");
        retry.setVisibility(View.GONE);
        listener = repo.catalog(!admin).addSnapshotListener((snapshot, error) -> {
            if (!isAdded() || notice == null) return;
            if (error != null || snapshot == null) {
                source.clear();
                rows.clear();
                adapter.notifyDataSetChanged();
                notice.setText("Không tải được danh sách gói");
                retry.setVisibility(View.VISIBLE);
                return;
            }
            source.clear();
            source.addAll(snapshot.getDocuments());
            retry.setVisibility(View.GONE);
            applyFilter();
        });
    }

    private void applyFilter() {
        if (notice == null) return;
        rows.clear();
        for (DocumentSnapshot item : source) {
            if (!"GYM".equals(item.getString("type"))
                    && !"PT".equals(item.getString("type"))
                    && !"COMBO".equals(item.getString("type"))) continue;
            boolean active = Boolean.TRUE.equals(item.getBoolean("active"));
            String name = item.getString("name");
            if (admin && filterIndex == 1 && !active) continue;
            if (admin && filterIndex == 2 && active) continue;
            if (name == null || !name.toLowerCase(Locale.ROOT)
                    .contains(search.toLowerCase(Locale.ROOT))) continue;
            rows.add(item);
        }
        notice.setText(rows.isEmpty() ? source.isEmpty() ? "Chưa có gói tập" : "Không có gói phù hợp"
                : rows.size() + " gói tập");
        adapter.notifyDataSetChanged();
    }

    private String summary(DocumentSnapshot d) {
        String type = d.getString("type");
        return d.getString("name") + " · " + type + "\n"
                + String.format(Locale.forLanguageTag("vi-VN"), "%,d ₫", d.getLong("priceVnd"))
                + ("PT".equals(type) ? "" : " · " + d.getLong("durationDays") + " ngày")
                + ("GYM".equals(type) ? "" : " · " + d.getLong("ptSessions") + " buổi");
    }

    private final class CatalogAdapter extends RecyclerView.Adapter<Row> {
        public Row onCreateViewHolder(ViewGroup parent, int type) {
            return new Row(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_package, parent, false));
        }
        public int getItemCount() { return rows.size(); }
        public void onBindViewHolder(Row row, int position) {
            DocumentSnapshot d = rows.get(position);
            row.type.setText(d.getString("type"));
            row.name.setText(d.getString("name"));
            Long price = d.getLong("priceVnd");
            row.price.setText(String.format(Locale.forLanguageTag("vi-VN"), "%,dđ", price == null ? 0 : price));
            row.duration.setText(duration(d));
            row.status.setText(Boolean.TRUE.equals(d.getBoolean("active")) ? "Đang bán" : "Đã ẩn");
            row.status.setTextColor(requireContext().getColor(
                    Boolean.TRUE.equals(d.getBoolean("active")) ? R.color.account_blue : R.color.account_red));
            row.itemView.setOnClickListener(v -> { if (admin) edit(d); else details(d); });
        }
    }
    private static final class Row extends RecyclerView.ViewHolder {
        final TextView type, name, price, duration, status;
        Row(View view) {
            super(view);
            type = view.findViewById(R.id.package_type);
            name = view.findViewById(R.id.package_name);
            price = view.findViewById(R.id.package_price);
            duration = view.findViewById(R.id.package_duration);
            status = view.findViewById(R.id.package_status);
        }
    }

    private String duration(DocumentSnapshot d) {
        String type = d.getString("type");
        Long days = d.getLong("durationDays");
        Long sessions = d.getLong("ptSessions");
        String time = "PT".equals(type) ? "" : (days == null ? 0 : days) + " ngày";
        String visits = "GYM".equals(type) ? "" : (sessions == null ? 0 : sessions) + " buổi PT";
        return time.isEmpty() ? visits : visits.isEmpty() ? time : time + " · " + visits;
    }

    private void edit(DocumentSnapshot d) {
        Bundle args = new Bundle();
        if (d != null) args.putString("packageId", d.getId());
        androidx.navigation.fragment.NavHostFragment.findNavController(this)
                .navigate(R.id.package_form_screen, args);
    }
    private void toast(String message) {
        if (isAdded()) Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show();
    }
    private void details(DocumentSnapshot d) {
        View view = getLayoutInflater().inflate(R.layout.dialog_package_details, null);
        bindPackage(view, d);
        String description = d.getString("description");
        ((TextView) view.findViewById(R.id.dialog_description)).setText(
                description == null || description.isBlank() ? "Chưa có mô tả" : description);
        AlertDialog dialog = packageDialog(view);
        view.findViewById(R.id.dialog_secondary).setOnClickListener(v -> dialog.dismiss());
        view.findViewById(R.id.dialog_primary).setOnClickListener(v -> {
            dialog.dismiss();
            preview(d);
        });
    }
    private void preview(DocumentSnapshot d) {
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null) return;
        repo.membership(uid).get().addOnSuccessListener(member -> {
            if (!isResumed()) return;
            long now = System.currentTimeMillis();
            long days = d.getLong("durationDays");
            String timing = "Hiệu lực dự kiến từ hôm nay";
            if (days > 0) {
                var expiry = member.getTimestamp("expiresAt");
                long current = expiry == null ? 0 : expiry.toDate().getTime();
                long end = GymRules.extendedExpiry(current, now, (int) days);
                timing = (current > now ? "Cộng dồn" : timing) + " đến "
                        + android.text.format.DateFormat.format("dd/MM/yyyy", end);
            }
            View view = getLayoutInflater().inflate(R.layout.dialog_package_confirm, null);
            bindPackage(view, d);
            ((TextView) view.findViewById(R.id.dialog_timing)).setText(timing);
            AlertDialog dialog = packageDialog(view);
            view.findViewById(R.id.dialog_secondary).setOnClickListener(v -> dialog.dismiss());
            TextView confirm = view.findViewById(R.id.dialog_primary);
            confirm.setOnClickListener(v -> purchase(d.getId(), d.getString("type"), dialog, confirm));
        }).addOnFailureListener(e -> toast("Không tải được thời hạn gói"));
    }

    private void bindPackage(View view, DocumentSnapshot d) {
        TextView type = view.findViewById(R.id.dialog_type);
        if (type != null) type.setText(d.getString("type"));
        ((TextView) view.findViewById(R.id.dialog_name)).setText(d.getString("name"));
        Long price = d.getLong("priceVnd");
        ((TextView) view.findViewById(R.id.dialog_price)).setText(
                String.format(Locale.forLanguageTag("vi-VN"), "%,d ₫", price == null ? 0 : price));
        ((TextView) view.findViewById(R.id.dialog_duration)).setText(duration(d));
    }

    private AlertDialog packageDialog(View view) {
        AlertDialog dialog = new AlertDialog.Builder(requireContext()).setView(view).create();
        dialog.show();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        }
        return dialog;
    }
    private void purchase(String id, String type, AlertDialog dialog, TextView confirm) {
        if (submitting) return;
        String key = id;
        if (!key.equals(pendingKey)) {
            pendingKey = key;
            pendingId = UUID.randomUUID().toString();
        }
        Map<String,Object> args = new HashMap<>();
        args.put("packageId", id);
        args.put("requestId", pendingId);
        submitting = true;
        confirm.setEnabled(false);
        confirm.setText("Đang xử lý...");
        repo.purchase(args).addOnCompleteListener(task -> {
            submitting = false;
            if (task.isSuccessful()) {
                pendingKey = null;
                dialog.dismiss();
                toast("Đăng ký gói thành công");
                if (("PT".equals(type) || "COMBO".equals(type)) && isAdded()) {
                    Bundle bookingArgs = new Bundle();
                    bookingArgs.putString("entitlementId", (String) task.getResult());
                    androidx.navigation.fragment.NavHostFragment.findNavController(this)
                            .navigate(R.id.pt_booking_screen, bookingArgs);
                }
            } else {
                confirm.setEnabled(true);
                confirm.setText("Xác nhận");
                toast("Đăng ký chưa thành công. Kiểm tra mạng rồi thử lại.");
            }
        });
    }
}
