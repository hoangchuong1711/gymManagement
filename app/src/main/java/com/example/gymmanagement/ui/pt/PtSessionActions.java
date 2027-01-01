package com.example.gymmanagement.ui.pt;

import android.view.View;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import com.example.gymmanagement.R;
import com.example.gymmanagement.data.repository.PtBookingManagementRepository;
import com.example.gymmanagement.data.repository.TrainerRepository;
import com.example.gymmanagement.ui.common.GymDialogs;
import com.google.firebase.firestore.DocumentSnapshot;

/** Shared actions for a PT session in the weekly calendar and daily details. */
public final class PtSessionActions {
    private PtSessionActions() {}

    public static void bindCancel(Fragment owner, View button, DocumentSnapshot booking) {
        boolean allowed = "BOOKED".equals(booking.getString("status"))
                && booking.getTimestamp("startsAt") != null
                && booking.getTimestamp("startsAt").toDate().getTime()
                > System.currentTimeMillis() + 86_400_000L;
        button.setVisibility(allowed ? View.VISIBLE : View.GONE);
        button.setOnClickListener(v -> {
            // The repository also checks the deadline inside the transaction.
            GymDialogs.information(owner.requireContext(), "Hủy lịch PT?",
                    "HLV " + booking.getString("trainerName"),
                    "Hủy trước 24 giờ sẽ hoàn lại 1 buổi PT. Bạn muốn tiếp tục?")
                    .setNegativeButton("Giữ lịch", null)
                    .setPositiveButton("Hủy lịch", (dialog, which) -> {
                        button.setEnabled(false);
                        new PtBookingManagementRepository().cancel(booking.getId())
                                .addOnCompleteListener(task -> {
                                    if (!owner.isAdded() || owner.getView() == null) return;
                                    button.setEnabled(true);
                                    Toast.makeText(owner.requireContext(), task.isSuccessful()
                                            ? "Đã hủy lịch và hoàn lại 1 buổi PT"
                                            : "Không thể hủy lịch. Kiểm tra mạng và hạn hủy.",
                                            Toast.LENGTH_SHORT).show();
                                });
                    }).show();
        });
    }

    public static void showTrainer(Fragment owner, DocumentSnapshot booking) {
        String id = booking.getString("trainerId");
        if (id == null || id.isBlank()) return;
        new TrainerRepository().get(id).get().addOnCompleteListener(task -> {
            if (!owner.isAdded() || owner.getView() == null) return;
            if (!task.isSuccessful() || task.getResult() == null || !task.getResult().exists()) {
                Toast.makeText(owner.requireContext(), "Không tải được hồ sơ HLV. Hãy thử lại.",
                        Toast.LENGTH_SHORT).show();
                return;
            }
            DocumentSnapshot trainer = task.getResult();
            View profile = owner.getLayoutInflater().inflate(R.layout.pt_trainer_profile_dialog, null);
            set(profile, R.id.trainer_profile_name, trainer.getString("name"));
            set(profile, R.id.trainer_profile_phone, trainer.getString("phone"));
            set(profile, R.id.trainer_profile_specialty, trainer.getString("specialty"));
            set(profile, R.id.trainer_profile_notes, trainer.getString("description"));
            AlertDialog dialog = new AlertDialog.Builder(owner.requireContext()).setView(profile).create();
            dialog.show();
            if (dialog.getWindow() != null)
                dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
            profile.findViewById(R.id.trainer_profile_close).setOnClickListener(v -> dialog.dismiss());
        });
    }

    private static void set(View root, int id, String value) {
        ((TextView) root.findViewById(id)).setText(
                value == null || value.isBlank() ? "Chưa cập nhật" : value);
    }
}
