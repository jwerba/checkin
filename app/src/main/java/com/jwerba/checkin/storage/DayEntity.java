package com.jwerba.checkin.storage;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

/**
 * Mirrors the "dates" table (id = epoch day, type = namespaced day-type id,
 * e.g. "core.office"). Column was an int DayType id before
 * specs/001-day-model-refactor/ (see CheckinDatabase.MIGRATION_2_3).
 *
 * {@code type} is marked @NonNull because Room treats object-typed fields
 * (unlike primitives like {@code id}) as nullable by default — without this,
 * Room's expected schema disagreed with MIGRATION_2_3's "type TEXT NOT NULL"
 * and every migrated real device crashed with "Migration didn't properly
 * handle: dates(...)" on first launch after upgrading.
 */
@Entity(tableName = "dates")
public class DayEntity {

    @PrimaryKey
    public long id;

    @NonNull
    public String type = "";
}
