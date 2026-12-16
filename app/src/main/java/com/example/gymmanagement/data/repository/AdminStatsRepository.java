package com.example.gymmanagement.data.repository;

import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QuerySnapshot;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

/** Loads the monthly totals shown on the Admin dashboard. */
public final class AdminStatsRepository {
    private static final TimeZone VIETNAM = TimeZone.getTimeZone("Asia/Ho_Chi_Minh");
    private final FirebaseFirestore db;

    public AdminStatsRepository() {
        this(FirebaseFirestore.getInstance());
    }

    AdminStatsRepository(FirebaseFirestore db) {
        this.db = db;
    }

    public Task<MonthlyStats> loadMonth(int year, int monthZeroBased) {
        if (monthZeroBased < Calendar.JANUARY || monthZeroBased > Calendar.DECEMBER) {
            throw new IllegalArgumentException("Tháng không hợp lệ");
        }
        Date start = boundary(year, monthZeroBased);
        Date end = boundary(year, monthZeroBased + 1);
        Timestamp from = new Timestamp(start);
        Timestamp until = new Timestamp(end);

        Task<QuerySnapshot> purchases = db.collection("purchases")
                .whereGreaterThanOrEqualTo("purchasedAt", from)
                .whereLessThan("purchasedAt", until)
                .get();
        Task<QuerySnapshot> members = db.collection("users")
                .whereGreaterThanOrEqualTo("createdAt", from)
                .whereLessThan("createdAt", until)
                .get();

        return Tasks.whenAll(purchases, members).continueWith(task -> {
            task.getResult();
            QuerySnapshot purchaseRows = purchases.getResult();
            QuerySnapshot memberRows = members.getResult();
            long revenue = 0;
            for (DocumentSnapshot purchase : purchaseRows.getDocuments()) {
                Long price = purchase.getLong("priceVnd");
                if (price != null && price > 0) revenue = Math.addExact(revenue, price);
            }
            int newMembers = 0;
            for (DocumentSnapshot member : memberRows.getDocuments()) {
                if ("MEMBER".equals(member.getString("role"))) newMembers++;
            }
            return new MonthlyStats(revenue, purchaseRows.size(), newMembers);
        });
    }

    private static Date boundary(int year, int month) {
        Calendar calendar = Calendar.getInstance(VIETNAM, Locale.ROOT);
        calendar.clear();
        calendar.set(year, month, 1, 0, 0, 0);
        return calendar.getTime();
    }

    public static final class MonthlyStats {
        public final long revenueVnd;
        public final int purchaseCount;
        public final int newMemberCount;

        MonthlyStats(long revenueVnd, int purchaseCount, int newMemberCount) {
            this.revenueVnd = revenueVnd;
            this.purchaseCount = purchaseCount;
            this.newMemberCount = newMemberCount;
        }
    }
}
