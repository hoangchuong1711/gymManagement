package com.example.gymmanagement.ui.pt;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.OnBackPressedCallback;
import androidx.fragment.app.Fragment;
import com.example.gymmanagement.MainActivity;
import com.example.gymmanagement.R;
import com.example.gymmanagement.data.logic.GymRules;
import com.example.gymmanagement.data.repository.PtBookingRepository;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.ListenerRegistration;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TimeZone;

public final class PtBookingFragment extends Fragment {
    private final PtBookingRepository repository = new PtBookingRepository();
    private final List<DocumentSnapshot> trainers = new ArrayList<>();
    private final List<DocumentSnapshot> entitlements = new ArrayList<>();
    private final Set<String> occupied = new HashSet<>();
    private final List<Calendar> days = new ArrayList<>();
    private ListenerRegistration trainerListener, slotListener, entitlementListener;
    private String selectedTrainerId, selectedEntitlementId, preferredEntitlementId;
    private int selectedDay, selectedHour = -1;
    private boolean slotsReady, submitting;
    private LinearLayout dayContainer;
    private Spinner trainerPicker;
    private TrainerAdapter trainerAdapter;
    private GridLayout timeContainer;
    private TextView trainerNotice, entitlementNotice, summary;
    private View confirm;

    public PtBookingFragment() {
        super(R.layout.pt_booking);
    }

