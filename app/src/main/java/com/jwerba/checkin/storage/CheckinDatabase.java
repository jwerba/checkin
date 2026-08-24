package com.jwerba.checkin.storage;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;
import androidx.room.migration.Migration;
import androidx.sqlite.db.SupportSQLiteDatabase;

@Database(entities = {DayEntity.class, DayTypeEntity.class, PluginDataEntity.class}, version = 5, exportSchema = false)
public abstract class CheckinDatabase extends RoomDatabase {

    private static final String DATABASE_NAME = "checkInDatabase";

    private static volatile CheckinDatabase instance;

    public abstract DayDao dayDao();

    public abstract DayTypeDao dayTypeDao();

    public abstract PluginDataDao pluginDataDao();

    /**
     * The legacy SQLiteOpenHelper-based storage left existing installs on DB
     * version 1 with "CREATE TABLE dates(id INTEGER PRIMARY KEY, type
     * INTEGER)" — no explicit NOT NULL. Room always generates NOT NULL for
     * its columns, so a plain no-op migration fails Room's schema
     * validation (PRAGMA table_info reports notnull=0 for both columns on
     * the legacy table). SQLite has no ALTER COLUMN, so this uses the
     * standard rebuild-and-copy pattern to reach the exact schema Room
     * expects without losing any existing rows.
     */
    static final Migration MIGRATION_1_2 = new Migration(1, 2) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase database) {
            database.execSQL("ALTER TABLE dates RENAME TO dates_old");
            database.execSQL("CREATE TABLE dates (id INTEGER NOT NULL, type INTEGER NOT NULL, PRIMARY KEY(id))");
            database.execSQL("INSERT INTO dates (id, type) SELECT id, type FROM dates_old WHERE id IS NOT NULL AND type IS NOT NULL");
            database.execSQL("DROP TABLE dates_old");
        }
    };

    /**
     * Collapses the legacy integer DayType ids into the namespaced ids
     * introduced by specs/001-day-model-refactor/: office (0) and the
     * now-removed WFA (1) and "verified office" (3) all become
     * "core.office"; holiday (2) becomes "core.holiday". The anomalous
     * "regular" id (-1) — which the app never actually persisted, since
     * marking a day as regular has always deleted its row instead — is
     * dropped rather than translated (see data-model.md). Same
     * rebuild-and-copy pattern as MIGRATION_1_2, so it runs inside the same
     * kind of transaction Room already wraps around it: if it's interrupted,
     * the database is left in its pre-migration state, never partially
     * migrated.
     */
    static final Migration MIGRATION_2_3 = new Migration(2, 3) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase database) {
            database.execSQL("ALTER TABLE dates RENAME TO dates_old");
            database.execSQL("CREATE TABLE dates (id INTEGER NOT NULL, type TEXT NOT NULL, PRIMARY KEY(id))");
            database.execSQL(
                    "INSERT INTO dates (id, type) " +
                            "SELECT id, CASE type " +
                            "  WHEN 0 THEN 'core.office' " +
                            "  WHEN 1 THEN 'core.office' " +
                            "  WHEN 2 THEN 'core.holiday' " +
                            "  WHEN 3 THEN 'core.office' " +
                            "END " +
                            "FROM dates_old " +
                            "WHERE type IN (0, 1, 2, 3)");
            database.execSQL("DROP TABLE dates_old");
        }
    };

    /**
     * Adds the "day_types" table (specs/005-configurable-day-types/) and
     * seeds the two protected rows — "core.office"/"core.holiday" — that
     * MIGRATION_2_3 already normalized every persisted `dates.type` value
     * down to, so no data translation is needed here, only the reference
     * table itself. Rebuilds "dates" (same pattern as MIGRATION_1_2/2_3)
     * because Room requires the foreign key declared on
     * {@link DayEntity#type} to be present from the table's CREATE
     * statement — SQLite has no ALTER TABLE ... ADD CONSTRAINT.
     */
    static final Migration MIGRATION_3_4 = new Migration(3, 4) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase database) {
            database.execSQL(
                    "CREATE TABLE day_types (" +
                            "stableId TEXT NOT NULL PRIMARY KEY, " +
                            "name TEXT, " +
                            "iconRef TEXT NOT NULL, " +
                            "deletable INTEGER NOT NULL)");
            database.execSQL(
                    "INSERT INTO day_types (stableId, name, iconRef, deletable) VALUES " +
                            "('core.office', NULL, 'preset:office', 0)");
            database.execSQL(
                    "INSERT INTO day_types (stableId, name, iconRef, deletable) VALUES " +
                            "('core.holiday', NULL, 'preset:holiday', 0)");

            database.execSQL("ALTER TABLE dates RENAME TO dates_old");
            database.execSQL(
                    "CREATE TABLE dates (" +
                            "id INTEGER NOT NULL, " +
                            "type TEXT NOT NULL, " +
                            "PRIMARY KEY(id), " +
                            "FOREIGN KEY(type) REFERENCES day_types(stableId) ON DELETE CASCADE)");
            database.execSQL("CREATE INDEX index_dates_type ON dates(type)");
            database.execSQL(
                    "INSERT INTO dates (id, type) SELECT id, type FROM dates_old " +
                            "WHERE id IS NOT NULL AND type IS NOT NULL");
            database.execSQL("DROP TABLE dates_old");
        }
    };

    /**
     * Room's Migrations only run when upgrading from an existing older-versioned
     * database file — a brand-new install (no prior "checkInDatabase" file at
     * all) has Room create every table directly from the current, compiled
     * schema, skipping the whole 1→2→3→4 migration chain entirely. Without
     * this callback, MIGRATION_3_4's seeding of the two protected day_types
     * rows would never run for a fresh install, leaving "day_types" empty and
     * every write to "dates" rejected by its foreign key (nothing to mark
     * Office/Holiday against). onCreate() is Room's dedicated hook for
     * exactly this "database file didn't exist before" case.
     */
    static final RoomDatabase.Callback SEED_CORE_DAY_TYPES_ON_CREATE = new RoomDatabase.Callback() {
        @Override
        public void onCreate(@NonNull SupportSQLiteDatabase database) {
            super.onCreate(database);
            database.execSQL(
                    "INSERT INTO day_types (stableId, name, iconRef, deletable) VALUES " +
                            "('core.office', NULL, 'preset:office', 0)");
            database.execSQL(
                    "INSERT INTO day_types (stableId, name, iconRef, deletable) VALUES " +
                            "('core.holiday', NULL, 'preset:holiday', 0)");
        }
    };

    /**
     * specs/008-plugin-ui-extensions/research.md #14: purely additive —
     * only creates "plugin_data" (+ its unique index), never touches
     * "dates"/"day_types". Lower risk than MIGRATION_1_2/2_3/3_4, which all
     * rebuilt "dates", but still verified against real data (Principio III)
     * since it's a real schema change.
     */
    static final Migration MIGRATION_4_5 = new Migration(4, 5) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase database) {
            database.execSQL(
                    "CREATE TABLE plugin_data (" +
                            "id INTEGER NOT NULL PRIMARY KEY AUTOINCREMENT, " +
                            "pluginId TEXT NOT NULL, " +
                            "recordType TEXT NOT NULL, " +
                            "recordId TEXT NOT NULL, " +
                            "date INTEGER, " +
                            "payload TEXT NOT NULL)");
            database.execSQL(
                    "CREATE UNIQUE INDEX index_plugin_data_pluginId_recordType_recordId " +
                            "ON plugin_data(pluginId, recordType, recordId)");
        }
    };

    public static CheckinDatabase getInstance(Context context) {
        if (instance == null) {
            synchronized (CheckinDatabase.class) {
                if (instance == null) {
                    instance = Room.databaseBuilder(
                                    context.getApplicationContext(),
                                    CheckinDatabase.class,
                                    DATABASE_NAME)
                            .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                            .addCallback(SEED_CORE_DAY_TYPES_ON_CREATE)
                            .build();
                }
            }
        }
        return instance;
    }
}
