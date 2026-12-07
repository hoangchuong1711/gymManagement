package com.example.gymmanagement.ui.home;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import com.example.gymmanagement.R;
import com.example.gymmanagement.data.model.Role;
import com.example.gymmanagement.data.model.UserProfile;
import com.example.gymmanagement.ui.auth.AccountViewModel;

public final class HomeFragment extends Fragment {
    @Override public View onCreateView(LayoutInflater inflater, ViewGroup parent, Bundle state) {
        AccountViewModel model = new ViewModelProvider(requireActivity()).get(AccountViewModel.class);
        UserProfile user = model.session().getValue();
        boolean admin = user != null && user.role == Role.ADMIN;
        View view = inflater.inflate(admin ? R.layout.home_admin : R.layout.home_member, parent, false);
        if (user != null && !admin) {
            ((TextView) view.findViewById(R.id.title)).setText("Xin chào, " + user.name);
        }
        return view;
    }
}
