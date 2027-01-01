package com.example.gymmanagement.ui.arena;

import android.app.DatePickerDialog;
import android.os.Bundle;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import androidx.fragment.app.Fragment;
import com.example.gymmanagement.R;
import java.util.Calendar;
import java.util.UUID;

public final class ContestFormFragment extends Fragment {
    private long start, end;

    public ContestFormFragment() { super(R.layout.arena_form); }

    @Override public void onViewCreated(View view, Bundle state) {
        ArenaUi ui = new ArenaUi(this, view, "Tạo cuộc thi");
        if (!ui.model.admin) {
            ui.nav.popBackStack();
            return;
        }
        start = state == null ? Contest.day(0) : state.getLong("start");
        end = state == null ? Contest.day(7) : state.getLong("end");
        bindDate(view.findViewById(R.id.arena_start), true);
        bindDate(view.findViewById(R.id.arena_end), false);
        Spinner spinner = view.findViewById(R.id.arena_mode);
        ArrayAdapter<String> adapter = new ArrayAdapter<>(requireContext(), android.R.layout.simple_spinner_item);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        for (Contest.Mode mode : Contest.Mode.values()) adapter.add(mode.label);
        spinner.setAdapter(adapter);
        spinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent, View v, int position, long id) {
                view.findViewById(R.id.arena_limit).setVisibility(
                        position == Contest.Mode.REPS.ordinal() ? View.VISIBLE : View.GONE);
            }
            @Override public void onNothingSelected(AdapterView<?> parent) {}
        });
        view.findViewById(R.id.arena_publish).setOnClickListener(v ->
                publish(ui, Contest.Mode.values()[spinner.getSelectedItemPosition()]));
    }

    private void bindDate(TextView label, boolean from) {
        label.setText(Contest.date(from ? start : end));
        label.setOnClickListener(v -> {
            Calendar date = Calendar.getInstance(Contest.ZONE);
            date.setTimeInMillis(from ? start : end);
            new DatePickerDialog(requireContext(), (picker, year, month, day) -> {
                date.set(year, month, day);
                if (from) start = date.getTimeInMillis();
                else end = date.getTimeInMillis();
                label.setText(Contest.date(date.getTimeInMillis()));
            }, date.get(Calendar.YEAR), date.get(Calendar.MONTH), date.get(Calendar.DAY_OF_MONTH)).show();
        });
    }

    private void publish(ArenaUi ui, Contest.Mode mode) {
        for (int id : new int[]{R.id.arena_name, R.id.arena_exercise, R.id.arena_award, R.id.arena_rules}) {
            EditText input = ui.root.findViewById(id);
            if (input.getText().toString().trim().isEmpty()) {
                input.requestFocus();
                input.setError("Vui lòng nhập nội dung");
                return;
            }
        }
        int seconds = 0;
        if (mode == Contest.Mode.REPS) {
            EditText duration = ui.root.findViewById(R.id.arena_seconds);
            if (duration.getText().length() > 0) seconds = Integer.parseInt(duration.getText().toString());
            if (seconds < 1) {
                duration.setError("Nhập số giây lớn hơn 0");
                duration.requestFocus();
                return;
            }
        }
        if (end < start || end < Contest.day(0)) {
            Toast.makeText(requireContext(), "Ngày kết thúc phải từ hôm nay và không trước ngày bắt đầu.",
                    Toast.LENGTH_LONG).show();
            return;
        }
        Contest contest = new Contest(UUID.randomUUID().toString(), read(R.id.arena_name),
                read(R.id.arena_exercise), mode, seconds, start, end,
                read(R.id.arena_rules), read(R.id.arena_award));
        ui.model.contests.add(0, contest);
        ui.model.filter = 0;
        Toast.makeText(requireContext(), "Đã đăng trong bản mẫu", Toast.LENGTH_SHORT).show();
        ui.nav.popBackStack();
    }

    private String read(int id) {
        return ((EditText) requireView().findViewById(id)).getText().toString().trim();
    }

    @Override public void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putLong("start", start);
        out.putLong("end", end);
    }
}
