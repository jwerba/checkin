package com.jwerba.checkin.storage;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;
import androidx.room.migration.Migration;
import androidx.sqlite.db.SupportSQLiteDatabase;

@Database(entities = {DayEntity.class}, version = 2, exportSchema = false)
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

    public static CheckinDatabase getInstance(Context context) {
        if (instance == null) {
            synchronized (CheckinDatabase.class) {
                if (instance == null) {
                    instance = Room.databaseBuilder(
                                    context.getApplicationContext(),
                                    CheckinDatabase.class,
                                    DATABASE_NAME)
                            .addMigrations(MIGRATION_1_2)
                            .build();
                }
            }
        }
        return instance;
    }
}
