package com.jwerba.checkin.model;

import androidx.annotation.Nullable;

import java.time.LocalDate;

/**
 * Base type for anything markable on the calendar. Concrete subtypes (core or,
 * in a future spec, plugin-provided) fix {@link #getTypeId()} and
 * {@link #countsAsPresent()} — see specs/001-day-model-refactor/data-model.md.
 */
public abstract class Day {
    private final LocalDate date;
    private final String description;

    protected Day(LocalDate date) {
        this(date, null);
    }

    protected Day(LocalDate date, @Nullable String description) {
        this.date = date;
        this.description = description;
    }

    public LocalDate getDate() {
        return date;
    }

    @Nullable
    public String getDescription() {
        return description;
    }

    public abstract DayTypeId getTypeId();

    public abstract boolean countsAsPresent();

    @Override
    public boolean equals(@Nullable Object obj) {
        if (!(obj instanceof Day)) {
            return false;
        }
        Day other = (Day) obj;
        if (other.getDate() == null) return false;
        return other.getDate().equals(this.getDate());
    }

    @Override
    public int hashCode() {
        return date == null ? 0 : date.hashCode();
    }
}
