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
import com.jwerba.checkin.strategies.GeoFencingDetectionStrategy;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.time.LocalDate;
import java.util.concurrent.ExecutionException;

/**
 * Integration-style test for the write path that couldn't be reliably
 * confirmed manually on the real phone (Samsung's aggressive background
 * process freezing kept cutting the async write short before it could be
 * observed — see Fase 4 notes). Runs DetectionWorker for real against the
 * app's actual DetectionStrategyManager/DataManager singletons and the
 * real on-device database, seeding a known geofence state first so the
 * outcome is deterministic regardless of the test device's actual
 * location/WiFi.
 */
@RunWith(AndroidJUnit4.class)
public class DetectionWorkerTest {

    private final Context context = ApplicationProvider.getApplicationContext();
    private final long todayEpochDay = LocalDate.now().toEpochDay();

    @Before
    public void seedGeofenceInsideState() {
        GeoFencingDetectionStrategy.setInsideGeofence(context, true);
    }

    @After
    public void cleanUp() {
        CheckinDatabase.getInstance(context).dayDao().deleteById(todayEpochDay);
        GeoFencingDetectionStrategy.setInsideGeofence(context, false);
    }

    @Test
    public void doWork_persistsVerifiedOfficeDayWhenGeofenceIsEntered() throws ExecutionException, InterruptedException {
        DetectionWorker worker = TestListenableWorkerBuilder.from(context, DetectionWorker.class).build();

        ListenableWorker.Result result = worker.startWork().get();

        assertThat(result).isInstanceOf(ListenableWorker.Result.Success.class);

        DayDao dayDao = CheckinDatabase.getInstance(context).dayDao();
        DayEntity todayRow = null;
        for (DayEntity entity : dayDao.getAll()) {
            if (entity.id == todayEpochDay) {
                todayRow = entity;
            }
        }
        assertThat(todayRow).isNotNull();
        assertThat(todayRow.type).isEqualTo(3); // VERIFIED_OFFICE_DAY
    }
}
