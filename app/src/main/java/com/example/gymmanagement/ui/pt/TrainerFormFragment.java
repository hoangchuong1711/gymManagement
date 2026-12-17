package com.example.gymmanagement.ui.pt;

import android.os.Bundle;
import android.os.LocaleList;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;
import androidx.fragment.app.Fragment;
import androidx.navigation.fragment.NavHostFragment;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import com.example.gymmanagement.R;
import com.example.gymmanagement.data.repository.TrainerRepository;
import com.example.gymmanagement.ui.profile.NameFormat;
import com.google.firebase.firestore.FirebaseFirestoreException;
import java.util.HashMap;
import java.util.Map;

public final class TrainerFormFragment extends Fragment {
    private final TrainerRepository repository = new TrainerRepository();
    private EditText name, phone, specialty, description;
    private Switch active;
    private String trainerId;

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup parent, Bundle state) {
        trainerId = getArguments() == null ? null : getArguments().getString("trainerId");
        View page = inflater.inflate(R.layout.pt_form, parent, false);
        View scroll = page.findViewById(R.id.pt_form_scroll);
        ViewCompat.setOnApplyWindowInsetsListener(scroll, (view, insets) -> {
            int keyboard = insets.getInsets(WindowInsetsCompat.Type.ime()).bottom;
            int systemBar = insets.getInsets(WindowInsetsCompat.Type.systemBars()).bottom;
            int bottom = insets.isVisible(WindowInsetsCompat.Type.ime())
                    ? Math.max(0, keyboard - systemBar) : 0;
            ViewGroup.MarginLayoutParams params = (ViewGroup.MarginLayoutParams) view.getLayoutParams();
            if (params.bottomMargin != bottom) {
                params.bottomMargin = bottom;
                view.setLayoutParams(params);
            }
            return insets;
        });
        name = page.findViewById(R.id.pt_name_input);
        phone = page.findViewById(R.id.pt_phone_input);
        specialty = page.findViewById(R.id.pt_specialty_input);
        description = page.findViewById(R.id.pt_description_input);
        LocaleList vietnamese = LocaleList.forLanguageTags("vi-VN");
        name.setImeHintLocales(vietnamese);
        NameFormat.capitalizeOnBlur(name);
        specialty.setImeHintLocales(vietnamese);
        description.setImeHintLocales(vietnamese);
        active = page.findViewById(R.id.pt_active_input);
        TextView back = page.findViewById(R.id.pt_back);
        back.setText(trainerId == null ? "‹  Thêm huấn luyện viên" : "‹  Sửa huấn luyện viên");
        back.setOnClickListener(v -> goBack());
        View save = page.findViewById(R.id.pt_save);
        save.setOnClickListener(v -> save(save));
        if (trainerId != null) {
            load();
        }
        return page;
    }

    private void load() {
        repository.get(trainerId).get().addOnSuccessListener(doc -> {
            if (!isAdded() || !doc.exists()) {
                return;
            }
            name.setText(doc.getString("name"));
            phone.setText(doc.getString("phone"));
            specialty.setText(doc.getString("specialty"));
            description.setText(doc.getString("description"));
            active.setChecked(Boolean.TRUE.equals(doc.getBoolean("active")));
        }).addOnFailureListener(error -> toast("Không tải được thông tin PT"));
    }

    private void save(View button) {
        String fullName = NameFormat.titleCase(name.getText().toString());
        name.setText(fullName);
        String number = phone.getText().toString().trim();
        String focus = specialty.getText().toString().trim();
        String bio = description.getText().toString().trim();
        if (fullName.isEmpty() || fullName.length() > 120) {
            name.setError("Nhập họ tên PT (tối đa 120 ký tự)");
            return;
        }
        if (number.isEmpty() || number.length() > 20) {
            phone.setError("Nhập số điện thoại hợp lệ");
            return;
        }
        if (focus.isEmpty() || focus.length() > 120) {
            specialty.setError("Nhập chuyên môn (tối đa 120 ký tự)");
            return;
        }
        if (bio.length() > 1000) {
            description.setError("Mô tả tối đa 1000 ký tự");
            return;
        }
        Map<String, Object> fields = new HashMap<>();
        fields.put("name", fullName);
        fields.put("phone", number);
        fields.put("specialty", focus);
        fields.put("description", bio);
        fields.put("active", active.isChecked());
        button.setEnabled(false);
        repository.save(trainerId, fields).addOnCompleteListener(task -> {
            if (!isAdded()) {
                return;
            }
            button.setEnabled(true);
            if (task.isSuccessful()) {
                goBack();
            } else if (task.getException() instanceof FirebaseFirestoreException) {
                FirebaseFirestoreException error = (FirebaseFirestoreException) task.getException();
                if (error.getCode() == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                    toast("Chưa có quyền lưu PT. Cần cập nhật Firestore Rules.");
                } else if (error.getCode() == FirebaseFirestoreException.Code.UNAVAILABLE) {
                    toast("Mất kết nối. Vui lòng thử lại.");
                } else {
                    toast("Không lưu được PT. Vui lòng thử lại.");
                }
            } else {
                toast("Không lưu được PT. Vui lòng thử lại.");
            }
        });
    }

    private void toast(String message) {
        if (isAdded()) {
            Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show();
        }
    }

    private void goBack() {
        NavHostFragment.findNavController(this).popBackStack();
    }
}
