package com.example.gymmanagement.ui.home;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Spinner;
import android.widget.TextView;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import com.example.gymmanagement.R;
import com.example.gymmanagement.data.model.Role;
import com.example.gymmanagement.data.model.UserProfile;
import com.example.gymmanagement.ui.auth.AccountViewModel;

public final class HomeFragment extends Fragment {
    private AdminOverview adminOverview;
    private com.google.firebase.firestore.ListenerRegistration membership;
    private com.google.firebase.firestore.ListenerRegistration upcoming, lastCheckIn;
    private com.google.firebase.firestore.ListenerRegistration announcements;
    private com.google.firebase.firestore.ListenerRegistration announcementReads;
    private ViewGroup announcementContainer;
    private View announcementBell, announcementRetry;
    private TextView announcementBadge;
    private TextView announcementState;
    private Spinner statsMonth, statsYear;
    private TextView statsState, statsRevenue, statsPurchases, statsNewMembers, statsRetry;
    private int statsRequest;
    private final java.util.Set<String> announcementReadIds = new java.util.HashSet<>();
    private final java.util.List<com.google.firebase.firestore.DocumentSnapshot> homeAnnouncements =
            new java.util.ArrayList<>();

    @Override public void onStart() {
        super.onStart();
        if (requireView().findViewById(R.id.admin_total_members) != null) {
            adminOverview = new AdminOverview(requireView());
            adminOverview.start();
        }
        TextView card = requireView().findViewById(R.id.membership_status);
        setupAdminStats(requireView());
        String uid = com.google.firebase.auth.FirebaseAuth.getInstance().getUid();
        if (card != null && uid != null) {
            TextView expiryLabel = requireView().findViewById(R.id.home_membership_expiry);
            TextView stateLabel = requireView().findViewById(R.id.home_membership_state);
            android.widget.ProgressBar remaining = requireView().findViewById(R.id.home_membership_progress);
            loadMemberActivity(uid);
            card.setOnClickListener(v -> ((com.example.gymmanagement.MainActivity) requireActivity()).openMemberPackages());
            membership = new com.example.gymmanagement.data.repository.PackageRepository().membership(uid)
                .addSnapshotListener((doc, error) -> {
                    if (getView() == null) return;
                    expiryLabel.setText("");
                    stateLabel.setVisibility(View.GONE);
                    remaining.setVisibility(View.GONE);
                    remaining.setProgress(0);
                    if (error != null) { card.setText("Không tải được trạng thái gói"); return; }
                    if (doc == null || !doc.exists()) { card.setText("Chưa có gói, đăng ký ngay"); return; }
                    com.google.firebase.Timestamp expiry = doc.getTimestamp("expiresAt");
                    if (expiry == null) { card.setText("Chưa có ngày hết hạn"); return; }
                    long days = com.example.gymmanagement.data.logic.GymRules.remainingDays(
                            expiry.toDate().getTime(), System.currentTimeMillis());
                    com.google.firebase.Timestamp updated = doc.getTimestamp("updatedAt");
                    if (updated != null && expiry.compareTo(updated) > 0) {
                        long totalDays = com.example.gymmanagement.data.logic.GymRules.remainingDays(
                                expiry.toDate().getTime(), updated.toDate().getTime());
                        remaining.setProgress((int) Math.min(100, days * 100 / Math.max(1, totalDays)));
                        remaining.setVisibility(View.VISIBLE);
                        remaining.setContentDescription("Gói tập còn " + days + " trên " + totalDays + " ngày");
                    }
                    String status = days == 0 ? "Hết hạn" : days <= 7 ? "Sắp hết" : "Còn hạn";
                    stateLabel.setText(days == 0 ? "HẾT HẠN" : "ĐANG HOẠT ĐỘNG");
                    stateLabel.setSelected(days == 0);
                    stateLabel.setVisibility(View.VISIBLE);
                    card.setText(doc.getString("packageName") + "\n" + (days == 0 ? "Hết hạn" : "Còn " + days + " ngày"));
                    expiryLabel.setText(status + " · Hết hạn "
                            + android.text.format.DateFormat.format("dd/MM/yyyy", expiry.toDate()));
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
        if (adminOverview != null) adminOverview.stop();
        adminOverview = null;
        if (membership != null) membership.remove();
        if (upcoming != null) upcoming.remove();
        if (lastCheckIn != null) lastCheckIn.remove();
        if (announcements != null) announcements.remove();
        if (announcementReads != null) announcementReads.remove();
        announcements = null;
        announcementReads = null;
        statsRequest++;
        super.onStop();
    }

    private void setupAdminStats(View view) {
        statsMonth = view.findViewById(R.id.stats_month);
        statsYear = view.findViewById(R.id.stats_year);
        statsState = view.findViewById(R.id.stats_state);
        statsRevenue = view.findViewById(R.id.stats_revenue);
        statsPurchases = view.findViewById(R.id.stats_purchases);
        statsNewMembers = view.findViewById(R.id.stats_new_members);
        statsRetry = view.findViewById(R.id.stats_retry);
        if (statsMonth == null || statsYear == null) return;

        String[] months = {"Tháng 1", "Tháng 2", "Tháng 3", "Tháng 4", "Tháng 5", "Tháng 6",
                "Tháng 7", "Tháng 8", "Tháng 9", "Tháng 10", "Tháng 11", "Tháng 12"};
        java.util.Calendar now = java.util.Calendar.getInstance(
                java.util.TimeZone.getTimeZone("Asia/Ho_Chi_Minh"));
        int currentYear = now.get(java.util.Calendar.YEAR);
        java.util.List<String> years = new java.util.ArrayList<>();
        for (int year = currentYear - 5; year <= currentYear + 1; year++) years.add(String.valueOf(year));
        ArrayAdapter<String> monthAdapter = new ArrayAdapter<>(requireContext(),
                android.R.layout.simple_spinner_item, months);
        monthAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        statsMonth.setAdapter(monthAdapter);
        ArrayAdapter<String> yearAdapter = new ArrayAdapter<>(requireContext(),
                android.R.layout.simple_spinner_item, years);
        yearAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        statsYear.setAdapter(yearAdapter);
        statsMonth.setSelection(now.get(java.util.Calendar.MONTH));
        statsYear.setSelection(years.indexOf(String.valueOf(currentYear)));
        AdapterView.OnItemSelectedListener selectionChanged = new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent, View item, int position, long id) {
                loadAdminStats();
            }
            @Override public void onNothingSelected(AdapterView<?> parent) { }
        };
        statsMonth.setOnItemSelectedListener(selectionChanged);
        statsYear.setOnItemSelectedListener(selectionChanged);
        statsRetry.setOnClickListener(v -> loadAdminStats());
        loadAdminStats();
    }

    private void loadAdminStats() {
        if (statsMonth == null || statsYear == null || !isAdded()) return;
        int month = statsMonth.getSelectedItemPosition();
        Object selectedYear = statsYear.getSelectedItem();
        if (month < 0 || selectedYear == null) return;
        int request = ++statsRequest;
        statsState.setText("Đang tải thống kê...");
        statsRetry.setVisibility(View.GONE);
        statsRevenue.setText("—");
        statsPurchases.setText("Giao dịch: —");
        statsNewMembers.setText("—");
        new com.example.gymmanagement.data.repository.AdminStatsRepository()
                .loadMonth(Integer.parseInt(selectedYear.toString()), month)
                .addOnCompleteListener(task -> {
                    if (!isAdded() || getView() == null || request != statsRequest) return;
                    if (!task.isSuccessful() || task.getResult() == null) {
                        statsState.setText("Không tải được thống kê tháng này");
                        statsRetry.setVisibility(View.VISIBLE);
                        return;
                    }
                    com.example.gymmanagement.data.repository.AdminStatsRepository.MonthlyStats result =
                            task.getResult();
                    java.text.NumberFormat number = java.text.NumberFormat.getNumberInstance(
                            java.util.Locale.forLanguageTag("vi-VN"));
                    statsRevenue.setText(number.format(result.revenueVnd) + " ₫");
                    statsPurchases.setText("Giao dịch: " + result.purchaseCount);
                    statsNewMembers.setText(String.valueOf(result.newMemberCount));
                    statsState.setText(result.purchaseCount == 0 && result.newMemberCount == 0
                            ? "Chưa có giao dịch hoặc hội viên mới trong tháng này"
                            : monthsLabel(month) + " " + selectedYear);
                });
    }

    private static String monthsLabel(int month) {
        return "Tháng " + (month + 1);
    }
    @Override public View onCreateView(LayoutInflater inflater, ViewGroup parent, Bundle state) {
        AccountViewModel model = new ViewModelProvider(requireActivity()).get(AccountViewModel.class);
        UserProfile user = model.session().getValue();
        boolean admin = user != null && user.role == Role.ADMIN;
        View view = inflater.inflate(admin ? R.layout.home_admin : R.layout.home_member, parent, false);
        if (user != null && !admin) {
            int hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY);
            String greeting = hour < 12 ? "Chào buổi sáng, " : hour < 18 ? "Chào buổi chiều, " : "Chào buổi tối, ";
            ((TextView) view.findViewById(R.id.title)).setText(greeting + user.name);
            String name = user.name == null ? "" : user.name.trim();
            String[] words = name.isEmpty() ? new String[0] : name.split("\\s+");
            String initials = "";
            for (int i = Math.max(0, words.length - 2); i < words.length; i++) {
                initials += words[i].substring(0, words[i].offsetByCodePoints(0, 1));
            }
            ((TextView) view.findViewById(R.id.home_avatar)).setText(initials.toUpperCase(java.util.Locale.forLanguageTag("vi-VN")));
            view.findViewById(R.id.home_avatar).setOnClickListener(v ->
                    ((com.example.gymmanagement.MainActivity) requireActivity()).openProfile());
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

    private void loadMemberActivity(String uid) {
        View next = requireView().findViewById(R.id.home_upcoming);
        TextView nextState = next.findViewById(R.id.home_upcoming_state);
        View details = next.findViewById(R.id.home_upcoming_details);
        TextView dayLabel = next.findViewById(R.id.home_upcoming_day);
        TextView timeLabel = next.findViewById(R.id.home_upcoming_time);
        TextView trainerLabel = next.findViewById(R.id.home_upcoming_trainer);
        View success = requireView().findViewById(R.id.home_checkin_success);
        TextView latest = requireView().findViewById(R.id.home_last_checkin);
        next.setOnClickListener(v -> ((com.example.gymmanagement.MainActivity) requireActivity()).openMyPtBookings());
        latest.setOnClickListener(v -> ((com.example.gymmanagement.MainActivity) requireActivity()).openHistory());
        upcoming = new com.example.gymmanagement.data.repository.PtBookingRepository()
                .memberBookings(uid).addSnapshotListener((rows, error) -> {
                    if (getView() == null) return;
                    nextState.setVisibility(View.VISIBLE);
                    details.setVisibility(View.GONE);
                    nextState.setText(error == null ? "Chưa có buổi PT sắp tới" : "Không tải được lịch PT");
                    if (rows == null || error != null) return;
                    com.google.firebase.firestore.DocumentSnapshot nearest = null;
                    for (com.google.firebase.firestore.DocumentSnapshot row : rows) {
                        com.google.firebase.Timestamp start = row.getTimestamp("startsAt");
                        if (!"BOOKED".equals(row.getString("status")) || start == null
                                || start.toDate().getTime() < System.currentTimeMillis()) continue;
                        if (nearest == null || start.compareTo(nearest.getTimestamp("startsAt")) < 0) nearest = row;
                    }
                    if (nearest != null) {
                        java.util.Date start = nearest.getTimestamp("startsAt").toDate();
                        dayLabel.setText(homeDay(start));
                        String time = android.text.format.DateFormat.format("HH:mm", start).toString();
                        if (nearest.getTimestamp("endsAt") != null) time += " – " + android.text.format.DateFormat.format("HH:mm", nearest.getTimestamp("endsAt").toDate());
                        timeLabel.setText(time);
                        trainerLabel.setText("Buổi PT · HLV " + nearest.getString("trainerName"));
                        nextState.setVisibility(View.GONE);
                        details.setVisibility(View.VISIBLE);
                    }
                });
        lastCheckIn = new com.example.gymmanagement.data.repository.MemberRepository()
                .checkIns(uid).addSnapshotListener((rows, error) -> {
                    if (getView() == null) return;
                    latest.setText(error == null ? "Chưa có lần check-in nào" : "Không tải được lịch sử check-in");
                    success.setVisibility(View.GONE);
                    if (rows == null || error != null) return;
                    com.google.firebase.Timestamp last = null;
                    for (com.google.firebase.firestore.DocumentSnapshot row : rows) {
                        com.google.firebase.Timestamp date = row.getTimestamp("checkedInAt");
                        if (date != null && (last == null || date.compareTo(last) > 0)) last = date;
                    }
                    if (last != null) {
                        String day = homeDay(last.toDate());
                        latest.setText(("HÔM NAY".equals(day) ? "Hôm nay" : day) + " "
                                + android.text.format.DateFormat.format("HH:mm", last.toDate()));
                        success.setVisibility(View.VISIBLE);
                    }
                });
    }

    private String homeDay(java.util.Date date) {
        String day = android.text.format.DateFormat.format("yyyyMMdd", date).toString();
        String today = android.text.format.DateFormat.format("yyyyMMdd", new java.util.Date()).toString();
        return day.equals(today) ? "HÔM NAY" : android.text.format.DateFormat.format("dd/MM/yyyy", date).toString();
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
            row.setOnClickListener(v -> openHomeAnnouncement(item));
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

    private void openHomeAnnouncement(com.google.firebase.firestore.DocumentSnapshot item) {
        com.example.gymmanagement.ui.announcements.AnnouncementDetails.show(requireContext(), item);
        String uid = com.google.firebase.auth.FirebaseAuth.getInstance().getUid();
        if (uid == null || announcementReadIds.contains(item.getId())) return;
        announcementReadIds.add(item.getId());
        renderHomeAnnouncements();
        new com.example.gymmanagement.data.repository.AnnouncementRepository()
                .markRead(uid, item.getId()).addOnFailureListener(error -> {
                    announcementReadIds.remove(item.getId());
                    if (getView() != null) renderHomeAnnouncements();
                });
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
