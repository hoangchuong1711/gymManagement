package com.example.gymmanagement.ui.profile;

import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import com.example.gymmanagement.R;
import com.example.gymmanagement.data.model.UserProfile;
import com.example.gymmanagement.ui.auth.AccountViewModel;

public final class ProfileFragment extends Fragment {
    public ProfileFragment() { super(R.layout.profile_details); }

    @Override public void onViewCreated(View view, Bundle state) {
        AccountViewModel model = new ViewModelProvider(requireActivity()).get(AccountViewModel.class);
        EditText name = view.findViewById(R.id.name);
        EditText phone = view.findViewById(R.id.phone);
        View editor = view.findViewById(R.id.editor);
        TextView edit = view.findViewById(R.id.edit);
        editor.setVisibility(View.GONE);
        model.session().observe(getViewLifecycleOwner(), user -> {
            if (user == null) return;
            ((TextView) view.findViewById(R.id.identity)).setText(user.name + "\n" + user.role);
            ((TextView) view.findViewById(R.id.contact)).setText(user.email + "\n" + user.phone);
            editor.setVisibility(View.GONE);
            edit.setText("Sửa hồ sơ");
        });
        edit.setOnClickListener(v -> {
            UserProfile user = model.session().getValue();
            if (user == null) return;
            if (editor.getVisibility() == View.GONE) {
                name.setText(user.name);
                phone.setText(user.phone);
                editor.setVisibility(View.VISIBLE);
                edit.setText("Lưu thay đổi");
            } else if (ContactFields.validContact(name, phone)) {
                model.save(name.getText().toString().trim(), phone.getText().toString().trim());
            }
        });
        view.findViewById(R.id.logout).setOnClickListener(v -> new AlertDialog.Builder(requireContext())
                .setMessage("Đăng xuất khỏi tài khoản?")
                .setNegativeButton("Ở lại", null)
                .setPositiveButton("Đăng xuất", (dialog, which) -> model.logout()).show());
        model.busy().observe(getViewLifecycleOwner(), busy -> {
            edit.setEnabled(!busy);
            view.findViewById(R.id.logout).setEnabled(!busy);
        });
    }
}
