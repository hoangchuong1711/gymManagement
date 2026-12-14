package com.example.gymmanagement.ui.pt;

import android.app.DatePickerDialog;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;
import androidx.activity.OnBackPressedCallback;
import androidx.fragment.app.Fragment;
import com.example.gymmanagement.MainActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.example.gymmanagement.R;
import com.example.gymmanagement.data.repository.MemberRepository;
import com.example.gymmanagement.data.repository.TrainerRepository;
import com.example.gymmanagement.data.repository.PtBookingManagementRepository;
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

public final class AdminPtScheduleFragment extends Fragment {
    private final MemberRepository members = new MemberRepository();
    private final TrainerRepository trainers = new TrainerRepository();
    private final BookingAdapter adapter = new BookingAdapter();
    private final List<String> trainerIds = new ArrayList<>();
    private final List<String> trainerNames = new ArrayList<>();
    private ListenerRegistration bookingListener, trainerListener, memberListener;
    private Calendar day = Calendar.getInstance();
    private TextView notice;
    private Spinner trainerFilter;

    public AdminPtScheduleFragment() {
        super(R.layout.pt_admin_schedule);
    }

    @Override
    public void onViewCreated(View view, Bundle state) {
        notice = view.findViewById(R.id.pt_schedule_notice);
        trainerFilter = view.findViewById(R.id.pt_schedule_trainer);
        view.findViewById(R.id.pt_schedule_back).setOnClickListener(v ->
                ((MainActivity) requireActivity()).openAdminHome());
        requireActivity().getOnBackPressedDispatcher().addCallback(getViewLifecycleOwner(),
                new OnBackPressedCallback(true) {
                    @Override public void handleOnBackPressed() {
                        ((MainActivity) requireActivity()).openAdminHome();
                    }
                });
        TextView date = view.findViewById(R.id.pt_schedule_date);
        date.setOnClickListener(v -> new DatePickerDialog(requireContext(), (picker, year, month, dayOfMonth) -> {
            day.set(year, month, dayOfMonth);
            showDate(date);
            adapter.filter();
        }, day.get(Calendar.YEAR), day.get(Calendar.MONTH), day.get(Calendar.DAY_OF_MONTH)).show());
        showDate(date);
        trainerFilter.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent, View item, int position, long id) {
                adapter.filter();
            }
            @Override public void onNothingSelected(AdapterView<?> parent) {}
        });
        RecyclerView list = view.findViewById(R.id.pt_schedule_list);
        list.setLayoutManager(new LinearLayoutManager(requireContext()));
        list.setAdapter(adapter);
    }

    private void showDate(TextView label) {
        label.setText("Ngày " + DateFormat.getDateInstance(DateFormat.SHORT,
                Locale.forLanguageTag("vi-VN")).format(day.getTime()) + "  ▾");
    }

    @Override
    public void onStart() {
        super.onStart();
        bookingListener = members.ptBookings().addSnapshotListener((result, error) -> {
            if (getView() == null) return;
            if (error != null || result == null) {
                notice.setText("Không tải được lịch PT");
                return;
            }
            adapter.setBookings(result.getDocuments());
        });
        trainerListener = trainers.list(false).addSnapshotListener((result, error) -> {
            if (getView() == null || error != null || result == null) return;
            trainerIds.clear();
            trainerNames.clear();
            trainerIds.add("");
            trainerNames.add("Tất cả PT");
            for (DocumentSnapshot trainer : result.getDocuments()) {
                trainerIds.add(trainer.getId());
                trainerNames.add(trainer.getString("name"));
            }
            ArrayAdapter<String> filterAdapter = new ArrayAdapter<>(requireContext(),
                    R.layout.pt_filter_item, trainerNames);
            filterAdapter.setDropDownViewResource(R.layout.pt_filter_item);
            trainerFilter.setAdapter(filterAdapter);
        });
        memberListener = members.members().addSnapshotListener((result, error) -> {
            if (getView() == null || error != null || result == null) return;
            adapter.setMembers(result.getDocuments());
        });
    }

    @Override
    public void onStop() {
        if (bookingListener != null) bookingListener.remove();
        if (trainerListener != null) trainerListener.remove();
        if (memberListener != null) memberListener.remove();
        super.onStop();
    }

    private final class BookingAdapter extends RecyclerView.Adapter<BookingRow> {
        private final List<DocumentSnapshot> all = new ArrayList<>();
        private final List<DocumentSnapshot> visible = new ArrayList<>();
        private final Map<String, String> memberNames = new HashMap<>();

        void setBookings(List<DocumentSnapshot> bookings) {
            all.clear();
            all.addAll(bookings);
            filter();
        }

        void setMembers(List<DocumentSnapshot> users) {
            memberNames.clear();
            for (DocumentSnapshot user : users) memberNames.put(user.getId(), user.getString("name"));
            notifyDataSetChanged();
        }

        void filter() {
            visible.clear();
            Calendar start = (Calendar) day.clone();
            start.set(Calendar.HOUR_OF_DAY, 0);
            start.set(Calendar.MINUTE, 0);
            start.set(Calendar.SECOND, 0);
            start.set(Calendar.MILLISECOND, 0);
            long from = start.getTimeInMillis();
            start.add(Calendar.DAY_OF_MONTH, 1);
            long to = start.getTimeInMillis();
            int selected = trainerFilter.getSelectedItemPosition();
            String trainerId = selected > 0 && selected < trainerIds.size()
                    ? trainerIds.get(selected) : "";
            for (DocumentSnapshot booking : all) {
                Timestamp time = booking.getTimestamp("startsAt");
                if (time == null) continue;
                long millis = time.toDate().getTime();
                if (millis >= from && millis < to
                        && (trainerId.isEmpty() || trainerId.equals(booking.getString("trainerId")))) {
                    visible.add(booking);
                }
            }
            visible.sort((a, b) -> Long.compare(a.getTimestamp("startsAt").toDate().getTime(),
                    b.getTimestamp("startsAt").toDate().getTime()));
            notice.setText(visible.isEmpty() ? "Không có lịch PT trong ngày" : visible.size() + " buổi PT");
            notifyDataSetChanged();
        }

        @Override
        public BookingRow onCreateViewHolder(ViewGroup parent, int type) {
            View view = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.pt_schedule_item, parent, false);
            return new BookingRow(view);
        }

        @Override public int getItemCount() { return visible.size(); }

        @Override
        public void onBindViewHolder(BookingRow row, int position) {
            DocumentSnapshot booking = visible.get(position);
            DateFormat clock = DateFormat.getTimeInstance(DateFormat.SHORT,
                    Locale.forLanguageTag("vi-VN"));
            Timestamp start = booking.getTimestamp("startsAt");
            Timestamp end = booking.getTimestamp("endsAt");
            row.time.setText(clock.format(start.toDate()) + " - "
                    + (end == null ? "?" : clock.format(end.toDate())));
            row.names.setText("PT " + booking.getString("trainerName") + " · "
                    + memberNames.getOrDefault(booking.getString("memberId"), "Hội viên"));
            String status = booking.getString("status");
            row.status.setText("COMPLETED".equals(status) ? "Hoàn thành"
                    : "CANCELLED".equals(status) ? "Đã hủy" : "Đã đặt");
            boolean booked = "BOOKED".equals(status);
            row.complete.setVisibility(booked ? View.VISIBLE : View.GONE);
            boolean ended = end != null && end.toDate().getTime() <= System.currentTimeMillis();
            row.complete.setEnabled(ended);
            row.complete.setText(ended ? "Xác nhận đã tập" : "Chưa kết thúc buổi tập");
            row.complete.setOnClickListener(v -> new AlertDialog.Builder(requireContext())
                    .setMessage("Xác nhận hội viên đã hoàn thành buổi tập này?")
                    .setNegativeButton("Hủy", null)
                    .setPositiveButton("Xác nhận", (dialog, which) -> {
                        row.complete.setEnabled(false);
                        new PtBookingManagementRepository().complete(booking.getId())
                                .addOnCompleteListener(task -> {
                                    if (!isAdded()) return;
                                    if (!task.isSuccessful()) row.complete.setEnabled(ended);
                                    Toast.makeText(requireContext(), task.isSuccessful()
                                            ? "Đã xác nhận buổi tập và trừ 1 lượt PT"
                                            : "Không thể xác nhận buổi tập", Toast.LENGTH_SHORT).show();
                                });
                    }).show());
        }
    }

    private static final class BookingRow extends RecyclerView.ViewHolder {
        final TextView time, names, status;
        final TextView complete;
        BookingRow(View view) {
            super(view);
            time = view.findViewById(R.id.pt_schedule_time);
            names = view.findViewById(R.id.pt_schedule_names);
            status = view.findViewById(R.id.pt_schedule_status);
            complete = view.findViewById(R.id.pt_schedule_complete);
        }
    }
}
