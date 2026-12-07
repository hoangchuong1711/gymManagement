package com.example.gymmanagement.ui.profile;

import android.util.Patterns;
import android.widget.EditText;

public final class ContactFields {
    private ContactFields() {}

    public static boolean validContact(EditText name, EditText phone) {
        String value = name.getText().toString().trim();
        if (value.isEmpty() || value.length() > 254) {
            name.setError("Nhập họ tên từ 1 đến 254 ký tự");
            return false;
        }
        String number = phone.getText().toString().trim();
        if (number.length() > 20 || !Patterns.PHONE.matcher(number).matches()) {
            phone.setError("Nhập số điện thoại hợp lệ");
            return false;
        }
        return true;
    }
}
