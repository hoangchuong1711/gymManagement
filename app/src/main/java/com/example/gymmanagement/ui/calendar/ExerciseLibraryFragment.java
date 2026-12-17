package com.example.gymmanagement.ui.calendar;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.navigation.fragment.NavHostFragment;
import com.example.gymmanagement.R;
import com.example.gymmanagement.data.repository.WorkoutPlanRepository;
import com.google.android.material.button.MaterialButton;
import org.json.JSONArray;
import org.json.JSONObject;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.Locale;

public final class ExerciseLibraryFragment extends Fragment {
    private JSONArray exercises = new JSONArray();
    private String group = "Ngực";
    private AlertDialog dialog;
    private boolean loadFailed;

    public ExerciseLibraryFragment() { super(R.layout.cal_library); }

    @Override public void onViewCreated(View view, Bundle state) {
        view.findViewById(R.id.library_back).setOnClickListener(v ->
                NavHostFragment.findNavController(this).popBackStack());
        try (java.io.InputStream stream = requireContext().getAssets().open("exercise_library.json")) {
            java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            int count;
            while ((count = stream.read(buffer)) != -1) bytes.write(buffer, 0, count);
            exercises = new JSONArray(bytes.toString(StandardCharsets.UTF_8.name()));
        } catch (Exception error) {
            loadFailed = true;
        }
        android.widget.GridLayout groups = view.findViewById(R.id.library_groups);
        for (int i = 0; i < groups.getChildCount(); i++) {
            MaterialButton chip = (MaterialButton) groups.getChildAt(i);
            chip.setChecked(group.contentEquals(chip.getText()));
            chip.setOnClickListener(v -> {
                group = chip.getText().toString();
                for (int j = 0; j < groups.getChildCount(); j++) {
                    MaterialButton option = (MaterialButton) groups.getChildAt(j);
                    option.setChecked(option == chip);
                }
                render();
            });
        }
        ((EditText) view.findViewById(R.id.library_search)).addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { render(); }
            @Override public void afterTextChanged(Editable text) {}
        });
        render();
    }

    private void render() {
        View root = getView();
        if (root == null) return;
        LinearLayout list = root.findViewById(R.id.library_list);
        list.removeAllViews();
        String query = normalized(((EditText) root.findViewById(R.id.library_search)).getText().toString());
        ((TextView) root.findViewById(R.id.library_heading)).setText("Bài tập " + group.toLowerCase(Locale.ROOT));
        for (int i = 0; i < exercises.length(); i++) {
            JSONObject exercise = exercises.optJSONObject(i);
            if (exercise == null || !group.equals(exercise.optString("group"))
                    || !normalized(exercise.optString("name")).contains(query)) continue;
            View row = getLayoutInflater().inflate(R.layout.cal_library_item, list, false);
            ((TextView) row.findViewById(R.id.library_muscle)).setText(group.toUpperCase(Locale.ROOT));
            ((TextView) row.findViewById(R.id.library_name)).setText(exercise.optString("name"));
            ((TextView) row.findViewById(R.id.library_detail)).setText(exercise.optString("detail"));
            row.findViewById(R.id.library_add).setOnClickListener(v -> addExercise(exercise.optString("name")));
            list.addView(row);
        }
        TextView empty = root.findViewById(R.id.library_empty);
        empty.setText(loadFailed ? "Không tải được thư viện bài tập" : "Không tìm thấy bài tập");
        empty.setVisibility(list.getChildCount() == 0 ? View.VISIBLE : View.GONE);
    }

    private void addExercise(String name) {
        String planId = getArguments() == null ? null : getArguments().getString("planId");
        if (planId == null || planId.isBlank()) {
            Toast.makeText(requireContext(), "Mở thư viện từ kế hoạch tập để thêm bài", Toast.LENGTH_SHORT).show();
            return;
        }
        View form = getLayoutInflater().inflate(R.layout.cal_exercise_form, null);
        EditText nameInput = form.findViewById(R.id.cal_exercise_input_name);
        nameInput.setImeHintLocales(android.os.LocaleList.forLanguageTags("vi-VN"));
        EditText sets = form.findViewById(R.id.cal_exercise_input_sets);
        EditText reps = form.findViewById(R.id.cal_exercise_input_reps);
        nameInput.setText(name);
        nameInput.setEnabled(false);
        sets.setText("3");
        reps.setText("12");
        AlertDialog current = com.example.gymmanagement.ui.common.GymDialogs.builder(requireContext(), "Thêm bài tập").setView(form)
                .setNegativeButton("Hủy", null).setPositiveButton("Thêm", null).create();
        dialog = current;
        current.setOnShowListener(d -> current.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            int setCount = number(sets, 100);
            int repCount = number(reps, 1000);
            if (setCount == 0 || repCount == 0) return;
            current.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(false);
            current.getButton(AlertDialog.BUTTON_NEGATIVE).setEnabled(false);
            current.setCancelable(false);
            new WorkoutPlanRepository().saveExercise(planId, null, name, setCount, repCount)
                    .addOnCompleteListener(task -> {
                        if (!isAdded() || !current.isShowing()) return;
                        if (task.isSuccessful()) {
                            current.dismiss();
                            Toast.makeText(requireContext(), "Đã thêm " + name, Toast.LENGTH_SHORT).show();
                        } else {
                            current.setCancelable(true);
                            current.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(true);
                            current.getButton(AlertDialog.BUTTON_NEGATIVE).setEnabled(true);
                            nameInput.setError("Không lưu được bài tập. Hãy thử lại.");
                            Toast.makeText(requireContext(), "Không lưu được bài tập", Toast.LENGTH_SHORT).show();
                        }
                    });
        }));
        current.show();
    }

    private int number(EditText input, int max) {
        try {
            int value = Integer.parseInt(input.getText().toString().trim());
            if (value > 0 && value <= max) return value;
        } catch (NumberFormatException ignored) {}
        input.setError("Nhập số từ 1 đến " + max);
        return 0;
    }

    private static String normalized(String value) {
        return Normalizer.normalize(value.toLowerCase(Locale.ROOT), Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "").replace('đ', 'd').trim();
    }

    @Override public void onDestroyView() {
        if (dialog != null) dialog.dismiss();
        dialog = null;
        super.onDestroyView();
    }
}
