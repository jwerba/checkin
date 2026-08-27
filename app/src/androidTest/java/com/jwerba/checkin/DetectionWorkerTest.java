package com.jwerba.checkin;

import static com.google.common.truth.Truth.assertThat;

import android.content.Context;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.work.ListenableWorker;
import androidx.work.testing.TestListenableWorkerBuilder;

import com.jwerba.checkin.storage.CheckinDatabase;
import com.jwerba.checkin.storage.DayDao;
import com.jwerba.checkin.storage.DayEntity;

import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.time.LocalDate;
import java.util.concurrent.ExecutionException;

/**
 * specs/001-day-model-refactor/ FR-005/SC-005: detection still runs and still
 * reports whether it fired (DetectionRunner uses that for the notification),
 * but no longer persists a day — "verified office" isn't a core type anymore,
 * and the whole detection subsystem is deferred to a future plugin (roadmap
 * step 8). This replaces the old assertion (from before that spec) that a
 * VERIFIED_OFFICE_DAY row got written on a successful detection.
 *
 * specs/010-geolocation-plugin/: {@code GeoFencingDetectionStrategy} — used
 * here only to force a deterministic {@code detected=true} run — was removed
 * (Wi-Fi's own detection moved to a plugin, geo's replaced by
 * {@code GeoDetectionPlugin}). {@code DetectionStrategyManager} now only
 * wraps {@code WifiDetectionStrategy}, whose result depends on real Wi-Fi
 * state that a test can't force — this test now only asserts the
 * non-persistence guarantee against whatever {@code runDetections()}
 * naturally reports on the test device, not specifically the detected=true
 * branch.
 */
@RunWith(AndroidJUnit4.class)
public class DetectionWorkerTest {

    private final Context context = ApplicationProvider.getApplicationContext();
    private final long todayEpochDay = LocalDate.now().toEpochDay();

    @After
    public void cleanUp() {
        CheckinDatabase.getInstance(context).dayDao().deleteById(todayEpochDay);
    }

    @Test
    public void doWork_reportsDetectedButDoesNotPersistAnyDay() throws ExecutionException, InterruptedException {
        DetectionWorker worker = TestListenableWorkerBuilder.from(context, DetectionWorker.class).build();

        ListenableWorker.Result result = worker.startWork().get();

        assertThat(result).isInstanceOf(ListenableWorker.Result.Success.class);

        DayDao dayDao = CheckinDatabase.getInstance(context).dayDao();
        boolean todayRowExists = false;
        for (DayEntity entity : dayDao.getAll()) {
            if (entity.id == todayEpochDay) {
                todayRowExists = true;
            }
        }
        assertThat(todayRowExists).isFalse();
    }
}
