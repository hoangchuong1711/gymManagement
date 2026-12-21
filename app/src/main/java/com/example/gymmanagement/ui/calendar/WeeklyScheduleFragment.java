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
    private boolean alignSelected = true, gridMode;

    public WeeklyScheduleFragment() { super(R.layout.cal_schedule); }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        if (state != null) {
            selected.setTimeInMillis(state.getLong("date"));
            horizontalPosition = state.getInt("horizontal");
            verticalPosition = state.getInt("vertical", -1);
            gridMode = state.getBoolean("gridMode");
            alignSelected = !gridMode;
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
        view.findViewById(R.id.cal_new_plan).setOnClickListener(v -> openPlanEditor(selected));
        com.google.android.material.button.MaterialButtonToggleGroup modes = view.findViewById(R.id.cal_modes);
        modes.check(gridMode ? R.id.cal_grid_mode : R.id.cal_list_mode);
        modes.addOnButtonCheckedListener((group, id, checked) -> {
            if (!checked || gridMode == (id == R.id.cal_grid_mode)) return;
            rememberScroll();
            gridMode = id == R.id.cal_grid_mode;
            render();
        });
        HorizontalScrollView header = view.findViewById(R.id.cal_header_scroll);
        HorizontalScrollView grid = view.findViewById(R.id.schedule_horizontal);
        header.setOnScrollChangeListener((v, x, y, oldX, oldY) -> grid.scrollTo(x, 0));
        grid.setOnScrollChangeListener((v, x, y, oldX, oldY) -> {
            horizontalPosition = x;
            header.scrollTo(x, 0);
        });
        grid.addOnLayoutChangeListener((v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
            // Let Sunday align at the left edge on either strip.
            int trailing = Math.max(0, right - left - getResources().getDimensionPixelSize(R.dimen.cal_day_width));
            grid.getChildAt(0).setPadding(0, 0, trailing, 0);
            header.getChildAt(0).setPadding(0, 0, trailing, 0);
        });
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
        if (getView() == null || !gridMode) return;
        horizontalPosition = getView().findViewById(R.id.schedule_horizontal).getScrollX();
        verticalPosition = getView().findViewById(R.id.schedule_vertical).getScrollY();
    }
    @Override public void onDestroyView() { rememberScroll(); super.onDestroyView(); }
    @Override public void onSaveInstanceState(Bundle state) {
        rememberScroll();
        state.putLong("date", selected.getTimeInMillis());
        state.putBoolean("gridMode", gridMode);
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
    private void openPlanEditor(Calendar date) {
        Bundle args = new Bundle();
        args.putLong("date", date.getTimeInMillis());
        args.putBoolean("newPlan", true);
        NavHostFragment.findNavController(this).navigate(R.id.workout_day_screen, args);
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

        Calendar start = monday();
        Map<String, List<String>> titles = new HashMap<>();
        for (DocumentSnapshot plan : plans) {
            String title = plan.getString("title");
            titles.computeIfAbsent(plan.getString("dateKey"), key -> new ArrayList<>())
                    .add(title == null || title.trim().isEmpty() ? "Tập cá nhân" : title);
        }
        Map<String, List<DocumentSnapshot>> byDate = new HashMap<>();
        for (DocumentSnapshot booking : bookings) {
            if ("CANCELLED".equals(booking.getString("status")) || booking.getTimestamp("startsAt") == null) continue;
            String date = format("yyyy-MM-dd", booking.getTimestamp("startsAt").toDate());
            byDate.computeIfAbsent(date, key -> new ArrayList<>()).add(booking);
        }
        LinearLayout agenda = root.findViewById(R.id.cal_agenda);
        agenda.removeAllViews();
        root.findViewById(R.id.cal_agenda_scroll).setVisibility(gridMode ? View.GONE : View.VISIBLE);
        root.findViewById(R.id.cal_header_scroll).setVisibility(gridMode ? View.VISIBLE : View.GONE);
        root.findViewById(R.id.schedule_vertical).setVisibility(gridMode ? View.VISIBLE : View.GONE);
        int personalCount = 0, ptCount = 0;
        LinearLayout headers = root.findViewById(R.id.cal_headers);
        headers.removeAllViews();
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
            List<String> dayPlans = titles.getOrDefault(date, Collections.emptyList());
            personalCount += dayPlans.size();
            List<DocumentSnapshot> dayBookings = byDate.getOrDefault(date, Collections.emptyList());
            if (dayBookings.size() > 1) dayBookings.sort(Comparator.comparing(item -> item.getTimestamp("startsAt")));
            ptCount += dayBookings.size();
            View dayChip = getLayoutInflater().inflate(R.layout.cal_overview_day, chips, false);
            TextView chip = dayChip.findViewById(R.id.pt_day_label);
            chip.setText((index == 6 ? "CN" : "T" + (index + 2)) + "\n" + day.get(Calendar.DAY_OF_MONTH));
            chip.setSelected(index == selectedIndex);
            boolean today = date.equals(format("yyyy-MM-dd", new Date()));
            chip.setActivated(today);
            dayChip.findViewById(R.id.cal_mark_personal).setVisibility(dayPlans.isEmpty() ? View.GONE : View.VISIBLE);
            chip.setOnClickListener(v -> {
                selected.setTimeInMillis(day.getTimeInMillis());
                alignSelected = true;
                render();
            });
            chips.addView(dayChip);
            String label = format(today ? "'Hôm nay' · dd/MM" : "EEEE · dd/MM", day.getTime());
            dayChip.findViewById(R.id.cal_mark_coach).setVisibility(dayBookings.isEmpty() ? View.GONE : View.VISIBLE);
            chip.setContentDescription(getString(R.string.cal_day_description, label, dayPlans.size(), dayBookings.size()));
            if (gridMode) {
                renderColumn(columns, headers, day, label, dayPlans, dayBookings);
            } else if (index == selectedIndex || !dayPlans.isEmpty() || !dayBookings.isEmpty()) {
                renderAgendaDay(agenda, day, label, index == selectedIndex, dayPlans, dayBookings);
            }
        }
        TextView personal = root.findViewById(R.id.cal_personal_total);
        TextView coach = root.findViewById(R.id.cal_coach_total);
        personal.setText(plansReady && !plansFailed ? getString(R.string.cal_personal_count, personalCount) : "●  Cá nhân");
        coach.setText(bookingsReady && !bookingsFailed ? getString(R.string.cal_pt_count, ptCount) : "●  PT");
        if (!gridMode) {
            if (alignSelected) {
                root.findViewById(R.id.cal_agenda_scroll).scrollTo(0, 0);
                agenda.setAlpha(.65f);
                agenda.animate().alpha(1f).setDuration(160).start();
            }
            alignSelected = false;
            horizontalPosition = selectedIndex * getResources().getDimensionPixelSize(R.dimen.cal_day_width);
            return;
        }
        int columnWidth = columns.getChildAt(0).getLayoutParams().width;
        if (alignSelected) horizontalPosition = selectedIndex * columnWidth;
        alignSelected = false;
        androidx.core.view.OneShotPreDrawListener.add(scroll, () -> {
            scroll.scrollTo(horizontalPosition, 0);
            ((HorizontalScrollView) root.findViewById(R.id.cal_header_scroll)).scrollTo(scroll.getScrollX(), 0);
        });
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

    private void renderAgendaDay(LinearLayout agenda, Calendar day, String label, boolean chosen,
                                 List<String> titles, List<DocumentSnapshot> sessions) {
        // Keep the selected date first, followed by the other active dates in calendar order.
        LinearLayout section = new LinearLayout(requireContext());
        section.setOrientation(LinearLayout.VERTICAL);
        agenda.addView(section, chosen ? 0 : -1);
        TextView heading = (TextView) getLayoutInflater().inflate(R.layout.cal_agenda_title, section, false);
        heading.setText(label);
        if (chosen) heading.setTextColor(requireContext().getColor(R.color.cal_personal));
        heading.setOnClickListener(v -> openDay(day));
        section.addView(heading);
        for (String title : titles) {
            agendaItem(section, false, "TẬP CÁ NHÂN", title, "Xem bài tập", v -> openDay(day));
        }
        for (DocumentSnapshot session : sessions) {
            Date at = session.getTimestamp("startsAt").toDate();
            Date end = session.getTimestamp("endsAt") == null ? new Date(at.getTime() + 5_400_000L)
                    : session.getTimestamp("endsAt").toDate();
            String time = format("HH:mm", at) + " – " + format("HH:mm", end);
            agendaItem(section, true, "BUỔI PT", time, "HLV " + session.getString("trainerName"),
                    v -> openDay(day, -1, session.getId()));
        }
        if (titles.isEmpty() && sessions.isEmpty() && plansReady && bookingsReady && !plansFailed && !bookingsFailed) {
            agendaItem(section, false, "KẾ HOẠCH", "Chưa có buổi tập", "Thêm kế hoạch cho ngày này",
                    v -> openPlanEditor(day));
        }
    }

    private void agendaItem(LinearLayout parent, boolean coach, String type, String title, String hint,
                            View.OnClickListener click) {
        View row = getLayoutInflater().inflate(R.layout.cal_agenda_item, parent, false);
        int color = requireContext().getColor(coach ? R.color.cal_coach : R.color.cal_personal);
        ImageView icon = row.findViewById(R.id.cal_item_icon);
        icon.setImageResource(coach ? R.drawable.ic_account_booking : R.drawable.ic_account_gym);
        icon.setBackgroundResource(coach ? R.drawable.cal_peach : R.drawable.cal_mint);
        icon.setColorFilter(color);
        TextView category = row.findViewById(R.id.cal_item_type);
        category.setText(type);
        category.setTextColor(color);
        ((TextView) row.findViewById(R.id.cal_item_title)).setText(title);
        ((TextView) row.findViewById(R.id.cal_item_hint)).setText(hint);
        row.setOnClickListener(click);
        parent.addView(row);
    }

    private void renderColumn(LinearLayout columns, LinearLayout headers, Calendar day, String label,
                              List<String> dayPlans, List<DocumentSnapshot> dayBookings) {
        View column = getLayoutInflater().inflate(R.layout.cal_schedule_column, columns, false);
        View header = getLayoutInflater().inflate(R.layout.cal_schedule_header, headers, false);
        View card = header.findViewById(R.id.cal_day_card);
        ((TextView) card.findViewById(R.id.schedule_column_day)).setText(label);
        TextView title = card.findViewById(R.id.cal_day_plan);
        TextView more = card.findViewById(R.id.cal_day_more);
        more.setVisibility(dayPlans.size() > 1 ? View.VISIBLE : View.GONE);
        if (!dayPlans.isEmpty()) {
            card.setBackgroundResource(R.drawable.cal_personal_card);
            title.setText(dayPlans.get(0));
            more.setText(getString(R.string.cal_more_plans, dayPlans.size() - 1));
        } else {
            title.setTextColor(requireContext().getColor(R.color.account_blue));
            title.setTextSize(13);
            title.setText(plansFailed ? "Xem chi tiết" : !plansReady ? "…" : getString(R.string.cal_add_day));
        }
        card.setOnClickListener(v -> openDay(day));
        headers.addView(header);
        LinearLayout lines = column.findViewById(R.id.schedule_column_lines);
        for (int hour = 7; hour < 24; hour += 2) {
            View line = getLayoutInflater().inflate(R.layout.cal_schedule_line, lines, false);
            line.setOnClickListener(v -> openDay(day));
            if (hour == 23) line.getLayoutParams().height /= 2;
            lines.addView(line);
        }
        FrameLayout grid = column.findViewById(R.id.schedule_column_grid);
        for (DocumentSnapshot booking : dayBookings) {
            Date at = booking.getTimestamp("startsAt").toDate();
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
        // The gym's time grid spans 07:00–24:00 in local time.
        float elapsed = (System.currentTimeMillis() - day.getTimeInMillis()) / 3_600_000f;
        if (elapsed >= 7 && elapsed < 24) {
            View now = new View(requireContext());
            now.setBackgroundResource(R.color.account_orange);
            int thickness = Math.round(2 * getResources().getDisplayMetrics().density);
            FrameLayout.LayoutParams marker = new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, thickness);
            marker.topMargin = Math.round((elapsed - 7) * lines.getChildAt(0).getLayoutParams().height / 2f);
            grid.addView(now, marker);
        }
        columns.addView(column);
    }
}
