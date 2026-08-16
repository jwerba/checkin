package com.jwerba.checkin.storage;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

/**
 * Backs the "day_types" table — specs/005-configurable-day-types/. Holds
 * every day type, fixed and custom alike (see data-model.md, "one table for
 * all types"). {@code name} is null for the two protected rows seeded by
 * MIGRATION_3_4 (Office/Holiday); their label is resolved from string
 * resources instead, to stay localizable — see research.md #3.
 */
@Entity(tableName = "day_types")
public class DayTypeEntity {

    @PrimaryKey
    @NonNull
    public String stableId = "";

    @Nullable
    public String name;

    @NonNull
    public String iconRef = "";

    public boolean deletable;
}
