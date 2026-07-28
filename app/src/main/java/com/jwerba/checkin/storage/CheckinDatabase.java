package com.jwerba.checkin.storage;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;
import androidx.room.migration.Migration;
import androidx.sqlite.db.SupportSQLiteDatabase;

@Database(entities = {DayEntity.class}, version = 3, exportSchema = false)
public abstract class CheckinDatabase extends RoomDatabase {

    private static final String DATABASE_NAME = "checkInDatabase";

    private static volatile CheckinDatabase instance;

    public abstract DayDao dayDao();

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

    public static CheckinDatabase getInstance(Context context) {
        if (instance == null) {
            synchronized (CheckinDatabase.class) {
                if (instance == null) {
                    instance = Room.databaseBuilder(
                                    context.getApplicationContext(),
                                    CheckinDatabase.class,
                                    DATABASE_NAME)
                            .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                            .build();
                }
            }
        }
        return instance;
    }
}
