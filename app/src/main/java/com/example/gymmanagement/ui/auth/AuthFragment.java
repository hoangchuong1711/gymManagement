package com.example.gymmanagement.ui.auth;

import android.os.Bundle;
import android.util.Patterns;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import com.example.gymmanagement.R;
import com.example.gymmanagement.ui.profile.ContactFields;
import com.example.gymmanagement.ui.profile.NameFormat;
import android.os.LocaleList;

public final class AuthFragment extends Fragment {
    private boolean registering;

    public AuthFragment() { super(R.layout.auth_form); }

    @Override public void onViewCreated(View view, Bundle state) {
        registering = state != null && state.getBoolean("registering");
        AccountViewModel model = new ViewModelProvider(requireActivity()).get(AccountViewModel.class);
        render(view);
        EditText nameField = view.findViewById(R.id.name);
        nameField.setImeHintLocales(LocaleList.forLanguageTags("vi-VN"));
        NameFormat.capitalizeOnBlur(nameField);
        view.findViewById(R.id.switch_mode).setOnClickListener(v -> {
            registering = !registering;
            for (int id : new int[]{R.id.name, R.id.phone, R.id.email, R.id.password, R.id.repeat_password}) {
                ((EditText) view.findViewById(id)).setError(null);
            }
            ((EditText) view.findViewById(R.id.repeat_password)).setText("");
            render(view);
        });
        view.findViewById(R.id.submit).setOnClickListener(v -> submit(view, model));
        // The preview navigates only to the local fixture, without creating an account session.
        if ((requireContext().getApplicationInfo().flags
                & android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0) {
            View preview = view.findViewById(R.id.arena_preview);
            preview.setVisibility(View.VISIBLE);
            preview.setOnClickListener(v -> androidx.navigation.fragment.NavHostFragment
                    .findNavController(this).navigate(R.id.arena_screen));
        }
        model.busy().observe(getViewLifecycleOwner(), busy -> {
            view.findViewById(R.id.progress).setVisibility(busy ? View.VISIBLE : View.GONE);
            view.findViewById(R.id.submit).setEnabled(!busy);
            view.findViewById(R.id.switch_mode).setEnabled(!busy);
        });
    }

    @Override public void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putBoolean("registering", registering);
    }

    private void render(View view) {
        String title = registering ? "Đăng ký" : "Đăng nhập";
        ((TextView) view.findViewById(R.id.title)).setText(title);
        ((TextView) view.findViewById(R.id.submit)).setText(title);
        ((TextView) view.findViewById(R.id.switch_mode)).setText(registering
                ? "Đã có tài khoản? Đăng nhập" : "Chưa có tài khoản? Đăng ký");
        int visibility = registering ? View.VISIBLE : View.GONE;
        view.findViewById(R.id.registration).setVisibility(visibility);
        view.findViewById(R.id.confirmation).setVisibility(visibility);
    }

    private void submit(View view, AccountViewModel model) {
        EditText email = view.findViewById(R.id.email);
        EditText password = view.findViewById(R.id.password);
        String address = email.getText().toString().trim();
        String secret = password.getText().toString();
        if (!Patterns.EMAIL_ADDRESS.matcher(address).matches()) {
            email.requestFocus();
            email.setError("Nhập email hợp lệ");
            return;
        }
        if (secret.isEmpty() || (registering && secret.length() < 6)) {
            password.requestFocus();
            password.setError(registering ? "Cần ít nhất 6 ký tự" : "Nhập mật khẩu");
            return;
        }
        if (!registering) {
            model.login(address, secret);
            return;
        }
        EditText repeat = view.findViewById(R.id.repeat_password);
        if (!secret.contentEquals(repeat.getText())) {
            repeat.requestFocus();
            repeat.setError("Mật khẩu chưa khớp");
            return;
        }
        EditText name = view.findViewById(R.id.name);
        name.setText(NameFormat.titleCase(name.getText().toString()));
        EditText phone = view.findViewById(R.id.phone);
        if (ContactFields.validContact(name, phone)) {
            model.register(name.getText().toString().trim(), phone.getText().toString().trim(), address, secret);
        }
    }

}
