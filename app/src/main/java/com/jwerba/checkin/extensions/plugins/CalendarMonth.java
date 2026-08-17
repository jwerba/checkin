package com.jwerba.checkin.extensions.plugins;

/**
 * Identifies a calendar month for plugin-facing lifecycle events —
 * specs/007-plugin-lifecycle-events/data-model.md. Replaces the internal
 * {@code int[]{year, month}} shape MainViewModel uses, for readability on
 * this public surface.
 */
public class CalendarMonth {

    public final int year;
    public final int month;

    public CalendarMonth(int year, int month) {
        this.year = year;
        this.month = month;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof CalendarMonth)) {
            return false;
        }
        CalendarMonth other = (CalendarMonth) o;
        return year == other.year && month == other.month;
    }

    @Override
    public int hashCode() {
        return year * 31 + month;
    }

    @Override
    public String toString() {
        return year + "-" + month;
    }
}
