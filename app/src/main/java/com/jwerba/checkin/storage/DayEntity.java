package com.jwerba.checkin.storage;

import androidx.room.Entity;
import androidx.room.PrimaryKey;

/**
 * Mirrors the legacy hand-written "dates" table exactly (id = epoch day,
 * type = DayType id) so Room adopts the existing on-disk database instead
 * of recreating it.
 */
@Entity(tableName = "dates")
public class DayEntity {

    @PrimaryKey
    public long id;

    public int type;
}
