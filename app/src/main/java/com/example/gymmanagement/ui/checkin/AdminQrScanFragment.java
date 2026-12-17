package com.example.gymmanagement.ui.checkin;

import android.Manifest;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.camera.core.CameraSelector;
import androidx.camera.mlkit.vision.MlKitAnalyzer;
import androidx.camera.view.CameraController;
import androidx.camera.view.LifecycleCameraController;
import androidx.camera.view.PreviewView;
import androidx.fragment.app.Fragment;
import androidx.navigation.fragment.NavHostFragment;
import com.example.gymmanagement.R;
import com.example.gymmanagement.data.repository.QrCheckInRepository;
import com.google.mlkit.vision.barcode.BarcodeScanner;
import com.google.mlkit.vision.barcode.BarcodeScannerOptions;
import com.google.mlkit.vision.barcode.BarcodeScanning;
import com.google.mlkit.vision.barcode.common.Barcode;
import java.util.List;
import java.util.Collections;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

public final class AdminQrScanFragment extends Fragment {
    private final QrCheckInRepository repository = new QrCheckInRepository();
    private final ExecutorService analysisExecutor = createAnalysisExecutor();
    private final ActivityResultLauncher<String> cameraPermission = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(), granted -> {
                if (granted) startCamera();
                else showPermissionHelp();
            });
    private PreviewView preview;
    private TextView status;
    private LifecycleCameraController controller;
    private BarcodeScanner scanner;
    private volatile boolean processing;
    private boolean showingResult;
    private boolean leavingScreen;
    private String lastScannedValue;
    private long lastScannedAt;

    public AdminQrScanFragment() { super(R.layout.checkin_scan); }

    @Override public void onViewCreated(@NonNull View view, Bundle state) {
        leavingScreen = false;
        showingResult = false;
        preview = view.findViewById(R.id.scan_preview);
        status = view.findViewById(R.id.scan_status);
        preview.setImplementationMode(PreviewView.ImplementationMode.COMPATIBLE);
        view.findViewById(R.id.scan_back).setOnClickListener(v -> returnToAdminHome());
        view.findViewById(R.id.checkin_scan_again).setOnClickListener(v -> {
            view.findViewById(R.id.scan_outcome).setVisibility(View.GONE);
            showingResult = false;
            lastScannedAt = System.currentTimeMillis();
            processing = false;
            status.setText("Đặt mã QR vào giữa khung");
        });
        requireActivity().getOnBackPressedDispatcher().addCallback(getViewLifecycleOwner(),
                new OnBackPressedCallback(true) {
                    @Override public void handleOnBackPressed() { returnToAdminHome(); }
                });
        BarcodeScannerOptions options = new BarcodeScannerOptions.Builder()
                .setBarcodeFormats(Barcode.FORMAT_QR_CODE).build();
        scanner = BarcodeScanning.getClient(options);
        if (hasCameraPermission()) startCamera();
        else requestCameraPermission();
    }

    @Override public void onResume() {
        super.onResume();
        processing = showingResult;
        if (preview != null && hasCameraPermission() && controller == null) startCamera();
    }

    @Override public void onDestroyView() {
        if (controller != null) {
            controller.clearImageAnalysisAnalyzer();
            controller = null;
        }
        if (scanner != null) scanner.close();
        preview = null;
        super.onDestroyView();
    }

    private boolean hasCameraPermission() {
        return requireContext().checkSelfPermission(Manifest.permission.CAMERA)
                == android.content.pm.PackageManager.PERMISSION_GRANTED;
    }

    private void requestCameraPermission() {
        if (shouldShowRequestPermissionRationale(Manifest.permission.CAMERA)) {
            new AlertDialog.Builder(requireContext()).setTitle("Cần quyền camera")
                    .setMessage("Camera được dùng để quét mã QR check-in của hội viên.")
                    .setNegativeButton("Để sau", (dialog, which) -> {})
                    .setPositiveButton("Tiếp tục", (dialog, which) -> cameraPermission.launch(Manifest.permission.CAMERA))
                    .show();
        } else cameraPermission.launch(Manifest.permission.CAMERA);
    }

    private void showPermissionHelp() {
        boolean askedBefore = requireContext().getSharedPreferences("camera_permission", 0)
                .getBoolean("asked", false);
        requireContext().getSharedPreferences("camera_permission", 0).edit()
                .putBoolean("asked", true).apply();
        if (askedBefore && !shouldShowRequestPermissionRationale(Manifest.permission.CAMERA)) {
            new AlertDialog.Builder(requireContext()).setTitle("Camera đang bị tắt")
                    .setMessage("Bật quyền Camera trong Cài đặt để tiếp tục quét QR.")
                    .setNegativeButton("Đóng", (dialog, which) -> {})
                    .setPositiveButton("Mở cài đặt", (dialog, which) -> {
                        Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.fromParts("package", requireContext().getPackageName(), null));
                        startActivity(intent);
                    }).show();
        } else if (isAdded()) Toast.makeText(requireContext(), "Chưa cấp quyền camera", Toast.LENGTH_SHORT).show();
    }

    private void startCamera() {
        if (!isAdded() || preview == null || controller != null || scanner == null) return;
        controller = new LifecycleCameraController(requireContext());
        controller.setCameraSelector(CameraSelector.DEFAULT_BACK_CAMERA);
        controller.setEnabledUseCases(CameraController.IMAGE_ANALYSIS);
        controller.setImageAnalysisAnalyzer(analysisExecutor, new MlKitAnalyzer(
                Collections.singletonList(scanner), CameraController.COORDINATE_SYSTEM_VIEW_REFERENCED,
                analysisExecutor, result -> {
                    if (processing) return;
                    List<Barcode> barcodes = result.getValue(scanner);
                    if (barcodes == null) return;
                    for (Barcode barcode : barcodes) {
                        String raw = barcode.getRawValue();
                        if (raw != null && !raw.isEmpty()) {
                            if (raw.equals(lastScannedValue)
                                    && System.currentTimeMillis() - lastScannedAt < 3_000L) return;
                            lastScannedValue = raw;
                            lastScannedAt = System.currentTimeMillis();
                            process(raw);
                            break;
                        }
                    }
                }));
        preview.setController(controller);
        controller.bindToLifecycle(getViewLifecycleOwner());
        status.setText("Đưa mã QR vào trong khung");
    }

    private void returnToAdminHome() {
        leavingScreen = true;
        androidx.navigation.NavController nav = NavHostFragment.findNavController(this);
        if (!nav.popBackStack(R.id.admin_home, false)
                && nav.getCurrentDestination() != null
                && nav.getCurrentDestination().getId() != R.id.admin_home) {
            nav.navigate(R.id.admin_home, null, new androidx.navigation.NavOptions.Builder()
                    .setPopUpTo(R.id.main_graph, false).build());
        }
    }

    private void process(String raw) {
        if (processing || leavingScreen || !isAdded()) return;
        processing = true;
        requireActivity().runOnUiThread(() -> status.setText("Đang kiểm tra mã QR..."));
        repository.checkIn(raw).addOnCompleteListener(task -> {
            if (!isAdded() || leavingScreen || getView() == null) return;
            androidx.navigation.NavController nav = NavHostFragment.findNavController(this);
            if (nav.getCurrentDestination() == null
                    || nav.getCurrentDestination().getId() != R.id.admin_qr_scan_screen) return;
            Bundle result = new Bundle();
            if (task.isSuccessful()) {
                QrCheckInRepository.CheckInOutcome outcome = task.getResult();
                result.putBoolean("valid", outcome.valid);
                result.putString("reason", outcome.reason);
                result.putString("reasonCode", outcome.reasonCode);
                result.putString("memberName", outcome.memberName);
                result.putString("packageName", outcome.packageName);
                result.putLong("remainingDays", outcome.remainingDays);
                result.putInt("todayCount", outcome.todayCount);
            } else {
                result.putBoolean("valid", false);
                result.putString("reason", "Không thể kết nối hoặc kiểm tra check-in");
                result.putString("reasonCode", "NETWORK_ERROR");
            }
            showResult(result);
        });
    }

    private void showResult(Bundle result) {
        View view = getView();
        if (view == null) return;
        showingResult = true;
        boolean valid = result.getBoolean("valid");
        view.findViewById(R.id.scan_outcome).setVisibility(View.VISIBLE);
        view.findViewById(R.id.checkin_valid_card).setVisibility(valid ? View.VISIBLE : View.GONE);
        view.findViewById(R.id.checkin_rejected_card).setVisibility(valid ? View.GONE : View.VISIBLE);
        if (valid) {
            setResultText(R.id.checkin_member, result.getString("memberName", ""));
            setResultText(R.id.checkin_package, "Hội viên " + result.getString("packageName", ""));
            setResultText(R.id.checkin_remaining, "Gói còn " + result.getLong("remainingDays") + " ngày");
            setResultText(R.id.checkin_count, "Lượt vào hôm nay: " + result.getInt("todayCount") + " / 2");
        } else {
            String reason = result.getString("reason", "");
            setResultText(R.id.checkin_reason, reason.isEmpty() ? "QR không hợp lệ. Hãy làm mới mã và thử lại." : reason);
        }
        setResultText(R.id.checkin_scan_again, valid ? "Hoàn tất" : "Quét lại");
        status.setText(valid ? "Đã xác nhận quyền vào phòng" : "Không thể xác nhận mã QR");
    }

    private void setResultText(int id, String text) {
        ((TextView) requireView().findViewById(id)).setText(text);
    }

    private static ExecutorService createAnalysisExecutor() {
        ThreadPoolExecutor executor = new ThreadPoolExecutor(1, 1, 30L, TimeUnit.SECONDS,
                new LinkedBlockingQueue<>());
        executor.allowCoreThreadTimeOut(true);
        return executor;
    }
}
