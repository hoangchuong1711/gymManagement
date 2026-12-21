package com.example.gymmanagement.ui.home;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import com.example.gymmanagement.R;
import com.example.gymmanagement.data.repository.MemberRepository;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import java.text.NumberFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

/** Binds live admin statistics to the XML dashboard. */
final class AdminOverview {
    private final View root;
    private final List<ListenerRegistration> listeners = new ArrayList<>();
    private final Locale locale = Locale.forLanguageTag("vi-VN");
    private final TimeZone zone = TimeZone.getTimeZone("Asia/Ho_Chi_Minh");

    AdminOverview(View root) {
        this.root = root;
    }

    void start() {
        Calendar day = Calendar.getInstance(zone);
        text(R.id.admin_overview_date, format("EEEE, dd/MM/yyyy", day.getTime()));
        int currentWeek = (day.get(Calendar.DAY_OF_MONTH) - 1) / 7;
        int weekCount = (day.getActualMaximum(Calendar.DAY_OF_MONTH) + 6) / 7;
        day.set(Calendar.HOUR_OF_DAY, 0);
        day.set(Calendar.MINUTE, 0);
        day.set(Calendar.SECOND, 0);
        day.set(Calendar.MILLISECOND, 0);
        Timestamp today = new Timestamp(day.getTime());
        day.add(Calendar.DAY_OF_MONTH, 1);
        Timestamp tomorrow = new Timestamp(day.getTime());
        day.add(Calendar.DAY_OF_MONTH, -1);
        day.set(Calendar.DAY_OF_MONTH, 1);
        Timestamp monthStart = new Timestamp(day.getTime());
        day.add(Calendar.MONTH, 1);
        Timestamp monthEnd = new Timestamp(day.getTime());
        MemberRepository repository = new MemberRepository();
        listeners.add(repository.members().addSnapshotListener((rows, error) -> {
            if (error != null || rows == null) {
                text(R.id.admin_total_members, "—");
                text(R.id.admin_new_members, "—");
                return;
            }
            int added = 0;
            for (DocumentSnapshot row : rows) {
                Timestamp created = row.getTimestamp("createdAt");
                if (created != null && created.compareTo(monthStart) >= 0
                        && created.compareTo(monthEnd) < 0) added++;
            }
            text(R.id.admin_total_members, String.valueOf(rows.size()));
            text(R.id.admin_new_members, "+" + added);
        }));
        listeners.add(repository.checkInsBetween(today, tomorrow).addSnapshotListener((rows, error) -> {
            ViewGroup list = root.findViewById(R.id.admin_recent_list);
            list.removeAllViews();
            text(R.id.admin_today_visits, rows == null || error != null ? "—" : String.valueOf(rows.size()));
            text(R.id.admin_recent_state, error != null ? "Không tải được lượt vào"
                    : rows == null || rows.isEmpty() ? "Chưa có lượt vào hôm nay" : "");
            root.findViewById(R.id.admin_recent_state).setVisibility(rows != null && !rows.isEmpty() && error == null ? View.GONE : View.VISIBLE);
            if (error != null || rows == null) return;
            List<DocumentSnapshot> visits = new ArrayList<>(rows.getDocuments());
            visits.sort((a, b) -> b.getTimestamp("checkedInAt").compareTo(a.getTimestamp("checkedInAt")));
            for (int i = 0; i < Math.min(3, visits.size()); i++) {
                DocumentSnapshot visit = visits.get(i);
                View item = LayoutInflater.from(root.getContext()).inflate(R.layout.admin_recent_checkin, list, false);
                ((TextView) item.findViewById(R.id.admin_visit_name)).setText(visit.getString("memberName"));
                ((TextView) item.findViewById(R.id.admin_visit_time)).setText(format("HH:mm", visit.getTimestamp("checkedInAt").toDate()));
                list.addView(item);
            }
        }));
        listeners.add(FirebaseFirestore.getInstance().collection("purchases")
                .whereGreaterThanOrEqualTo("purchasedAt", monthStart)
                .whereLessThan("purchasedAt", monthEnd)
                .addSnapshotListener((rows, error) -> {
                    long total = 0;
                    long[] weeks = new long[5];
                    if (error == null && rows != null) for (DocumentSnapshot row : rows) {
                        Number price = (Number) row.get("priceVnd");
                        Timestamp purchased = row.getTimestamp("purchasedAt");
                        if (price == null || purchased == null) continue;
                        Calendar date = Calendar.getInstance(zone);
                        date.setTime(purchased.toDate());
                        weeks[(date.get(Calendar.DAY_OF_MONTH) - 1) / 7] += price.longValue();
                        total += price.longValue();
                    }
                    String amount = error != null || rows == null ? "—"
                            : NumberFormat.getNumberInstance(locale).format(total) + " đ";
                    boolean available = rows != null && error == null;
                    text(R.id.admin_revenue_total, amount);
                    long maximum = 1;
                    for (long value : weeks) maximum = Math.max(maximum, value);
                    int[] ids = {R.id.admin_bar_0, R.id.admin_bar_1, R.id.admin_bar_2, R.id.admin_bar_3, R.id.admin_bar_4};
                    ViewGroup columns = root.findViewById(R.id.admin_weeks);
                    for (int i = 0; i < ids.length; i++) {
                        int week = i;
                        View column = columns.getChildAt(i);
                        column.setVisibility(i < weekCount ? View.VISIBLE : View.GONE);
                        String value = "Tuần " + (week + 1) + "  ·  "
                                + NumberFormat.getNumberInstance(locale).format(weeks[i]) + " đ";
                        column.setContentDescription(available ? value : null);
                        column.setOnClickListener(v -> selectWeek(columns, week, value));
                        column.setEnabled(available);
                        if (available && week == currentWeek) selectWeek(columns, week, value);
                        View bar = root.findViewById(ids[i]);
                        float fraction = (float) weeks[i] / maximum;

                        bar.post(() -> {
                            bar.setPivotY(bar.getHeight());
                            bar.animate().scaleY(fraction).setDuration(350).start();
                        });
                    }
                    if (!available) text(R.id.admin_week_amount, "Không tải được doanh thu");
                }));
    }

    private void selectWeek(ViewGroup columns, int week, String value) {
        text(R.id.admin_week_amount, value);
        for (int i = 0; i < columns.getChildCount(); i++) {
            columns.getChildAt(i).setSelected(i == week);
        }
    }

    void stop() {
        for (ListenerRegistration listener : listeners) listener.remove();
        listeners.clear();
    }

    private void text(int id, String value) {
        ((TextView) root.findViewById(id)).setText(value);
    }

    private String format(String pattern, Date date) {
        SimpleDateFormat formatter = new SimpleDateFormat(pattern, locale);
        formatter.setTimeZone(zone);
        return formatter.format(date);
    }
}
