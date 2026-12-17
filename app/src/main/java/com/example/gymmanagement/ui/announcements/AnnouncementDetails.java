package com.example.gymmanagement.ui.announcements;

import android.content.Context;
import com.example.gymmanagement.ui.common.GymDialogs;
import com.google.firebase.firestore.DocumentSnapshot;
import java.text.SimpleDateFormat;
import java.util.Locale;
import java.util.TimeZone;

public final class AnnouncementDetails {
    private AnnouncementDetails() {}

    public static void show(Context context, DocumentSnapshot item) {
        String type = item.getString("type");
        String meta = "CLOSED".equals(type) ? "Tạm nghỉ"
                : "MAINTENANCE".equals(type) ? "Bảo trì"
                : "HOURS".equals(type) ? "Đổi giờ"
                : "OFFER".equals(type) ? "Ưu đãi" : "Thông báo";
        var created = item.getTimestamp("createdAt");
        if (created != null) {
            SimpleDateFormat format = new SimpleDateFormat("dd/MM/yyyy · HH:mm",
                    Locale.forLanguageTag("vi-VN"));
            format.setTimeZone(TimeZone.getTimeZone("Asia/Ho_Chi_Minh"));
            meta += " · " + format.format(created.toDate());
        }
        GymDialogs.information(context, item.getString("title"), meta, item.getString("body"))
                .setPositiveButton("Đóng", null).show();
    }
}