    @Override
    public void onViewCreated(View view, Bundle state) {
        preferredEntitlementId = getArguments() == null ? null
                : getArguments().getString("entitlementId");
        if (state != null) {
            selectedTrainerId = state.getString("trainerId");
            selectedDay = state.getInt("day");
            selectedHour = state.getInt("hour", -1);
        }
        trainerPicker = view.findViewById(R.id.booking_trainer_picker);
        trainerAdapter = new TrainerAdapter();
        trainerPicker.setAdapter(trainerAdapter);
        trainerPicker.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent, View item,
                                                 int position, long id) {
                String trainerId = position == 0 ? null : trainers.get(position - 1).getId();
                if (java.util.Objects.equals(selectedTrainerId, trainerId)) return;
                selectedTrainerId = trainerId;
                selectedHour = -1;
                renderDays();
                renderTimes();
                renderSummary();
            }
            @Override public void onNothingSelected(AdapterView<?> parent) {}
        });
        dayContainer = view.findViewById(R.id.booking_days);
        timeContainer = view.findViewById(R.id.booking_times);
        trainerNotice = view.findViewById(R.id.booking_trainers_empty);
        entitlementNotice = view.findViewById(R.id.booking_entitlement);
        summary = view.findViewById(R.id.booking_summary);
        confirm = view.findViewById(R.id.booking_confirm);
        view.findViewById(R.id.booking_back).setOnClickListener(v -> goBack());
        requireActivity().getOnBackPressedDispatcher().addCallback(getViewLifecycleOwner(),
                new OnBackPressedCallback(true) {
                    @Override public void handleOnBackPressed() { goBack(); }
                });
        confirm.setOnClickListener(v -> book());
        Calendar first = Calendar.getInstance(TimeZone.getTimeZone("Asia/Ho_Chi_Minh"));
        for (int i = 0; i < 7; i++) {
            Calendar day = (Calendar) first.clone();
            day.add(Calendar.DAY_OF_MONTH, i);
            days.add(day);
        }
        render();
    }

    @Override
    public void onStart() {
        super.onStart();
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null) return;
        entitlementListener = repository.entitlements(uid).addSnapshotListener((result, error) -> {
            if (getView() == null) return;
            entitlements.clear();
            if (result != null) entitlements.addAll(result.getDocuments());
            entitlementNotice.setText(error == null ? "" : "Không tải được gói PT");
            render();
        });
        trainerListener = repository.trainers().addSnapshotListener((result, error) -> {
            if (getView() == null) return;
            trainers.clear();
            if (result != null) trainers.addAll(result.getDocuments());
            trainerNotice.setText(error == null ? "" : "Không tải được huấn luyện viên");
            render();
        });
        slotListener = repository.slotsBetween(days.get(0), days.get(days.size() - 1))
                .addSnapshotListener((result, error) -> {
                    if (getView() == null) return;
                    occupied.clear();
                    slotsReady = error == null && result != null;
                    if (result != null) for (DocumentSnapshot slot : result.getDocuments()) {
                        occupied.add(slot.getId());
                    }
                    if (error != null) trainerNotice.setText("Không tải được lịch trống");
                    render();
                });
    }

    @Override
    public void onStop() {
        if (trainerListener != null) trainerListener.remove();
        if (slotListener != null) slotListener.remove();
        if (entitlementListener != null) entitlementListener.remove();
        super.onStop();
    }

    @Override
    public void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putString("trainerId", selectedTrainerId);
        state.putInt("day", selectedDay);
        state.putInt("hour", selectedHour);
    }

    private void render() {
        if (trainerPicker == null) return;
        chooseEntitlement();
        renderTrainers();
        renderDays();
        renderTimes();
        renderSummary();
    }

    private void chooseEntitlement() {
        DocumentSnapshot chosen = null;
        for (DocumentSnapshot item : entitlements) {
            Long total = item.getLong("totalSessions");
            Long used = item.getLong("usedSessions");
            Long reserved = item.getLong("reservedSessions");
            if (total == null || used == null || reserved == null || total <= used + reserved) continue;
            if (chosen == null || item.getId().equals(preferredEntitlementId)) chosen = item;
        }
        selectedEntitlementId = chosen == null ? null : chosen.getId();
        if (chosen == null) entitlementNotice.setText("Chưa có lượt PT. Hãy mua gói PT trước.");
        else {
            long left = chosen.getLong("totalSessions") - chosen.getLong("usedSessions")
                    - chosen.getLong("reservedSessions");
            entitlementNotice.setText("Gói PT còn " + left + " lượt đặt");
        }
    }

    private void renderTrainers() {
        if (trainers.isEmpty()) {
            trainerNotice.setVisibility(View.VISIBLE);
            if (trainerNotice.getText().length() == 0)
                trainerNotice.setText("Chưa có PT đang hoạt động");
            trainerAdapter.notifyDataSetChanged();
            return;
        }
        trainerNotice.setVisibility(View.GONE);
        int selectedPosition = 0;
        for (int i = 0; i < trainers.size(); i++) {
            DocumentSnapshot trainer = trainers.get(i);
            if (trainer.getId().equals(selectedTrainerId) && hasFreeSlot(trainer.getId())) {
                selectedPosition = i + 1;
                break;
            }
        }
        if (selectedPosition == 0) {
            selectedTrainerId = null;
            selectedHour = -1;
        }
        trainerAdapter.notifyDataSetChanged();
        if (trainerPicker.getSelectedItemPosition() != selectedPosition)
            trainerPicker.setSelection(selectedPosition);
    }

    private final class TrainerAdapter extends ArrayAdapter<String> {
        TrainerAdapter() { super(requireContext(), R.layout.pt_booking_choice); }

        @Override public int getCount() { return trainers.size() + 1; }

        @Override public boolean isEnabled(int position) {
            return position == 0 || (slotsReady && hasFreeSlot(trainers.get(position - 1).getId()));
        }

        @Override public View getView(int position, View convertView, ViewGroup parent) {
            TextView label = (TextView) getLayoutInflater()
                    .inflate(R.layout.pt_booking_choice, parent, false);
            label.setText(position == 0 ? "Lựa chọn PT  ▾"
                    : trainers.get(position - 1).getString("name") + "  ▾");
            return label;
        }

        @Override public View getDropDownView(int position, View convertView, ViewGroup parent) {
            if (position == 0) return getView(position, convertView, parent);
            DocumentSnapshot trainer = trainers.get(position - 1);
            View row = getLayoutInflater().inflate(R.layout.pt_booking_trainer, parent, false);
            String name = trainer.getString("name");
            ((TextView) row.findViewById(R.id.booking_trainer_avatar)).setText(initials(name));
            ((TextView) row.findViewById(R.id.booking_trainer_name)).setText(name);
            ((TextView) row.findViewById(R.id.booking_trainer_specialty))
                    .setText(trainer.getString("specialty"));
            boolean available = hasFreeSlot(trainer.getId());
            TextView status = row.findViewById(R.id.booking_trainer_status);
            status.setText(!slotsReady ? "Đang kiểm tra lịch"
                    : available ? "● Còn lịch" : "Kín lịch");
            status.setTextColor(requireContext().getColor(available
                    ? R.color.account_orange : R.color.account_red));
            row.setAlpha(isEnabled(position) ? 1f : 0.45f);
            return row;
        }
    }

    private boolean hasFreeSlot(String trainerId) {
        for (Calendar day : days) for (int hour : PtBookingRepository.HOURS) {
            if (isFree(trainerId, day, hour)) return true;
        }
        return false;
    }

    private boolean isFree(String trainerId, Calendar day, int hour) {
        String slotId = PtBookingRepository.slotId(trainerId, day, hour);
        return PtBookingRepository.startMillis(day, hour) > System.currentTimeMillis()
                && !occupied.contains(slotId);
    }

    private void renderDays() {
        dayContainer.removeAllViews();
        for (int i = 0; i < days.size(); i++) {
            final int position = i;
            TextView chip = (TextView) getLayoutInflater()
                    .inflate(R.layout.pt_booking_day, dayContainer, false);
            SimpleDateFormat format = new SimpleDateFormat("EEE\ndd", Locale.forLanguageTag("vi-VN"));
            format.setTimeZone(TimeZone.getTimeZone("Asia/Ho_Chi_Minh"));
            chip.setText(format.format(days.get(i).getTime()));
            boolean available = selectedTrainerId == null;
            if (!available) for (int hour : PtBookingRepository.HOURS) {
                if (isFree(selectedTrainerId, days.get(i), hour)) {
                    available = true;
                    break;
                }
            }
            if (!available) {
                chip.setBackgroundResource(R.drawable.pt_booking_unavailable);
                chip.setAlpha(0.6f);
            }
            if (selectedDay == i) select(chip);
            final boolean dayAvailable = available;
            chip.setOnClickListener(v -> {
                if (!dayAvailable) return;
                selectedDay = position;
                selectedHour = -1;
                render();
            });
            dayContainer.addView(chip);
        }
    }

    private void renderTimes() {
        timeContainer.removeAllViews();
        for (int hour : PtBookingRepository.HOURS) {
            TextView chip = (TextView) getLayoutInflater()
                    .inflate(R.layout.pt_booking_time, timeContainer, false);
            chip.setText(String.format(Locale.ROOT, "%02d:00", hour));
            boolean free = slotsReady && selectedTrainerId != null
                    && isFree(selectedTrainerId, days.get(selectedDay), hour);
            if (!free) {
                chip.setBackgroundResource(R.drawable.pt_booking_unavailable);
                chip.setTextColor(requireContext().getColor(R.color.account_ink));
                chip.setAlpha(0.55f);
            } else if (hour == selectedHour) select(chip);
            chip.setOnClickListener(v -> {
                if (!free) return;
                selectedHour = hour;
                renderTimes();
                renderSummary();
            });
            timeContainer.addView(chip);
        }
    }

    private void renderSummary() {
        if (selectedHour >= 0 && selectedTrainerId != null
                && !isFree(selectedTrainerId, days.get(selectedDay), selectedHour)) {
            selectedHour = -1;
        }
        boolean ready = !submitting && selectedEntitlementId != null
                && selectedTrainerId != null && selectedHour >= 0 && slotsReady;
        confirm.setEnabled(ready);
        if (!ready) {
            summary.setText("Chọn PT, ngày và giờ để xem tóm tắt");
            return;
        }
        String trainerName = "PT";
        for (DocumentSnapshot trainer : trainers) if (trainer.getId().equals(selectedTrainerId)) {
            trainerName = trainer.getString("name");
            break;
        }
        Calendar day = days.get(selectedDay);
        SimpleDateFormat date = new SimpleDateFormat("dd/MM/yyyy", Locale.forLanguageTag("vi-VN"));
        date.setTimeZone(TimeZone.getTimeZone("Asia/Ho_Chi_Minh"));
        long end = PtBookingRepository.startMillis(day, selectedHour)
                + GymRules.PT_DURATION_MINUTES * 60_000L;
        SimpleDateFormat clock = new SimpleDateFormat("HH:mm", Locale.ROOT);
        clock.setTimeZone(TimeZone.getTimeZone("Asia/Ho_Chi_Minh"));
        summary.setText("TÓM TẮT ĐẶT LỊCH\n" + date.format(day.getTime()) + " · "
                + String.format(Locale.ROOT, "%02d:00", selectedHour) + "–"
                + clock.format(end) + "\nHLV " + trainerName);
    }

    private void book() {
        if (submitting || selectedEntitlementId == null || selectedTrainerId == null
                || selectedHour < 0) return;
        submitting = true;
        renderSummary();
        repository.book(selectedEntitlementId, selectedTrainerId, days.get(selectedDay), selectedHour)
                .addOnCompleteListener(task -> {
                    submitting = false;
                    if (!isAdded()) return;
                    if (task.isSuccessful()) {
                        selectedHour = -1;
                        Toast.makeText(requireContext(), "Đặt lịch PT thành công", Toast.LENGTH_LONG).show();
                    } else {
                        Toast.makeText(requireContext(), "Ca này không còn trống hoặc gói PT đã hết lượt",
                                Toast.LENGTH_LONG).show();
                    }
                    render();
                });
    }

    private void select(TextView chip) {
        chip.setBackgroundResource(R.drawable.pt_booking_selected);
        chip.setTextColor(requireContext().getColor(R.color.account_white));
    }

    private String initials(String name) {
        if (name == null || name.isBlank()) return "PT";
        String[] parts = name.trim().split("\\s+");
        String first = parts[0].substring(0, 1);
        String last = parts.length > 1 ? parts[parts.length - 1].substring(0, 1) : "";
        return (first + last).toUpperCase(Locale.forLanguageTag("vi-VN"));
    }

    private void goBack() {
        ((MainActivity) requireActivity()).openMemberHome();
    }
}
