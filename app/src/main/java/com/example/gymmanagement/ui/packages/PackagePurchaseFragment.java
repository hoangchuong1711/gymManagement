package com.example.gymmanagement.ui.packages;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.OnBackPressedCallback;
import androidx.fragment.app.Fragment;
import androidx.navigation.fragment.NavHostFragment;
import com.example.gymmanagement.R;
import com.example.gymmanagement.data.logic.GymRules;
import com.example.gymmanagement.data.repository.PackageRepository;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;
import java.util.UUID;

public final class PackagePurchaseFragment extends Fragment {
    private final PackageRepository repository = new PackageRepository();
    private DocumentSnapshot selected;
    private boolean confirming, busy;
    private String requestId = UUID.randomUUID().toString();

    public PackagePurchaseFragment() {
        super(R.layout.package_purchase);
    }

    @Override
    public void onViewCreated(View view, Bundle state) {
        if (state != null) {
            confirming = state.getBoolean("confirming");
            requestId = state.getString("requestId", requestId);
        }
        view.findViewById(R.id.flow_back).setOnClickListener(v -> back());
        requireActivity().getOnBackPressedDispatcher().addCallback(getViewLifecycleOwner(),
                new OnBackPressedCallback(true) {
                    @Override public void handleOnBackPressed() { back(); }
                });
        view.findViewById(R.id.flow_action).setEnabled(false);
        view.findViewById(R.id.flow_action).setOnClickListener(v -> {
            if (confirming) purchase(); else preview();
        });
        FirebaseFirestore.getInstance().collection("packages")
                .document(requireArguments().getString("packageId")).get()
                .addOnSuccessListener(doc -> {
                    if (getView() == null) return;
                    if (!doc.exists() || !Boolean.TRUE.equals(doc.getBoolean("active"))) {
                        error("Gói này hiện không còn được bán.");
                        return;
                    }
                    selected = doc;
                    bind();
                    if (confirming) preview(); else show(false);
                }).addOnFailureListener(e -> error("Không tải được thông tin gói. Hãy quay lại và thử lại."));
    }

