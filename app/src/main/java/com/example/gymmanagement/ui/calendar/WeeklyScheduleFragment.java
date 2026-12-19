package com.example.gymmanagement.ui.calendar;

import android.os.Bundle;
import android.view.View;
import android.widget.*;
import androidx.fragment.app.Fragment;
import androidx.navigation.fragment.NavHostFragment;
import com.example.gymmanagement.MainActivity;
import com.example.gymmanagement.R;
import com.example.gymmanagement.data.repository.PtBookingRepository;
import com.example.gymmanagement.data.repository.WorkoutPlanRepository;
import com.example.gymmanagement.ui.pt.PtSessionActions;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.ListenerRegistration;
import java.text.SimpleDateFormat;
import java.util.*;

/** Weekly overview; existing daily screen owns plan and exercise editing. */
public final class WeeklyScheduleFragment extends Fragment {
    private final Calendar selected = Calendar.getInstance(TimeZone.getTimeZone("Asia/Ho_Chi_Minh"));
    private final List<DocumentSnapshot> bookings = new ArrayList<>(), plans = new ArrayList<>();
    private ListenerRegistration bookingListener, planListener;
    private boolean bookingsReady, plansReady, bookingsFailed, plansFailed;
    private int horizontalPosition, verticalPosition = -1;
    private boolean alignSelected = true;

