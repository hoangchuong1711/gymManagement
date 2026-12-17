package com.example.gymmanagement.ui.packages;

import android.os.Bundle;
import android.view.*;
import android.widget.*;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.*;
import com.example.gymmanagement.R;
import com.example.gymmanagement.data.model.Role;
import com.example.gymmanagement.data.repository.PackageRepository;
import com.example.gymmanagement.ui.auth.AccountViewModel;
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
    private int memberFilter;
    private GridLayoutManager catalogLayout;

    @Override public View onCreateView(LayoutInflater inflater, ViewGroup parent, Bundle state) {
        var profile = new ViewModelProvider(requireActivity()).get(AccountViewModel.class).session().getValue();
        admin = profile != null && profile.role == Role.ADMIN;
        if (state != null) {
            filterIndex = state.getInt("filter");
            search = state.getString("search", "");
            memberFilter = state.getInt("memberFilter", 0);
        }
        View page = inflater.inflate(admin ? R.layout.package_admin_list : R.layout.package_list, parent, false);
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
        catalogLayout = new GridLayoutManager(requireContext(), !admin && memberFilter == 1 ? 2 : 1);
        list.setLayoutManager(catalogLayout);
        list.setAdapter(adapter);
        if (!admin) {
            page.findViewById(R.id.package_member_controls).setVisibility(View.VISIBLE);
            int[] memberIds = {R.id.catalog_filter_0, R.id.catalog_filter_1, R.id.catalog_filter_2};
            for (int i = 0; i < memberIds.length; i++) {
                final int selected = i;
                ((com.google.android.material.button.MaterialButton) page.findViewById(memberIds[i])).setChecked(i == memberFilter);
                page.findViewById(memberIds[i]).setOnClickListener(v -> {
                    memberFilter = selected;
                    for (int j = 0; j < memberIds.length; j++) {
                        ((com.google.android.material.button.MaterialButton) page.findViewById(memberIds[j])).setChecked(j == selected);
                    }
                    catalogLayout.setSpanCount(selected == 1 ? 2 : 1);
                    applyFilter();
                });
            }
        }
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
            int[] ids = {R.id.filter_all, R.id.filter_active, R.id.filter_hidden};
            for (int i = 0; i < ids.length; i++) {
                final int selected = i;
                ((com.google.android.material.chip.Chip) page.findViewById(ids[i])).setChecked(i == filterIndex);
                page.findViewById(ids[i]).setOnClickListener(v -> {
                    filterIndex = selected;
                    for (int j = 0; j < ids.length; j++) {
                        ((com.google.android.material.chip.Chip) page.findViewById(ids[j])).setChecked(j == selected);
                    }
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
        state.putInt("memberFilter", memberFilter);
        state.putString("search", search);
    }

    private void listen() {
        if (listener != null) listener.remove();
        notice.setText("Đang tải danh sách gói...");
        retry.setVisibility(View.GONE);
        listener = repo.catalog(!admin).addSnapshotListener((snapshot, error) -> {
            if (getView() == null) return;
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
            if (!admin && !new String[]{"GYM", "PT", "COMBO"}[memberFilter].equals(item.getString("type"))) continue;
            String name = item.getString("name");
            if (admin && filterIndex == 1 && !active) continue;
            if (admin && filterIndex == 2 && active) continue;
            if (name == null || !name.toLowerCase(Locale.ROOT)
                    .contains(search.toLowerCase(Locale.ROOT))) continue;
            rows.add(item);
        }
        if (!admin) rows.sort(Comparator.comparing((DocumentSnapshot d) -> !Boolean.TRUE.equals(d.getBoolean("featured")))
                .thenComparing(d -> d.getString("name"), Comparator.nullsLast(String::compareToIgnoreCase)));
        notice.setText(rows.isEmpty() ? "Không có gói phù hợp" : admin ? rows.size() + " gói tập"
                : new String[]{"GÓI PHÒNG GYM", "GÓI PT · 90 PHÚT/BUỔI", "GÓI COMBO · GYM + PT"}[memberFilter]);
        adapter.notifyDataSetChanged();
    }

    private final class CatalogAdapter extends RecyclerView.Adapter<Row> {
        @Override public int getItemViewType(int position) {
            return admin ? 0 : "PT".equals(rows.get(position).getString("type")) ? 2 : 1;
        }
        public Row onCreateViewHolder(ViewGroup parent, int type) {
            return new Row(LayoutInflater.from(parent.getContext()).inflate(type == 0 ? R.layout.item_package
                    : type == 2 ? R.layout.catalog_pt_item : R.layout.catalog_gym_item, parent, false));
        }
        public int getItemCount() { return rows.size(); }
        public void onBindViewHolder(Row row, int position) {
            DocumentSnapshot d = rows.get(position);
            if (row.type != null) row.type.setText(d.getString("type"));
            if (admin && row.type != null) {
                row.type.setSelected("COMBO".equals(d.getString("type")));
                row.type.setActivated("PT".equals(d.getString("type")));
            }
            row.name.setText(d.getString("name"));
            Long price = d.getLong("priceVnd");
            row.price.setText(String.format(Locale.forLanguageTag("vi-VN"), "%,dđ", price == null ? 0 : price));
            row.duration.setText(duration(d));
            if (row.status != null) {
                row.status.setText(Boolean.TRUE.equals(d.getBoolean("active")) ? "Đang bán" : "Đã ẩn");
                row.status.setSelected(Boolean.TRUE.equals(d.getBoolean("active")));
            }
            if (!admin) {
                boolean featured = Boolean.TRUE.equals(d.getBoolean("featured"));
                row.itemView.setSelected(featured);
                row.name.setSelected(featured);
                row.price.setSelected(featured);
                row.duration.setSelected(featured);
                row.itemView.findViewById(R.id.catalog_details).setSelected(featured);
                row.itemView.findViewById(R.id.catalog_featured).setVisibility(featured ? View.VISIBLE : View.GONE);
            }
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
    private void details(DocumentSnapshot d) {
        Bundle args = new Bundle();
        args.putString("packageId", d.getId());
        androidx.navigation.fragment.NavHostFragment.findNavController(this)
                .navigate(R.id.package_purchase_screen, args);
    }
}
