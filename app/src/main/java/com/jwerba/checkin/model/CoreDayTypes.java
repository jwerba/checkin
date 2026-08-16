package com.jwerba.checkin.model;

/**
 * Stable identity of the two protected day types every install has —
 * replaces {@code OfficeDay.TYPE_ID}/{@code HolidayDay.TYPE_ID} now that
 * {@link Day} is a single concrete class instead of a subclass per type. See
 * specs/005-configurable-day-types/data-model.md.
 */
public final class CoreDayTypes {

    public static final DayTypeId OFFICE = DayTypeId.core("office");
    public static final DayTypeId HOLIDAY = DayTypeId.core("holiday");

    private CoreDayTypes() {
    }
}
