package com.example.gymmanagement.ui.profile;

import android.widget.EditText;
import java.util.Locale;

public final class NameFormat {
    private NameFormat() {}

    public static String titleCase(String value) {
        String trimmed = value == null ? "" : value.trim();
        String[] words = trimmed.toLowerCase(Locale.forLanguageTag("vi-VN")).split("\\s+");
        StringBuilder result = new StringBuilder();
        for (String word : words) {
            if (word.isEmpty()) continue;
            if (result.length() > 0) result.append(' ');
            int first = word.offsetByCodePoints(0, 1);
            result.append(word.substring(0, first).toUpperCase(Locale.forLanguageTag("vi-VN")))
                    .append(word.substring(first));
        }
        return result.toString();
    }

    public static void capitalizeOnBlur(EditText field) {
        field.setOnFocusChangeListener((view, hasFocus) -> {
            if (!hasFocus) field.setText(titleCase(field.getText().toString()));
        });
    }
}
