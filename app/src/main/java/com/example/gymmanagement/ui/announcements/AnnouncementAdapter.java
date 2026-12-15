package com.example.gymmanagement.ui.announcements;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.example.gymmanagement.R;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentSnapshot;
import java.text.DateFormat;
import java.util.ArrayList;
import java.util.List;

final class AnnouncementAdapter extends RecyclerView.Adapter<AnnouncementAdapter.Row> {
    interface Actions {
        void onOpen(DocumentSnapshot announcement);
        void onToggleActive(DocumentSnapshot announcement);
        boolean isNew(DocumentSnapshot announcement);
    }

    private final boolean admin;
    private final Actions actions;
    private final List<DocumentSnapshot> items = new ArrayList<>();

    AnnouncementAdapter(boolean admin, Actions actions) {
        this.admin = admin;
        this.actions = actions;
    }

    void submit(List<DocumentSnapshot> values) {
        items.clear();
        items.addAll(values);
        notifyDataSetChanged();
    }

    @NonNull @Override public Row onCreateViewHolder(@NonNull ViewGroup parent, int type) {
        int layout = admin ? R.layout.announcement_admin_item : R.layout.announcement_member_item;
        return new Row(LayoutInflater.from(parent.getContext()).inflate(layout, parent, false));
    }

    @Override public void onBindViewHolder(@NonNull Row row, int position) {
        DocumentSnapshot item = items.get(position);
        String title = item.getString("title");
        String body = item.getString("body");
        Timestamp created = item.getTimestamp("createdAt");
        String time = created == null ? "Đang cập nhật thời gian"
                : DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
                .format(created.toDate());
        row.title.setText(title == null ? "Thông báo" : title);
        row.meta.setText(time + (admin && !Boolean.TRUE.equals(item.getBoolean("active")) ? " · Đã ẩn" : ""));
        row.body.setText(body == null ? "" : body);
        if (admin) {
            TextView action = row.itemView.findViewById(R.id.announcement_item_action);
            boolean active = Boolean.TRUE.equals(item.getBoolean("active"));
            action.setVisibility(View.VISIBLE);
            action.setText(active ? "Ẩn thông báo" : "Hiện lại thông báo");
            action.setTextColor(row.itemView.getContext().getColor(
                    active ? R.color.account_red : R.color.account_blue));
            action.setOnClickListener(v -> actions.onToggleActive(item));
            row.itemView.setOnClickListener(v -> actions.onOpen(item));
        } else {
            TextView badge = row.itemView.findViewById(R.id.announcement_member_new);
            badge.setVisibility(actions.isNew(item) ? View.VISIBLE : View.GONE);
            row.itemView.setOnClickListener(v -> actions.onOpen(item));
        }
    }

    @Override public int getItemCount() { return items.size(); }

    static final class Row extends RecyclerView.ViewHolder {
        final TextView title, meta, body;
        Row(View view) {
            super(view);
            if (view.findViewById(R.id.announcement_item_title) != null) {
                title = view.findViewById(R.id.announcement_item_title);
                meta = view.findViewById(R.id.announcement_item_meta);
                body = view.findViewById(R.id.announcement_item_body);
            } else {
                title = view.findViewById(R.id.announcement_member_title);
                meta = view.findViewById(R.id.announcement_member_meta);
                body = view.findViewById(R.id.announcement_member_body);
            }
        }
    }
}
