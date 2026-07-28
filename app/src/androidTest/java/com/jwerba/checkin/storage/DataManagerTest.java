package com.jwerba.checkin.storage;

import static com.google.common.truth.Truth.assertThat;

import android.content.Context;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.jwerba.checkin.model.Day;
import com.jwerba.checkin.model.OfficeDay;

import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.time.LocalDate;
import java.util.List;

/**
 * Exercises the real, disk-backed DataManager.getInstance() singleton (same
 * precedent as DetectionWorkerTest) against a single, far-future test date
 * that's cleaned up afterwards, so it never touches the rest of the user's
 * real history.
 */
@RunWith(AndroidJUnit4.class)
public class DataManagerTest {

    private static final LocalDate FAR_FUTURE_TEST_DATE = LocalDate.of(2099, 1, 1);

    private final Context context = ApplicationProvider.getApplicationContext();
    private final DataManager dataManager = DataManager.getInstance(context);
    private final DayDao dayDao = CheckinDatabase.getInstance(context).dayDao();

    @After
    public void cleanUp() {
        dayDao.deleteById(FAR_FUTURE_TEST_DATE.toEpochDay());
    }

    /** FR-007: an unrecognized type doesn't surface as a Day, but the row survives untouched. */
    @Test
    public void getAll_excludesAnUnrecognizedTypeButDoesNotDeleteIt() {
        DayEntity entity = new DayEntity();
        entity.id = FAR_FUTURE_TEST_DATE.toEpochDay();
        entity.type = "plugins.travel.worktravel";
        dayDao.upsert(entity);

        List<Day> days = dataManager.getAll();
        boolean surfaced = days.stream().anyMatch(d -> d.getDate().equals(FAR_FUTURE_TEST_DATE));
        assertThat(surfaced).isFalse();

        List<DayEntity> rawRows = dayDao.getAll();
        boolean rowStillExists = rawRows.stream().anyMatch(e -> e.id == FAR_FUTURE_TEST_DATE.toEpochDay());
        assertThat(rowStillExists).isTrue();
    }

    @Test
    public void applySelection_withClear_removesAPreviouslyMarkedDay() {
        dataManager.add(new OfficeDay(FAR_FUTURE_TEST_DATE));

        dataManager.applySelection(FAR_FUTURE_TEST_DATE, DataManager.CLEAR_SELECTION);

        List<DayEntity> rawRows = dayDao.getAll();
        boolean rowStillExists = rawRows.stream().anyMatch(e -> e.id == FAR_FUTURE_TEST_DATE.toEpochDay());
        assertThat(rowStillExists).isFalse();
    }

    @Test
    public void applySelection_clearOnAnUnmarkedDay_isANoOp() {
        dataManager.applySelection(FAR_FUTURE_TEST_DATE, DataManager.CLEAR_SELECTION);

        List<DayEntity> rawRows = dayDao.getAll();
        boolean rowExists = rawRows.stream().anyMatch(e -> e.id == FAR_FUTURE_TEST_DATE.toEpochDay());
        assertThat(rowExists).isFalse();
    }
}