    public WeeklyScheduleFragment() { super(R.layout.cal_schedule); }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        if (state != null) {
            selected.setTimeInMillis(state.getLong("date"));
            horizontalPosition = state.getInt("horizontal");
            verticalPosition = state.getInt("vertical", -1);
            alignSelected = false;
        }
    }

    @Override public void onViewCreated(View view, Bundle state) {
        view.findViewById(R.id.schedule_back).setOnClickListener(v ->
                ((MainActivity) requireActivity()).openMemberHome());
        view.findViewById(R.id.schedule_month_previous).setOnClickListener(v -> changeMonth(-1));
        view.findViewById(R.id.schedule_month_next).setOnClickListener(v -> changeMonth(1));
        view.findViewById(R.id.schedule_week_previous).setOnClickListener(v -> changeWeek(-1));
        view.findViewById(R.id.schedule_week_next).setOnClickListener(v -> changeWeek(1));
        view.findViewById(R.id.schedule_retry).setOnClickListener(v -> listen());
        LinearLayout hours = view.findViewById(R.id.schedule_hours);
        for (int hour = 7; hour <= 24; hour += hour == 23 ? 1 : 2) {
            TextView label = (TextView) getLayoutInflater().inflate(R.layout.cal_schedule_hour, hours, false);
            label.setText(String.format(Locale.ROOT, "%02d:00", hour));
            if (hour == 23) label.getLayoutParams().height /= 2;
            if (hour == 24) label.getLayoutParams().height = label.getPaddingTop() + Math.round(24 * getResources().getDisplayMetrics().density);
            hours.addView(label);
        }
    }

    @Override public void onStart() { super.onStart(); listen(); }
    @Override public void onStop() {
        if (bookingListener != null) bookingListener.remove();
        if (planListener != null) planListener.remove();
        super.onStop();
    }
    private void rememberScroll() {
        if (getView() == null) return;
        horizontalPosition = getView().findViewById(R.id.schedule_horizontal).getScrollX();
        verticalPosition = getView().findViewById(R.id.schedule_vertical).getScrollY();
    }
    @Override public void onDestroyView() { rememberScroll(); super.onDestroyView(); }
    @Override public void onSaveInstanceState(Bundle state) {
        rememberScroll();
        state.putLong("date", selected.getTimeInMillis());
        state.putInt("horizontal", horizontalPosition);
        state.putInt("vertical", verticalPosition);
        super.onSaveInstanceState(state);
    }

    private void listen() {
        if (bookingListener != null) bookingListener.remove();
        if (planListener != null) planListener.remove();
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null) return;
        bookingsReady = plansReady = bookingsFailed = plansFailed = false;
        render();
        bookingListener = new PtBookingRepository().memberBookings(uid).addSnapshotListener((rows, error) -> {
            if (getView() == null) return;
            bookingsReady = true;
            bookingsFailed = error != null || rows == null;
            bookings.clear();
            if (!bookingsFailed) bookings.addAll(rows.getDocuments());
            render();
        });
        planListener = new WorkoutPlanRepository().plans(uid).addSnapshotListener((rows, error) -> {
            if (getView() == null) return;
            plansReady = true;
            plansFailed = error != null || rows == null;
            plans.clear();
            if (!plansFailed) plans.addAll(rows.getDocuments());
            render();
        });
    }

    private Calendar monday() {
        Calendar start = (Calendar) selected.clone();
        start.add(Calendar.DATE, -(start.get(Calendar.DAY_OF_WEEK) + 5) % 7);
        start.set(Calendar.HOUR_OF_DAY, 0);
        start.set(Calendar.MINUTE, 0);
        start.set(Calendar.SECOND, 0);
        start.set(Calendar.MILLISECOND, 0);
        return start;
    }
    private String format(String pattern, Date value) {
        SimpleDateFormat formatter = new SimpleDateFormat(pattern, Locale.forLanguageTag("vi-VN"));
        formatter.setTimeZone(selected.getTimeZone());
        return formatter.format(value);
    }
    private void changeMonth(int amount) {
        selected.set(Calendar.DAY_OF_MONTH, 1);
        selected.add(Calendar.MONTH, amount);
        alignSelected = true;
        render();
    }
    private void changeWeek(int amount) {
        selected.add(Calendar.DATE, amount * 7);
        alignSelected = true;
        render();
    }
    private void openDay(Calendar date) {
        openDay(date, -1);
    }
    private void openDay(Calendar date, int hour) {
        openDay(date, hour, null);
    }
    private void openDay(Calendar date, int hour, String bookingId) {
        selected.setTimeInMillis(date.getTimeInMillis());
        Bundle args = new Bundle();
        args.putLong("date", date.getTimeInMillis());
        args.putInt("startHour", hour);
        if (bookingId != null) args.putString("bookingId", bookingId);
        NavHostFragment.findNavController(this).navigate(R.id.workout_day_screen, args);
    }

    private void render() {
        View root = getView();
        if (root == null) return;
        if (root.findViewById(R.id.schedule_columns) == null) return;
        HorizontalScrollView scroll = root.findViewById(R.id.schedule_horizontal);
        if (scroll.getChildAt(0).getWidth() > 0) horizontalPosition = scroll.getScrollX();
        Calendar start = monday();
        Calendar end = (Calendar) start.clone();
        end.add(Calendar.DATE, 6);
        ((TextView) root.findViewById(R.id.schedule_month)).setText(format("'Tháng' M, yyyy", selected.getTime()));
        boolean failed = bookingsFailed || plansFailed;
        ((TextView) root.findViewById(R.id.schedule_state)).setText(failed
                ? "Không tải đủ lịch. Hãy thử lại."
                : !bookingsReady || !plansReady ? "Đang tải lịch..."
                : "");
        root.findViewById(R.id.schedule_state).setVisibility(
                failed || !bookingsReady || !plansReady ? View.VISIBLE : View.GONE);
        root.findViewById(R.id.schedule_retry).setVisibility(failed ? View.VISIBLE : View.GONE);
        LinearLayout chips = root.findViewById(R.id.schedule_days);
        LinearLayout columns = root.findViewById(R.id.schedule_columns);
        chips.removeAllViews();
        columns.removeAllViews();
        int selectedIndex = (selected.get(Calendar.DAY_OF_WEEK) + 5) % 7;
        for (int index = 0; index < 7; index++) {
            Calendar day = (Calendar) start.clone();
            day.add(Calendar.DATE, index);
            String date = format("yyyy-MM-dd", day.getTime());
            View dayChip = getLayoutInflater().inflate(R.layout.pt_schedule_day, chips, false);
            TextView chip = dayChip.findViewById(R.id.pt_day_label);
            chip.setText((index == 6 ? "CN" : "T" + (index + 2)) + "\n" + day.get(Calendar.DAY_OF_MONTH));
            chip.setSelected(index == selectedIndex);
            boolean today = date.equals(format("yyyy-MM-dd", new Date()));
            chip.setActivated(today);
            dayChip.findViewById(R.id.pt_today_line).setVisibility(today && index == selectedIndex ? View.VISIBLE : View.INVISIBLE);
            chip.setOnClickListener(v -> {
                selected.setTimeInMillis(day.getTimeInMillis());
                alignSelected = true;
                render();
            });
            chips.addView(dayChip);
            View column = getLayoutInflater().inflate(R.layout.cal_schedule_column, columns, false);
            ((TextView) column.findViewById(R.id.schedule_column_day)).setText(format("EEEE · dd/MM", day.getTime()));
            column.findViewById(R.id.schedule_column_day).setOnClickListener(v -> openDay(day));
            LinearLayout lines = column.findViewById(R.id.schedule_column_lines);
            for (int hour = 7; hour < 24; hour += 2) {
                View line = getLayoutInflater().inflate(R.layout.cal_schedule_line, lines, false);
                line.setOnClickListener(v -> openDay(day));
                if (hour == 23) line.getLayoutParams().height /= 2;
                lines.addView(line);
            }
            FrameLayout grid = column.findViewById(R.id.schedule_column_grid);
            for (DocumentSnapshot booking : bookings) {
                if ("CANCELLED".equals(booking.getString("status")) || booking.getTimestamp("startsAt") == null) continue;
                Date at = booking.getTimestamp("startsAt").toDate();
                if (!date.equals(format("yyyy-MM-dd", at))) continue;
                Date until = booking.getTimestamp("endsAt") == null
                        ? new Date(at.getTime() + 5_400_000L) : booking.getTimestamp("endsAt").toDate();
                View event = getLayoutInflater().inflate(R.layout.cal_schedule_event, grid, false);
                ((TextView) event.findViewById(R.id.cal_pt_start)).setText(format("HH:mm", at) + " – " + format("HH:mm", until));
                ((TextView) event.findViewById(R.id.cal_pt_name)).setText("HLV " + booking.getString("trainerName"));
                ((TextView) event.findViewById(R.id.cal_pt_status)).setText(until.getTime() <= System.currentTimeMillis() ? "Đã qua · đã trừ lượt" : "Đã đặt lịch");
                PtSessionActions.bindCancel(this, event.findViewById(R.id.cal_pt_cancel), booking);
                // XML defines the hourly scale; only time-dependent placement is calculated here.
                FrameLayout.LayoutParams params = (FrameLayout.LayoutParams) event.getLayoutParams();
                int hourHeight = lines.getChildAt(0).getLayoutParams().height / 2;
                params.topMargin = Math.round(((at.getTime() - day.getTimeInMillis()) / 3_600_000f - 7) * hourHeight);
                params.height = Math.max(1, Math.round((until.getTime() - at.getTime()) / 3_600_000f * hourHeight));
                grid.addView(event, params);
                event.setOnClickListener(v -> openDay(day, -1, booking.getId()));
            }
            columns.addView(column);
        }
        int columnWidth = columns.getChildAt(0).getLayoutParams().width;
        // Extra trailing room lets Sunday, too, be aligned at the left edge.
        columns.setPadding(0, 0, Math.max(0, scroll.getWidth() - columnWidth), 0);
        int targetX = alignSelected ? selectedIndex * columnWidth : horizontalPosition;
        horizontalPosition = targetX;
        alignSelected = false;
        scroll.post(() -> { if (getView() == root) scroll.scrollTo(targetX, 0); });
        if (verticalPosition < 0) {
            verticalPosition = 0;
            ScrollView vertical = root.findViewById(R.id.schedule_vertical);
            vertical.post(() -> { if (getView() == root) vertical.scrollTo(0, verticalPosition); });
        } else {
            ScrollView vertical = root.findViewById(R.id.schedule_vertical);
            if (vertical.getScrollY() == 0)
                vertical.post(() -> { if (getView() == root) vertical.scrollTo(0, verticalPosition); });
        }
    }
}
