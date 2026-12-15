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
    private BookingAdapter adapter;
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
        adapter = new BookingAdapter();
        list.setAdapter(adapter);
        view.findViewById(R.id.member_pt_bookings_back).setOnClickListener(v ->
                ((MainActivity) requireActivity()).openMemberHome());
        addButton = view.findViewById(R.id.member_pt_bookings_add);
        addButton.setOnClickListener(v -> {
            MainActivity activity = (MainActivity) requireActivity();
            if (hasPtPackage) activity.openPtBooking();
            else activity.openPackages();
        });
    }

    @Override public void onStart() {
        super.onStart();
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null) return;
        listener = new PtBookingRepository().memberBookings(uid).addSnapshotListener((result, error) -> {
            if (getView() == null) return;
            bookingsLoadFailed = error != null;
            bookings.clear();
            if (result != null) bookings.addAll(result.getDocuments());
            bookings.sort(Comparator.comparingLong(item -> {
                if (item.getTimestamp("startsAt") == null) return Long.MIN_VALUE;
                return item.getTimestamp("startsAt").toDate().getTime();
            }));
            adapter.notifyDataSetChanged();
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
        else notice.setText("Lịch PT của tôi");
        addButton.setText(hasAvailableSessions ? "+ Đặt buổi PT" : "Mua gói PT");
    }

    @Override public void onStop() {
        if (listener != null) listener.remove();
        if (entitlementListener != null) entitlementListener.remove();
        super.onStop();
    }

    private final class BookingAdapter extends RecyclerView.Adapter<BookingRow> {
        @NonNull @Override public BookingRow onCreateViewHolder(@NonNull ViewGroup parent, int type) {
            View row = LayoutInflater.from(parent.getContext()).inflate(R.layout.pt_member_booking_item, parent, false);
            return new BookingRow(row);
        }
        @Override public int getItemCount() { return bookings.size(); }
        @Override public void onBindViewHolder(@NonNull BookingRow row, int position) {
            DocumentSnapshot booking = bookings.get(position);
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
            row.status.setText("COMPLETED".equals(status) ? "Hoàn thành"
                    : "CANCELLED".equals(status) ? "Đã hủy · hoàn lượt"
                    : sessionEnded ? "Đã qua · mất lượt"
                    : Boolean.TRUE.equals(booking.getBoolean("sessionCharged"))
                    ? "Đã đặt · đã trừ lượt" : "Đã đặt");
            long cutoff = startsAt == null ? Long.MIN_VALUE
                    : startsAt.getTime() - 24L * 60 * 60 * 1_000;
            boolean canCancel = booked && cutoff > System.currentTimeMillis();
            row.cancel.setVisibility(booked ? View.VISIBLE : View.GONE);
            row.cancel.setText(canCancel ? "Hủy lịch · Hoàn lại lượt" : "Quá hạn hủy · đã mất lượt");
            row.cancel.setEnabled(canCancel);
            row.cancel.setOnClickListener(v -> new AlertDialog.Builder(requireContext())
                    .setMessage("Hủy lịch PT này? Lượt đã trừ khi đặt sẽ được hoàn lại vào gói.")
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
