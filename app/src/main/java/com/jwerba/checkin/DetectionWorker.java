package com.jwerba.checkin;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.work.Data;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import com.jwerba.checkin.model.Day;
import com.jwerba.checkin.model.DayType;
import com.jwerba.checkin.storage.DataManager;
import com.jwerba.checkin.strategies.DetectionResult;

import java.time.LocalDate;
import java.util.List;


public class DetectionWorker extends Worker {

    private DetectionStrategyManager manager;
    public DetectionWorker(
            @NonNull Context context,
            @NonNull WorkerParameters params) {
        super(context, params);
        manager = DetectionStrategyManager.getInstance(context);
    }

    @Override
    public Result doWork() {
        List<DetectionResult> results = manager.runDetections();
        boolean detected = false;
        for (DetectionResult result: results) {
            if (result.isDetected()) {
                detected = true;
                saveToStorage(result);
                break;
            }
        }
        Data outputData = new Data.Builder().putBoolean("detected", detected).build();
        return Result.success(outputData);
    }

    private void saveToStorage(DetectionResult result) {
        DataManager.getInstance(this.getApplicationContext()).add(new Day(LocalDate.now(), DayType.VERIFIED_OFFICE_DAY));
    }
}