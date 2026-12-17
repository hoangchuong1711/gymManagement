package com.example.gymmanagement.ui.announcements;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.example.gymmanagement.MainActivity;
import com.example.gymmanagement.R;
import com.example.gymmanagement.data.repository.AnnouncementRepository;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.ListenerRegistration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class MemberAnnouncementsFragment extends Fragment {
    private final AnnouncementRepository repository = new AnnouncementRepository();
    private final Set<String> readIds = new HashSet<>();
    private ListenerRegistration announcementsListener, readsListener;
    private AnnouncementAdapter adapter;
    private TextView state, retry;
    private String memberId;

    public MemberAnnouncementsFragment() { super(R.layout.announcement_member); }

    @Override public void onViewCreated(View view, Bundle savedState) {
        view.findViewById(R.id.announcement_member_back).setOnClickListener(v ->
                ((MainActivity) requireActivity()).openMemberHome());
        requireActivity().getOnBackPressedDispatcher().addCallback(getViewLifecycleOwner(),
                new androidx.activity.OnBackPressedCallback(true) {
                    @Override public void handleOnBackPressed() {
                        ((MainActivity) requireActivity()).openMemberHome();
                    }
                });
        state = view.findViewById(R.id.announcement_member_state);
        retry = view.findViewById(R.id.announcement_member_retry);
        RecyclerView list = view.findViewById(R.id.announcement_member_list);
        list.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new AnnouncementAdapter(false, new AnnouncementAdapter.Actions() {
            @Override public void onOpen(DocumentSnapshot item) { openAnnouncement(item); }
            @Override public void onToggleActive(DocumentSnapshot item) { }
            @Override public boolean isNew(DocumentSnapshot item) {
                return !readIds.contains(item.getId());
            }
        });
        list.setAdapter(adapter);
        retry.setOnClickListener(v -> startListeners());
    }

    @Override public void onStart() { super.onStart(); startListeners(); }
    @Override public void onStop() {
        if (announcementsListener != null) announcementsListener.remove();
        if (readsListener != null) readsListener.remove();
        announcementsListener = null; readsListener = null;
        super.onStop();
    }

    private void startListeners() {
        if (!isAdded()) return;
        if (announcementsListener != null) announcementsListener.remove();
        if (readsListener != null) readsListener.remove();
        memberId = FirebaseAuth.getInstance().getUid();
        state.setText("Đang tải thông báo...");
        retry.setVisibility(View.GONE);
        if (memberId == null) {
            state.setText("Đăng nhập để xem thông báo.");
            return;
        }
        readsListener = repository.reads(memberId).addSnapshotListener((snapshot, error) -> {
            if (getView() == null) return;
            if (error != null || snapshot == null) return;
            readIds.clear();
            for (DocumentSnapshot read : snapshot.getDocuments()) {
                String id = read.getString("announcementId");
                if (id != null) readIds.add(id);
            }
            adapter.notifyDataSetChanged();
        });
        announcementsListener = repository.activeAnnouncements().addSnapshotListener((snapshot, error) -> {
            if (getView() == null) return;
            if (error != null || snapshot == null) {
                state.setText("Không tải được thông báo.");
                retry.setVisibility(View.VISIBLE);
                return;
            }
            List<DocumentSnapshot> items = new ArrayList<>(snapshot.getDocuments());
            items.sort(Comparator.comparingLong(MemberAnnouncementsFragment::createdAt).reversed());
            adapter.submit(items);
            state.setText(items.isEmpty() ? "Chưa có thông báo mới." : "MỚI NHẤT");
            retry.setVisibility(View.GONE);
        });
    }

    private void openAnnouncement(DocumentSnapshot item) {
        if (memberId == null) return;
        boolean unread = !readIds.contains(item.getId());
        if (unread) {
            readIds.add(item.getId());
            adapter.notifyDataSetChanged();
            repository.markRead(memberId, item.getId()).addOnFailureListener(error -> {
                readIds.remove(item.getId());
                if (getView() != null) adapter.notifyDataSetChanged();
            });
        }
        AnnouncementDetails.show(requireContext(), item);
    }

    private static long createdAt(DocumentSnapshot item) {
        com.google.firebase.Timestamp timestamp = item.getTimestamp("createdAt");
        return timestamp == null ? 0 : timestamp.toDate().getTime();
    }
}
