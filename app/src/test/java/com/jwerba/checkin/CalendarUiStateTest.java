package com.jwerba.checkin;

import static com.google.common.truth.Truth.assertThat;

import com.jwerba.checkin.model.Day;
import com.jwerba.checkin.model.DayType;

import org.junit.Test;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

public class CalendarUiStateTest {

    // July 2026: a Wednesday-starting, 31-day month with no leading/trailing
    // edge-case weekends, used as a stable fixture for these assertions.
    private static final int YEAR = 2026;
    private static final int MONTH = 7;

    @Test
    public void compute_filtersToRequestedMonthOnly() {
        List<Day> days = new ArrayList<>();
        days.add(new Day(LocalDate.of(YEAR, MONTH, 6), DayType.OFFICE_DAY));
        days.add(new Day(LocalDate.of(YEAR, MONTH + 1, 6), DayType.OFFICE_DAY)); // different month

        CalendarUiState state = CalendarUiState.compute(YEAR, MONTH, days);

        assertThat(state.officeDays).isEqualTo(1);
    }

    @Test
    public void compute_countsEachDayTypeSeparately() {
        List<Day> days = new ArrayList<>();
        days.add(new Day(LocalDate.of(YEAR, MONTH, 1), DayType.OFFICE_DAY));
        days.add(new Day(LocalDate.of(YEAR, MONTH, 2), DayType.OFFICE_DAY));
        days.add(new Day(LocalDate.of(YEAR, MONTH, 3), DayType.WFA_DAY));
        days.add(new Day(LocalDate.of(YEAR, MONTH, 6), DayType.VERIFIED_OFFICE_DAY));
        days.add(new Day(LocalDate.of(YEAR, MONTH, 4), DayType.HOLIDAY_DAY)); // Saturday

        CalendarUiState state = CalendarUiState.compute(YEAR, MONTH, days);

        assertThat(state.officeDays).isEqualTo(2);
        assertThat(state.wfaDays).isEqualTo(1);
        assertThat(state.verifiedOfficeDays).isEqualTo(1);
        // all 5 days get a calendar marker, even the Saturday holiday — the
        // weekend filter only affects the nonWeekendHolidays *stat*, not
        // whether an EventDay is shown (see the next test).
        assertThat(state.events).hasSize(5);
    }

    @Test
    public void compute_onlyCountsWeekdayHolidaysTowardNonWeekendHolidays() {
        List<Day> days = new ArrayList<>();
        days.add(new Day(LocalDate.of(YEAR, MONTH, 1), DayType.HOLIDAY_DAY)); // Wednesday
        days.add(new Day(LocalDate.of(YEAR, MONTH, 4), DayType.HOLIDAY_DAY)); // Saturday

        CalendarUiState state = CalendarUiState.compute(YEAR, MONTH, days);

        assertThat(state.nonWeekendHolidays).isEqualTo(1);
    }

    @Test
    public void compute_requiredDaysIsSixtyPercentOfWeekdaysMinusHolidays() {
        List<Day> days = new ArrayList<>();
        days.add(new Day(LocalDate.of(YEAR, MONTH, 1), DayType.HOLIDAY_DAY)); // Wednesday

        CalendarUiState state = CalendarUiState.compute(YEAR, MONTH, days);

        int weekdays = countWeekdays(YEAR, MONTH);
        int expectedRequired = Math.round(weekdays * 0.6f) - 1; // minus the one weekday holiday
        assertThat(state.requiredDays).isEqualTo(expectedRequired);
    }

    @Test
    public void compute_dayTypeMapUsesZeroIndexedMonthLikeCalendar() {
        List<Day> days = new ArrayList<>();
        days.add(new Day(LocalDate.of(YEAR, MONTH, 15), DayType.OFFICE_DAY));

        CalendarUiState state = CalendarUiState.compute(YEAR, MONTH, days);

        String key = String.format("%d-%d-%d", YEAR, MONTH - 1, 15);
        assertThat(state.dayTypeMap).containsEntry(key, DayType.OFFICE_DAY);
    }

    @Test
    public void compute_regularDaysProduceNoEventsAndAreNotInDayTypeMap() {
        List<Day> days = new ArrayList<>();
        days.add(new Day(LocalDate.of(YEAR, MONTH, 10), DayType.REGULAR_DAY));

        CalendarUiState state = CalendarUiState.compute(YEAR, MONTH, days);

        assertThat(state.events).isEmpty();
        assertThat(state.dayTypeMap).isEmpty();
    }

    private static int countWeekdays(int year, int month) {
        int workingDays = 0;
        LocalDate indexDate = LocalDate.of(year, month, 1);
        while (indexDate.getMonthValue() == month) {
            if (indexDate.getDayOfWeek() != DayOfWeek.SUNDAY && indexDate.getDayOfWeek() != DayOfWeek.SATURDAY) {
                workingDays++;
            }
            indexDate = indexDate.plus(1, ChronoUnit.DAYS);
        }
        return workingDays;
    }
}
