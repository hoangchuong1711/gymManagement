package com.example.gymmanagement.ui.packages;

import android.os.Bundle;
import android.view.*;
import android.widget.*;
import androidx.fragment.app.Fragment;
import androidx.navigation.fragment.NavHostFragment;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import com.example.gymmanagement.R;
import com.example.gymmanagement.data.repository.PackageRepository;
import com.google.firebase.firestore.DocumentSnapshot;
import java.util.HashMap;
import java.util.Map;

public final class PackageFormFragment extends Fragment {
    private final PackageRepository repository = new PackageRepository();
    private final String[] types = {"GYM", "PT", "COMBO"};
    private EditText name, price, days, sessions, description;
    private RadioGroup typeGroup;
    private Switch active, featured;
    private String packageId;

    @Override public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle state) {
        packageId = getArguments() == null ? null : getArguments().getString("packageId");
        View page = inflater.inflate(R.layout.package_form, container, false);
        View scroll = page.findViewById(R.id.package_form_scroll);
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
        name = page.findViewById(R.id.package_name_input);
        price = page.findViewById(R.id.package_price_input);
        days = page.findViewById(R.id.package_days_input);
        sessions = page.findViewById(R.id.package_sessions_input);
        description = page.findViewById(R.id.package_description_input);
        name.setImeHintLocales(android.os.LocaleList.forLanguageTags("vi-VN"));
        description.setImeHintLocales(android.os.LocaleList.forLanguageTags("vi-VN"));
        active = page.findViewById(R.id.package_active_input);
        featured = page.findViewById(R.id.package_featured_input);
        typeGroup = page.findViewById(R.id.package_type_group);
        TextView back = page.findViewById(R.id.package_back);
        back.setText(packageId == null ? "‹  Thêm gói tập" : "‹  Sửa gói tập");
        back.setOnClickListener(v -> goBack());
        typeGroup.setOnCheckedChangeListener((group, checked) -> updateFields());
        View save = page.findViewById(R.id.package_save);
        save.setOnClickListener(v -> save(save));
        updateFields();
        if (packageId != null) load();
        return page;
    }
    private String selectedType() {
        int selectedId = typeGroup.getCheckedRadioButtonId();
        if (selectedId == R.id.package_type_pt) return "PT";
        if (selectedId == R.id.package_type_combo) return "COMBO";
        return "GYM";
    }
    private void updateFields() {
        String type = selectedType();
        ((View) days.getParent()).setVisibility("PT".equals(type) ? View.GONE : View.VISIBLE);
        ((View) sessions.getParent()).setVisibility("GYM".equals(type) ? View.GONE : View.VISIBLE);
    }
    private void load() {
        repository.catalog(false).get().addOnSuccessListener(result -> {
            if (!isAdded()) return;
            for (DocumentSnapshot d : result.getDocuments()) {
                if (!d.getId().equals(packageId)) continue;
                name.setText(d.getString("name"));
                price.setText(String.valueOf(d.getLong("priceVnd")));
                days.setText(String.valueOf(d.getLong("durationDays")));
                sessions.setText(String.valueOf(d.getLong("ptSessions")));
                description.setText(d.getString("description"));
                active.setChecked(Boolean.TRUE.equals(d.getBoolean("active")));
                featured.setChecked(Boolean.TRUE.equals(d.getBoolean("featured")));
                for (int i = 0; i < types.length; i++)
                    if (types[i].equals(d.getString("type")))
                        ((RadioButton) typeGroup.getChildAt(i)).setChecked(true);
                break;
            }
        });
    }
    private void save(View button) {
        String title = name.getText().toString().trim();
        if (title.isEmpty()) { name.setError("Nhập tên gói"); return; }
        String kind = selectedType();
        Map<String, Object> values = new HashMap<>();
        try {
            long amount = Long.parseLong(price.getText().toString());
            int duration = kind.equals("PT") ? 0 : Integer.parseInt(days.getText().toString());
            int visits = kind.equals("GYM") ? 0 : Integer.parseInt(sessions.getText().toString());
            if (amount <= 0 || (!kind.equals("PT") && duration <= 0)
                    || (!kind.equals("GYM") && visits <= 0)) throw new NumberFormatException();
            values.put("priceVnd", amount);
            values.put("durationDays", duration);
            values.put("ptSessions", visits);
        } catch (NumberFormatException error) {
            Toast.makeText(requireContext(), "Giá và ngày/buổi phải lớn hơn 0", Toast.LENGTH_LONG).show();
            return;
        }
        values.put("name", title);
        values.put("type", kind);
        values.put("description", description.getText().toString().trim());
        values.put("active", active.isChecked());
        values.put("featured", featured.isChecked());
        button.setEnabled(false);
        repository.save(packageId, values).addOnCompleteListener(task -> {
            if (!isAdded()) return;
            button.setEnabled(true);
            if (task.isSuccessful()) goBack();
            else Toast.makeText(requireContext(), "Không lưu được gói tập", Toast.LENGTH_LONG).show();
        });
    }
    private void goBack() { NavHostFragment.findNavController(this).popBackStack(); }
}
