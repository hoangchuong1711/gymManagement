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
import android.widget.ImageButton;
import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AlertDialog;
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
import java.util.Collections;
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
    private final Set<Long> memberBookedTimes = new HashSet<>();
    private final List<Calendar> days = new ArrayList<>();
    private ListenerRegistration trainerListener, slotListener, entitlementListener, memberBookingListener;
    private String selectedTrainerId, selectedEntitlementId, preferredEntitlementId;
    private int selectedDay;
    private boolean slotsReady, memberBookingsReady, submitting;
    private boolean entitlementsLoaded, entitlementLoadFailed;
    private final Set<Integer> selectedHours = new java.util.LinkedHashSet<>();
    private LinearLayout dayContainer;
    private Spinner trainerPicker;
    private TrainerAdapter trainerAdapter;
    private GridLayout timeContainer;
    private TextView trainerNotice, entitlementNotice, summary, bookingNotice;
    private ImageButton trainerDetails;
    private View buyPackage;
    private TextView confirm;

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
            int[] savedHours = state.getIntArray("hours");
            if (savedHours != null) for (int hour : savedHours) selectedHours.add(hour);
        }
        trainerPicker = view.findViewById(R.id.booking_trainer_picker);
        trainerAdapter = new TrainerAdapter();
        trainerPicker.setAdapter(trainerAdapter);
        trainerPicker.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent, View item,
                                                 int position, long id) {
                if (submitting) return;
                String trainerId = position == 0 ? null : trainers.get(position - 1).getId();
                if (java.util.Objects.equals(selectedTrainerId, trainerId)) return;
                selectedTrainerId = trainerId;
                selectedHours.clear();
                renderDays();
                renderTimes();
                renderSummary();
                trainerDetails.setVisibility(selectedTrainerId == null ? View.GONE : View.VISIBLE);
            }
            @Override public void onNothingSelected(AdapterView<?> parent) {}
        });
        dayContainer = view.findViewById(R.id.booking_days);
        timeContainer = view.findViewById(R.id.booking_times);
        trainerNotice = view.findViewById(R.id.booking_trainers_empty);
        trainerDetails = view.findViewById(R.id.booking_trainer_details);
        trainerDetails.setOnClickListener(v -> showTrainerDetails());
        entitlementNotice = view.findViewById(R.id.booking_entitlement);
        buyPackage = view.findViewById(R.id.booking_buy_package);
        buyPackage.setOnClickListener(v -> ((MainActivity) requireActivity()).openPackages());
        summary = view.findViewById(R.id.booking_summary);
        bookingNotice = view.findViewById(R.id.booking_notice);
        confirm = view.findViewById(R.id.booking_confirm);
        view.findViewById(R.id.booking_back).setOnClickListener(v -> goBack());
        requireActivity().getOnBackPressedDispatcher().addCallback(getViewLifecycleOwner(),
                new OnBackPressedCallback(true) {
                    @Override public void handleOnBackPressed() { goBack(); }
                });
        confirm.setOnClickListener(v -> book());
        Calendar first = Calendar.getInstance(TimeZone.getTimeZone("Asia/Ho_Chi_Minh"));
        days.clear();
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
        memberBookingsReady = false;
        memberBookingListener = repository.memberBookings(uid).addSnapshotListener((result, error) -> {
            if (getView() == null) return;
            memberBookedTimes.clear();
            memberBookingsReady = error == null && result != null;
            if (result != null) for (DocumentSnapshot booking : result.getDocuments()) {
                if ("BOOKED".equals(booking.getString("status")) && booking.getTimestamp("startsAt") != null) {
                    memberBookedTimes.add(booking.getTimestamp("startsAt").toDate().getTime());
                }
            }
            if (error != null) trainerNotice.setText("Không tải được lịch PT của bạn");
            render();
        });
        entitlementListener = repository.entitlements(uid).addSnapshotListener((result, error) -> {
            if (getView() == null) return;
            entitlements.clear();
            if (result != null) entitlements.addAll(result.getDocuments());
            entitlementsLoaded = true;
            entitlementLoadFailed = error != null;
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
        if (memberBookingListener != null) memberBookingListener.remove();
        super.onStop();
    }

    @Override
    public void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putString("trainerId", selectedTrainerId);
        state.putInt("day", selectedDay);
        int[] hours = new int[selectedHours.size()];
        int index = 0;
        for (int hour : selectedHours) hours[index++] = hour;
        state.putIntArray("hours", hours);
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
        if (!entitlementsLoaded || entitlementLoadFailed) {
            entitlementNotice.setText(entitlementLoadFailed
                    ? "Không tải được gói PT" : "Đang tải gói PT...");
            buyPackage.setVisibility(View.GONE);
            selectedEntitlementId = null;
            return;
        }
        DocumentSnapshot chosen = null;
        for (DocumentSnapshot item : entitlements) {
            if (!com.example.gymmanagement.data.logic.PtValidity.active(expiryMillis(item), System.currentTimeMillis())) continue;
            Long total = item.getLong("totalSessions");
            Long used = item.getLong("usedSessions");
            Long reserved = item.getLong("reservedSessions");
            if (total == null || used == null || reserved == null || total <= used + reserved) continue;
            if (chosen == null || item.getId().equals(preferredEntitlementId)) chosen = item;
        }
        selectedEntitlementId = chosen == null ? null : chosen.getId();
        if (chosen == null) {
            boolean hasPackage = false;
            for (DocumentSnapshot item : entitlements) {
                Long total = item.getLong("totalSessions");
                if (total != null && total > 0) { hasPackage = true; break; }
            }
            entitlementNotice.setText(hasPackage ? "Gói PT đã hết buổi hoặc hết hạn" : "Chưa có gói PT");
            buyPackage.setVisibility(View.VISIBLE);
        }
        else {
            long left = chosen.getLong("totalSessions") - chosen.getLong("usedSessions")
                    - chosen.getLong("reservedSessions");
            Long expiry = expiryMillis(chosen);
            java.text.SimpleDateFormat dateFormat = new java.text.SimpleDateFormat("dd/MM/yyyy",
                    java.util.Locale.forLanguageTag("vi-VN"));
            dateFormat.setTimeZone(java.util.TimeZone.getTimeZone("Asia/Ho_Chi_Minh"));
            entitlementNotice.setText("Gói PT còn " + left + " buổi"
                    + (expiry == null ? "" : " · Hết hạn " + dateFormat.format(new java.util.Date(expiry))));
            buyPackage.setVisibility(View.GONE);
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
            selectedHours.clear();
        }
        trainerDetails.setVisibility(selectedTrainerId == null ? View.GONE : View.VISIBLE);
        trainerAdapter.notifyDataSetChanged();
        if (trainerPicker.getSelectedItemPosition() != selectedPosition)
            trainerPicker.setSelection(selectedPosition);
    }

    private final class TrainerAdapter extends ArrayAdapter<String> {
        TrainerAdapter() { super(requireContext(), R.layout.pt_booking_choice); }

        @Override public int getCount() { return trainers.size() + 1; }

        @Override public boolean areAllItemsEnabled() { return false; }

        @Override public boolean isEnabled(int position) {
            return position == 0 || (slotsReady && hasFreeSlot(trainers.get(position - 1).getId()));
        }

        @Override public View getView(int position, View convertView, ViewGroup parent) {
            if (position > 0) return trainerRow(position, parent);
            TextView label = (TextView) getLayoutInflater()
                    .inflate(R.layout.pt_booking_choice, parent, false);
            label.setText("Chọn huấn luyện viên  ▾");
            return label;
        }

        @Override public View getDropDownView(int position, View convertView, ViewGroup parent) {
            if (position == 0) return getView(position, convertView, parent);
            return trainerRow(position, parent);
        }

        private View trainerRow(int position, ViewGroup parent) {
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
                    : available ? getString(R.string.booking_available) : getString(R.string.booking_unavailable));
            status.setTextColor(requireContext().getColor(available
                    ? R.color.catalog_green : R.color.catalog_secondary));
            row.setAlpha(isEnabled(position) ? 1f : 0.75f);
            return row;
        }
    }

    private boolean hasFreeSlot(String trainerId) {
        for (Calendar day : days) for (int hour : PtBookingRepository.HOURS) {
            if (isFree(trainerId, day, hour)) return true;
        }
        return false;
    }

    private void showTrainerDetails() {
        if (selectedTrainerId == null) {
            android.widget.Toast.makeText(requireContext(), "Chọn PT để xem thông tin",
                    android.widget.Toast.LENGTH_SHORT).show();
            return;
        }
        for (DocumentSnapshot trainer : trainers) {
            if (!trainer.getId().equals(selectedTrainerId)) continue;
            View profile = getLayoutInflater().inflate(R.layout.pt_trainer_profile_dialog, null);
            ((TextView) profile.findViewById(R.id.trainer_profile_name))
                    .setText(displayValue(trainer.getString("name")));
            ((TextView) profile.findViewById(R.id.trainer_profile_phone))
                    .setText(displayValue(trainer.getString("phone")));
            ((TextView) profile.findViewById(R.id.trainer_profile_specialty))
                    .setText(displayValue(trainer.getString("specialty")));
            ((TextView) profile.findViewById(R.id.trainer_profile_notes))
                    .setText(displayValue(trainer.getString("description")));
            AlertDialog dialog = new AlertDialog.Builder(requireContext()).setView(profile).create();
            dialog.show();
            if (dialog.getWindow() != null) {
                dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
            }
            profile.findViewById(R.id.trainer_profile_close).setOnClickListener(v -> dialog.dismiss());
            return;
        }
    }

    private static String displayValue(String value) {
        return value == null || value.isBlank() ? "Chưa cập nhật" : value;
    }

    private static Long expiryMillis(DocumentSnapshot item) {
        var expiry = item.getTimestamp("expiresAt");
        return expiry == null ? null : expiry.toDate().getTime();
    }

    private boolean entitlementCovers(long startsAt) {
        for (DocumentSnapshot item : entitlements) {
            if (item.getId().equals(selectedEntitlementId))
                return com.example.gymmanagement.data.logic.PtValidity.covers(
                        expiryMillis(item), System.currentTimeMillis(), startsAt);
        }
        return false;
    }

    private boolean isFree(String trainerId, Calendar day, int hour) {
        String slotId = PtBookingRepository.slotId(trainerId, day, hour);
        return PtBookingRepository.startMillis(day, hour) > System.currentTimeMillis()
                && entitlementCovers(PtBookingRepository.startMillis(day, hour))
                && !memberBookedTimes.contains(PtBookingRepository.startMillis(day, hour))
                && !occupied.contains(slotId);
    }

    private void renderDays() {
        dayContainer.removeAllViews();
        for (int i = 0; i < days.size(); i++) {
            final int position = i;
            TextView chip = (TextView) getLayoutInflater()
                    .inflate(R.layout.pt_booking_day, dayContainer, false);
            int weekday = days.get(i).get(Calendar.DAY_OF_WEEK);
            chip.setText((weekday == Calendar.SUNDAY ? "CN" : "T" + weekday)
                    + "\n" + days.get(i).get(Calendar.DAY_OF_MONTH));
            boolean available = selectedTrainerId == null;
            if (!available) for (int hour : PtBookingRepository.HOURS) {
                if (isFree(selectedTrainerId, days.get(i), hour)) {
                    available = true;
                    break;
                }
            }
            if (!available) {
                chip.setBackgroundResource(R.drawable.pt_booking_unavailable);
                chip.setEnabled(false);
            } else if (selectedDay == i) select(chip);
            final boolean dayAvailable = available;
            chip.setOnClickListener(v -> {
                if (submitting || !dayAvailable) return;
                selectedDay = position;
                selectedHours.clear();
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
            boolean free = slotsReady && memberBookingsReady && selectedTrainerId != null
                    && isFree(selectedTrainerId, days.get(selectedDay), hour);
            if (!free) {
                chip.setBackgroundResource(R.drawable.pt_booking_unavailable);
                chip.setTextColor(requireContext().getColor(R.color.catalog_secondary));
                chip.setPaintFlags(chip.getPaintFlags() | android.graphics.Paint.STRIKE_THRU_TEXT_FLAG);
                chip.setEnabled(false);
            } else if (selectedHours.contains(hour)) select(chip);
            chip.setOnClickListener(v -> {
                if (submitting || !free) return;
                if (selectedHours.contains(hour)) selectedHours.remove(hour);
                else selectedHours.add(hour);
                renderTimes();
                renderSummary();
            });
            timeContainer.addView(chip);
        }
    }

    private void renderSummary() {
        selectedHours.removeIf(hour -> selectedTrainerId == null
                || !isFree(selectedTrainerId, days.get(selectedDay), hour));
        int remaining = remainingSessions();
        boolean overLimit = selectedHours.size() > remaining;
        boolean ready = !submitting && selectedEntitlementId != null
                && selectedTrainerId != null && !selectedHours.isEmpty()
                && slotsReady && memberBookingsReady && !overLimit;
        confirm.setEnabled(ready);
        confirm.setText(submitting ? R.string.booking_progress : R.string.booking_confirm_label);
        bookingNotice.setTextColor(requireContext().getColor(R.color.catalog_rust));
        if (overLimit) {
            summary.setText(getString(R.string.booking_pick_time));
            bookingNotice.setText("Bạn chỉ còn " + remaining + " buổi PT, hãy bỏ bớt "
                    + (selectedHours.size() - remaining) + " ca đã chọn.");
            bookingNotice.setVisibility(View.VISIBLE);
            return;
        }
        bookingNotice.setVisibility(View.GONE);
        if (!ready) {
            if (!slotsReady || !memberBookingsReady || submitting) {
                summary.setText(R.string.booking_pending);
            } else if (selectedEntitlementId == null) {
                summary.setText(entitlementNotice.getText());
            } else if (selectedTrainerId == null) {
                summary.setText(R.string.booking_pick_trainer);
            } else {
                boolean available = false;
                for (int i = 0; i < timeContainer.getChildCount(); i++) {
                    if (timeContainer.getChildAt(i).isEnabled()) {
                        available = true;
                        break;
                    }
                }
                summary.setText(available ? R.string.booking_pick_time : R.string.booking_no_slots);
            }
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
        SimpleDateFormat clock = new SimpleDateFormat("HH:mm", Locale.ROOT);
        clock.setTimeZone(TimeZone.getTimeZone("Asia/Ho_Chi_Minh"));
        List<Integer> hours = new ArrayList<>(selectedHours);
        Collections.sort(hours);
        StringBuilder times = new StringBuilder();
        for (int hour : hours) {
            if (times.length() > 0) times.append(", ");
            long end = PtBookingRepository.startMillis(day, hour)
                    + GymRules.PT_DURATION_MINUTES * 60_000L;
            times.append(String.format(Locale.ROOT, "%02d:00", hour)).append("–").append(clock.format(end));
        }
        summary.setText("HLV " + trainerName + " · " + date.format(day.getTime()) + "\n" + times);
        confirm.setText("Xác nhận đặt " + hours.size() + " buổi");
    }

    private void book() {
        if (submitting || selectedEntitlementId == null || selectedTrainerId == null
                || selectedHours.isEmpty() || selectedHours.size() > remainingSessions()) return;
        submitting = true;
        trainerPicker.setEnabled(false);
        bookingNotice.setVisibility(View.GONE);
        renderSummary();
        List<Integer> hours = new ArrayList<>(selectedHours);
        Collections.sort(hours);
        bookNext(selectedEntitlementId, selectedTrainerId,
                (Calendar) days.get(selectedDay).clone(), hours, 0);
    }

    private void bookNext(String entitlementId, String trainerId, Calendar day,
                          List<Integer> hours, int index) {
        if (index >= hours.size()) {
            submitting = false;
            if (getView() == null) return;
            trainerPicker.setEnabled(true);
            selectedHours.clear();
            render();
            bookingNotice.setTextColor(requireContext().getColor(R.color.catalog_green));
            bookingNotice.setText("Đặt lịch PT thành công");
            bookingNotice.setVisibility(View.VISIBLE);
            return;
        }
        repository.book(entitlementId, trainerId, day, hours.get(index))
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        bookNext(entitlementId, trainerId, day, hours, index + 1);
                        return;
                    }
                    submitting = false;
                    if (getView() == null) return;
                    trainerPicker.setEnabled(true);
                    if (index > 0) {
                        selectedHours.clear();
                        render();
                        bookingNotice.setText("Đã đặt " + index + "/" + hours.size()
                                + " buổi. Ca còn lại không đặt được.");
                        bookingNotice.setVisibility(View.VISIBLE);
                    } else {
                        renderSummary();
                        bookingNotice.setText("Ca này không còn trống hoặc gói PT đã hết lượt.");
                        bookingNotice.setVisibility(View.VISIBLE);
                    }
                });
    }

    private int remainingSessions() {
        for (DocumentSnapshot item : entitlements) {
            if (!item.getId().equals(selectedEntitlementId)) continue;
            if (!com.example.gymmanagement.data.logic.PtValidity.active(expiryMillis(item), System.currentTimeMillis())) return 0;
            Long total = item.getLong("totalSessions");
            Long used = item.getLong("usedSessions");
            Long reserved = item.getLong("reservedSessions");
            if (total == null || used == null || reserved == null) return 0;
            return (int) Math.max(0, total - used - reserved);
        }
        return 0;
    }

    private String remainingNotice() {
        int remaining = remainingSessions();
        return "Bạn chỉ còn " + remaining + " buổi PT, hãy bỏ bớt "
                + Math.max(1, selectedHours.size() - remaining) + " ca đã chọn.";
    }

    private void select(TextView chip) {
        chip.setSelected(true);
        chip.setBackgroundResource(R.drawable.pt_booking_selected);
        chip.setTextColor(requireContext().getColor(R.color.account_white));
    }

    private String initials(String name) {
        if (name == null || name.isBlank()) return "PT";
        String[] parts = name.trim().split("\\s+");
        String first = parts[Math.max(0, parts.length - 2)].substring(0, 1);
        String last = parts.length > 1 ? parts[parts.length - 1].substring(0, 1) : "";
        return (first + last).toUpperCase(Locale.forLanguageTag("vi-VN"));
    }

    private void goBack() {
        ((MainActivity) requireActivity()).openMemberHome();
    }
}
