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
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.ListenerRegistration;
import java.util.ArrayList;
import java.util.List;

public final class TrainerListFragment extends Fragment {
    private final TrainerRepository repository = new TrainerRepository();
    private final List<DocumentSnapshot> trainers = new ArrayList<>();
    private final TrainerAdapter adapter = new TrainerAdapter();
    private ListenerRegistration listener;
    private TextView notice;

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup parent, Bundle state) {
        View page = inflater.inflate(R.layout.pt_list, parent, false);
        notice = page.findViewById(R.id.pt_notice);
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
            notice.setText(trainers.isEmpty() ? "Chưa có PT. Hãy thêm PT đầu tiên." : trainers.size() + " PT");
            adapter.notifyDataSetChanged();
        });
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
    private final class TrainerAdapter extends RecyclerView.Adapter<Row> {
        @Override
        public Row onCreateViewHolder(ViewGroup parent, int type) {
            return new Row(LayoutInflater.from(parent.getContext()).inflate(R.layout.pt_item, parent, false));
        }
        @Override
        public int getItemCount() {
            return trainers.size();
        }

        @Override
        public void onBindViewHolder(Row row, int position) {
            DocumentSnapshot trainer = trainers.get(position);
            row.name.setText(trainer.getString("name"));
            row.specialty.setText(trainer.getString("specialty"));
            boolean active = Boolean.TRUE.equals(trainer.getBoolean("active"));
            row.status.setText(active ? "Đang làm" : "Đã ẩn");
            row.status.setTextColor(requireContext().getColor(active ? R.color.account_blue : R.color.account_red));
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
