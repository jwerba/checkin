package com.jwerba.checkin.storage;

import static com.google.common.truth.Truth.assertThat;
import static org.junit.Assert.assertThrows;

import android.content.Context;
import android.database.sqlite.SQLiteConstraintException;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.jwerba.checkin.model.CoreDayTypes;
import com.jwerba.checkin.model.Day;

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

    /**
     * specs/005-configurable-day-types/ added a foreign key from
     * {@code dates.type} to {@code day_types.stableId} — a type that isn't a
     * real "day_types" row is now rejected at write time by the database
     * itself, superseding spec-001's old FR-007 allowance for storing an
     * unrecognized type as-is (that leniency only existed for a
     * hypothetical future plugin defining its own type; spec 005's
     * philosophy retired that idea — a plugin selects an existing type, it
     * never invents one).
     */
    @Test
    public void applySelection_withATypeNotInDayTypes_isRejectedByTheForeignKey() {
        // DataManager.runOnExecutor always rewraps the background task's
        // exception in a plain RuntimeException — assert on its cause.
        RuntimeException thrown = assertThrows(RuntimeException.class, () ->
                dataManager.applySelection(FAR_FUTURE_TEST_DATE, "plugins.travel.worktravel"));
        assertThat(thrown.getCause()).isInstanceOf(SQLiteConstraintException.class);
    }

    @Test
    public void applySelection_withClear_removesAPreviouslyMarkedDay() {
        dataManager.add(new Day(FAR_FUTURE_TEST_DATE, CoreDayTypes.OFFICE));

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
