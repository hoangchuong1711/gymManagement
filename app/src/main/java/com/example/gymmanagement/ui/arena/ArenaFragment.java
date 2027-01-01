package com.example.gymmanagement.ui.arena;

import android.os.Bundle;
import android.view.View;
import androidx.fragment.app.Fragment;
import com.example.gymmanagement.R;

public final class ArenaFragment extends Fragment {
    public ArenaFragment() { super(R.layout.arena_screen); }

    @Override public void onViewCreated(View view, Bundle state) {
        ArenaUi ui = new ArenaUi(this, view, "Đấu trường");
        ui.tabs(ui.model.filter, position -> render(ui, position),
                "Tất cả", "Đang diễn ra", "Sắp tới", "Đã kết thúc");
        ui.action.setText("+   Tạo cuộc thi");
        ui.action.setOnClickListener(v -> ui.nav.navigate(R.id.arena_create));
    }

    private void render(ArenaUi ui, int filter) {
        ui.model.filter = filter;
        ui.body.removeAllViews();
        ui.action.setVisibility(ui.model.admin ? View.VISIBLE : View.GONE);
        for (Contest c : ui.model.contests) {
            if (filter == 0 || c.phase().ordinal() + 1 == filter) ui.card(c, true);
        }
        if (ui.body.getChildCount() == 0)
            ui.note("Chưa có cuộc thi", "Hãy chọn bộ lọc khác để xem các cuộc thi còn lại.");
    }
}
