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
        entity.type = 3; // VERIFIED_OFFICE_DAY

        dao.upsert(entity);
        List<DayEntity> all = dao.getAll();

        assertThat(all).hasSize(1);
        assertThat(all.get(0).id).isEqualTo(20653);
        assertThat(all.get(0).type).isEqualTo(3);
    }

    @Test
    public void upsert_withSameIdReplacesTheExistingRow() {
        DayEntity first = new DayEntity();
        first.id = 20653;
        first.type = 0; // OFFICE_DAY
        dao.upsert(first);

        DayEntity updated = new DayEntity();
        updated.id = 20653;
        updated.type = 1; // WFA_DAY
        dao.upsert(updated);

        List<DayEntity> all = dao.getAll();
        assertThat(all).hasSize(1);
        assertThat(all.get(0).type).isEqualTo(1);
    }

    @Test
    public void deleteById_removesOnlyTheMatchingRow() {
        DayEntity keep = new DayEntity();
        keep.id = 1;
        keep.type = 0;
        DayEntity remove = new DayEntity();
        remove.id = 2;
        remove.type = 0;
        dao.upsert(keep);
        dao.upsert(remove);

        dao.deleteById(2);

        List<DayEntity> all = dao.getAll();
        assertThat(all).hasSize(1);
        assertThat(all.get(0).id).isEqualTo(1);
    }
}
