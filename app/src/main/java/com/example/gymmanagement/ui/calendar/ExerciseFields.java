package com.example.gymmanagement.ui.calendar;

import android.view.View;
import android.widget.EditText;

import com.example.gymmanagement.R;

/** Shared numeric controls for adding and editing an exercise. */
final class ExerciseFields {
    private ExerciseFields() {}

    static void bind(View form) {
        bind(form, R.id.cal_exercise_input_sets, R.id.cal_sets_down, R.id.cal_sets_up, 100);
        bind(form, R.id.cal_exercise_input_reps, R.id.cal_reps_down, R.id.cal_reps_up, 1000);
    }

    private static void bind(View form, int field, int decrement, int increment, int max) {
        EditText input = form.findViewById(field);
        form.findViewById(decrement).setOnClickListener(v -> step(input, -1, max));
        form.findViewById(increment).setOnClickListener(v -> step(input, 1, max));
    }

    private static void step(EditText input, int delta, int max) {
        String value = input.getText().toString();
        int current;
        try {
            current = Integer.parseInt(value);
        } catch (NumberFormatException empty) {
            current = 0;
        }
        input.setError(null);
        input.setText(String.valueOf(Math.max(1, Math.min(max, current + delta))));
        input.setSelection(input.length());
    }

    static int number(EditText input, int maximum) {
        try {
            int number = Integer.parseInt(input.getText().toString().trim());
            if (number > 0 && number <= maximum) return number;
        } catch (NumberFormatException ignored) {
            // Show the same validation message for empty and invalid input.
        }
        input.setError("Nhập số từ 1 đến " + maximum);
        return 0;
    }
}
