package com.example.gymmanagement.ui.arena;

import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.MediaController;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.VideoView;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import com.example.gymmanagement.R;
import java.math.BigDecimal;

public final class SubmissionFragment extends Fragment {
    private String video;
    private AlertDialog player;
    private final ActivityResultLauncher<String> picker = registerForActivityResult(
            new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null && getView() != null && "content".equals(uri.getScheme())) {
                    video = uri.toString();
                    showPreview(requireView());
                }
            });

    public SubmissionFragment() { super(R.layout.arena_submission); }

    @Override public void onViewCreated(View view, Bundle state) {
        int index = requireArguments().getInt("entry", -1);
        boolean review = index >= 0;
        ArenaUi ui = new ArenaUi(this, view, review ? "Duyệt bài thi" : "Nộp bài dự thi");
        Contest c = ui.model.find(requireArguments().getString("contest"));
        if (c == null || review != ui.model.admin || index >= c.entries.size()
                || (review && c.entries.get(index).status != Contest.Status.PENDING)) {
            ui.nav.popBackStack();
            return;
        }
        Contest.Entry submission = review ? c.entries.get(index) : null;
        EditText result = view.findViewById(R.id.arena_result);
        EditText comment = view.findViewById(R.id.arena_comment);
        TextView choose = view.findViewById(R.id.arena_choose);
        TextView send = view.findViewById(R.id.arena_send);
        ArenaUi.label(view, R.id.arena_summary, c.title);
        boolean weight = c.mode == Contest.Mode.WEIGHT;
        result.setInputType(InputType.TYPE_CLASS_NUMBER | (weight ? InputType.TYPE_NUMBER_FLAG_DECIMAL : 0));
        double step = weight ? 0.5 : 1;
        double example = weight ? 120 : c.mode == Contest.Mode.HOLD ? 200 : 55;
        result.setText(number(review ? submission.claimed : example));
        ArenaUi.label(view, R.id.arena_score_label,
                (review ? "Thành tích công nhận" : "Thành tích của bạn") + " (" + c.mode.unit + ")");
        view.findViewById(R.id.arena_less).setOnClickListener(v ->
                result.setText(number(Math.max(step, parse(result) - step))));
        view.findViewById(R.id.arena_more).setOnClickListener(v ->
                result.setText(number(Math.min(99999, parse(result) + step))));
        if (review) {
            video = submission.videoUri;
            String name = submission.isMine() ? "Hội viên mẫu" : submission.member;
            ArenaUi.label(view, R.id.arena_identity, name + "   ·   Khai báo "
                    + c.mode.format(submission.claimed) + (submission.note.isEmpty() ? "" : "\n" + submission.note));
            choose.setVisibility(View.GONE);
            ArenaUi.label(view, R.id.arena_proof_note, video == null
                    ? "Bài mẫu chưa có video. Bạn có thể thử điều chỉnh và duyệt thành tích."
                    : "Chạm vào khung trên để xem lại video trên máy.");
            ArenaUi.label(view, R.id.arena_comment_label, "Nhận xét của Admin");
            comment.setHint("Cần lý do khi sửa điểm hoặc từ chối");
            send.setText("Phê duyệt thành tích");
            View reject = view.findViewById(R.id.arena_reject);
            reject.setVisibility(View.VISIBLE);
            reject.setOnClickListener(v -> {
                String reason = comment.getText().toString().trim();
                if (reason.isEmpty()) {
                    error(comment, "Vui lòng nhập lý do từ chối");
                } else if (c.review(submission, false, 0, reason)) {
                    finish(ui, "Đã từ chối bài thi");
                }
            });
        } else {
            video = state == null ? null : state.getString("video");
            ArenaUi.label(view, R.id.arena_identity, c.event() + "   ·   Còn " + c.remaining()
                    + " lượt\nMã dự thi mẫu   GYM-" + (4821 + Contest.MAX_ATTEMPTS - c.remaining()));
            choose.setOnClickListener(v -> picker.launch("video/*"));
        }
        showPreview(view);
        send.setOnClickListener(v -> {
            double score = parse(result);
            String text = comment.getText().toString().trim();
            if (!c.validScore(score)) {
                error(result, "Nhập thành tích từ " + (weight ? "0.01" : "1") + " đến 99999");
            } else if (review) {
                if (c.review(submission, true, score, text)) finish(ui, "Đã cập nhật bảng xếp hạng");
                else error(comment, "Vui lòng giải thích lý do điều chỉnh");
            } else if (c.submit(score, video, text)) {
                finish(ui, "Đã gửi bài mẫu, chờ Admin duyệt");
            } else {
                finish(ui, "Cuộc thi hiện không nhận thêm bài");
            }
        });
    }

    private static double parse(EditText input) {
        String value = input.getText().toString().replace(',', '.');
        if (!value.matches("[0-9]+(\\.[0-9]{1,2})?")) return 0;
        return Double.parseDouble(value);
    }

    private static String number(double value) {
        return BigDecimal.valueOf(value).stripTrailingZeros().toPlainString();
    }

    private static void error(EditText field, String message) {
        field.requestFocus();
        field.setError(message);
    }

    private void finish(ArenaUi ui, String message) {
        Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
        ui.nav.popBackStack();
    }

    private void showPreview(View view) {
        if (video == null) return;
        ArenaUi.label(view, R.id.arena_choose, "Chọn video khác");
        ArenaUi.label(view, R.id.arena_preview_text, "▶   Phát video đã chọn");
        if (view.findViewById(R.id.arena_choose).getVisibility() == View.VISIBLE)
            ArenaUi.label(view, R.id.arena_proof_note, "Video đã chọn chỉ phát trên máy trong phiên xem thử này.");
        view.findViewById(R.id.arena_preview_text).setOnClickListener(v -> play());
    }

    private void play() {
        VideoView clip = new VideoView(requireContext());
        MediaController controls = new MediaController(requireContext());
        clip.setMediaController(controls);
        player = new AlertDialog.Builder(requireContext()).setView(clip)
                .setPositiveButton("Đóng", null).create();
        player.setOnDismissListener(dialog -> clip.stopPlayback());
        clip.setOnErrorListener((mp, what, extra) -> {
            if (isAdded()) Toast.makeText(requireContext(), "Không phát được video trên máy.", Toast.LENGTH_LONG).show();
            if (player != null) player.dismiss();
            return true;
        });
        player.show();
        clip.setVideoURI(Uri.parse(video));
        clip.start();
    }

    @Override public void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putString("video", video);
    }

    @Override public void onDestroyView() {
        if (player != null) player.dismiss();
        player = null;
        super.onDestroyView();
    }
}
