package com.jwerba.checkin;

import androidx.appcompat.app.AppCompatActivity;
import androidx.work.BackoffPolicy;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkInfo;
import androidx.work.WorkManager;

import com.jwerba.checkin.strategies.DetectionListener;

import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.TimeUnit;

public class DetectionRunner {
    private static final String DETECTION_WORK_NAME = "checkin-detection-work";

    private final AppCompatActivity context;
    private final Set<DetectionListener> listeners = new HashSet<>();

    public DetectionRunner(AppCompatActivity context){
        this.context = context;
    }

    public void addListener(DetectionListener listener){
        listeners.add(listener);
    }

    public void start(){
        // WorkManager enforces a 15-minute floor on periodic work
        // (PeriodicWorkRequest.MIN_PERIODIC_INTERVAL_MILLIS) — the previous
        // implementation tried to poll every 10s by recursively re-enqueueing a
        // OneTimeWorkRequest inside its own observer callback, which leaked a new
        // LiveData observer on every cycle and never removed the old ones.
        PeriodicWorkRequest workRequest = new PeriodicWorkRequest.Builder(
                DetectionWorker.class,
                PeriodicWorkRequest.MIN_PERIODIC_INTERVAL_MILLIS,
                TimeUnit.MILLISECONDS)
                .setBackoffCriteria(BackoffPolicy.LINEAR, PeriodicWorkRequest.MIN_BACKOFF_MILLIS, TimeUnit.MILLISECONDS)
                .build();

        WorkManager workManager = WorkManager.getInstance(this.context);
        workManager.enqueueUniquePeriodicWork(DETECTION_WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, workRequest);

        workManager.getWorkInfosForUniqueWorkLiveData(DETECTION_WORK_NAME)
                .observe(this.context, workInfos -> {
                    if (workInfos == null) return;
                    for (WorkInfo workInfo : workInfos) {
                        if (workInfo.getState() != WorkInfo.State.SUCCEEDED) continue;
                        boolean detected = workInfo.getOutputData().getBoolean("detected", false);
                        if (!detected) continue;
                        for (DetectionListener listener : this.listeners) {
                            // TODO(Fase 3): propagar la estrategia/contexto real. WorkManager's
                            // Data only supports primitives, so the specific DetectionResult that
                            // fired can't cross the Worker boundary without a larger redesign
                            // (e.g. re-querying DataManager, or serializing a typed result).
                            listener.onDetected(null, null);
                        }
                    }
                });
    }
}
