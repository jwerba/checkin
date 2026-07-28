package com.jwerba.checkin.model;

import androidx.annotation.Nullable;

import java.time.LocalDate;

/** Manually marked office day — the only core type this app existed to track. */
public final class OfficeDay extends Day {

    public static final DayTypeId TYPE_ID = DayTypeId.core("office");

    public OfficeDay(LocalDate date) {
        super(date);
    }

    public OfficeDay(LocalDate date, @Nullable String description) {
        super(date, description);
    }

    @Override
    public DayTypeId getTypeId() {
        return TYPE_ID;
    }

    @Override
    public boolean countsAsPresent() {
        return true;
    }
}
