package com.example.gymmanagement.ui.calendar;

import android.os.Bundle;
import android.view.View;
import android.widget.*;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import com.example.gymmanagement.R;
import com.example.gymmanagement.data.repository.*;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.*;
import java.text.SimpleDateFormat;
import java.util.*;

public final class WorkoutCalendarFragment extends Fragment {
    private final WorkoutPlanRepository repository = new WorkoutPlanRepository();
    private final List<DocumentSnapshot> plans = new ArrayList<>(), bookings = new ArrayList<>();
    private ListenerRegistration planListener, bookingListener;
    private final List<ListenerRegistration> exerciseListeners = new ArrayList<>();
    private AlertDialog exerciseDialog;
    private final Calendar week = Calendar.getInstance(TimeZone.getTimeZone("Asia/Ho_Chi_Minh"));
    private boolean plansReady, bookingsReady, plansFailed, bookingsFailed;
    private int selectedDay;

    public WorkoutCalendarFragment() { super(R.layout.cal_week); }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        selectedDay = state == null ? 0 : state.getInt("selectedDay");
        if (state != null) week.setTimeInMillis(state.getLong("week", week.getTimeInMillis()));
        startOfDay();
    }

    @Override public void onViewCreated(View view, Bundle state) {
        view.findViewById(R.id.cal_retry).setOnClickListener(v -> listen());
    }

    private void startOfDay() {
        week.set(Calendar.HOUR_OF_DAY, 0);
        week.set(Calendar.MINUTE, 0);
        week.set(Calendar.SECOND, 0);
        week.set(Calendar.MILLISECOND, 0);
    }
    @Override public void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putLong("week", week.getTimeInMillis());
        state.putInt("selectedDay", selectedDay);
    }
    @Override public void onStart() { super.onStart(); listen(); }
    @Override public void onStop() { detach(); super.onStop(); }
    private void detach() {
        if (planListener != null) planListener.remove();
        if (bookingListener != null) bookingListener.remove();
        detachExercises();
    }
    private void detachExercises() {
        for (ListenerRegistration listener : exerciseListeners) listener.remove();
        exerciseListeners.clear();
    }
    @Override public void onDestroyView() {
        if (exerciseDialog != null) exerciseDialog.dismiss();
        exerciseDialog = null;
        super.onDestroyView();
    }
    private void listen() {
        detach();
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null) return;
        plansReady = bookingsReady = plansFailed = bookingsFailed = false;
        render();
        planListener = repository.plans(uid).addSnapshotListener((rows, error) -> {
            if (getView() == null) return;
            plansReady = true;
            plansFailed = error != null || rows == null;
            plans.clear();
            if (rows != null) plans.addAll(rows.getDocuments());
            render();
        });
        bookingListener = new PtBookingRepository().memberBookings(uid).addSnapshotListener((rows, error) -> {
            if (getView() == null) return;
            bookingsReady = true;
            bookingsFailed = error != null || rows == null;
            bookings.clear();
            if (rows != null) bookings.addAll(rows.getDocuments());
            bookings.sort(Comparator.comparingLong(this::bookingTime));
            render();
        });
    }
    private long bookingTime(DocumentSnapshot booking) {
        return booking.getTimestamp("startsAt") == null ? 0 : booking.getTimestamp("startsAt").toDate().getTime();
    }
    private String format(String pattern, Date date) {
        SimpleDateFormat formatter = new SimpleDateFormat(pattern, Locale.forLanguageTag("vi-VN"));
        formatter.setTimeZone(week.getTimeZone());
        return formatter.format(date);
    }
    private void render() {
        View root = getView();
        if (root == null) return;
        Calendar last = (Calendar) week.clone();
        last.add(Calendar.DATE, 6);
        ((TextView) root.findViewById(R.id.cal_range)).setText("7 ngày · "
                + format("dd/MM", week.getTime()) + " – " + format("dd/MM/yyyy", last.getTime()));
        boolean failed = plansFailed || bookingsFailed;
        root.findViewById(R.id.cal_state).setVisibility(failed || !plansReady || !bookingsReady ? View.VISIBLE : View.GONE);
        ((TextView) root.findViewById(R.id.cal_state)).setText(failed
                ? "Không tải đủ dữ liệu lịch. Hãy thử lại."
                : !plansReady || !bookingsReady ? "Đang tải lịch tập..." : "");
        root.findViewById(R.id.cal_retry).setVisibility(failed ? View.VISIBLE : View.GONE);
        LinearLayout container = root.findViewById(R.id.cal_days);
        detachExercises();
        container.removeAllViews();
        String today = format("yyyy-MM-dd", new Date());
        LinearLayout chips = root.findViewById(R.id.cal_week_days);
        chips.removeAllViews();
        for (int index = 0; index < 7; index++) {
            Calendar date = (Calendar) week.clone();
            date.add(Calendar.DATE, index);
            String key = format("yyyy-MM-dd", date.getTime());
            final int position = index;
            TextView chip = (TextView) getLayoutInflater().inflate(R.layout.cal_day_chip, chips, false);
            int weekday = date.get(Calendar.DAY_OF_WEEK);
            chip.setText((weekday == Calendar.SUNDAY ? "CN" : "T" + weekday) + "\n" + date.get(Calendar.DAY_OF_MONTH));
            chip.setSelected(index == selectedDay);
            chip.setOnClickListener(v -> { selectedDay = position; render(); });
            chips.addView(chip);
            if (index != selectedDay) continue;
            ((TextView) root.findViewById(R.id.cal_selected_date)).setText(
                    (key.equals(today) ? "HÔM NAY · " : "") + format("EEEE, dd/MM", date.getTime()));
            LinearLayout entries = container;
            for (DocumentSnapshot booking : bookings) {
                if ("CANCELLED".equals(booking.getString("status")) || bookingTime(booking) == 0) continue;
                if (key.equals(format("yyyy-MM-dd", new Date(bookingTime(booking))))) {
                    View item = getLayoutInflater().inflate(R.layout.cal_pt_card, entries, false);
                    ((TextView) item.findViewById(R.id.cal_pt_start)).setText(format("HH:mm", new Date(bookingTime(booking))));
                    ((TextView) item.findViewById(R.id.cal_pt_end)).setText(booking.getTimestamp("endsAt") == null
                            ? "" : format("HH:mm", booking.getTimestamp("endsAt").toDate()));
                    ((TextView) item.findViewById(R.id.cal_pt_name)).setText("HLV " + booking.getString("trainerName"));
                    ((TextView) item.findViewById(R.id.cal_pt_status)).setText(
                            bookingTime(booking) < System.currentTimeMillis() ? "Đã đến giờ tập" : "Đã đặt lịch");
                    entries.addView(item);
                    item.setOnClickListener(v -> showBooking(booking));
                }
            }
            for (DocumentSnapshot plan : plans) if (key.equals(plan.getString("dateKey"))) {
                View item = getLayoutInflater().inflate(R.layout.cal_plan_card, entries, false);
                ((TextView) item.findViewById(R.id.cal_plan_name)).setText(plan.getString("title"));
                entries.addView(item);
                item.findViewById(R.id.cal_edit_plan).setOnClickListener(v -> edit(key, plan));
                item.findViewById(R.id.cal_add_exercise).setOnClickListener(v -> {
                    Bundle arguments = new Bundle();
                    arguments.putString("planId", plan.getId());
                    androidx.navigation.fragment.NavHostFragment.findNavController(this)
                            .navigate(R.id.exercise_library_screen, arguments);
                });
                bindExercises(item, plan.getId());
            }
            root.findViewById(R.id.cal_empty).setVisibility(entries.getChildCount() == 0 ? View.VISIBLE : View.GONE);
            root.findViewById(R.id.cal_add).setOnClickListener(v -> edit(key, null));
        }
    }
    private void bindExercises(View card, String planId) {
        androidx.recyclerview.widget.RecyclerView list = card.findViewById(R.id.cal_exercises);
        list.setLayoutManager(new androidx.recyclerview.widget.LinearLayoutManager(requireContext()));
        PlanExerciseAdapter adapter = new PlanExerciseAdapter(requireContext(), planId, repository,
                exercise -> editExercise(planId, exercise));
        list.setAdapter(adapter);
        adapter.attach(list);
        TextView state = card.findViewById(R.id.cal_exercise_state);
        exerciseListeners.add(repository.exercises(planId).orderBy("createdAt")
                .addSnapshotListener((rows, error) -> {
                    if (getView() == null) return;
                    if (error != null || rows == null) {
                        state.setText("Không tải được bài tập. Chạm để thử lại.");
                        state.setVisibility(View.VISIBLE);
                        state.setOnClickListener(v -> render());
                        return;
                    }
                    state.setOnClickListener(null);
                    state.setText("Chưa có bài tập. Thêm bài tập bên dưới.");
                    state.setVisibility(rows.isEmpty() ? View.VISIBLE : View.GONE);
                    ((TextView) card.findViewById(R.id.cal_plan_summary)).setText(
                            "Không cố định giờ · " + rows.size() + " bài tập");
                    adapter.submit(rows.getDocuments());
                }));
    }

    private void editExercise(String planId, DocumentSnapshot exercise) {
        View form = getLayoutInflater().inflate(R.layout.cal_exercise_form, null);
        EditText name = form.findViewById(R.id.cal_exercise_input_name);
        name.setImeHintLocales(android.os.LocaleList.forLanguageTags("vi-VN"));
        EditText sets = form.findViewById(R.id.cal_exercise_input_sets);
        EditText reps = form.findViewById(R.id.cal_exercise_input_reps);
        if (exercise != null) {
            name.setText(exercise.getString("name"));
            sets.setText(String.valueOf(exercise.getLong("sets")));
            reps.setText(String.valueOf(exercise.getLong("reps")));
        }
        AlertDialog dialog = com.example.gymmanagement.ui.common.GymDialogs.builder(requireContext(),
                        exercise == null ? "Thêm bài tập" : "Sửa bài tập")
                .setView(form)
                .setNegativeButton("Đóng", null)
                .setPositiveButton("Lưu", null)
                .setNeutralButton(exercise == null ? null : "Xóa", null)
                .create();
        exerciseDialog = dialog;
        dialog.setOnShowListener(d -> {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                String value = name.getText().toString().trim();
                if (value.isEmpty()) { name.setError("Nhập tên bài tập"); return; }
                int setCount = positiveNumber(sets, 100);
                int repCount = positiveNumber(reps, 1000);
                if (setCount == 0 || repCount == 0) return;
                dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(false);
                dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setEnabled(false);
                repository.saveExercise(planId, exercise == null ? null : exercise.getId(), value, setCount, repCount)
                        .addOnCompleteListener(task -> {
                            if (!isAdded() || !dialog.isShowing()) return;
                            if (task.isSuccessful()) dialog.dismiss();
                            else {
                                dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(true);
                                dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setEnabled(true);
                                name.setError("Không lưu được bài tập. Hãy thử lại.");
                            }
                        });
            });
            if (exercise != null) dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> {
                new AlertDialog.Builder(requireContext())
                        .setMessage("Xóa bài tập này khỏi kế hoạch?")
                        .setNegativeButton("Giữ lại", null)
                        .setPositiveButton("Xóa", (confirm, which) -> {
                            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(false);
                            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setEnabled(false);
                            repository.exercises(planId).document(exercise.getId()).delete()
                                    .addOnCompleteListener(task -> {
                                        if (!isAdded() || !dialog.isShowing()) return;
                                        if (task.isSuccessful()) dialog.dismiss();
                                        else {
                                            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(true);
                                            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setEnabled(true);
                                            message("Không xóa được bài tập. Hãy thử lại.");
                                        }
                                    });
                        }).show();
            });
        });
        dialog.show();
    }

    private int positiveNumber(EditText input, int maximum) {
        try {
            int number = Integer.parseInt(input.getText().toString().trim());
            if (number > 0 && number <= maximum) return number;
        } catch (NumberFormatException ignored) {
            // Show the same validation message for empty and invalid input.
        }
        input.setError("Nhập số từ 1 đến " + maximum);
        return 0;
    }

    private void edit(String date, DocumentSnapshot plan) {
        View form = getLayoutInflater().inflate(R.layout.cal_plan_form, null);
        EditText title = form.findViewById(R.id.cal_plan_title);
        if (android.os.Build.VERSION.SDK_INT >= 24) {
            title.setImeHintLocales(android.os.LocaleList.forLanguageTags("vi-VN"));
        }
        if (plan != null) title.setText(plan.getString("title"));
        String[] dateParts = date.split("-");
        ((TextView) form.findViewById(R.id.cal_plan_form_date)).setText("Lịch tập ngày "
                + dateParts[2] + "/" + dateParts[1] + "/" + dateParts[0]);
        AlertDialog dialog = com.example.gymmanagement.ui.common.GymDialogs.builder(requireContext(),
                        plan == null ? "Thêm kế hoạch" : "Sửa kế hoạch").setView(form)
                .setNegativeButton("Đóng", null).setPositiveButton("Lưu", null)
                .setNeutralButton(plan == null ? null : "Xóa", (d, w) ->
                        new AlertDialog.Builder(requireContext()).setMessage("Xóa kế hoạch cá nhân này?")
                                .setNegativeButton("Giữ lại", null)
                                .setPositiveButton("Xóa", (confirm, which) -> repository.delete(plan.getId())
                                        .addOnCompleteListener(task -> message(task.isSuccessful() ? "Đã xóa kế hoạch" : "Không xóa được kế hoạch")))
                                .show()).create();
        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String value = title.getText().toString().trim();
            if (value.isEmpty()) { title.setError("Nhập nội dung kế hoạch"); return; }
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(false);
            repository.save(plan == null ? null : plan.getId(), date, value).addOnCompleteListener(task -> {
                if (!isAdded()) return;
                if (task.isSuccessful()) dialog.dismiss();
                else { dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(true); title.setError("Không lưu được. Hãy thử lại."); }
            });
        }));
        dialog.show();
    }
    private void showBooking(DocumentSnapshot booking) {
        boolean cancellable = "BOOKED".equals(booking.getString("status"))
                && bookingTime(booking) > System.currentTimeMillis() + 86_400_000L;
        AlertDialog.Builder dialog = com.example.gymmanagement.ui.common.GymDialogs.information(
                        requireContext(), "Chi tiết buổi tập PT",
                        format("dd/MM/yyyy", new Date(bookingTime(booking))),
                        "Huấn luyện viên: " + booking.getString("trainerName") + "\n\n"
                        + "Giờ tập: " + format("HH:mm", new Date(bookingTime(booking)))
                        + (booking.getTimestamp("endsAt") == null ? "" : " – "
                        + format("HH:mm", booking.getTimestamp("endsAt").toDate()))
                        + "\n\n" + (cancellable ? "Hủy trước 24 giờ được hoàn lại 1 buổi PT."
                        : "Buổi này không còn được hủy."))
                .setPositiveButton("Đóng", null);
        if (cancellable) dialog.setNegativeButton("Hủy buổi PT", (d, w) ->
                com.example.gymmanagement.ui.common.GymDialogs.information(requireContext(),
                        "Hủy lịch PT?", "HLV " + booking.getString("trainerName"),
                        format("dd/MM/yyyy HH:mm", new Date(bookingTime(booking)))
                        + "\n\nHủy buổi này sẽ hoàn lại 1 buổi PT vào gói. Bạn muốn tiếp tục?")
                        .setNegativeButton("Giữ lịch", null)
                        .setPositiveButton("Hủy buổi", (confirm, which) ->
                                new PtBookingManagementRepository().cancel(booking.getId())
                                        .addOnCompleteListener(task -> message(task.isSuccessful()
                                                ? "Đã hủy và hoàn lượt" : "Không hủy được. Kiểm tra mạng và hạn hủy.")))
                        .show());
        dialog.show();
    }
    private void message(String text) {
        if (isAdded()) Toast.makeText(requireContext(), text, Toast.LENGTH_SHORT).show();
    }
}
