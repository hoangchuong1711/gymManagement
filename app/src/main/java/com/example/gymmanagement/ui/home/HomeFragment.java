package com.example.gymmanagement.ui.home;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import com.example.gymmanagement.R;
import com.example.gymmanagement.data.model.Role;
import com.example.gymmanagement.data.model.UserProfile;
import com.example.gymmanagement.ui.auth.AccountViewModel;

public final class HomeFragment extends Fragment {
    private com.google.firebase.firestore.ListenerRegistration membership;
    private com.google.firebase.firestore.ListenerRegistration announcements;
    private com.google.firebase.firestore.ListenerRegistration announcementReads;
    private ViewGroup announcementContainer;
    private View announcementBell, announcementRetry;
    private TextView announcementBadge;
    private TextView announcementState;
    private final java.util.Set<String> announcementReadIds = new java.util.HashSet<>();
    private final java.util.List<com.google.firebase.firestore.DocumentSnapshot> homeAnnouncements =
            new java.util.ArrayList<>();

    @Override public void onStart() {
        super.onStart();
        TextView card = requireView().findViewById(R.id.membership_status);
        String uid = com.google.firebase.auth.FirebaseAuth.getInstance().getUid();
        if (card != null && uid != null) {
            card.setOnClickListener(v -> ((com.example.gymmanagement.MainActivity) requireActivity()).openMemberPackages());
            membership = new com.example.gymmanagement.data.repository.PackageRepository().membership(uid)
                .addSnapshotListener((doc, error) -> {
                    if (error != null) { card.setText("Không tải được trạng thái gói"); return; }
                    if (!doc.exists()) { card.setText("Chưa có gói, đăng ký ngay"); return; }
                    com.google.firebase.Timestamp expiry = doc.getTimestamp("expiresAt");
                    if (expiry == null) { card.setText("Chưa có ngày hết hạn"); return; }
                    long days = com.example.gymmanagement.data.logic.GymRules.remainingDays(
                            expiry.toDate().getTime(), System.currentTimeMillis());
                    String status = days == 0 ? "Hết hạn" : days <= 7 ? "Sắp hết" : "Còn hạn";
                    card.setText(doc.getString("packageName") + " · " + status + "\nHết hạn "
                            + android.text.format.DateFormat.format("dd/MM/yyyy", expiry.toDate())
                            + " · " + days + " ngày còn lại");
                });
        }
        announcementContainer = requireView().findViewById(R.id.home_announcements_list);
        announcementState = requireView().findViewById(R.id.home_announcements_state);
        announcementBell = requireView().findViewById(R.id.home_announcements_bell);
        announcementBadge = requireView().findViewById(R.id.home_announcements_badge);
        announcementRetry = requireView().findViewById(R.id.home_announcements_retry);
        if (uid != null && announcementContainer != null && announcementState != null) {
            announcementReadIds.clear();
            announcementReads = new com.example.gymmanagement.data.repository.AnnouncementRepository()
                    .reads(uid).addSnapshotListener((reads, readError) -> {
                        announcementReadIds.clear();
                        if (reads != null) for (com.google.firebase.firestore.DocumentSnapshot read : reads.getDocuments()) {
                            String id = read.getString("announcementId");
                            if (id != null) announcementReadIds.add(id);
                        }
                        renderHomeAnnouncements();
                    });
            loadHomeAnnouncements();
            if (announcementBell != null) announcementBell.setOnClickListener(v ->
                    ((com.example.gymmanagement.MainActivity) requireActivity()).openMemberAnnouncements());
            if (announcementRetry != null) announcementRetry.setOnClickListener(v -> loadHomeAnnouncements());
        }
    }
    @Override public void onStop() {
        if (membership != null) membership.remove();
        if (announcements != null) announcements.remove();
        if (announcementReads != null) announcementReads.remove();
        announcements = null;
        announcementReads = null;
        super.onStop();
    }
    @Override public View onCreateView(LayoutInflater inflater, ViewGroup parent, Bundle state) {
        AccountViewModel model = new ViewModelProvider(requireActivity()).get(AccountViewModel.class);
        UserProfile user = model.session().getValue();
        boolean admin = user != null && user.role == Role.ADMIN;
        View view = inflater.inflate(admin ? R.layout.home_admin : R.layout.home_member, parent, false);
        if (user != null && !admin) {
            ((TextView) view.findViewById(R.id.title)).setText("Xin chào, " + user.name);
        }
        view.findViewById(R.id.open_packages).setOnClickListener(v ->
                ((com.example.gymmanagement.MainActivity) requireActivity()).openPackages());
        View myPtBookings = view.findViewById(R.id.open_my_pt_bookings);
        if (myPtBookings != null) myPtBookings.setOnClickListener(v ->
                ((com.example.gymmanagement.MainActivity) requireActivity()).openMyPtBookings());
        View qr = view.findViewById(R.id.open_qr);
        if (qr != null) qr.setOnClickListener(v ->
                ((com.example.gymmanagement.MainActivity) requireActivity()).openMemberQr());
        View adminQr = view.findViewById(R.id.open_admin_qr);
        if (adminQr != null) adminQr.setOnClickListener(v ->
                ((com.example.gymmanagement.MainActivity) requireActivity()).openAdminQr());
        View trainers = view.findViewById(R.id.open_trainers);
        if (trainers != null) trainers.setOnClickListener(v ->
                ((com.example.gymmanagement.MainActivity) requireActivity()).openTrainers());
        View members = view.findViewById(R.id.open_members);
        if (members != null) members.setOnClickListener(v ->
                ((com.example.gymmanagement.MainActivity) requireActivity()).openMembers());
        View history = view.findViewById(R.id.open_history);
        if (history != null) history.setOnClickListener(v ->
                ((com.example.gymmanagement.MainActivity) requireActivity()).openHistory());
        View booking = view.findViewById(R.id.open_pt_booking);
        if (booking != null) booking.setOnClickListener(v ->
                ((com.example.gymmanagement.MainActivity) requireActivity()).openPtBooking());
        View today = view.findViewById(R.id.open_today_checkins);
        if (today != null) today.setOnClickListener(v ->
                ((com.example.gymmanagement.MainActivity) requireActivity()).openTodayCheckIns());
        View schedule = view.findViewById(R.id.open_pt_schedule);
        if (schedule != null) schedule.setOnClickListener(v ->
                ((com.example.gymmanagement.MainActivity) requireActivity()).openPtSchedule());
        View adminAnnouncements = view.findViewById(R.id.open_admin_announcements);
        if (adminAnnouncements != null) adminAnnouncements.setOnClickListener(v ->
                ((com.example.gymmanagement.MainActivity) requireActivity()).openAdminAnnouncements());
        return view;
    }