    @Override
    public void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putBoolean("confirming", confirming);
        state.putString("requestId", requestId);
    }

    private void back() {
        if (busy) return;
        if (confirming) show(false);
        else NavHostFragment.findNavController(this).popBackStack();
    }

    private long number(String key) {
        Long value = selected.getLong(key);
        return value == null ? 0 : value;
    }

    private boolean ptOnly() { return "PT".equals(selected.getString("type")); }

    private String term() {
        String type = selected.getString("type");
        if (ptOnly()) return number("ptSessions") + " buổi PT · " + number("durationDays") + " ngày";
        return number("durationDays") + " ngày"
                + ("COMBO".equals(type) ? " · " + number("ptSessions") + " buổi PT" : "");
    }

    private void bind() {
        text(R.id.flow_name, selected.getString("name"));
        String price = String.format(Locale.forLanguageTag("vi-VN"), "%,dđ", number("priceVnd"));
        text(R.id.flow_price, price);
        text(R.id.flow_total, price);
        text(R.id.flow_duration, selected.getString("type") + " · " + term());
        String description = selected.getString("description");
        text(R.id.flow_description, description == null || description.isBlank()
                ? "Quyền lợi gói: " + term() : description.trim());
        text(R.id.flow_term, term());
        if (ptOnly()) {
            text(R.id.flow_detail_note_title, "Buổi tập cùng PT");
            text(R.id.flow_detail_note, "Dùng trong " + number("durationDays")
                    + " ngày từ lúc mua. Lượt chưa dùng sẽ hết hiệu lực khi gói hết hạn.");
        } else if ("COMBO".equals(selected.getString("type"))) {
            text(R.id.flow_detail_note_title, "Thời hạn GYM và PT");
            text(R.id.flow_detail_note, "Phần PT dùng chung ngày hết hạn GYM của lần mua này, gồm cả số ngày GYM được cộng dồn.");
        }
    }

    private void show(boolean confirm) {
        confirming = confirm;
        View view = getView();
        if (view == null) return;
        view.findViewById(R.id.flow_details).setVisibility(confirm ? View.GONE : View.VISIBLE);
        view.findViewById(R.id.flow_confirm).setVisibility(confirm ? View.VISIBLE : View.GONE);
        text(R.id.flow_back, confirm ? "Xác nhận mua gói" : "Chi tiết gói tập");
        text(R.id.flow_subtitle, confirm ? "Kiểm tra thông tin trước khi hoàn tất"
                : "Tìm hiểu quyền lợi trước khi đăng ký");
        text(R.id.flow_action, confirm ? "Xác nhận" : "Đăng ký gói");
        view.findViewById(R.id.flow_total_row).setVisibility(confirm ? View.VISIBLE : View.GONE);
        view.findViewById(R.id.flow_scroll).scrollTo(0, 0);
        view.findViewById(R.id.flow_error).setVisibility(View.GONE);
        text(R.id.flow_badge, confirm ? "GÓI ĐÃ CHỌN" : "NỔI BẬT");
        view.findViewById(R.id.flow_badge).setVisibility(confirm
                || Boolean.TRUE.equals(selected.getBoolean("featured")) ? View.VISIBLE : View.GONE);
        view.findViewById(R.id.flow_action).setEnabled(!busy);
    }

    private void preview() {
        if (busy || selected == null) return;
        if (number("durationDays") <= 0) {
            error("Gói chưa có thời hạn sử dụng. Vui lòng chờ quản trị viên cập nhật.");
            return;
        }
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null) { error("Cần đăng nhập để mua gói."); return; }
        setBusy(true);
        repository.membership(uid).get().addOnCompleteListener(task -> {
            if (getView() == null) return;
            setBusy(false);
            if (!task.isSuccessful()) {
                error("Không tải được thời hạn gói. Vui lòng thử lại.");
                return;
            }
            long now = System.currentTimeMillis();
            var expiry = task.getResult().getTimestamp("expiresAt");
            long current = expiry == null ? 0 : expiry.toDate().getTime();
            text(R.id.flow_start, date(ptOnly() ? now : Math.max(now, current)));
            text(R.id.flow_end, date(
                    GymRules.extendedExpiry(ptOnly() ? 0 : current, now, (int) number("durationDays"))));
            text(R.id.flow_confirm_note_title, ptOnly() ? "Thời hạn sử dụng PT"
                    : current > now ? "Bạn đang có gói còn hạn" : "Kích hoạt ngay sau khi mua");
            text(R.id.flow_confirm_note, ptOnly() ? "Hạn tính từ lúc mua. Ca PT phải kết thúc trong hạn sử dụng."
                    : "COMBO".equals(selected.getString("type")) ? "PT dùng chung ngày hết hạn GYM ở trên. Ca PT phải kết thúc trong hạn sử dụng."
                    : current > now ? "Thời hạn mới sẽ được cộng dồn."
                    : "Thời hạn gói được tính từ lúc đăng ký thành công.");
            show(true);
        });
    }

    private void purchase() {
        if (busy || selected == null) return;
        setBusy(true);
        Map<String, Object> args = new HashMap<>();
        args.put("packageId", selected.getId());
        args.put("requestId", requestId);
        repository.purchase(args).addOnCompleteListener(task -> {
            if (getView() == null) return;
            setBusy(false);
            if (!task.isSuccessful()) {
                error("Đăng ký chưa thành công. Vui lòng thử lại.");
                return;
            }
            Toast.makeText(requireContext(), "Đăng ký gói thành công", Toast.LENGTH_LONG).show();
            var nav = NavHostFragment.findNavController(this);
            String type = selected.getString("type");
            nav.popBackStack();
            if ("PT".equals(type) || "COMBO".equals(type)) {
                Bundle argsBooking = new Bundle();
                argsBooking.putString("entitlementId", (String) task.getResult());
                nav.navigate(R.id.pt_booking_screen, argsBooking);
            }
        });
    }

    private void setBusy(boolean value) {
        busy = value;
        if (getView() == null) return;
        getView().findViewById(R.id.flow_action).setEnabled(!value);
        text(R.id.flow_action, value ? (confirming ? "Đang đăng ký…" : "Đang kiểm tra…")
                : (confirming ? "Xác nhận" : "Đăng ký gói"));
        getView().findViewById(R.id.flow_error).setVisibility(View.GONE);
    }

    private void error(String message) {
        if (getView() == null) return;
        text(R.id.flow_error, message);
        getView().findViewById(R.id.flow_error).setVisibility(View.VISIBLE);
    }

    private void text(int id, String value) {
        ((TextView) requireView().findViewById(id)).setText(value);
    }

    private String date(long millis) {
        SimpleDateFormat format = new SimpleDateFormat("dd/MM/yyyy", Locale.forLanguageTag("vi-VN"));
        format.setTimeZone(TimeZone.getTimeZone("Asia/Ho_Chi_Minh"));
        return format.format(new Date(millis));
    }
}
