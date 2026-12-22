package com.example.gymmanagement.ui.arena;

import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.NavBackStackEntry;
import androidx.navigation.NavController;
import androidx.navigation.fragment.NavHostFragment;
import com.example.gymmanagement.R;
import com.google.android.material.tabs.TabLayout;
import java.util.Locale;
import java.util.function.IntConsumer;

/** Shared header and content binding for one arena view. */
final class ArenaUi {
    final View root;
    final ArenaViewModel model;
    final NavController nav;
    final LinearLayout body;
    final TextView action;

    ArenaUi(Fragment owner, View root, String title) {
        this.root = root;
        nav = NavHostFragment.findNavController(owner);
        NavBackStackEntry arena = nav.getBackStackEntry(R.id.arena_screen);
        model = new ViewModelProvider(arena).get(ArenaViewModel.class);
        Bundle options = arena.getArguments();
        model.admin = options != null && options.getBoolean("admin");
        body = root.findViewById(R.id.arena_body);
        action = root.findViewById(R.id.arena_action);
        label(root, R.id.arena_title, title);
        root.findViewById(R.id.arena_back).setOnClickListener(v -> nav.popBackStack());
    }

    void tabs(int selected, IntConsumer render, String... labels) {
        TabLayout tabs = root.findViewById(R.id.arena_tabs);
        tabs.clearOnTabSelectedListeners();
        tabs.removeAllTabs();
        for (String label : labels) tabs.addTab(tabs.newTab().setText(label), false);
        tabs.selectTab(tabs.getTabAt(selected));
        tabs.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override public void onTabSelected(TabLayout.Tab tab) {
                root.findViewById(R.id.arena_scroll).scrollTo(0, 0);
                render.accept(tab.getPosition());
            }
            @Override public void onTabUnselected(TabLayout.Tab tab) {}
            @Override public void onTabReselected(TabLayout.Tab tab) {}
        });
        render.accept(selected);
    }

    static TextView label(View view, int id, String value) {
        TextView text = view.findViewById(id);
        text.setText(value);
        return text;
    }

    static View add(LinearLayout parent, int layout) {
        View view = LayoutInflater.from(parent.getContext()).inflate(layout, parent, false);
        parent.addView(view);
        return view;
    }

    void card(Contest c, boolean openable) {
        View card = add(body, R.layout.arena_card);
        TextView phase = label(card, R.id.arena_status, c.phase().label.toUpperCase(Locale.forLanguageTag("vi")));
        if (c.phase() != Contest.Phase.LIVE)
            phase.setTextColor(c.phase() == Contest.Phase.SOON ? 0xFFFFCF81 : 0xFFD0D4E0);
        label(card, R.id.arena_name, c.title);
        label(card, R.id.arena_time, c.timing());
        label(card, R.id.arena_event, c.event());
        label(card, R.id.arena_count, c.participants() + " người tham gia");
        int pending = openable && model.admin ? c.pendingCount() : 0;
        label(card, R.id.arena_prize, pending > 0
                ? pending + " bài chờ duyệt" : "Giải nhất · " + c.prize);
        if (!openable) return;
        card.setFocusable(true);
        card.setOnClickListener(v -> {
            Bundle args = new Bundle();
            args.putString("contest", c.id);
            nav.navigate(R.id.arena_contest, args);
        });
    }

    View note(String title, String description) {
        View note = add(body, R.layout.arena_note);
        label(note, R.id.arena_note_title, title);
        label(note, R.id.arena_note_body, description);
        return note;
    }

    static void initials(View row, String name, int tint) {
        String[] parts = name.split(" ");
        String chars = name.equals(Contest.ME) ? "B" : parts[0].substring(0, 1)
                + parts[parts.length - 1].substring(0, 1);
        TextView avatar = label(row, R.id.arena_initials, chars.toUpperCase(Locale.ROOT));
        avatar.setBackgroundTintList(ColorStateList.valueOf(tint));
    }
}
