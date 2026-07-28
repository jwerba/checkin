package com.jwerba.checkin;

import static com.google.common.truth.Truth.assertThat;

import com.jwerba.checkin.model.Day;
import com.jwerba.checkin.model.HolidayDay;
import com.jwerba.checkin.model.OfficeDay;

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
    private static final double DEFAULT_QUOTA_RATIO = 0.6D;

    @Test
    public void compute_filtersToRequestedMonthOnly() {
        List<Day> days = new ArrayList<>();
        days.add(new OfficeDay(LocalDate.of(YEAR, MONTH, 6)));
        days.add(new OfficeDay(LocalDate.of(YEAR, MONTH + 1, 6))); // different month

        CalendarUiState state = CalendarUiState.compute(YEAR, MONTH, days, DEFAULT_QUOTA_RATIO);

        // Only the in-month day should have reduced the gap toward the quota.
        int required = requiredDays(DEFAULT_QUOTA_RATIO);
        assertThat(state.missingDays).isEqualTo(required - 1);
    }

    @Test
    public void compute_allEventsGetAMarker() {
        List<Day> days = new ArrayList<>();
        days.add(new OfficeDay(LocalDate.of(YEAR, MONTH, 1)));
        days.add(new OfficeDay(LocalDate.of(YEAR, MONTH, 2)));
        days.add(new HolidayDay(LocalDate.of(YEAR, MONTH, 4))); // Saturday

        CalendarUiState state = CalendarUiState.compute(YEAR, MONTH, days, DEFAULT_QUOTA_RATIO);

        assertThat(state.events).hasSize(3);
    }

    @Test
    public void compute_requiredDaysIsSixtyPercentOfWeekdays() {
        List<Day> days = new ArrayList<>();

        CalendarUiState state = CalendarUiState.compute(YEAR, MONTH, days, DEFAULT_QUOTA_RATIO);

        assertThat(state.requiredDays).isEqualTo(requiredDays(DEFAULT_QUOTA_RATIO));
    }

    /**
     * Equivalence check against the pre-refactor formula
     * (round(weekdays*0.6) - nonWeekendHolidays, compared against
     * officeDays+wfaDays+verifiedOfficeDays): a weekday holiday used to
     * reduce the target directly. Under countsAsPresent, HolidayDay instead
     * adds to the presence side — the resulting "missing" number is the same
     * either way. See research.md for the algebra and
     * specs/001-day-model-refactor/spec.md SC-002/SC-003.
     */
    @Test
    public void compute_missingDaysMatchesThePreRefactorFormula_withAWeekdayHolidayAndSomeOfficeDays() {
        List<Day> days = new ArrayList<>();
        days.add(new HolidayDay(LocalDate.of(YEAR, MONTH, 1))); // Wednesday
        days.add(new OfficeDay(LocalDate.of(YEAR, MONTH, 6)));
        days.add(new OfficeDay(LocalDate.of(YEAR, MONTH, 7)));

        CalendarUiState state = CalendarUiState.compute(YEAR, MONTH, days, DEFAULT_QUOTA_RATIO);

        int oldRequired = requiredDays(DEFAULT_QUOTA_RATIO) - 1; // minus the one weekday holiday
        int oldAttended = 2; // the two OfficeDay markings (WFA/verified would have added here too, pre-refactor)
        int oldMissing = oldRequired - oldAttended;

        assertThat(state.missingDays).isEqualTo(oldMissing);
    }

    @Test
    public void compute_dayTypeMapUsesZeroIndexedMonthLikeCalendar() {
        List<Day> days = new ArrayList<>();
        days.add(new OfficeDay(LocalDate.of(YEAR, MONTH, 15)));

        CalendarUiState state = CalendarUiState.compute(YEAR, MONTH, days, DEFAULT_QUOTA_RATIO);

        String key = String.format("%d-%d-%d", YEAR, MONTH - 1, 15);
        assertThat(state.dayTypeMap).containsEntry(key, OfficeDay.TYPE_ID);
    }

    @Test
    public void compute_emptyMonthHasMissingDaysEqualToRequiredDays() {
        CalendarUiState state = CalendarUiState.compute(YEAR, MONTH, new ArrayList<>(), DEFAULT_QUOTA_RATIO);

        assertThat(state.missingDays).isEqualTo(state.requiredDays);
    }

    // --- specs/003-configurable-quota/: requiredDays must track whatever
    // ratio the caller passes in, not a value baked into CalendarUiState.

    @Test
    public void compute_zeroQuota_requiresNoDays() {
        CalendarUiState state = CalendarUiState.compute(YEAR, MONTH, new ArrayList<>(), 0.0D);

        assertThat(state.requiredDays).isEqualTo(0);
        assertThat(state.missingDays).isEqualTo(0);
    }

    @Test
    public void compute_fullQuota_requiresEveryWorkingDay() {
        CalendarUiState state = CalendarUiState.compute(YEAR, MONTH, new ArrayList<>(), 1.0D);

        assertThat(state.requiredDays).isEqualTo(requiredDays(1.0D));
    }

    @Test
    public void compute_customQuota_matchesTheGivenRatioNotTheOldDefault() {
        CalendarUiState state = CalendarUiState.compute(YEAR, MONTH, new ArrayList<>(), 0.8D);

        assertThat(state.requiredDays).isEqualTo(requiredDays(0.8D));
        assertThat(state.requiredDays).isNotEqualTo(requiredDays(DEFAULT_QUOTA_RATIO));
    }

    private static int requiredDays(double quotaRatio) {
        int workingDays = 0;
        LocalDate indexDate = LocalDate.of(YEAR, MONTH, 1);
        while (indexDate.getMonthValue() == MONTH) {
            if (indexDate.getDayOfWeek() != DayOfWeek.SUNDAY && indexDate.getDayOfWeek() != DayOfWeek.SATURDAY) {
                workingDays++;
            }
            indexDate = indexDate.plus(1, ChronoUnit.DAYS);
        }
        return (int) Math.round(workingDays * quotaRatio);
    }
}
