package com.example.gymmanagement.ui.arena;

import androidx.lifecycle.ViewModel;
import java.util.ArrayList;
import java.util.List;

/** Scoped to the arena navigation entry. No Firebase reads, uploads or account role changes. */
public final class ArenaViewModel extends ViewModel {
    final List<Contest> contests = new ArrayList<>();
    boolean admin;
    int filter;
    private static final String[] NAMES = {
            "Minh Hoàng", "Tuấn Phong", "Ngọc Anh", "Quốc Huy", "Thanh Trúc",
            "Đức Long", "Gia Bảo", "Mai Linh", "Hải Nam", "Nhật Minh", "Hà My", "Anh Thư"
    };

    public ArenaViewModel() {
        Contest push = new Contest("push", "Vua hít đất", "Hít đất", Contest.Mode.REPS, 60,
                Contest.day(-9), Contest.day(5),
                "Đếm số lần hợp lệ trong 60 giây. Hạ ngực gần chạm sàn và duỗi thẳng tay khi lên. Quay ngang để thấy trọn động tác.",
                "30 ngày tập");
        seed(push, 0, 68, 62, 59, 56, 54, 51, 48, 43, 40, 38);
        push.entries.add(new Contest.Entry("Bảo An", 65, null, "Mình thi lần đầu, quay từ góc bên phải."));
        push.entries.add(new Contest.Entry("Kim Chi", 52, null, ""));

        Contest bench = new Contest("bench", "Bench Press King", "Đẩy ngực", Contest.Mode.WEIGHT, 0,
                Contest.day(-6), Contest.day(12),
                "Một lần đẩy hợp lệ được tính theo tổng khối lượng thanh đòn và đĩa tạ. Quay rõ mức tạ ở cả hai đầu thanh.",
                "500.000 đ");
        seed(bench, 4, 130, 122.5, 115, 105, 100, 95, 90, 85, 80);
        approved(bench, Contest.ME, 110);
        bench.entries.add(new Contest.Entry("Quang Đức", 125, null, "Gồm thanh đòn 20 kg."));

        Contest plank = new Contest("plank", "Thử thách Plank", "Plank", Contest.Mode.HOLD, 0,
                Contest.day(-3), Contest.day(8),
                "Tính thời gian từ khi vào tư thế plank khuỷu tay đến khi đầu gối chạm sàn hoặc mất tư thế. Quay rõ toàn thân.",
                "2 buổi PT");
        seed(plank, 2, 272, 240, 217, 191, 175, 150, 122);
        Contest.Entry retry = new Contest.Entry(Contest.ME, 180, null, "");
        plank.entries.add(retry);
        plank.review(retry, false, 0, "Chưa thấy rõ đầu gối. Bạn hãy quay từ bên cạnh và nộp lại nhé.");

        contests.add(new Contest("deadlift", "Đỉnh cao Deadlift", "Deadlift", Contest.Mode.WEIGHT, 0,
                Contest.day(3), Contest.day(17),
                "Ghi hình một lần nâng hoàn chỉnh từ mặt sàn. Cần thấy rõ các đĩa tạ và tư thế kết thúc.",
                "60 ngày tập"));

        Contest ended = new Contest("squat", "Squat bứt tốc", "Squat", Contest.Mode.REPS, 90,
                Contest.day(-20), Contest.day(-1),
                "Đếm số lần squat hoàn chỉnh trong 90 giây, không dùng tạ. Quay từ bên cạnh để thấy độ sâu của mỗi lần squat.",
                "15 ngày tập");
        seed(ended, 6, 79, 72, 64, 60, 56, 54, 50, 49);
        approved(ended, Contest.ME, 75);
    }

    private void seed(Contest contest, int offset, double... scores) {
        contests.add(contest);
        for (int i = 0; i < scores.length; i++)
            approved(contest, NAMES[(i + offset) % NAMES.length], scores[i]);
    }

    private void approved(Contest contest, String name, double score) {
        Contest.Entry e = new Contest.Entry(name, score, null, "");
        contest.entries.add(e);
        contest.review(e, true, score, "");
    }

    Contest find(String id) {
        for (Contest c : contests) if (c.id.equals(id)) return c;
        return null;
    }
}
