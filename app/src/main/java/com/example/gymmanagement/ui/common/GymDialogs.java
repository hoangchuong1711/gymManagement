package com.example.gymmanagement.ui.common;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.TextView;
import com.example.gymmanagement.R;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

/** Shared XML appearance for the editable forms and information dialogs. */
public final class GymDialogs {
    private GymDialogs() {}

    public static MaterialAlertDialogBuilder builder(Context context, String title) {
        return new MaterialAlertDialogBuilder(context, R.style.GymDialog).setTitle(title);
    }

    public static MaterialAlertDialogBuilder information(
            Context context, String title, String meta, String body) {
        View view = LayoutInflater.from(context).inflate(R.layout.dialog_information, null);
        TextView subtitle = view.findViewById(R.id.dialog_information_meta);
        subtitle.setText(meta);
        subtitle.setVisibility(meta == null || meta.isBlank() ? View.GONE : View.VISIBLE);
        ((TextView) view.findViewById(R.id.dialog_information_body)).setText(body);
        return builder(context, title).setView(view);
    }
}
