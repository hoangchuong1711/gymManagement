package com.example.gymmanagement.ui.checkin;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.widget.EditText;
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
import java.text.SimpleDateFormat;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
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
    private TextView total;

    public AdminTodayFragment() {
        super(R.layout.checkin_admin_today);
    }

    @Override
    public void onViewCreated(View view, Bundle state) {
        notice = view.findViewById(R.id.checkin_today_notice);
        total = view.findViewById(R.id.checkin_today_total);
        TextView date = view.findViewById(R.id.checkin_today_date);
        date.setText(formatDate(new Date(), "dd/MM/yyyy"));
        EditText search = view.findViewById(R.id.checkin_today_search);
        search.setImeHintLocales(new android.os.LocaleList(Locale.forLanguageTag("vi-VN")));
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                adapter.query = normalize(s.toString());
                adapter.filter();
            }
            @Override public void afterTextChanged(Editable s) {}
        });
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
                notice.setVisibility(View.VISIBLE);
                notice.setText("Không tải được check-in hôm nay");
                retry.setVisibility(View.VISIBLE);
                return;
            }
            adapter.setRows(result.getDocuments());
            total.setText(String.valueOf(result.size()));
            notice.setText("Hôm nay chưa có lượt check-in");
            notice.setVisibility(result.isEmpty() ? View.VISIBLE : View.GONE);
        });
        memberListener = repository.members().addSnapshotListener((result, error) -> {
            if (getView() == null || error != null || result == null) return;
            adapter.setMembers(result.getDocuments());
        });
    }

    @Override
    public void onStop() {
        if (checkInListener != null) checkInListener.remove();
        if (memberListener != null) memberListener.remove();
        super.onStop();
    }

    private static String formatDate(Date date, String pattern) {
        SimpleDateFormat format = new SimpleDateFormat(pattern, Locale.forLanguageTag("vi-VN"));
        format.setTimeZone(TimeZone.getTimeZone("Asia/Ho_Chi_Minh"));
        return format.format(date);
    }

    private static String normalize(String value) {
        return Normalizer.normalize(value, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT).replace('đ', 'd').trim();
    }

    private static final class TodayAdapter extends RecyclerView.Adapter<TodayRow> {
        private final List<DocumentSnapshot> allRows = new ArrayList<>();
        private final List<DocumentSnapshot> rows = new ArrayList<>();
        private final Map<String, String> names = new HashMap<>();
        private final Map<String, Integer> visits = new HashMap<>();
        private String query = "";

        void setRows(List<DocumentSnapshot> documents) {
            allRows.clear();
            allRows.addAll(documents);
            allRows.sort((a, b) -> Long.compare(time(a), time(b)));
            visits.clear();
            Map<String, Integer> counts = new HashMap<>();
            for (DocumentSnapshot doc : allRows) {
                String uid = doc.getString("memberId");
                int count = counts.getOrDefault(uid, 0) + 1;
                counts.put(uid, count);
                visits.put(doc.getId(), count);
            }
            allRows.sort((a, b) -> Long.compare(time(b), time(a)));
            filter();
        }

        void setMembers(List<DocumentSnapshot> members) {
            names.clear();
            for (DocumentSnapshot member : members) {
                names.put(member.getId(), member.getString("name"));
            }
            filter();
        }

        private String name(DocumentSnapshot doc) {
            String name = names.get(doc.getString("memberId"));
            if (name == null || name.trim().isEmpty()) name = doc.getString("memberName");
            return name == null || name.trim().isEmpty() ? "Hội viên" : name.trim();
        }

        void filter() {
            rows.clear();
            for (DocumentSnapshot doc : allRows) {
                if (normalize(name(doc)).contains(query)) rows.add(doc);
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
                    .inflate(R.layout.checkin_today_item, parent, false);
            return new TodayRow(view);
        }

        @Override public int getItemCount() { return rows.size(); }

        @Override
        public void onBindViewHolder(TodayRow holder, int position) {
            DocumentSnapshot doc = rows.get(position);
            String name = name(doc);
            holder.title.setText(name);
            String[] words = name.split("\\s+");
            String initials = words.length > 1
                    ? words[words.length - 2].substring(0, 1) : "";
            initials += words[words.length - 1].substring(0, 1);
            holder.avatar.setText(initials.toUpperCase(Locale.forLanguageTag("vi-VN")));
            String packageName = doc.getString("packageName");
            Long days = doc.getLong("remainingDays");
            holder.subtitle.setText((packageName == null ? "Gói tập" : packageName)
                    + (days == null ? "" : " · Còn " + days + " ngày"));
            Timestamp checkedInAt = doc.getTimestamp("checkedInAt");
            holder.time.setText(checkedInAt == null ? "—" : formatDate(checkedInAt.toDate(), "HH:mm"));
            holder.count.setText("Lượt " + visits.getOrDefault(doc.getId(), 1) + "/2");
        }
    }

    private static final class TodayRow extends RecyclerView.ViewHolder {
        final TextView title, subtitle, avatar, time, count;
        TodayRow(View view) {
            super(view);
            title = view.findViewById(R.id.today_name);
            subtitle = view.findViewById(R.id.today_package);
            avatar = view.findViewById(R.id.today_avatar);
            time = view.findViewById(R.id.today_time);
            count = view.findViewById(R.id.today_count);
        }
    }
}
