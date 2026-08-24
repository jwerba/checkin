package com.jwerba.checkin.storage;

import static com.google.common.truth.Truth.assertThat;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;

import androidx.room.Room;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.File;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Regression test for the Room migration bug found while testing on a real
 * device: the legacy SQLiteOpenHelper-created "dates" table
 * (CREATE TABLE dates(id INTEGER PRIMARY KEY, type INTEGER)) has no
 * explicit NOT NULL, so a naive no-op migration failed Room's schema
 * validation with IllegalStateException on first launch after upgrading.
 * This test builds a database file with exactly that legacy shape, runs
 * MIGRATION_1_2 against it the same way a real upgrade would, and asserts
 * both that it doesn't throw and that existing rows survive.
 */
@RunWith(AndroidJUnit4.class)
public class CheckinDatabaseMigrationTest {

    private static final String TEST_DB_NAME = "migration-test.db";

    private final Context context = ApplicationProvider.getApplicationContext();

    @After
    public void deleteTestDb() {
        context.deleteDatabase(TEST_DB_NAME);
    }

    @Test
    public void migration1To2To3To4_survivesTheLegacySchemaWithoutExplicitNotNull() {
        createLegacyV1Database();

        // CheckinDatabase now declares version 5, so a build() targets that
        // version regardless of which single migration is registered — a
        // very old (never-updated) install needs the full 1→2→3→4→5 chain
        // (specs/008-plugin-ui-extensions/ added MIGRATION_4_5).
        CheckinDatabase db = Room.databaseBuilder(context, CheckinDatabase.class, TEST_DB_NAME)
                .addMigrations(CheckinDatabase.MIGRATION_1_2, CheckinDatabase.MIGRATION_2_3, CheckinDatabase.MIGRATION_3_4, CheckinDatabase.MIGRATION_4_5)
                .build();

        List<DayEntity> rows = db.dayDao().getAll();
        db.close();

        assertThat(rows).hasSize(2);
        Map<Long, String> typeById = new HashMap<>();
        for (DayEntity entity : rows) {
            typeById.put(entity.id, entity.type);
        }
        assertThat(typeById).containsEntry(20653L, "core.office");  // was OFFICE_DAY (0)
        assertThat(typeById).containsEntry(20654L, "core.office");  // was VERIFIED_OFFICE_DAY (3)
    }

    /**
     * specs/001-day-model-refactor/: MIGRATION_2_3 collapses the legacy
     * integer DayType ids (0=office, 1=WFA, 2=holiday, 3=verified office)
     * into the two namespaced core ids that survive the refactor, dropping
     * the anomalous -1 ("regular", never actually persisted by the app) —
     * see data-model.md for the full mapping table. Run against a real v2
     * database file (not MigrationTestHelper) to keep using the same
     * lightweight pattern already established for MIGRATION_1_2 above.
     */
    @Test
    public void migration2To3To4_collapsesLegacyTypesToTheNewNamespacedIds() {
        createLegacyV2Database();

        CheckinDatabase db = Room.databaseBuilder(context, CheckinDatabase.class, TEST_DB_NAME)
                .addMigrations(CheckinDatabase.MIGRATION_1_2, CheckinDatabase.MIGRATION_2_3, CheckinDatabase.MIGRATION_3_4, CheckinDatabase.MIGRATION_4_5)
                .build();

        Map<Long, String> typeById = new HashMap<>();
        for (DayEntity entity : db.dayDao().getAll()) {
            typeById.put(entity.id, entity.type);
        }
        db.close();

        assertThat(typeById).containsEntry(1L, "core.office");   // was OFFICE_DAY (0)
        assertThat(typeById).containsEntry(2L, "core.office");   // was WFA_DAY (1)
        assertThat(typeById).containsEntry(3L, "core.holiday");  // was HOLIDAY_DAY (2)
        assertThat(typeById).containsEntry(4L, "core.office");   // was VERIFIED_OFFICE_DAY (3)
        assertThat(typeById).doesNotContainKey(5L);              // was REGULAR_DAY (-1) — dropped, never real data
        assertThat(typeById).hasSize(4);
    }

