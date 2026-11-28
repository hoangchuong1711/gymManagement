package com.example.gymmanagement.data.repository;
import androidx.lifecycle.LiveData;
import com.example.gymmanagement.core.Result;
import com.example.gymmanagement.data.model.*;
import java.util.List;
public interface GymRepository {
    LiveData<List<GymPackage>> packages();
    LiveData<List<Trainer>> trainers();
    LiveData<List<Announcement>> announcements();
    LiveData<List<WorkoutPlan>> plans();
    LiveData<List<PtBooking>> bookings();
    LiveData<List<CheckIn>> checkIns();
    LiveData<Membership> membership();
    void addPlan(String dateKey, String title, Result.Callback<Void> callback);
    void removePlan(String id, Result.Callback<Void> callback);
}
