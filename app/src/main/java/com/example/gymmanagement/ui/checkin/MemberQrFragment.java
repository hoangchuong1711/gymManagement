package com.example.gymmanagement.ui.checkin;

import android.graphics.Bitmap;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.WindowManager;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.activity.OnBackPressedCallback;
import androidx.fragment.app.Fragment;
import androidx.navigation.NavController;
import androidx.navigation.NavOptions;
import androidx.navigation.fragment.NavHostFragment;
import com.example.gymmanagement.R;
import com.example.gymmanagement.data.repository.QrCheckInRepository;
import com.google.firebase.auth.FirebaseAuth;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.MultiFormatWriter;
import com.google.zxing.common.BitMatrix;
import java.util.EnumMap;
import java.util.Map;
import java.util.Locale;

public final class MemberQrFragment extends Fragment {
    private static final long COUNTDOWN_INTERVAL_MS = 1_000L;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final QrCheckInRepository repository = new QrCheckInRepository();
    private TextView name, membership, status;
    private ImageView image;
    private float originalBrightness = Float.NaN;
    private int issueGeneration;
    private long expiresAtMillis;
    private boolean issuing;
    private final Runnable countdown = new Runnable() {
        @Override public void run() {
            if (!isAdded() || status == null || expiresAtMillis == 0) return;
            long remaining = expiresAtMillis - System.currentTimeMillis();
            if (remaining <= 0) {
                status.setText("Mã hết hạn · Đang tạo mã mới...");
                issue();
                return;
            }
            long seconds = (remaining + 999L) / 1_000L;
            status.setText("Mã hết hạn sau " + String.format(Locale.ROOT, "%02d:%02d",
                    seconds / 60, seconds % 60));
            handler.postDelayed(this, COUNTDOWN_INTERVAL_MS);
        }
    };

    public MemberQrFragment() { super(R.layout.checkin_member_qr); }

    @Override public void onViewCreated(@NonNull View view, Bundle state) {
        name = view.findViewById(R.id.member_qr_name);
        membership = view.findViewById(R.id.member_qr_membership);
        status = view.findViewById(R.id.member_qr_status);
        image = view.findViewById(R.id.member_qr_image);
        view.findViewById(R.id.member_qr_back).setOnClickListener(v -> returnToMemberHome());
        requireActivity().getOnBackPressedDispatcher().addCallback(getViewLifecycleOwner(),
                new OnBackPressedCallback(true) {
                    @Override public void handleOnBackPressed() { returnToMemberHome(); }
                });
        view.findViewById(R.id.member_qr_refresh).setOnClickListener(v -> issue());
        view.findViewById(R.id.member_qr_buy_package).setOnClickListener(v ->
                ((com.example.gymmanagement.MainActivity) requireActivity()).openPackages());
        issue();
    }

    @Override public void onDestroyView() {
        handler.removeCallbacks(countdown);
        issueGeneration++;
        issuing = false;
        expiresAtMillis = 0;
        image = null;
        name = null;
        membership = null;
        status = null;
        super.onDestroyView();
    }

    @Override public void onResume() {
        super.onResume();
        WindowManager.LayoutParams params = requireActivity().getWindow().getAttributes();
        originalBrightness = params.screenBrightness;
        params.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_FULL;
        requireActivity().getWindow().setAttributes(params);
        handler.removeCallbacks(countdown);
        if (expiresAtMillis > 0) handler.post(countdown);
        else if (!issuing) issue();
    }

    @Override public void onPause() {
        handler.removeCallbacks(countdown);
        if (!Float.isNaN(originalBrightness) && isAdded()) {
            WindowManager.LayoutParams params = requireActivity().getWindow().getAttributes();
            params.screenBrightness = originalBrightness;
            requireActivity().getWindow().setAttributes(params);
            originalBrightness = Float.NaN;
        }
        super.onPause();
    }

    private void issue() {
        if (!isAdded() || issuing) return;
        handler.removeCallbacks(countdown);
        issuing = true;
        int generation = ++issueGeneration;
        status.setText("Đang tạo mã QR...");
        repository.issueToken().addOnCompleteListener(task -> {
            if (generation == issueGeneration) issuing = false;
            if (generation != issueGeneration || !isAdded() || getView() == null) return;
            if (!task.isSuccessful()) {
                expiresAtMillis = 0;
                handler.removeCallbacks(countdown);
                image.setImageDrawable(null);
                String message = task.getException() == null ? "Không tạo được mã QR"
                        : task.getException().getLocalizedMessage();
                String errorMessage = message == null ? "Không tạo được mã QR" : message;
                boolean packageRequired = isMembershipRequired(task.getException());
                status.setText(packageRequired
                        ? "Hội viên cần gói GYM còn hạn để check-in" : errorMessage);
                membership.setText(packageRequired ? "Bạn chưa có gói GYM còn hạn"
                        : "Không xác minh được trạng thái gói hội viên");
                getView().findViewById(R.id.member_qr_buy_package)
                        .setVisibility(packageRequired ? View.VISIBLE : View.GONE);
                return;
            }
            getView().findViewById(R.id.member_qr_buy_package).setVisibility(View.GONE);
            QrCheckInRepository.QrInfo info = task.getResult();
            expiresAtMillis = info.expiresAtMillis;
            String uid = FirebaseAuth.getInstance().getUid();
            name.setText(info.memberName);
            membership.setText(info.packageName + " · Còn " + info.remainingDays + " ngày");
            try {
                image.setImageBitmap(makeQr(QrCheckInRepository.qrValue(uid, info.token)));
                handler.removeCallbacks(countdown);
                handler.post(countdown);
            } catch (Exception e) {
                status.setText("Không hiển thị được mã QR");
                Toast.makeText(requireContext(), "Không tạo được hình QR", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private boolean isMembershipRequired(Exception error) {
        Throwable current = error;
        while (current != null) {
            String message = current.getMessage();
            if (message != null && message.contains("Hội viên cần gói GYM còn hạn để check-in")) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }

    private void returnToMemberHome() {
        NavController nav = NavHostFragment.findNavController(this);
        if (!nav.popBackStack(R.id.member_home, false)
                && nav.getCurrentDestination() != null
                && nav.getCurrentDestination().getId() != R.id.member_home) {
            nav.navigate(R.id.member_home, null, new NavOptions.Builder()
                    .setPopUpTo(R.id.main_graph, false).build());
        }
    }

    private Bitmap makeQr(String value) throws Exception {
        Map<EncodeHintType, Object> hints = new EnumMap<>(EncodeHintType.class);
        hints.put(EncodeHintType.MARGIN, 1);
        BitMatrix matrix = new MultiFormatWriter().encode(value, BarcodeFormat.QR_CODE, 512, 512, hints);
        Bitmap bitmap = Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888);
        for (int x = 0; x < 512; x++) {
            for (int y = 0; y < 512; y++) bitmap.setPixel(x, y, matrix.get(x, y) ? Color.BLACK : Color.WHITE);
        }
        return bitmap;
    }
}
