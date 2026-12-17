package com.example.gymmanagement.ui.pt;

import android.app.DatePickerDialog;
import android.os.Bundle;
import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Filter;
import android.widget.Filterable;
import android.widget.TextView;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import androidx.activity.OnBackPressedCallback;
import androidx.fragment.app.Fragment;
import com.example.gymmanagement.MainActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.example.gymmanagement.R;
import com.example.gymmanagement.data.repository.MemberRepository;
import com.example.gymmanagement.data.repository.TrainerRepository;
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
    private final List<TrainerOption> trainerOptions = new ArrayList<>();
    private ListenerRegistration bookingListener, trainerListener, memberListener;
    private Calendar day = Calendar.getInstance();
    private TextView notice;
    private MaterialAutoCompleteTextView trainerFilter;
    private TrainerFilterAdapter trainerFilterAdapter;
    private String selectedTrainerId = "";

    public AdminPtScheduleFragment() {
        super(R.layout.pt_admin_schedule);
    }

    @Override
    public void onViewCreated(View view, Bundle state) {
        notice = view.findViewById(R.id.pt_schedule_notice);
        trainerFilter = view.findViewById(R.id.pt_schedule_trainer);
        trainerFilter.setThreshold(0);
        trainerFilter.setOnClickListener(v -> trainerFilter.showDropDown());
        trainerFilterAdapter = new TrainerFilterAdapter(requireContext());
        trainerFilter.setAdapter(trainerFilterAdapter);
        trainerFilterAdapter.setOptions(trainerOptions);
        trainerFilter.setText("", false);
        trainerFilter.setOnItemClickListener((parent, itemView, position, id) -> {
            TrainerOption selected = trainerFilterAdapter.getItem(position);
            if (selected == null) return;
            selectedTrainerId = selected.id;
            trainerFilter.setText(selected.name, false);
            trainerFilter.dismissDropDown();
            adapter.filter();
        });
        trainerFilter.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (s.length() == 0 && !selectedTrainerId.isEmpty()) {
                    selectedTrainerId = "";
                    adapter.filter();
                }
            }
            @Override public void afterTextChanged(android.text.Editable s) { }
        });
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
        view.findViewById(R.id.pt_week_previous).setOnClickListener(v -> {
            day.set(Calendar.DAY_OF_MONTH, 1);
            day.add(Calendar.MONTH, -1);
            showDate(date);
            adapter.filter();
        });
        view.findViewById(R.id.pt_week_next).setOnClickListener(v -> {
            day.set(Calendar.DAY_OF_MONTH, 1);
            day.add(Calendar.MONTH, 1);
            showDate(date);
            adapter.filter();
        });
        view.findViewById(R.id.pt_days_previous).setOnClickListener(v -> {
            day.add(Calendar.DAY_OF_MONTH, -7); showDate(date); adapter.filter();
        });
        view.findViewById(R.id.pt_days_next).setOnClickListener(v -> {
            day.add(Calendar.DAY_OF_MONTH, 7); showDate(date); adapter.filter();
        });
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
        label.setText("Tháng " + (day.get(Calendar.MONTH) + 1) + ", " + day.get(Calendar.YEAR));
        ViewGroup week = requireView().findViewById(R.id.pt_schedule_week);
        week.removeAllViews();
        Calendar first = (Calendar) day.clone();
        first.add(Calendar.DAY_OF_MONTH, -(first.get(Calendar.DAY_OF_WEEK) + 5) % 7);
        for (int i = 0; i < 7; i++) {
            Calendar date = (Calendar) first.clone();
            date.add(Calendar.DAY_OF_MONTH, i);
            View cell = getLayoutInflater().inflate(R.layout.pt_schedule_day, week, false);
            TextView chip = cell.findViewById(R.id.pt_day_label);
            chip.setText((i == 6 ? "CN" : "T" + (i + 2)) + "\n" + date.get(Calendar.DAY_OF_MONTH));
            boolean selected = sameDay(date, day);
            boolean today = sameDay(date, Calendar.getInstance());
            chip.setSelected(selected);
            chip.setActivated(today);
            cell.findViewById(R.id.pt_today_line).setVisibility(today && selected ? View.VISIBLE : View.INVISIBLE);
            cell.setOnClickListener(v -> { day = date; showDate(label); adapter.filter(); });
            week.addView(cell);
        }
    }

    private static boolean sameDay(Calendar first, Calendar second) {
        return first.get(Calendar.YEAR) == second.get(Calendar.YEAR)
                && first.get(Calendar.DAY_OF_YEAR) == second.get(Calendar.DAY_OF_YEAR);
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
            trainerOptions.clear();
            for (DocumentSnapshot trainer : result.getDocuments()) {
                trainerOptions.add(new TrainerOption(trainer.getId(), trainer.getString("name")));
            }
            boolean selectedStillExists = false;
            for (TrainerOption option : trainerOptions) {
                if (selectedTrainerId.equals(option.id)) selectedStillExists = true;
            }
            if (!selectedStillExists) selectedTrainerId = "";
            trainerFilterAdapter.setOptions(trainerOptions);
            String displayedName = "";
            for (TrainerOption option : trainerOptions) {
                if (selectedTrainerId.equals(option.id)) displayedName = option.name;
            }
            trainerFilter.setText(displayedName, false);
            adapter.filter();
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
            for (DocumentSnapshot booking : all) {
                Timestamp time = booking.getTimestamp("startsAt");
                if (time == null) continue;
                long millis = time.toDate().getTime();
                if (millis >= from && millis < to
                        && (selectedTrainerId.isEmpty()
                        || selectedTrainerId.equals(booking.getString("trainerId")))) {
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
            row.time.setText(clock.format(start.toDate()) + "\n"
                    + (end == null ? "?" : clock.format(end.toDate())));
            row.names.setText("PT " + booking.getString("trainerName"));
            ((TextView) row.itemView.findViewById(R.id.pt_schedule_member)).setText(
                    memberNames.getOrDefault(booking.getString("memberId"), "Hội viên"));
            String status = booking.getString("status");
            row.status.setSelected("COMPLETED".equals(status));
            row.status.setActivated("CANCELLED".equals(status));
            boolean booked = "BOOKED".equals(status);
            boolean ended = end != null && end.toDate().getTime() <= System.currentTimeMillis();
            row.status.setText("COMPLETED".equals(status) ? "Hoàn thành"
                    : "CANCELLED".equals(status) ? "Đã hủy · hoàn lượt"
                    : booked && ended ? "Đã qua · mất lượt"
                    : booked && Boolean.TRUE.equals(booking.getBoolean("sessionCharged"))
                    ? "Đã đặt · đã trừ lượt" : "Đã đặt");
        }
    }

    private static final class TrainerOption {
        final String id;
        final String name;
        TrainerOption(String id, String name) {
            this.id = id;
            this.name = name == null || name.isBlank() ? "PT" : name;
        }
        @Override public String toString() { return name; }
    }

    private static final class TrainerFilterAdapter extends ArrayAdapter<TrainerOption>
            implements Filterable {
        private final List<TrainerOption> allOptions = new ArrayList<>();
        private final List<TrainerOption> visibleOptions = new ArrayList<>();
        private final Filter filter = new Filter() {
            @Override protected FilterResults performFiltering(CharSequence constraint) {
                String query = constraint == null ? "" : constraint.toString().trim();
                List<TrainerOption> matches = new ArrayList<>();
                for (TrainerOption option : allOptions) {
                    if (query.isEmpty() || option.name.toLowerCase(Locale.ROOT)
                            .contains(query.toLowerCase(Locale.ROOT))) matches.add(option);
                }
                FilterResults results = new FilterResults();
                results.values = matches;
                results.count = matches.size();
                return results;
            }

            @Override protected void publishResults(CharSequence constraint, FilterResults results) {
                visibleOptions.clear();
                if (results.values instanceof List<?>) {
                    for (Object value : (List<?>) results.values) {
                        if (value instanceof TrainerOption) visibleOptions.add((TrainerOption) value);
                    }
                }
                clear();
                addAll(visibleOptions);
                notifyDataSetChanged();
            }

            @Override public CharSequence convertResultToString(Object resultValue) {
                return resultValue instanceof TrainerOption ? ((TrainerOption) resultValue).name : "";
            }
        };

        TrainerFilterAdapter(Context context) {
            super(context, R.layout.pt_filter_item, new ArrayList<>());
        }

        void setOptions(List<TrainerOption> options) {
            allOptions.clear();
            allOptions.addAll(options);
            filter.filter("");
        }

        @Override public Filter getFilter() { return filter; }
    }

    private static final class BookingRow extends RecyclerView.ViewHolder {
        final TextView time, names, status;
        BookingRow(View view) {
            super(view);
            time = view.findViewById(R.id.pt_schedule_time);
            names = view.findViewById(R.id.pt_schedule_names);
            status = view.findViewById(R.id.pt_schedule_status);
        }
    }
}
