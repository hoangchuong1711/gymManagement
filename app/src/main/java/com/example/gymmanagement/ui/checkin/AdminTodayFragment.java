package com.example.gymmanagement.ui.checkin;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.activity.OnBackPressedCallback;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.example.gymmanagement.R;
import com.example.gymmanagement.MainActivity;
import com.example.gymmanagement.data.repository.MemberRepository;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.ListenerRegistration;
import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;

public final class AdminTodayFragment extends Fragment {
    private final MemberRepository repository = new MemberRepository();
    private final TodayAdapter adapter = new TodayAdapter();
    private ListenerRegistration checkInListener;
    private ListenerRegistration memberListener;
    private TextView notice;
    private View retry;

    public AdminTodayFragment() {
        super(R.layout.checkin_admin_today);
    }

    @Override
    public void onViewCreated(View view, Bundle state) {
        notice = view.findViewById(R.id.checkin_today_notice);
        retry = view.findViewById(R.id.checkin_today_retry);
        retry.setOnClickListener(v -> loadCheckIns());
        view.findViewById(R.id.checkin_today_back).setOnClickListener(v ->
                ((MainActivity) requireActivity()).openAdminHome());
        requireActivity().getOnBackPressedDispatcher().addCallback(getViewLifecycleOwner(),
                new OnBackPressedCallback(true) {
                    @Override public void handleOnBackPressed() {
                        ((MainActivity) requireActivity()).openAdminHome();
                    }
                });
        RecyclerView list = view.findViewById(R.id.checkin_today_list);
        list.setLayoutManager(new LinearLayoutManager(requireContext()));
        list.setAdapter(adapter);
    }

    @Override
    public void onStart() {
        super.onStart();
        loadCheckIns();
        memberListener = repository.members().addSnapshotListener((result, error) -> {
            if (getView() == null || error != null || result == null) return;
            adapter.setMembers(result.getDocuments());
        });
    }

    private void loadCheckIns() {
        if (checkInListener != null) checkInListener.remove();
        notice.setText("Đang tải check-in hôm nay...");
        retry.setVisibility(View.GONE);
        Calendar day = Calendar.getInstance();
        day.setTimeZone(TimeZone.getTimeZone("Asia/Ho_Chi_Minh"));
        day.set(Calendar.HOUR_OF_DAY, 0);
        day.set(Calendar.MINUTE, 0);
        day.set(Calendar.SECOND, 0);
        day.set(Calendar.MILLISECOND, 0);
        Timestamp start = new Timestamp(day.getTime());
        day.add(Calendar.DAY_OF_MONTH, 1);
        Timestamp end = new Timestamp(day.getTime());
        checkInListener = repository.checkInsBetween(start, end).addSnapshotListener((result, error) -> {
            if (getView() == null) return;
            if (error != null || result == null) {
                notice.setText("Không tải được check-in hôm nay");
                retry.setVisibility(View.VISIBLE);
                return;
            }
            adapter.setRows(result.getDocuments());
            notice.setText(result.isEmpty() ? "Hôm nay chưa có lượt check-in"
                    : result.size() + " lượt check-in hôm nay");
            retry.setVisibility(View.GONE);
        });
    }

    @Override
    public void onStop() {
        if (checkInListener != null) checkInListener.remove();
        if (memberListener != null) memberListener.remove();
        super.onStop();
    }

    private static final class TodayAdapter extends RecyclerView.Adapter<TodayRow> {
        private final List<DocumentSnapshot> rows = new ArrayList<>();
        private final Map<String, String> names = new HashMap<>();

        void setRows(List<DocumentSnapshot> documents) {
            rows.clear();
            rows.addAll(documents);
            rows.sort((a, b) -> Long.compare(time(b), time(a)));
            notifyDataSetChanged();
        }

        void setMembers(List<DocumentSnapshot> members) {
            names.clear();
            for (DocumentSnapshot member : members) {
                names.put(member.getId(), member.getString("name"));
            }
            notifyDataSetChanged();
        }

        private long time(DocumentSnapshot doc) {
            Timestamp value = doc.getTimestamp("checkedInAt");
            return value == null ? 0 : value.toDate().getTime();
        }

        @Override
        public TodayRow onCreateViewHolder(ViewGroup parent, int type) {
            View view = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.member_history_item, parent, false);
            return new TodayRow(view);
        }

        @Override public int getItemCount() { return rows.size(); }

        @Override
        public void onBindViewHolder(TodayRow holder, int position) {
            DocumentSnapshot doc = rows.get(position);
            String uid = doc.getString("memberId");
            holder.title.setText(names.getOrDefault(uid, "Hội viên"));
            Timestamp checkedInAt = doc.getTimestamp("checkedInAt");
            holder.subtitle.setText(checkedInAt == null ? "" : DateFormat.getTimeInstance(
                    DateFormat.SHORT, Locale.forLanguageTag("vi-VN"))
                    .format(checkedInAt.toDate()));
        }
    }

    private static final class TodayRow extends RecyclerView.ViewHolder {
        final TextView title, subtitle;
        TodayRow(View view) {
            super(view);
            title = view.findViewById(R.id.history_title);
            subtitle = view.findViewById(R.id.history_subtitle);
        }
    }
}
