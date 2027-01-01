package com.example.gymmanagement.ui.home;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.LinearLayout;
import androidx.navigation.fragment.NavHostFragment;
import com.example.gymmanagement.MainActivity;
import com.example.gymmanagement.data.repository.WorkoutPlanRepository;
import com.google.firebase.firestore.DocumentSnapshot;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.TimeZone;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import com.example.gymmanagement.R;
import com.example.gymmanagement.data.model.Role;
import com.example.gymmanagement.data.model.UserProfile;
import com.example.gymmanagement.ui.auth.AccountViewModel;

public final class HomeFragment extends Fragment {
    private static final TimeZone GYM_ZONE = TimeZone.getTimeZone("Asia/Ho_Chi_Minh");
    private AdminOverview adminOverview;
    private String nextPersonalDate, nextPtDate;
    private com.google.firebase.firestore.ListenerRegistration personalPlans;
    private com.google.firebase.firestore.ListenerRegistration membership;
    private com.google.firebase.firestore.ListenerRegistration upcoming, lastCheckIn;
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
        if (requireView().findViewById(R.id.admin_total_members) != null) {
            adminOverview = new AdminOverview(requireView());
            adminOverview.start();
        }
        TextView card = requireView().findViewById(R.id.membership_status);
        String uid = com.google.firebase.auth.FirebaseAuth.getInstance().getUid();
        if (card != null && uid != null) {
            TextView expiryLabel = requireView().findViewById(R.id.home_membership_expiry);
            TextView stateLabel = requireView().findViewById(R.id.home_membership_state);
            android.widget.ProgressBar remaining = requireView().findViewById(R.id.home_membership_progress);
            loadMemberActivity(uid);
            TextView left = requireView().findViewById(R.id.home_days_left);
            requireView().findViewById(R.id.home_pass).setOnClickListener(v ->
                    ((MainActivity) requireActivity()).openMemberPackages());
            membership = new com.example.gymmanagement.data.repository.PackageRepository().membership(uid)
                .addSnapshotListener((doc, error) -> {
                    if (getView() == null) return;
                    expiryLabel.setText("");
                    left.setText("Xem gói");
                    stateLabel.setVisibility(View.GONE);
                    remaining.setVisibility(View.GONE);
                    remaining.setProgress(0);
                    if (error != null) { card.setText("Không tải được trạng thái gói"); return; }
                    if (doc == null || !doc.exists()) {
                        card.setText("Chưa có gói tập");
                        expiryLabel.setText("Chọn gói để bắt đầu");
                        requireView().findViewById(R.id.home_pass).setOnClickListener(v ->
                                ((MainActivity) requireActivity()).openPackages());
                        return;
                    }
                    requireView().findViewById(R.id.home_pass).setOnClickListener(v ->
                            ((MainActivity) requireActivity()).openMemberPackages());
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
                    stateLabel.setText(days == 0 ? "HẾT HẠN" : days <= 7 ? "SẮP HẾT HẠN" : "ĐANG HOẠT ĐỘNG");
                    stateLabel.setSelected(days == 0);
                    stateLabel.setVisibility(View.VISIBLE);
                    String packageName = doc.getString("packageName");
                    card.setText(packageName == null ? "Thẻ hội viên" : packageName);
                    left.setText(days == 0 ? "Xem gói" : "Còn " + days + " ngày");
                    expiryLabel.setText("Hết hạn " + format("dd/MM/yyyy", expiry.toDate()));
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
        if (personalPlans != null) personalPlans.remove();
        if (lastCheckIn != null) lastCheckIn.remove();
        if (announcements != null) announcements.remove();
        if (announcementReads != null) announcementReads.remove();
        announcements = null;
        announcementReads = null;
        super.onStop();
    }
    @Override public void onDestroyView() {
        announcementContainer = null;
        announcementState = null;
        announcementBadge = null;
        announcementBell = null;
        announcementRetry = null;
        super.onDestroyView();
    }

    @Override public View onCreateView(LayoutInflater inflater, ViewGroup parent, Bundle state) {
        AccountViewModel model = new ViewModelProvider(requireActivity()).get(AccountViewModel.class);
        UserProfile user = model.session().getValue();
        boolean admin = user != null && user.role == Role.ADMIN;
        View view = inflater.inflate(admin ? R.layout.home_admin : R.layout.home_member, parent, false);
        if (admin) {
            ((TextView) view.findViewById(R.id.arena_banner_title)).setText("Quản lý cuộc thi");
            ((TextView) view.findViewById(R.id.arena_banner_subtitle)).setText("Tạo cuộc thi và duyệt bài");
        }
        view.findViewById(R.id.open_arena).setOnClickListener(v -> {
            Bundle options = new Bundle();
            options.putBoolean("admin", admin);
            NavHostFragment.findNavController(this).navigate(R.id.arena_screen, options);
        });
        if (user != null && !admin) {
            int hour = Calendar.getInstance(GYM_ZONE).get(Calendar.HOUR_OF_DAY);
            String greeting = hour < 12 ? "Chào buổi sáng" : hour < 18 ? "Chào buổi chiều" : "Chào buổi tối";
            ((TextView) view.findViewById(R.id.home_greeting)).setText(greeting);
            ((TextView) view.findViewById(R.id.title)).setText(user.name);
            view.findViewById(R.id.home_all_announcements).setOnClickListener(v ->
                    ((MainActivity) requireActivity()).openMemberAnnouncements());
            view.findViewById(R.id.home_all_schedule).setOnClickListener(v ->
                    ((MainActivity) requireActivity()).openMyPtBookings());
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
        nextPersonalDate = nextPtDate = null;
        observePersonalPlans(uid);
        View activity = requireView().findViewById(R.id.home_activity);
        TextView latest = requireView().findViewById(R.id.home_last_checkin);
        next.setOnClickListener(v -> ((com.example.gymmanagement.MainActivity) requireActivity()).openMyPtBookings());
        activity.setOnClickListener(v -> ((MainActivity) requireActivity()).openHistory());
        upcoming = new com.example.gymmanagement.data.repository.PtBookingRepository()
                .memberBookings(uid).addSnapshotListener((rows, error) -> {
                    if (getView() == null) return;
                    nextPtDate = null;
                    next.findViewById(R.id.home_pt_skeleton).setVisibility(View.GONE);
                    dayLabel.setText("HUẤN LUYỆN VIÊN");
                    next.setOnClickListener(v -> ((MainActivity) requireActivity()).openPtBooking());
                    nextState.setVisibility(View.VISIBLE);
                    details.setVisibility(View.GONE);
                    nextState.setText(error == null ? "Đặt buổi tập với PT" : "Không tải được lịch PT");
                    if (rows == null || error != null) return;
                    com.google.firebase.firestore.DocumentSnapshot nearest = null;
                    for (com.google.firebase.firestore.DocumentSnapshot row : rows) {
                        com.google.firebase.Timestamp start = row.getTimestamp("startsAt");
                        if (!"BOOKED".equals(row.getString("status")) || start == null
                                || start.toDate().getTime() < System.currentTimeMillis()) continue;
                        if (nearest == null || start.compareTo(nearest.getTimestamp("startsAt")) < 0) nearest = row;
                    }
                    if (nearest != null) {
                        nextPtDate = format("yyyy-MM-dd", nearest.getTimestamp("startsAt").toDate());
                        java.util.Date start = nearest.getTimestamp("startsAt").toDate();
                        dayLabel.setText("PT  ·  " + homeDay(start));
                        String time = format("HH:mm", start);
                        if (nearest.getTimestamp("endsAt") != null) time += " – " + format("HH:mm", nearest.getTimestamp("endsAt").toDate());
                        timeLabel.setText(time);
                        trainerLabel.setText("HLV " + nearest.getString("trainerName"));
                        next.setOnClickListener(v -> openDay(start));
                        nextState.setVisibility(View.GONE);
                        details.setVisibility(View.VISIBLE);
                    }
                    sortSchedule();
                });
        lastCheckIn = new com.example.gymmanagement.data.repository.MemberRepository()
                .checkIns(uid).addSnapshotListener((rows, error) -> {
                    if (getView() == null) return;
                    latest.setText(error == null ? "Chưa có lần check-in nào" : "Không tải được lịch sử check-in");
                    if (rows == null || error != null) return;
                    Set<String> visited = new HashSet<>();
                    SimpleDateFormat key = gymFormat("yyyy-MM-dd");
                    Date last = null;
                    for (DocumentSnapshot row : rows) {
                        if (row.getTimestamp("checkedInAt") == null) continue;
                        Date date = row.getTimestamp("checkedInAt").toDate();
                        visited.add(key.format(date));
                        if (last == null || date.after(last)) last = date;
                    }
                    if (last != null) {
                        latest.setText("Lần vào gần nhất · " + homeDay(last) + " " + format("HH:mm", last));
                    }
                    showWeek(visited, key);
                });
    }

    private void showWeek(Set<String> visited, SimpleDateFormat key) {
        LinearLayout strip = requireView().findViewById(R.id.home_week);
        strip.removeAllViews();
        Calendar day = Calendar.getInstance(GYM_ZONE);
        int today = (day.get(Calendar.DAY_OF_WEEK) + 5) % 7;
        day.add(Calendar.DATE, -today);
        int count = 0;
        for (int i = 0; i < 7; i++, day.add(Calendar.DATE, 1)) {
            TextView tile = (TextView) getLayoutInflater().inflate(R.layout.home_week_day, strip, false);
            boolean checked = visited.contains(key.format(day.getTime()));
            String weekday = i == 6 ? "CN" : "T" + (i + 2);
            tile.setText(weekday + "\n" + (checked ? "✓" : day.get(Calendar.DAY_OF_MONTH)));
            tile.setContentDescription(weekday + ", " + format("dd/MM", day.getTime())
                    + (checked ? ", đã đến phòng" : ""));
            if (checked) {
                count++;
                tile.setBackgroundResource(R.drawable.profile_day_checked);
                tile.setTextColor(requireContext().getColor(R.color.account_white));
            } else if (i == today) {
                tile.setBackgroundResource(R.drawable.gym_orange_tile);
                tile.setTextColor(requireContext().getColor(R.color.gym_rust));
            }
            strip.addView(tile);
        }
        ((TextView) requireView().findViewById(R.id.home_week_count)).setText(count + " ngày đến phòng");
    }

    private void observePersonalPlans(String uid) {
        View row = requireView().findViewById(R.id.home_personal);
        TextView date = row.findViewById(R.id.home_personal_date);
        TextView title = row.findViewById(R.id.home_personal_title);
        personalPlans = new WorkoutPlanRepository().plans(uid).addSnapshotListener((snapshot, error) -> {
            if (getView() == null) return;
            nextPersonalDate = null;
            row.findViewById(R.id.home_personal_skeleton).setVisibility(View.GONE);
            title.setVisibility(View.VISIBLE);
            date.setText("TẬP CÁ NHÂN");
            row.setOnClickListener(v -> ((MainActivity) requireActivity()).openMyPtBookings());
            if (error != null || snapshot == null) {
                title.setText("Không tải được kế hoạch");
                return;
            }
            // dateKey uses the gym's local date and sorts chronologically.
            SimpleDateFormat keys = gymFormat("yyyy-MM-dd");
            String today = keys.format(new Date());
            String first = null;
            String label = "";
            int count = 0;
            for (DocumentSnapshot plan : snapshot) {
                String key = plan.getString("dateKey");
                if (key == null || key.compareTo(today) < 0) continue;
                if (first == null || key.compareTo(first) < 0) {
                    first = key;
                    label = plan.getString("title");
                    count = 1;
                } else if (first.equals(key)) count++;
            }
            if (first == null) {
                title.setText("Lên kế hoạch hôm nay");
                sortSchedule();
                row.setOnClickListener(v -> {
                    Bundle args = new Bundle();
                    args.putLong("date", System.currentTimeMillis());
                    args.putBoolean("newPlan", true);
                    NavHostFragment.findNavController(this).navigate(R.id.workout_day_screen, args);
                });
                return;
            }
            try {
                Date day = keys.parse(first);
                nextPersonalDate = first;
                sortSchedule();
                date.setText("CÁ NHÂN  ·  " + homeDay(day));
                title.setText((label == null ? "Kế hoạch tập" : label) + (count > 1 ? "  +" + (count - 1) : ""));
                row.setOnClickListener(v -> openDay(day));
            } catch (java.text.ParseException invalidDate) {
                title.setText("Xem lịch tập");
            }
        });
    }

    private void sortSchedule() {
        LinearLayout group = requireView().findViewById(R.id.home_schedule_group);
        boolean ptFirst = nextPtDate != null && (nextPersonalDate == null || nextPtDate.compareTo(nextPersonalDate) < 0);
        View first = group.findViewById(ptFirst ? R.id.home_upcoming : R.id.home_personal);
        if (group.getChildAt(0) != first) {
            group.removeView(first);
            group.addView(first, 0);
        }
    }

    private void openDay(Date day) {
        Bundle args = new Bundle();
        args.putLong("date", day.getTime());
        NavHostFragment.findNavController(this).navigate(R.id.workout_day_screen, args);
    }

    private static SimpleDateFormat gymFormat(String pattern) {
        SimpleDateFormat formatter = new SimpleDateFormat(pattern, Locale.ROOT);
        formatter.setTimeZone(GYM_ZONE);
        return formatter;
    }

    private static String format(String pattern, Date date) {
        return gymFormat(pattern).format(date);
    }

    private static String homeDay(Date date) {
        return format("yyyyMMdd", date).equals(format("yyyyMMdd", new Date()))
                ? "Hôm nay" : format("dd/MM/yyyy", date);
    }

    private void loadHomeAnnouncements() {
        if (announcements != null) announcements.remove();
        announcementState.setVisibility(View.VISIBLE);
        announcementState.setText("Đang tải thông báo…");
        announcements = new com.example.gymmanagement.data.repository.AnnouncementRepository()
                .activeAnnouncements().addSnapshotListener((snapshot, error) -> {
                    if (getView() == null) return;
                    if (error != null || snapshot == null) {
                        announcementState.setVisibility(View.VISIBLE);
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
        announcementState.setVisibility(count == 0 ? View.VISIBLE : View.GONE);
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
