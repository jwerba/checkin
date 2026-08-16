package com.jwerba.checkin.storage;

import static com.google.common.truth.Truth.assertThat;
import static org.junit.Assert.assertThrows;

import android.content.Context;
import android.database.sqlite.SQLiteConstraintException;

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
 *
 * specs/005-configurable-day-types/ added a foreign key from
 * {@code dates.type} to {@code day_types.stableId} — every test that inserts
 * a {@link DayEntity} now seeds the referenced {@code day_types} row first,
 * the same way a real install always has (day_types is seeded by
 * MIGRATION_3_4 before any date can be marked).
 */
@RunWith(AndroidJUnit4.class)
public class DayDaoTest {

    private CheckinDatabase db;
    private DayDao dao;
    private DayTypeDao dayTypeDao;

    @Before
    public void createDb() {
        Context context = ApplicationProvider.getApplicationContext();
        db = Room.inMemoryDatabaseBuilder(context, CheckinDatabase.class).build();
        dao = db.dayDao();
        dayTypeDao = db.dayTypeDao();
        seedDayType("core.office");
        seedDayType("core.holiday");
    }

    @After
    public void closeDb() {
        db.close();
    }

    private void seedDayType(String stableId) {
        DayTypeEntity entity = new DayTypeEntity();
        entity.stableId = stableId;
        entity.iconRef = "preset:office";
        entity.deletable = false;
        dayTypeDao.upsert(entity);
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

    /**
     * specs/005-configurable-day-types/ tightened this on purpose: a
     * {@code dates.type} now MUST reference an existing {@code day_types}
     * row (enforced by the foreign key added in that spec), superseding the
     * old spec-001 allowance for storing an unrecognized type as-is (that
     * leniency existed only for a hypothetical future plugin defining its
     * own type — spec 005's philosophy retired that idea: a plugin selects
     * an existing type, it never invents one, so there is no longer a real
     * case where a "day_types"-less type string should be accepted).
     */
    @Test
    public void upsert_withATypeNotInDayTypes_isRejectedByTheForeignKey() {
        DayEntity entity = new DayEntity();
        entity.id = 30000;
        entity.type = "plugins.travel.worktravel";

        assertThrows(SQLiteConstraintException.class, () -> dao.upsert(entity));
    }
}
