package com.jwerba.checkin;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.work.Data;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import com.jwerba.checkin.strategies.DetectionResult;

import java.util.List;


public class DetectionWorker extends Worker {

    private DetectionStrategyManager manager;
    public DetectionWorker(
            @NonNull Context context,
            @NonNull WorkerParameters params) {
        super(context, params);
        manager = DetectionStrategyManager.getInstance(context);
    }

    /**
     * No longer persists a day (specs/001-day-model-refactor/spec.md FR-005):
     * "verified office" is no longer a core day type, and the detection
     * subsystem itself belongs to a future plugin (roadmap step 8) — until
     * that plugin exists, detection still runs (and still reports whether it
     * fired, for the notification in DetectionRunner) but doesn't write
     * anything. Deliberate, not a bug.
     */
    @Override
    public Result doWork() {
        List<DetectionResult> results = manager.runDetections();
        boolean detected = false;
        for (DetectionResult result : results) {
            if (result.isDetected()) {
                detected = true;
                break;
            }
        }
        Data outputData = new Data.Builder().putBoolean("detected", detected).build();
        return Result.success(outputData);
    }
}
