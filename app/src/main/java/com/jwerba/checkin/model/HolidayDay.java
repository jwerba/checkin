package com.jwerba.checkin.model;

import androidx.annotation.Nullable;

import java.time.LocalDate;

/** Holiday — counts as presence for quota purposes (see CalendarUiState). */
public final class HolidayDay extends Day {

    public static final DayTypeId TYPE_ID = DayTypeId.core("holiday");

    public HolidayDay(LocalDate date) {
        super(date);
    }

    public HolidayDay(LocalDate date, @Nullable String description) {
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
