package com.example.gymmanagement.ui.announcements;

import android.os.Bundle;
import android.view.View;
import android.os.LocaleList;
import android.widget.EditText;
import android.widget.ArrayAdapter;
import android.widget.AdapterView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.example.gymmanagement.MainActivity;
import com.example.gymmanagement.R;
import com.example.gymmanagement.data.repository.AnnouncementRepository;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.ListenerRegistration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class AdminAnnouncementsFragment extends Fragment {
    private final AnnouncementRepository repository = new AnnouncementRepository();
    private ListenerRegistration listener;
    private AnnouncementAdapter adapter;
    private TextView state, retry;
    private final List<DocumentSnapshot> allItems = new ArrayList<>();
    private String selectedFilter = "";
    private int visibilityFilter;
    private boolean editing;

    public AdminAnnouncementsFragment() { super(R.layout.announcement_admin); }

    @Override public void onViewCreated(View view, Bundle savedState) {
        view.findViewById(R.id.announcement_admin_back).setOnClickListener(v ->
                ((MainActivity) requireActivity()).openAdminHome());
        state = view.findViewById(R.id.announcement_admin_state);
        retry = view.findViewById(R.id.announcement_admin_retry);
        ((com.google.android.material.chip.ChipGroup) view.findViewById(R.id.announcement_types)).check(R.id.announcement_type_0);
        view.findViewById(R.id.announcement_open_form).setOnClickListener(v -> showForm(true));
        view.findViewById(R.id.announcement_form_back).setOnClickListener(v -> showForm(false));
        requireActivity().getOnBackPressedDispatcher().addCallback(getViewLifecycleOwner(),
                new androidx.activity.OnBackPressedCallback(true) {
                    @Override public void handleOnBackPressed() {
                        if (editing) showForm(false);
                        else ((MainActivity) requireActivity()).openAdminHome();
                    }
                });
        int[] visibilityIds = {R.id.announcement_all, R.id.announcement_visible, R.id.announcement_hidden};
        for (int i = 0; i < visibilityIds.length; i++) {
            final int selected = i;
            com.google.android.material.chip.Chip chip = view.findViewById(visibilityIds[i]);
            chip.setChecked(i == visibilityFilter);
            chip.setOnClickListener(v -> {
                visibilityFilter = selected;
                for (int j = 0; j < visibilityIds.length; j++) {
                    ((com.google.android.material.chip.Chip) view.findViewById(visibilityIds[j]))
                            .setChecked(j == selected);
                }
                applyFilter();
            });
        }
        Spinner filter = view.findViewById(R.id.announcement_admin_filter);
        setSpinner(filter, new String[]{"Tất cả", "Tạm nghỉ", "Bảo trì", "Đổi giờ hoạt động", "Ưu đãi", "Khác", "Đã ẩn"});
        filter.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent, View item, int position, long id) {
                String[] filters = {"", "CLOSED", "MAINTENANCE", "HOURS", "OFFER", "OTHER", "HIDDEN"};
                selectedFilter = filters[position];
                applyFilter();
            }
            @Override public void onNothingSelected(AdapterView<?> parent) { }
        });
        LocaleList vietnamese = LocaleList.forLanguageTags("vi-VN");
        ((EditText) view.findViewById(R.id.announcement_admin_title)).setImeHintLocales(vietnamese);
        ((EditText) view.findViewById(R.id.announcement_admin_body)).setImeHintLocales(vietnamese);
        RecyclerView list = view.findViewById(R.id.announcement_admin_list);
        list.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new AnnouncementAdapter(true, new AnnouncementAdapter.Actions() {
            @Override public void onOpen(DocumentSnapshot item) { showDetails(item); }
            @Override public void onToggleActive(DocumentSnapshot item) { confirmToggleActive(item); }
            @Override public boolean isNew(DocumentSnapshot item) { return false; }
        });
        list.setAdapter(adapter);
        retry.setOnClickListener(v -> attachAnnouncements());
        view.findViewById(R.id.announcement_admin_publish).setOnClickListener(v -> publish(view));
    }

    @Override public void onStart() { super.onStart(); attachAnnouncements(); }
    @Override public void onStop() {
        if (listener != null) listener.remove();
        listener = null;
        super.onStop();
    }

    private void attachAnnouncements() {
        if (!isAdded()) return;
        if (listener != null) listener.remove();
        state.setText("Đang tải thông báo...");
        retry.setVisibility(View.GONE);
        listener = repository.allAnnouncements().addSnapshotListener((snapshot, error) -> {
            if (getView() == null) return;
            if (error != null || snapshot == null) {
                state.setText("Không tải được thông báo.");
                retry.setVisibility(View.VISIBLE);
                return;
            }
            allItems.clear();
            allItems.addAll(snapshot.getDocuments());
            allItems.sort(Comparator.comparingLong(AdminAnnouncementsFragment::createdAt).reversed());
            applyFilter();
            retry.setVisibility(View.GONE);
        });
    }

    private void publish(View root) {
        EditText title = root.findViewById(R.id.announcement_admin_title);
        EditText body = root.findViewById(R.id.announcement_admin_body);
        int checked = ((com.google.android.material.chip.ChipGroup) root.findViewById(R.id.announcement_types)).getCheckedChipId();
        int[] typeIds = {R.id.announcement_type_0, R.id.announcement_type_1, R.id.announcement_type_2, R.id.announcement_type_3, R.id.announcement_type_4};
        int typeIndex = 0;
        for (int i = 0; i < typeIds.length; i++) if (typeIds[i] == checked) typeIndex = i;
        String heading = title.getText().toString().trim();
        String message = body.getText().toString().trim();
        if (heading.isEmpty() || message.isEmpty()) {
            Toast.makeText(requireContext(), "Nhập tiêu đề và nội dung thông báo", Toast.LENGTH_SHORT).show();
            return;
        }
        String[] values = {"CLOSED", "MAINTENANCE", "HOURS", "OFFER", "OTHER"};
        root.findViewById(R.id.announcement_admin_publish).setEnabled(false);
        repository.publish(heading, message, values[typeIndex])
                .addOnCompleteListener(task -> root.findViewById(R.id.announcement_admin_publish).setEnabled(true))
                .addOnSuccessListener(unused -> {
                    if (!isAdded()) return;
                    title.setText(""); body.setText("");
                    if (getView() != null) showForm(false);
                    Toast.makeText(requireContext(), "Đã đăng thông báo", Toast.LENGTH_SHORT).show();
                })
                .addOnFailureListener(error -> showError("Không đăng được thông báo. Kiểm tra kết nối hoặc quyền Admin."));
    }

    private void confirmToggleActive(DocumentSnapshot item) {
        boolean active = Boolean.TRUE.equals(item.getBoolean("active"));
        String action = active ? "Ẩn thông báo này khỏi danh sách thông báo hội viên?"
                : "Hiện lại thông báo này cho hội viên?";
        new AlertDialog.Builder(requireContext()).setMessage(action)
                .setNegativeButton("Hủy", null).setPositiveButton(active ? "Ẩn" : "Hiện lại", (dialog, which) ->
                        repository.setActive(item.getId(), !active)
                                .addOnFailureListener(error -> showError(active
                                        ? "Không ẩn được thông báo" : "Không hiện lại được thông báo")))
                .show();
    }

    private void showDetails(DocumentSnapshot item) {
        AnnouncementDetails.show(requireContext(), item);
    }

    private void showError(String message) {
        if (isAdded()) Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show();
    }

    private void applyFilter() {
        if (adapter == null) return;
        List<DocumentSnapshot> filtered = new ArrayList<>();
        for (DocumentSnapshot item : allItems) {
            boolean hidden = !Boolean.TRUE.equals(item.getBoolean("active"));
            if (visibilityFilter == 1 && hidden || visibilityFilter == 2 && !hidden) continue;
            if (selectedFilter.isEmpty()
                    || "HIDDEN".equals(selectedFilter) && hidden
                    || !"HIDDEN".equals(selectedFilter) && selectedFilter.equals(item.getString("type"))) {
                filtered.add(item);
            }
        }
        adapter.submit(filtered);
        state.setText(filtered.isEmpty() ? (allItems.isEmpty() ? "Chưa có thông báo nào." : "Không có thông báo thuộc loại này.")
                : "Đã đăng " + filtered.size() + " thông báo");
    }

    private void setSpinner(Spinner spinner, String[] choices) {
        ArrayAdapter<String> items = new ArrayAdapter<>(requireContext(),
                android.R.layout.simple_spinner_item, choices);
        items.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinner.setAdapter(items);
    }

    private void showForm(boolean show) {
        editing = show;
        requireView().findViewById(R.id.announcement_form_panel).setVisibility(show ? View.VISIBLE : View.GONE);
        requireView().findViewById(R.id.announcement_list_panel).setVisibility(show ? View.GONE : View.VISIBLE);
    }

    private static long createdAt(DocumentSnapshot item) {
        com.google.firebase.Timestamp timestamp = item.getTimestamp("createdAt");
        return timestamp == null ? 0 : timestamp.toDate().getTime();
    }
}
