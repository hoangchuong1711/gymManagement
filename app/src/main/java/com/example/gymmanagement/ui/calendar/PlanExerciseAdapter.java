package com.example.gymmanagement.ui.calendar;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.RecyclerView;
import com.example.gymmanagement.R;
import com.example.gymmanagement.data.repository.WorkoutPlanRepository;
import com.google.firebase.firestore.DocumentSnapshot;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.InputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.function.Consumer;

/** Drag is started only from the muscle badge; tapping the row still edits the exercise. */
final class PlanExerciseAdapter extends RecyclerView.Adapter<PlanExerciseAdapter.Row> {
    private final List<DocumentSnapshot> items = new ArrayList<>();
    private final Map<String, JSONObject> library = new HashMap<>();
    private final WorkoutPlanRepository repository;
    private final String planId;
    private final Consumer<DocumentSnapshot> edit;
    private final ItemTouchHelper touchHelper;
    private List<DocumentSnapshot> pending, beforeDrag;
    private boolean dragging, saving, moved;

    PlanExerciseAdapter(Context context, String planId, WorkoutPlanRepository repository,
                        Consumer<DocumentSnapshot> edit) {
        this.planId = planId;
        this.repository = repository;
        this.edit = edit;
        try (InputStream input = context.getAssets().open("exercise_library.json");
             ByteArrayOutputStream bytes = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[4096];
            int count;
            while ((count = input.read(buffer)) != -1) bytes.write(buffer, 0, count);
            JSONArray array = new JSONArray(bytes.toString(StandardCharsets.UTF_8.name()));
            for (int i = 0; i < array.length(); i++) {
                JSONObject entry = array.getJSONObject(i);
                library.put(entry.getString("name"), entry);
            }
        } catch (Exception error) {
            android.util.Log.w("PlanExerciseAdapter", "Cannot load exercise descriptions", error);
        }
        touchHelper = new ItemTouchHelper(new ItemTouchHelper.SimpleCallback(
                ItemTouchHelper.UP | ItemTouchHelper.DOWN, 0) {
            @Override public boolean isLongPressDragEnabled() { return false; }
            @Override public boolean isItemViewSwipeEnabled() { return false; }
            @Override public boolean onMove(RecyclerView list, RecyclerView.ViewHolder source,
                                            RecyclerView.ViewHolder target) {
                int from = source.getBindingAdapterPosition(), to = target.getBindingAdapterPosition();
                if (from == RecyclerView.NO_POSITION || to == RecyclerView.NO_POSITION) return false;
                DocumentSnapshot item = items.remove(from);
                items.add(to, item);
                notifyItemMoved(from, to);
                moved = true;
                return true;
            }
            @Override public void onSwiped(RecyclerView.ViewHolder holder, int direction) {}
            @Override public void clearView(RecyclerView list, RecyclerView.ViewHolder holder) {
                super.clearView(list, holder);
                if (!dragging) return;
                dragging = false;
                if (moved) saveOrder(list.getContext());
                else applyPending();
            }
        });
    }

    void attach(RecyclerView list) { touchHelper.attachToRecyclerView(list); }

    void submit(List<DocumentSnapshot> rows) {
        if (dragging || saving) {
            pending = new ArrayList<>(rows);
            return;
        }
        items.clear();
        items.addAll(rows);
        items.sort(Comparator.comparingLong((DocumentSnapshot d) -> {
            Long order = d.getLong("sortOrder");
            return order == null ? Long.MAX_VALUE : order;
        }).thenComparingLong(d -> d.getTimestamp("createdAt") == null ? Long.MAX_VALUE
                : d.getTimestamp("createdAt").toDate().getTime()).thenComparing(DocumentSnapshot::getId));
        notifyDataSetChanged();
    }

    private void applyPending() {
        if (pending == null) return;
        List<DocumentSnapshot> rows = pending;
        pending = null;
        submit(rows);
    }

    private void saveOrder(Context context) {
        saving = true;
        List<String> ids = new ArrayList<>();
        for (DocumentSnapshot item : items) ids.add(item.getId());
        repository.reorderExercises(planId, ids).addOnCompleteListener(task -> {
            saving = false;
            if (!task.isSuccessful()) {
                items.clear();
                items.addAll(beforeDrag);
                notifyDataSetChanged();
                Toast.makeText(context, "Không lưu được thứ tự. Vui lòng thử lại.", Toast.LENGTH_SHORT).show();
            }
            applyPending();
        });
    }

    @Override public Row onCreateViewHolder(ViewGroup parent, int type) {
        return new Row(LayoutInflater.from(parent.getContext())
                .inflate(R.layout.cal_exercise_item, parent, false));
    }
    @Override public int getItemCount() { return items.size(); }
    @Override public void onBindViewHolder(Row row, int position) {
        DocumentSnapshot item = items.get(position);
        String name = item.getString("name");
        JSONObject metadata = library.get(name);
        row.name.setText(name);
        row.group.setText(metadata == null ? "KHÁC"
                : metadata.optString("group").toUpperCase(Locale.forLanguageTag("vi-VN")));
        row.detail.setText(metadata == null ? "Bài tập cá nhân" : metadata.optString("detail"));
        row.sets.setText(item.getLong("sets") + " hiệp");
        row.reps.setText(item.getLong("reps") + " lần");
        row.itemView.setOnClickListener(v -> { if (!dragging && !saving) edit.accept(item); });
        row.group.setOnLongClickListener(v -> {
            if (saving || row.getBindingAdapterPosition() == RecyclerView.NO_POSITION) return false;
            beforeDrag = new ArrayList<>(items);
            dragging = true;
            moved = false;
            touchHelper.startDrag(row);
            return true;
        });
    }

    static final class Row extends RecyclerView.ViewHolder {
        final TextView group, name, detail, sets, reps;
        Row(View view) {
            super(view);
            group = view.findViewById(R.id.cal_exercise_group);
            name = view.findViewById(R.id.cal_exercise_name);
            detail = view.findViewById(R.id.cal_exercise_detail);
            sets = view.findViewById(R.id.cal_exercise_sets);
            reps = view.findViewById(R.id.cal_exercise_reps);
        }
    }
}