    /**
     * specs/005-configurable-day-types/: MIGRATION_3_4 creates "day_types"
     * and seeds the two protected rows ("core.office"/"core.holiday",
     * deletable=0) — since MIGRATION_2_3 already normalized every persisted
     * `dates.type` value down to exactly those two stableIds, no data
     * translation is needed here, only the reference table and the rebuild
     * of "dates" to carry the new foreign key (see data-model.md
     * "MIGRATION_3_4").
     */
    @Test
    public void migration3To4_seedsProtectedDayTypesAndPreservesExistingDates() {
        createLegacyV3Database();

        CheckinDatabase db = Room.databaseBuilder(context, CheckinDatabase.class, TEST_DB_NAME)
                .addMigrations(CheckinDatabase.MIGRATION_1_2, CheckinDatabase.MIGRATION_2_3, CheckinDatabase.MIGRATION_3_4, CheckinDatabase.MIGRATION_4_5)
                .build();

        List<DayTypeEntity> dayTypes = db.dayTypeDao().getAll();
        List<DayEntity> days = db.dayDao().getAll();
        db.close();

        Map<String, DayTypeEntity> byStableId = new HashMap<>();
        for (DayTypeEntity entity : dayTypes) {
            byStableId.put(entity.stableId, entity);
        }
        assertThat(byStableId).containsKey("core.office");
        assertThat(byStableId).containsKey("core.holiday");
        assertThat(byStableId.get("core.office").deletable).isFalse();
        assertThat(byStableId.get("core.office").iconRef).isEqualTo("preset:office");
        assertThat(byStableId.get("core.holiday").deletable).isFalse();
        assertThat(byStableId.get("core.holiday").iconRef).isEqualTo("preset:holiday");

        Map<Long, String> typeById = new HashMap<>();
        for (DayEntity entity : days) {
            typeById.put(entity.id, entity.type);
        }
        assertThat(typeById).containsEntry(20653L, "core.office");
        assertThat(typeById).containsEntry(20654L, "core.holiday");
        assertThat(typeById).hasSize(2);
    }

    /**
     * A brand-new install (no prior "checkInDatabase" file at all, unlike
     * the migration tests above which start from an existing legacy file)
     * has Room create every table directly from the current schema — the
     * whole 1→2→3→4 Migration chain never runs for it. Regression test for
     * a real bug found on this exact scenario: without
     * CheckinDatabase.SEED_CORE_DAY_TYPES_ON_CREATE, a fresh install left
     * "day_types" empty, so every write to "dates" (marking a day) was
     * rejected by the foreign key — a brand-new user couldn't mark Office or
     * Holiday at all.
     */
    @Test
    public void freshInstall_seedsProtectedDayTypesViaOnCreateCallback() {
        context.deleteDatabase(TEST_DB_NAME);

        CheckinDatabase db = Room.databaseBuilder(context, CheckinDatabase.class, TEST_DB_NAME)
                .addMigrations(CheckinDatabase.MIGRATION_1_2, CheckinDatabase.MIGRATION_2_3, CheckinDatabase.MIGRATION_3_4, CheckinDatabase.MIGRATION_4_5)
                .addCallback(CheckinDatabase.SEED_CORE_DAY_TYPES_ON_CREATE)
                .build();

        List<DayTypeEntity> dayTypes = db.dayTypeDao().getAll();
        db.close();

        Map<String, DayTypeEntity> byStableId = new HashMap<>();
        for (DayTypeEntity entity : dayTypes) {
            byStableId.put(entity.stableId, entity);
        }
        assertThat(byStableId).containsKey("core.office");
        assertThat(byStableId).containsKey("core.holiday");
        assertThat(byStableId.get("core.office").deletable).isFalse();
        assertThat(byStableId.get("core.holiday").deletable).isFalse();
    }

    /**
     * specs/008-plugin-ui-extensions/: MIGRATION_4_5 is purely additive
     * (only CREATE TABLE plugin_data + its unique index) — this asserts
     * both that the new table is usable after the upgrade and that
     * pre-existing "dates"/"day_types" rows from a real v4 database survive
     * untouched (Principio III).
     */
    @Test
    public void migration4To5_addsPluginDataTableAndPreservesExistingData() {
        createLegacyV4Database();

        CheckinDatabase db = Room.databaseBuilder(context, CheckinDatabase.class, TEST_DB_NAME)
                .addMigrations(CheckinDatabase.MIGRATION_1_2, CheckinDatabase.MIGRATION_2_3,
                        CheckinDatabase.MIGRATION_3_4, CheckinDatabase.MIGRATION_4_5)
                .build();

        PluginDataEntity entity = new PluginDataEntity();
        entity.pluginId = "test-plugin";
        entity.recordType = "detection";
        entity.recordId = "2026-08-23";
        entity.date = 20688L;
        entity.payload = "{}";
        db.pluginDataDao().upsert(entity);
        List<PluginDataEntity> pluginData = db.pluginDataDao().getByType("test-plugin", "detection");

        List<DayEntity> days = db.dayDao().getAll();
        List<DayTypeEntity> dayTypes = db.dayTypeDao().getAll();
        db.close();

        assertThat(pluginData).hasSize(1);
        assertThat(pluginData.get(0).payload).isEqualTo("{}");

        Map<Long, String> typeById = new HashMap<>();
        for (DayEntity dayEntity : days) {
            typeById.put(dayEntity.id, dayEntity.type);
        }
        assertThat(typeById).containsEntry(20653L, "core.office");
        assertThat(typeById).containsEntry(20654L, "core.holiday");
        assertThat(dayTypes).hasSize(2);
    }

