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
 * real device data.
 */
@RunWith(AndroidJUnit4.class)
public class DayDaoTest {

    private CheckinDatabase db;
    private DayDao dao;

    @Before
    public void createDb() {
        Context context = ApplicationProvider.getApplicationContext();
        db = Room.inMemoryDatabaseBuilder(context, CheckinDatabase.class).build();
        dao = db.dayDao();
    }

    @After
    public void closeDb() {
        db.close();
    }

    @Test
    public void getAll_isEmptyForAFreshDatabase() {
        assertThat(dao.getAll()).isEmpty();
    }

    @Test
    public void upsert_thenGetAll_returnsTheInsertedRow() {
        DayEntity entity = new DayEntity();
        entity.id = 20653;
        entity.type = "core.office";

        dao.upsert(entity);
        List<DayEntity> all = dao.getAll();

        assertThat(all).hasSize(1);
        assertThat(all.get(0).id).isEqualTo(20653);
        assertThat(all.get(0).type).isEqualTo("core.office");
    }

    @Test
    public void upsert_withSameIdReplacesTheExistingRow() {
        DayEntity first = new DayEntity();
        first.id = 20653;
        first.type = "core.office";
        dao.upsert(first);

        DayEntity updated = new DayEntity();
        updated.id = 20653;
        updated.type = "core.holiday";
        dao.upsert(updated);

        List<DayEntity> all = dao.getAll();
        assertThat(all).hasSize(1);
        assertThat(all.get(0).type).isEqualTo("core.holiday");
    }

    @Test
    public void deleteById_removesOnlyTheMatchingRow() {
        DayEntity keep = new DayEntity();
        keep.id = 1;
        keep.type = "core.office";
        DayEntity remove = new DayEntity();
        remove.id = 2;
        remove.type = "core.office";
        dao.upsert(keep);
        dao.upsert(remove);

        dao.deleteById(2);

        List<DayEntity> all = dao.getAll();
        assertThat(all).hasSize(1);
        assertThat(all.get(0).id).isEqualTo(1);
    }

    /** FR-007: an unrecognized type string is stored as-is, not rejected. */
    @Test
    public void upsert_withUnrecognizedType_isStoredWithoutModification() {
        DayEntity entity = new DayEntity();
        entity.id = 30000;
        entity.type = "plugins.travel.worktravel";

        dao.upsert(entity);

        List<DayEntity> all = dao.getAll();
        assertThat(all).hasSize(1);
        assertThat(all.get(0).type).isEqualTo("plugins.travel.worktravel");
    }
}
