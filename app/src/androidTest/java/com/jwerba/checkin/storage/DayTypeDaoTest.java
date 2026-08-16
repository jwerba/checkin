package com.jwerba.checkin.storage;

import static com.google.common.truth.Truth.assertThat;

import android.content.Context;

import androidx.room.Room;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.List;

/**
 * Runs against a fresh in-memory Room database (not the app's real,
 * disk-backed CheckinDatabase.getInstance() singleton) so it never touches
 * real device data — same pattern as DayDaoTest.
 */
@RunWith(AndroidJUnit4.class)
public class DayTypeDaoTest {

    private CheckinDatabase db;
    private DayTypeDao dayTypeDao;
    private DayDao dayDao;

    @Before
    public void createDb() {
        Context context = ApplicationProvider.getApplicationContext();
        db = Room.inMemoryDatabaseBuilder(context, CheckinDatabase.class).build();
        dayTypeDao = db.dayTypeDao();
        dayDao = db.dayDao();
    }

    @After
    public void closeDb() {
        db.close();
    }

    @Test
    public void getAll_isEmptyForAFreshDatabase() {
        assertThat(dayTypeDao.getAll()).isEmpty();
    }

    @Test
    public void upsert_thenGetAll_returnsTheInsertedRow() {
        DayTypeEntity entity = new DayTypeEntity();
        entity.stableId = "custom.abc123";
        entity.name = "Viaje";
        entity.iconRef = "preset:plane";
        entity.deletable = true;

        dayTypeDao.upsert(entity);
        List<DayTypeEntity> all = dayTypeDao.getAll();

        assertThat(all).hasSize(1);
        assertThat(all.get(0).stableId).isEqualTo("custom.abc123");
        assertThat(all.get(0).name).isEqualTo("Viaje");
        assertThat(all.get(0).iconRef).isEqualTo("preset:plane");
        assertThat(all.get(0).deletable).isTrue();
    }

    @Test
    public void upsert_withSameStableIdReplacesTheExistingRow() {
        DayTypeEntity first = new DayTypeEntity();
        first.stableId = "custom.abc123";
        first.name = "Viaje";
        first.iconRef = "preset:plane";
        first.deletable = true;
        dayTypeDao.upsert(first);

        DayTypeEntity updated = new DayTypeEntity();
        updated.stableId = "custom.abc123";
        updated.name = "Viaje de trabajo";
        updated.iconRef = "preset:briefcase";
        updated.deletable = true;
        dayTypeDao.upsert(updated);

        List<DayTypeEntity> all = dayTypeDao.getAll();
        assertThat(all).hasSize(1);
        assertThat(all.get(0).name).isEqualTo("Viaje de trabajo");
    }

    /**
     * research.md #4: deleting a day_types row must cascade-delete the
     * `dates` rows referencing it, via the ON DELETE CASCADE foreign key
     * declared on DayEntity.type — not via application code.
     */
    @Test
    public void deleteById_cascadesToAssociatedDatesRows() {
        DayTypeEntity type = new DayTypeEntity();
        type.stableId = "custom.abc123";
        type.name = "Viaje";
        type.iconRef = "preset:plane";
        type.deletable = true;
        dayTypeDao.upsert(type);

        DayEntity markedDay = new DayEntity();
        markedDay.id = 20653;
        markedDay.type = "custom.abc123";
        dayDao.upsert(markedDay);

        dayTypeDao.deleteById("custom.abc123");

        assertThat(dayTypeDao.getAll()).isEmpty();
        assertThat(dayDao.getAll()).isEmpty();
    }

    @Test
    public void deleteById_doesNotAffectDatesRowsOfOtherTypes() {
        DayTypeEntity officeType = new DayTypeEntity();
        officeType.stableId = "core.office";
        officeType.iconRef = "preset:office";
        officeType.deletable = false;
        dayTypeDao.upsert(officeType);

        DayTypeEntity customType = new DayTypeEntity();
        customType.stableId = "custom.abc123";
        customType.name = "Viaje";
        customType.iconRef = "preset:plane";
        customType.deletable = true;
        dayTypeDao.upsert(customType);

        DayEntity officeDay = new DayEntity();
        officeDay.id = 1;
        officeDay.type = "core.office";
        dayDao.upsert(officeDay);

        dayTypeDao.deleteById("custom.abc123");

        List<DayEntity> remaining = dayDao.getAll();
        assertThat(remaining).hasSize(1);
        assertThat(remaining.get(0).type).isEqualTo("core.office");
    }
}
