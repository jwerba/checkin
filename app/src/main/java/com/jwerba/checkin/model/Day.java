package com.jwerba.checkin.model;

import androidx.annotation.Nullable;

import java.time.LocalDate;

/**
 * A calendar day marked with a day type. Used to be an abstract base with a
 * subclass per type ({@code OfficeDay}/{@code HolidayDay}) and an abstract
 * {@code countsAsPresent()} — collapsed to this single concrete class by
 * specs/005-configurable-day-types/, since no day type ever returned
 * {@code false} from {@code countsAsPresent()} and type-specific behavior no
 * longer exists (a day type is now just data: name + icon, resolved from
 * {@link com.jwerba.checkin.model.registry.DayTypeRegistry}, not a Java
 * type).
 */
public final class Day {
    private final LocalDate date;
    private final DayTypeId typeId;
    private final String description;

    public Day(LocalDate date, DayTypeId typeId) {
        this(date, typeId, null);
    }

    public Day(LocalDate date, DayTypeId typeId, @Nullable String description) {
        this.date = date;
        this.typeId = typeId;
        this.description = description;
    }

    public LocalDate getDate() {
        return date;
    }

    @Nullable
    public String getDescription() {
        return description;
    }

    public DayTypeId getTypeId() {
        return typeId;
    }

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