    private void loadHomeAnnouncements() {
        if (announcements != null) announcements.remove();
        announcementState.setText("Đang tải thông báo...");
        announcements = new com.example.gymmanagement.data.repository.AnnouncementRepository()
                .activeAnnouncements().addSnapshotListener((snapshot, error) -> {
                    if (getView() == null) return;
                    if (error != null || snapshot == null) {
                        announcementState.setText("Không tải được thông báo");
                        announcementContainer.setVisibility(View.GONE);
                        if (announcementRetry != null) announcementRetry.setVisibility(View.VISIBLE);
                        return;
                    }
                    homeAnnouncements.clear();
                    homeAnnouncements.addAll(snapshot.getDocuments());
                    homeAnnouncements.sort((a, b) -> Long.compare(announcementTime(b), announcementTime(a)));
                    renderHomeAnnouncements();
                    if (announcementRetry != null) announcementRetry.setVisibility(View.GONE);
                });
    }

    private void renderHomeAnnouncements() {
        if (getView() == null || announcementContainer == null) return;
                    announcementContainer.setVisibility(View.VISIBLE);
                    announcementContainer.removeAllViews();
                    int count = Math.min(3, homeAnnouncements.size());
                    announcementState.setText(count == 0 ? "Chưa có thông báo" : "");
                    for (int index = 0; index < count; index++) {
                        com.google.firebase.firestore.DocumentSnapshot item = homeAnnouncements.get(index);
                        View row = LayoutInflater.from(requireContext()).inflate(
                                R.layout.announcement_member_item, (ViewGroup) announcementContainer, false);
                        ((TextView) row.findViewById(R.id.announcement_member_title)).setText(item.getString("title"));
                        ((TextView) row.findViewById(R.id.announcement_member_meta)).setText(announcementDate(item));
                        ((TextView) row.findViewById(R.id.announcement_member_body)).setText(item.getString("body"));
                        row.findViewById(R.id.announcement_member_new).setVisibility(
                                announcementReadIds.contains(item.getId()) ? View.GONE : View.VISIBLE);
                        row.setOnClickListener(v -> ((com.example.gymmanagement.MainActivity) requireActivity())
                                .openMemberAnnouncements());
                        announcementContainer.addView(row);
                    }
                    if (announcementRetry != null) announcementRetry.setVisibility(View.GONE);
                    int unread = 0;
                    for (com.google.firebase.firestore.DocumentSnapshot item : homeAnnouncements) {
                        if (!announcementReadIds.contains(item.getId())) unread++;
                    }
                    if (announcementBadge != null) {
                        announcementBadge.setVisibility(unread == 0 ? View.GONE : View.VISIBLE);
                        announcementBadge.setText(unread > 9 ? "9+" : String.valueOf(unread));
                    }
    }

    private static long announcementTime(com.google.firebase.firestore.DocumentSnapshot item) {
        com.google.firebase.Timestamp timestamp = item.getTimestamp("createdAt");
        return timestamp == null ? 0 : timestamp.toDate().getTime();
    }

    private static String announcementDate(com.google.firebase.firestore.DocumentSnapshot item) {
        com.google.firebase.Timestamp timestamp = item.getTimestamp("createdAt");
        return timestamp == null ? "Vừa đăng" : android.text.format.DateFormat.format("dd/MM/yyyy HH:mm", timestamp.toDate()).toString();
    }

}
