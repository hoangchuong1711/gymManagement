package com.example.gymmanagement.ui.arena;

import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import com.example.gymmanagement.R;
import com.google.android.material.tabs.TabLayout;
import java.util.List;

public final class ContestFragment extends Fragment {
    private static final int RANKING = 0, RULES = 1, ENTRIES = 2;
    private int selected = -1;

    public ContestFragment() { super(R.layout.arena_screen); }

    @Override public void onViewCreated(View view, Bundle state) {
        ArenaUi ui = new ArenaUi(this, view, "Cuộc thi");
        Contest c = ui.model.find(requireArguments().getString("contest"));
        if (c == null) {
            ui.nav.popBackStack();
            return;
        }
        if (selected < 0) selected = state != null ? state.getInt("tab")
                : c.phase() == Contest.Phase.SOON || c.ranking().isEmpty() ? RULES : RANKING;
        TabLayout tabs = view.findViewById(R.id.arena_tabs);
        tabs.setTabMode(TabLayout.MODE_FIXED);
        tabs.setTabGravity(TabLayout.GRAVITY_FILL);
        bind(ui, c);
    }

    @Override public void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt("tab", selected);
    }

    private void bind(ArenaUi ui, Contest c) {
        ui.tabs(selected, position -> {
            selected = position;
            ui.body.removeAllViews();
            ui.card(c, false);
            if (position == RANKING) ranking(ui, c);
            if (position == RULES) {
                ui.note(c.mode.label, Contest.date(c.start) + "  –  " + Contest.date(c.end)
                        + "\n\n" + c.rules);
                ui.note("Quy định dự thi", "Mỗi người có 3 lượt. Đọc mã dự thi ở đầu video và quay liên tục. "
                        + "Chờ duyệt trước khi thi lại. Chỉ tính kết quả tốt nhất đã duyệt. "
                        + "Nếu bằng điểm, lượt nộp sớm hơn được ưu tiên.");
                ui.note("Giải nhất", c.prize + "  ·  Phần thưởng minh họa");
            }
            if (position == ENTRIES) submissions(ui, c);
            action(ui, c);
        }, "Xếp hạng", "Thể lệ", ui.model.admin ? "Duyệt (" + c.pendingCount() + ")" : "Bài của tôi");
    }

    private void action(ArenaUi ui, Contest c) {
        ui.action.setVisibility(View.VISIBLE);
        if (ui.model.admin && c.pendingCount() > 0 && selected != ENTRIES) {
            ui.action.setText("Xem " + c.pendingCount() + " bài chờ duyệt");
            ui.action.setOnClickListener(v -> {
                TabLayout tabs = ui.root.findViewById(R.id.arena_tabs);
                tabs.selectTab(tabs.getTabAt(ENTRIES));
            });
        } else if (ui.model.admin && c.phase() == Contest.Phase.ENDED
                && c.pendingCount() == 0 && !c.finalized && !c.ranking().isEmpty()) {
            ui.action.setText("Chốt kết quả");
            ui.action.setOnClickListener(v -> new AlertDialog.Builder(requireContext())
                    .setTitle("Chốt bảng xếp hạng?")
                    .setMessage("Kết quả sẽ được đánh dấu chính thức trong phiên xem thử này.")
                    .setNegativeButton("Để sau", null)
                    .setPositiveButton("Chốt kết quả", (d, w) -> {
                        c.finalized = true;
                        selected = RANKING;
                        bind(ui, c);
                    }).show());
        } else if (!ui.model.admin && c.canSubmit()) {
            ui.action.setText(c.remaining() == Contest.MAX_ATTEMPTS ? "Tham gia cuộc thi"
                    : "Thi lại  ·  Còn " + c.remaining() + " lượt");
            ui.action.setOnClickListener(v -> openEntry(ui, c, -1));
        } else {
            ui.action.setVisibility(View.GONE);
        }
    }

    private void openEntry(ArenaUi ui, Contest c, int index) {
        Bundle args = new Bundle();
        args.putString("contest", c.id);
        args.putInt("entry", index);
        selected = ENTRIES;
        ui.nav.navigate(R.id.arena_submission, args);
    }

    private void submissions(ArenaUi ui, Contest c) {
        boolean admin = ui.model.admin;
        boolean visible = false;
        for (int i = c.entries.size() - 1; i >= 0; i--) {
            Contest.Entry e = c.entries.get(i);
            if (admin ? e.status != Contest.Status.PENDING : !e.isMine()) continue;
            visible = true;
            String name = e.isMine() ? "Hội viên mẫu" : e.member;
            String title = admin ? name + "   ·   " + c.mode.format(e.claimed)
                    : e.status.label + "   ·   " + c.mode.format(
                            e.status == Contest.Status.APPROVED ? e.score : e.claimed);
            String details = e.videoUri == null ? "Minh chứng mẫu" : "Video trên thiết bị";
            if (!e.note.isEmpty()) details += "\n" + e.note;
            if (!e.feedback.isEmpty()) details += "\nNhận xét của Admin — " + e.feedback;
            if (!admin && e.status == Contest.Status.PENDING)
                details += "\nBài sẽ được xếp hạng sau khi duyệt.";
            View note = ui.note(title, details);
            if (!admin) {
                int color = e.status == Contest.Status.APPROVED ? R.color.account_blue
                        : e.status == Contest.Status.REJECTED ? R.color.account_red : R.color.gym_rust;
                ((TextView) note.findViewById(R.id.arena_note_title))
                        .setTextColor(requireContext().getColor(color));
            }
            if (admin) {
                int index = i;
                ArenaUi.label(note, R.id.arena_note_action, "Xem và duyệt").setVisibility(View.VISIBLE);
                note.setOnClickListener(v -> openEntry(ui, c, index));
            }
        }
        if (!visible) {
            if (admin) ui.note("Đã xử lý hết", "Không có bài thi nào đang chờ duyệt.");
            else ui.note("Chưa có bài dự thi", c.canSubmit() ? "Bạn còn 3 lượt. Hãy thử nộp bài đầu tiên."
                    : "Cuộc thi hiện không nhận bài.");
        }
    }

    private void ranking(ArenaUi ui, Contest c) {
        List<Contest.Entry> ranked = c.ranking();
        if (ranked.isEmpty()) {
            ui.note("Chưa có thứ hạng", c.phase() == Contest.Phase.SOON
                    ? "Cuộc thi mở ngày " + Contest.date(c.start) + "."
                    : "Thành tích sẽ xuất hiện khi Admin duyệt bài đầu tiên.");
            return;
        }
        for (int i = 0; i < ranked.size(); i++) {
            Contest.Entry e = ranked.get(i);
            View row = ArenaUi.add(ui.body, R.layout.arena_rank);
            ArenaUi.label(row, R.id.arena_position, String.valueOf(i + 1));
            int avatarColor = i % 2 == 0 ? 0xFFFFE2D2 : 0xFFC6F3E8;
            if (i == 0) {
                avatarColor = 0xFFFFC55D;
                row.setBackgroundTintList(ColorStateList.valueOf(0xFFFFF3D5));
            } else if (e.isMine()) {
                row.setBackgroundTintList(ColorStateList.valueOf(0xFFFFE9DE));
            }
            ArenaUi.initials(row, e.member, avatarColor);
            ArenaUi.label(row, R.id.arena_member, e.member);
            ArenaUi.label(row, R.id.arena_score, c.mode.format(e.score));
        }
        for (int i = 0; i < ranked.size(); i++) {
            if (ranked.get(i).isMine()) {
                ui.note("Hạng của bạn   ·   " + (i + 1) + "/" + ranked.size(),
                        "Thành tích tốt nhất   " + c.mode.format(ranked.get(i).score));
                break;
            }
        }
    }
}