    // Atomicity (FR-009): not covered by a dedicated test here. A faithful
    // test would need to force migrate() to throw partway through real
    // execution and assert the pre-migration table survives — attempts at
    // that ended up simulating a generic SQLite transaction rollback rather
    // than exercising MIGRATION_2_3 itself, which would have been a
    // misleading test (looks rigorous, proves nothing about this migration).
    // Atomicity instead comes for free from the same mechanism MIGRATION_1_2
    // already relies on in production: SQLiteOpenHelper runs onUpgrade
    // (which is where Room invokes Migration.migrate()) inside a single
    // transaction, so a mid-migration exception rolls back everything.

    private void createLegacyV1Database() {
        context.deleteDatabase(TEST_DB_NAME);
        File dbFile = context.getDatabasePath(TEST_DB_NAME);
        SQLiteDatabase legacyDb = SQLiteDatabase.openOrCreateDatabase(dbFile, null);
        legacyDb.execSQL("CREATE TABLE dates (id INTEGER PRIMARY KEY, type INTEGER)");
        legacyDb.execSQL("INSERT INTO dates (id, type) VALUES (20653, 0)");
        legacyDb.execSQL("INSERT INTO dates (id, type) VALUES (20654, 3)");
        legacyDb.setVersion(1);
        legacyDb.close();
    }

    private void createLegacyV2Database() {
        context.deleteDatabase(TEST_DB_NAME);
        File dbFile = context.getDatabasePath(TEST_DB_NAME);
        SQLiteDatabase legacyDb = SQLiteDatabase.openOrCreateDatabase(dbFile, null);
        legacyDb.execSQL("CREATE TABLE dates (id INTEGER NOT NULL, type INTEGER NOT NULL, PRIMARY KEY(id))");
        legacyDb.execSQL("INSERT INTO dates (id, type) VALUES (1, 0)");  // OFFICE_DAY
        legacyDb.execSQL("INSERT INTO dates (id, type) VALUES (2, 1)");  // WFA_DAY
        legacyDb.execSQL("INSERT INTO dates (id, type) VALUES (3, 2)");  // HOLIDAY_DAY
        legacyDb.execSQL("INSERT INTO dates (id, type) VALUES (4, 3)");  // VERIFIED_OFFICE_DAY
        legacyDb.execSQL("INSERT INTO dates (id, type) VALUES (5, -1)"); // REGULAR_DAY (anomalous)
        legacyDb.setVersion(2);
        legacyDb.close();
    }

    private void createLegacyV3Database() {
        context.deleteDatabase(TEST_DB_NAME);
        File dbFile = context.getDatabasePath(TEST_DB_NAME);
        SQLiteDatabase legacyDb = SQLiteDatabase.openOrCreateDatabase(dbFile, null);
        legacyDb.execSQL("CREATE TABLE dates (id INTEGER NOT NULL, type TEXT NOT NULL, PRIMARY KEY(id))");
        legacyDb.execSQL("INSERT INTO dates (id, type) VALUES (20653, 'core.office')");
        legacyDb.execSQL("INSERT INTO dates (id, type) VALUES (20654, 'core.holiday')");
        legacyDb.setVersion(3);
        legacyDb.close();
    }

    private void createLegacyV4Database() {
        context.deleteDatabase(TEST_DB_NAME);
        File dbFile = context.getDatabasePath(TEST_DB_NAME);
        SQLiteDatabase legacyDb = SQLiteDatabase.openOrCreateDatabase(dbFile, null);
        legacyDb.execSQL(
                "CREATE TABLE day_types (" +
                        "stableId TEXT NOT NULL PRIMARY KEY, " +
                        "name TEXT, " +
                        "iconRef TEXT NOT NULL, " +
                        "deletable INTEGER NOT NULL)");
        legacyDb.execSQL("INSERT INTO day_types (stableId, name, iconRef, deletable) VALUES ('core.office', NULL, 'preset:office', 0)");
        legacyDb.execSQL("INSERT INTO day_types (stableId, name, iconRef, deletable) VALUES ('core.holiday', NULL, 'preset:holiday', 0)");
        legacyDb.execSQL(
                "CREATE TABLE dates (" +
                        "id INTEGER NOT NULL, " +
                        "type TEXT NOT NULL, " +
                        "PRIMARY KEY(id), " +
                        "FOREIGN KEY(type) REFERENCES day_types(stableId) ON DELETE CASCADE)");
        legacyDb.execSQL("CREATE INDEX index_dates_type ON dates(type)");
        legacyDb.execSQL("INSERT INTO dates (id, type) VALUES (20653, 'core.office')");
        legacyDb.execSQL("INSERT INTO dates (id, type) VALUES (20654, 'core.holiday')");
        legacyDb.setVersion(4);
        legacyDb.close();
    }
}
