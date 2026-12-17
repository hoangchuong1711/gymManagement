package com.example.gymmanagement.ui.member;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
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
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public final class CheckInHistoryFragment extends Fragment {
    private final MemberRepository repository = new MemberRepository();
    private final CheckInAdapter adapter = new CheckInAdapter();
    private ListenerRegistration listener;
    private TextView notice;
    private View retry;

    public CheckInHistoryFragment() {
        super(R.layout.checkin_history);
    }

    @Override
    public void onViewCreated(View view, Bundle state) {
        notice = view.findViewById(R.id.checkin_notice);
        retry = view.findViewById(R.id.checkin_retry);
        retry.setOnClickListener(v -> loadHistory());
        view.findViewById(R.id.checkin_back).setOnClickListener(v ->
                ((com.example.gymmanagement.MainActivity) requireActivity()).openMemberHome());
        RecyclerView list = view.findViewById(R.id.checkin_list);
        list.setLayoutManager(new LinearLayoutManager(requireContext()));
        list.setAdapter(adapter);
    }

    @Override
    public void onStart() {
        super.onStart();
        loadHistory();
    }

    private void loadHistory() {
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null) return;
        if (listener != null) listener.remove();
        notice.setText("Đang tải lịch sử check-in...");
        retry.setVisibility(View.GONE);
        listener = repository.checkIns(uid).addSnapshotListener((result, error) -> {
            if (getView() == null) return;
            if (error != null || result == null) {
                notice.setText("Không tải được lịch sử check-in");
                retry.setVisibility(View.VISIBLE);
                return;
            }
            adapter.setRows(result.getDocuments());
            notice.setText(result.isEmpty() ? "Chưa có lượt check-in" : "");
            retry.setVisibility(View.GONE);
        });
    }

    @Override
    public void onStop() {
        if (listener != null) listener.remove();
        super.onStop();
    }

    private static final class CheckInAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
        private final List<Object> rows = new ArrayList<>();
        private final Locale vietnamese = Locale.forLanguageTag("vi-VN");

        void setRows(List<DocumentSnapshot> documents) {
            rows.clear();
            List<DocumentSnapshot> sorted = new ArrayList<>(documents);
            sorted.sort(Comparator.comparingLong((DocumentSnapshot doc) -> {
                Timestamp time = doc.getTimestamp("checkedInAt");
                return time == null ? 0 : time.toDate().getTime();
            }).reversed());
            SimpleDateFormat monthFormat = new SimpleDateFormat("MMMM yyyy", vietnamese);
            String month = "";
            for (DocumentSnapshot doc : sorted) {
                Timestamp time = doc.getTimestamp("checkedInAt");
                if (time == null) continue;
                String currentMonth = monthFormat.format(time.toDate());
                if (!currentMonth.equals(month)) {
                    rows.add(currentMonth);
                    month = currentMonth;
                }
                rows.add(doc);
            }
            notifyDataSetChanged();
        }

        @Override public int getItemViewType(int position) {
            return rows.get(position) instanceof String ? 0 : 1;
        }

        @Override
        public RecyclerView.ViewHolder onCreateViewHolder(ViewGroup parent, int type) {
            LayoutInflater inflater = LayoutInflater.from(parent.getContext());
            if (type == 0) {
                return new MonthRow(inflater.inflate(R.layout.checkin_month, parent, false));
            }
            return new EntryRow(inflater.inflate(R.layout.member_history_item, parent, false));
        }

        @Override public int getItemCount() { return rows.size(); }

        @Override
        public void onBindViewHolder(RecyclerView.ViewHolder holder, int position) {
            Object row = rows.get(position);
            if (row instanceof String) {
                ((MonthRow) holder).title.setText((String) row);
                return;
            }
            DocumentSnapshot doc = (DocumentSnapshot) row;
            Timestamp time = doc.getTimestamp("checkedInAt");
            EntryRow entry = (EntryRow) holder;
            entry.title.setText("Check-in hợp lệ");
            entry.subtitle.setText(time == null ? "" : DateFormat.getDateTimeInstance(
                    DateFormat.SHORT, DateFormat.SHORT, vietnamese).format(time.toDate()));
        }
    }

    private static final class MonthRow extends RecyclerView.ViewHolder {
        final TextView title;
        MonthRow(View view) {
            super(view);
            title = view.findViewById(R.id.checkin_month_title);
        }
    }

    private static final class EntryRow extends RecyclerView.ViewHolder {
        final TextView title, subtitle;
        EntryRow(View view) {
            super(view);
            title = view.findViewById(R.id.history_title);
            subtitle = view.findViewById(R.id.history_subtitle);
        }
    }
}
