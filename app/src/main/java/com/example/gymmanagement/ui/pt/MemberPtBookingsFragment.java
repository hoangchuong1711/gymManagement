package com.example.gymmanagement.ui.pt;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.example.gymmanagement.MainActivity;
import com.example.gymmanagement.R;
import com.example.gymmanagement.data.repository.PtBookingManagementRepository;
import com.example.gymmanagement.data.repository.PtBookingRepository;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.ListenerRegistration;
import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public final class MemberPtBookingsFragment extends Fragment {
    private final List<DocumentSnapshot> bookings = new ArrayList<>();
    private ListenerRegistration listener, entitlementListener;
    private final List<DocumentSnapshot> activeBookings = new ArrayList<>();
    private final List<DocumentSnapshot> expiredBookings = new ArrayList<>();
    private BookingAdapter activeAdapter, expiredAdapter;
    private SectionAdapter activeHeading, expiredHeading;
    private final android.os.Handler refreshHandler = new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable refreshSections = new Runnable() {
        @Override public void run() {
            if (getView() == null) return;
            sortSections();
            updateEmptyState();
            refreshHandler.postDelayed(this, 30_000);
        }
    };
    private TextView notice;
    private TextView addButton;
    private boolean hasPtPackage, hasAvailableSessions;
    private boolean entitlementsLoaded, entitlementsLoadFailed;
    private boolean bookingsLoadFailed;

    public MemberPtBookingsFragment() { super(R.layout.pt_member_bookings); }

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        notice = view.findViewById(R.id.member_pt_bookings_notice);
        RecyclerView list = view.findViewById(R.id.member_pt_bookings_list);
        list.setLayoutManager(new LinearLayoutManager(requireContext()));
        activeAdapter = new BookingAdapter(activeBookings);
        expiredAdapter = new BookingAdapter(expiredBookings);
        activeHeading = new SectionAdapter("Lịch đã đặt", activeBookings);
        expiredHeading = new SectionAdapter("Lịch sử", expiredBookings);
        list.setAdapter(new androidx.recyclerview.widget.ConcatAdapter(
                activeHeading, activeAdapter, expiredHeading, expiredAdapter));
        view.findViewById(R.id.member_pt_bookings_back).setOnClickListener(v ->
                ((MainActivity) requireActivity()).openMemberHome());
        addButton = view.findViewById(R.id.member_pt_bookings_add);
        addButton.setOnClickListener(v -> {
            MainActivity activity = (MainActivity) requireActivity();
            if (hasAvailableSessions) activity.openPtBooking();
            else activity.openPackages();
        });
    }

    @Override public void onStart() {
        super.onStart();
        refreshHandler.post(refreshSections);
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null) return;
        listener = new PtBookingRepository().memberBookings(uid).addSnapshotListener((result, error) -> {
            if (getView() == null) return;
            bookingsLoadFailed = error != null;
            bookings.clear();
            if (result != null) bookings.addAll(result.getDocuments());
            sortSections();
            updateEmptyState();
        });
        entitlementListener = new PtBookingRepository().entitlements(uid).addSnapshotListener((result, error) -> {
            if (getView() == null) return;
            hasPtPackage = false;
            hasAvailableSessions = false;
            entitlementsLoaded = true;
            entitlementsLoadFailed = error != null;
            if (result != null) for (DocumentSnapshot item : result.getDocuments()) {
                Long total = item.getLong("totalSessions");
                if (total != null && total > 0) {
                    hasPtPackage = true;
                    Long used = item.getLong("usedSessions");
                    Long reserved = item.getLong("reservedSessions");
                    if (used != null && reserved != null && total > used + reserved) {
                        hasAvailableSessions = true;
                    }
                }
            }
            updateEmptyState();
        });
    }

    private static long startTime(DocumentSnapshot booking) {
        var start = booking.getTimestamp("startsAt");
        return start == null ? 0 : start.toDate().getTime();
    }

    private static boolean upcoming(DocumentSnapshot booking, long now) {
        var end = booking.getTimestamp("endsAt");
        long endTime = end == null ? startTime(booking) : end.toDate().getTime();
        return "BOOKED".equals(booking.getString("status")) && endTime > now;
    }

    private static long endTime(DocumentSnapshot booking) {
        var end = booking.getTimestamp("endsAt");
        return end == null ? startTime(booking) : end.toDate().getTime();
    }

    private void sortSections() {
        long now = System.currentTimeMillis();
        activeBookings.clear();
        expiredBookings.clear();
        for (DocumentSnapshot booking : bookings) {
            (upcoming(booking, now) ? activeBookings : expiredBookings).add(booking);
        }
        activeBookings.sort(Comparator.comparingLong(MemberPtBookingsFragment::startTime));
        // Cancelled sessions stay in history, after sessions that have actually ended.
        expiredBookings.sort(Comparator
                .comparing((DocumentSnapshot b) -> "CANCELLED".equals(b.getString("status")))
                .thenComparing(Comparator.comparingLong(MemberPtBookingsFragment::endTime).reversed()));
        activeHeading.notifyDataSetChanged();
        expiredHeading.notifyDataSetChanged();
        activeAdapter.notifyDataSetChanged();
        expiredAdapter.notifyDataSetChanged();
    }

    private void updateEmptyState() {
        if (!entitlementsLoaded) {
            notice.setText("Đang kiểm tra gói PT...");
            addButton.setVisibility(View.GONE);
            return;
        }
        addButton.setVisibility(View.VISIBLE);
        if (entitlementsLoadFailed) {
            notice.setText("Không tải được gói PT");
            addButton.setVisibility(View.GONE);
        } else if (bookingsLoadFailed) notice.setText("Không tải được lịch PT");
        else if (!hasPtPackage && bookings.isEmpty()) notice.setText("Bạn chưa có gói PT nào");
        else if (!hasAvailableSessions && bookings.isEmpty()) notice.setText("Gói PT của bạn đã hết buổi");
        else if (bookings.isEmpty()) notice.setText("Bạn chưa đặt buổi PT nào");
        else notice.setText(getString(R.string.booking_counts, activeBookings.size(), expiredBookings.size()));
        addButton.setText(hasAvailableSessions ? "+ Đặt buổi PT" : "Mua gói PT");
    }

    @Override public void onStop() {
        refreshHandler.removeCallbacks(refreshSections);
        if (listener != null) listener.remove();
        if (entitlementListener != null) entitlementListener.remove();
        super.onStop();
    }

    private final class BookingAdapter extends RecyclerView.Adapter<BookingRow> {
        private final List<DocumentSnapshot> section;
        BookingAdapter(List<DocumentSnapshot> section) { this.section = section; }
        @NonNull @Override public BookingRow onCreateViewHolder(@NonNull ViewGroup parent, int type) {
            View row = LayoutInflater.from(parent.getContext()).inflate(R.layout.pt_member_booking_item, parent, false);
            return new BookingRow(row);
        }
        @Override public int getItemCount() { return section.size(); }
        @Override public void onBindViewHolder(@NonNull BookingRow row, int position) {
            DocumentSnapshot booking = section.get(position);
            DateFormat date = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT,
                    Locale.forLanguageTag("vi-VN"));
            Date startsAt = booking.getTimestamp("startsAt") == null ? null
                    : booking.getTimestamp("startsAt").toDate();
            Date endsAt = booking.getTimestamp("endsAt") == null ? null
                    : booking.getTimestamp("endsAt").toDate();
            row.time.setText(startsAt == null ? "Chưa có thời gian"
                    : date.format(startsAt) + (endsAt == null ? "" : " – " +
                    DateFormat.getTimeInstance(DateFormat.SHORT, Locale.forLanguageTag("vi-VN")).format(endsAt)));
            row.trainer.setText("HLV " + booking.getString("trainerName"));
            String status = booking.getString("status");
            boolean booked = "BOOKED".equals(status);
            Date endForStatus = endsAt;
            boolean sessionEnded = endForStatus != null && endForStatus.getTime() <= System.currentTimeMillis();
            boolean cancelled = "CANCELLED".equals(status);
            row.status.setBackgroundResource(cancelled ? R.drawable.package_flow_orange : R.drawable.package_flow_blue);
            row.status.setTextColor(requireContext().getColor(cancelled ? R.color.catalog_rust : R.color.catalog_green));
            row.status.setText("COMPLETED".equals(status) ? "Hoàn thành"
                    : cancelled ? "Đã hủy · hoàn lượt"
                    : sessionEnded ? "Đã qua · mất lượt"
                    : Boolean.TRUE.equals(booking.getBoolean("sessionCharged"))
                    ? "Đã đặt · đã trừ lượt" : "Đã đặt");
            long cutoff = startsAt == null ? Long.MIN_VALUE
                    : startsAt.getTime() - 24L * 60 * 60 * 1_000;
            boolean canCancel = booked && cutoff > System.currentTimeMillis();
            row.cancel.setVisibility(canCancel ? View.VISIBLE : View.GONE);
            row.cancel.setText("Hủy lịch");
            row.cancel.setEnabled(canCancel);
            row.cancel.setOnClickListener(v -> com.example.gymmanagement.ui.common.GymDialogs.information(requireContext(),
                            "Hủy lịch PT?", "HLV " + booking.getString("trainerName"),
                            row.time.getText() + "\n\nHủy buổi này sẽ hoàn lại 1 buổi PT vào gói. Bạn muốn tiếp tục?")
                    .setNegativeButton("Giữ lịch", null)
                    .setPositiveButton("Hủy lịch", (dialog, which) -> {
                        row.cancel.setEnabled(false);
                        new PtBookingManagementRepository().cancel(booking.getId())
                                .addOnCompleteListener(task -> {
                                    if (!isAdded()) return;
                                    if (!task.isSuccessful()) row.cancel.setEnabled(canCancel);
                                    Toast.makeText(requireContext(), task.isSuccessful()
                                            ? "Đã hủy lịch và hoàn lại 1 buổi PT"
                                            : "Không thể hủy lịch. Có thể đã quá hạn 24 giờ.",
                                            Toast.LENGTH_SHORT).show();
                                });
                    }).show());
        }
    }

    private static final class SectionAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
        private final String title;
        private final List<DocumentSnapshot> items;
        SectionAdapter(String title, List<DocumentSnapshot> items) {
            this.title = title;
            this.items = items;
        }
        @Override public int getItemCount() { return items.isEmpty() ? 0 : 1; }
        @NonNull @Override public RecyclerView.ViewHolder onCreateViewHolder(
                @NonNull ViewGroup parent, int type) {
            return new RecyclerView.ViewHolder(LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.pt_booking_section, parent, false)) {};
        }
        @Override public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
            ((TextView) holder.itemView).setText(title + " · " + items.size() + " buổi");
        }
    }

    private static final class BookingRow extends RecyclerView.ViewHolder {
        final TextView time, trainer, status;
        final TextView cancel;
        BookingRow(View view) {
            super(view);
            time = view.findViewById(R.id.pt_member_booking_time);
            trainer = view.findViewById(R.id.pt_member_booking_trainer);
            status = view.findViewById(R.id.pt_member_booking_status);
            cancel = view.findViewById(R.id.pt_member_booking_cancel);
        }
    }
}
