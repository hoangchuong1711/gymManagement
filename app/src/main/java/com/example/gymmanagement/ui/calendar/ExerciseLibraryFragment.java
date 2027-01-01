package com.example.gymmanagement.ui.calendar;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.ImageView;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.snackbar.Snackbar;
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
    private String group = "Tất cả";
    private BottomSheetDialog dialog;
    private boolean loadFailed;

    public ExerciseLibraryFragment() { super(R.layout.cal_library); }

    @Override public void onViewCreated(View view, Bundle state) {
        view.findViewById(R.id.library_back).setOnClickListener(v ->
                NavHostFragment.findNavController(this).popBackStack());
        if (state != null) group = state.getString("group", group);
        loadFailed = false;
        try (java.io.InputStream stream = requireContext().getAssets().open("exercise_library.json")) {
            java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            int count;
            while ((count = stream.read(buffer)) != -1) bytes.write(buffer, 0, count);
            exercises = new JSONArray(bytes.toString(StandardCharsets.UTF_8.name()));
        } catch (Exception error) {
            loadFailed = true;
        }
        LinearLayout groups = view.findViewById(R.id.library_groups);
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
                view.findViewById(R.id.cal_library_scroll).scrollTo(0, 0);
            });
        }
        ((EditText) view.findViewById(R.id.library_search)).addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { render(); }
            @Override public void afterTextChanged(Editable text) {}
        });
        render();
    }

    @Override public void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putString("group", group);
    }

    private int illustration(String muscle) {
        switch (muscle) {
            case "Ngực": return R.drawable.cal_muscle_chest;
            case "Lưng": return R.drawable.cal_muscle_back;
            case "Vai": return R.drawable.cal_muscle_shoulder;
            case "Tay": return R.drawable.cal_muscle_arms;
            case "Chân": return R.drawable.cal_muscle_legs;
            case "Bụng": return R.drawable.cal_muscle_abs;
            default: return R.drawable.ic_account_gym;
        }
    }

    private void render() {
        View root = getView();
        if (root == null) return;
        LinearLayout list = root.findViewById(R.id.library_list);
        list.removeAllViews();
        String query = normalized(((EditText) root.findViewById(R.id.library_search)).getText().toString());
        boolean all = "Tất cả".equals(group);
        for (int i = 0; i < exercises.length(); i++) {
            JSONObject exercise = exercises.optJSONObject(i);
            if (exercise == null || (!all && !group.equals(exercise.optString("group")))
                    || !normalized(exercise.optString("name")).contains(query)) continue;
            View row = getLayoutInflater().inflate(R.layout.cal_library_item, list, false);
            String muscle = exercise.optString("group");
            ((ImageView) row.findViewById(R.id.library_muscle)).setImageResource(illustration(muscle));
            ((TextView) row.findViewById(R.id.library_name)).setText(exercise.optString("name"));
            ((TextView) row.findViewById(R.id.library_detail)).setText(muscle + " · " + exercise.optString("detail"));
            row.setOnClickListener(v -> addExercise(exercise));
            list.addView(row);
        }
        String heading = all ? "Tất cả bài tập" : "Bài tập " + group.toLowerCase(Locale.ROOT);
        ((TextView) root.findViewById(R.id.library_heading)).setText(heading + "  ·  " + list.getChildCount());
        TextView empty = root.findViewById(R.id.library_empty);
        empty.setText(loadFailed ? "Không tải được thư viện bài tập" : "Không tìm thấy bài tập");
        empty.setVisibility(list.getChildCount() == 0 ? View.VISIBLE : View.GONE);
    }

    private void addExercise(JSONObject exercise) {
        String name = exercise.optString("name");
        String planId = getArguments() == null ? null : getArguments().getString("planId");
        if (planId == null || planId.isBlank()) {
            Toast.makeText(requireContext(), "Mở thư viện từ kế hoạch tập để thêm bài", Toast.LENGTH_SHORT).show();
            return;
        }
        View form = getLayoutInflater().inflate(R.layout.cal_exercise_sheet, null);
        ExerciseFields.bind(form);
        String groupName = exercise.optString("group");
        ((ImageView) form.findViewById(R.id.cal_sheet_icon)).setImageResource(illustration(groupName));
        ((TextView) form.findViewById(R.id.cal_sheet_name)).setText(name);
        ((TextView) form.findViewById(R.id.cal_sheet_detail)).setText(groupName + " · " + exercise.optString("detail"));
        EditText nameInput = form.findViewById(R.id.cal_exercise_input_name);
        nameInput.setImeHintLocales(android.os.LocaleList.forLanguageTags("vi-VN"));
        EditText sets = form.findViewById(R.id.cal_exercise_input_sets);
        EditText reps = form.findViewById(R.id.cal_exercise_input_reps);
        nameInput.setVisibility(View.GONE);
        form.findViewById(R.id.cal_exercise_name_label).setVisibility(View.GONE);
        sets.setText("3");
        reps.setText("12");
        BottomSheetDialog current = new BottomSheetDialog(requireContext());
        current.setContentView(form);
        dialog = current;
        View submit = form.findViewById(R.id.cal_sheet_add);
        submit.setOnClickListener(v -> {
            int setCount = ExerciseFields.number(sets, 100);
            int repCount = ExerciseFields.number(reps, 1000);
            if (setCount == 0 || repCount == 0) return;
            submit.setEnabled(false);
            current.setCancelable(false);
            new WorkoutPlanRepository().saveExercise(planId, null, name, setCount, repCount)
                    .addOnCompleteListener(task -> {
                        if (getView() == null || !current.isShowing()) return;
                        if (task.isSuccessful()) {
                            current.dismiss();
                            Snackbar.make(requireView(), "Đã thêm " + name, Snackbar.LENGTH_SHORT).show();
                        } else {
                            current.setCancelable(true);
                            submit.setEnabled(true);
                            Toast.makeText(requireContext(), "Không lưu được bài tập", Toast.LENGTH_SHORT).show();
                        }
                    });
        });
        current.show();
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
