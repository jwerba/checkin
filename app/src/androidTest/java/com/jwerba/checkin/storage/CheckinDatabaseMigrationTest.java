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
import java.util.List;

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
    public void migration1To2_survivesTheLegacySchemaWithoutExplicitNotNull() {
        createLegacyV1Database();

        CheckinDatabase db = Room.databaseBuilder(context, CheckinDatabase.class, TEST_DB_NAME)
                .addMigrations(CheckinDatabase.MIGRATION_1_2)
                .build();

        List<DayEntity> rows = db.dayDao().getAll();
        db.close();

        assertThat(rows).hasSize(2);
    }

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
}
