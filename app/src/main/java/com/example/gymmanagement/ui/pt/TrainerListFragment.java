package com.example.gymmanagement.ui.pt;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.fragment.app.Fragment;
import androidx.navigation.fragment.NavHostFragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.example.gymmanagement.R;
import com.example.gymmanagement.data.repository.TrainerRepository;
import com.google.android.material.chip.Chip;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.ListenerRegistration;
import java.util.ArrayList;
import java.util.List;

public final class TrainerListFragment extends Fragment {
    private final TrainerRepository repository = new TrainerRepository();
    private final List<DocumentSnapshot> trainers = new ArrayList<>();
    private final List<DocumentSnapshot> visibleTrainers = new ArrayList<>();
    private final TrainerAdapter adapter = new TrainerAdapter();
    private ListenerRegistration listener;
    private TextView notice;
    private int filterIndex;
    private String search = "";

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup parent, Bundle state) {
        View page = inflater.inflate(R.layout.pt_list, parent, false);
        page.findViewById(R.id.pt_list_back).setOnClickListener(v ->
                ((com.example.gymmanagement.MainActivity) requireActivity()).openAdminHome());
        notice = page.findViewById(R.id.pt_notice);
        android.widget.EditText searchField = page.findViewById(R.id.pt_search);
        searchField.setText(search);
        searchField.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                search = s.toString();
                applyFilter();
            }
            public void afterTextChanged(android.text.Editable s) {}
        });
        int[] filterIds = {R.id.pt_filter_all, R.id.pt_filter_active, R.id.pt_filter_hidden};
        for (int i = 0; i < filterIds.length; i++) {
            final int selected = i;
            Chip chip = page.findViewById(filterIds[i]);
            chip.setChecked(i == filterIndex);
            chip.setOnClickListener(v -> {
                filterIndex = selected;
                for (int j = 0; j < filterIds.length; j++) {
                    ((Chip) page.findViewById(filterIds[j])).setChecked(j == selected);
                }
                applyFilter();
            });
        }
        RecyclerView list = page.findViewById(R.id.pt_list);
        list.setLayoutManager(new LinearLayoutManager(requireContext()));
        list.setAdapter(adapter);
        page.findViewById(R.id.pt_add).setOnClickListener(v -> open(null));
        return page;
    }
    @Override
    public void onStart() {
        super.onStart();
        listener = repository.list(false).addSnapshotListener((result, error) -> {
            if (!isAdded() || notice == null) {
                return;
            }
            if (error != null) {
                notice.setText("Không tải được danh sách PT");
                return;
            }
            trainers.clear();
            if (result != null) {
                trainers.addAll(result.getDocuments());
            }
            applyFilter();
        });
    }

    private void applyFilter() {
        visibleTrainers.clear();
        for (DocumentSnapshot trainer : trainers) {
            boolean active = Boolean.TRUE.equals(trainer.getBoolean("active"));
            if (filterIndex == 1 && !active || filterIndex == 2 && active) continue;
            if (!normalize(trainer.getString("name") + " " + trainer.getString("specialty"))
                    .contains(normalize(search))) continue;
            visibleTrainers.add(trainer);
        }
        notice.setText(visibleTrainers.isEmpty()
                ? trainers.isEmpty() ? "Chưa có PT. Hãy thêm PT đầu tiên." : "Không có PT phù hợp."
                : visibleTrainers.size() + " huấn luyện viên");
        adapter.notifyDataSetChanged();
    }
    @Override
    public void onStop() {
        if (listener != null) {
            listener.remove();
        }
        super.onStop();
    }
    private void open(String id) {
        Bundle args = new Bundle();
        if (id != null) {
            args.putString("trainerId", id);
        }
        NavHostFragment.findNavController(this).navigate(R.id.pt_form_screen, args);
    }

    private static String normalize(String text) {
        return java.text.Normalizer.normalize(text, java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").replace('đ', 'd').replace('Đ', 'D')
                .toLowerCase(java.util.Locale.ROOT).trim();
    }

    private void showProfile(DocumentSnapshot trainer) {
        View profile = getLayoutInflater().inflate(R.layout.pt_trainer_profile_dialog, null);
        int[] ids = {R.id.trainer_profile_name, R.id.trainer_profile_phone,
                R.id.trainer_profile_specialty, R.id.trainer_profile_notes};
        String[] fields = {"name", "phone", "specialty", "description"};
        for (int i = 0; i < ids.length; i++) {
            String value = trainer.getString(fields[i]);
            ((TextView) profile.findViewById(ids[i])).setText(
                    value == null || value.isBlank() ? "Chưa cập nhật" : value);
        }
        androidx.appcompat.app.AlertDialog dialog = new androidx.appcompat.app.AlertDialog.Builder(requireContext())
                .setView(profile).create();
        dialog.show();
        if (dialog.getWindow() != null) dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        profile.findViewById(R.id.trainer_profile_close).setOnClickListener(v -> dialog.dismiss());
    }

    private void toggleTrainer(DocumentSnapshot trainer, View button) {
        boolean active = Boolean.TRUE.equals(trainer.getBoolean("active"));
        button.setEnabled(false);
        repository.get(trainer.getId()).update("active", !active).addOnCompleteListener(task -> {
            button.setEnabled(true);
            if (!isAdded()) return;
            android.widget.Toast.makeText(requireContext(), task.isSuccessful()
                    ? active ? "Đã ẩn PT" : "Đã hiện lại PT"
                    : "Không cập nhật được PT. Vui lòng thử lại.", android.widget.Toast.LENGTH_SHORT).show();
        });
    }
    private final class TrainerAdapter extends RecyclerView.Adapter<Row> {
        @Override
        public Row onCreateViewHolder(ViewGroup parent, int type) {
            return new Row(LayoutInflater.from(parent.getContext()).inflate(R.layout.pt_item, parent, false));
        }
        @Override
        public int getItemCount() {
            return visibleTrainers.size();
        }

        @Override
        public void onBindViewHolder(Row row, int position) {
            DocumentSnapshot trainer = visibleTrainers.get(position);
            row.name.setText(trainer.getString("name"));
            String name = trainer.getString("name");
            String[] words = name == null || name.isBlank() ? new String[0] : name.trim().split("\\s+");
            StringBuilder initials = new StringBuilder();
            for (int i = Math.max(0, words.length - 2); i < words.length; i++) {
                initials.appendCodePoint(words[i].codePointAt(0));
            }
            ((TextView) row.itemView.findViewById(R.id.pt_initials))
                    .setText(initials.toString().toUpperCase(java.util.Locale.forLanguageTag("vi-VN")));
            row.specialty.setText(trainer.getString("specialty"));
            boolean active = Boolean.TRUE.equals(trainer.getBoolean("active"));
            row.status.setText(active ? "Đang làm" : "Đã ẩn");
            row.status.setSelected(active);
            row.itemView.findViewById(R.id.pt_view).setOnClickListener(v -> showProfile(trainer));
            row.itemView.findViewById(R.id.pt_edit).setOnClickListener(v -> open(trainer.getId()));
            ((TextView) row.itemView.findViewById(R.id.pt_toggle)).setText(active ? "Ẩn PT" : "Hiện PT");
            row.itemView.findViewById(R.id.pt_toggle).setOnClickListener(v -> toggleTrainer(trainer, v));
            row.itemView.setOnClickListener(v -> open(trainer.getId()));
        }
    }
    private static final class Row extends RecyclerView.ViewHolder {
        final TextView name, specialty, status;
        Row(View view) {
            super(view);
            name = view.findViewById(R.id.pt_name);
            specialty = view.findViewById(R.id.pt_specialty);
            status = view.findViewById(R.id.pt_status);
        }
    }
}
