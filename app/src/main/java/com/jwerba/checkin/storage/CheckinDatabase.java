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
     * The legacy SQLiteOpenHelper-based storage left existing installs on
     * DB version 1 with a "dates" table already matching this entity's
     * shape (id INTEGER PRIMARY KEY, type INTEGER). This migration is a
     * deliberate no-op so Room adopts that table as-is instead of wiping
     * user data via fallbackToDestructiveMigration().
     */
    static final Migration MIGRATION_1_2 = new Migration(1, 2) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase database) {
            // no schema change needed, see class javadoc above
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
