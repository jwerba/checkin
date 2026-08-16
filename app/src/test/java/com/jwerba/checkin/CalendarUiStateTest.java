package com.jwerba.checkin;

import static com.google.common.truth.Truth.assertThat;

import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;

import com.jwerba.checkin.model.CoreDayTypes;
import com.jwerba.checkin.model.Day;

import org.junit.Test;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class CalendarUiStateTest {

    // July 2026: a Wednesday-starting, 31-day month with no leading/trailing
    // edge-case weekends, used as a stable fixture for these assertions.
    private static final int YEAR = 2026;
    private static final int MONTH = 7;
    private static final double DEFAULT_QUOTA_RATIO = 0.6D;

    // specs/005-configurable-day-types/: compute() takes a typeId->Drawable
    // lookup instead of resolving a fixed drawable by instanceof — this
    // fixture stands in for what DayTypeMarkerFactory would build at
    // runtime, keeping this test on the JVM (no real Context needed).
    private static Map<String, Drawable> markerDrawables() {
        Map<String, Drawable> markers = new HashMap<>();
        markers.put(CoreDayTypes.OFFICE.toStableId(), new ColorDrawable(0xFF3B4B6B));
        markers.put(CoreDayTypes.HOLIDAY.toStableId(), new ColorDrawable(0xFF3B4B6B));
        return markers;
    }

    @Test
    public void compute_quotaMathIsScopedToTheRequestedMonthOnly() {
        List<Day> days = new ArrayList<>();
        days.add(new Day(LocalDate.of(YEAR, MONTH, 6), CoreDayTypes.OFFICE));
        days.add(new Day(LocalDate.of(YEAR, MONTH + 1, 6), CoreDayTypes.OFFICE)); // different month

        CalendarUiState state = CalendarUiState.compute(YEAR, MONTH, days, DEFAULT_QUOTA_RATIO, markerDrawables());

        // Only the in-month day should have reduced the gap toward the quota.
        int required = requiredDays(DEFAULT_QUOTA_RATIO);
        assertThat(state.missingDays).isEqualTo(required - 1);
    }

    /**
     * Regression test: the calendar grid also renders leading/trailing days
     * from adjacent months (e.g. early August while viewing July's page) —
     * a day marked in one of those visible-but-adjacent dates must still get
     * a marker/appear in dayTypeMap, even though it doesn't count toward
     * July's quota.
     */
    @Test
    public void compute_stillMarksDaysOutsideTheRequestedMonth() {
        List<Day> days = new ArrayList<>();
        LocalDate nextMonthDay = LocalDate.of(YEAR, MONTH, 1).plusMonths(1).withDayOfMonth(5);
        days.add(new Day(nextMonthDay, CoreDayTypes.OFFICE));

        CalendarUiState state = CalendarUiState.compute(YEAR, MONTH, days, DEFAULT_QUOTA_RATIO, markerDrawables());

        assertThat(state.events).hasSize(1);
        Calendar cal = Calendar.getInstance();
        cal.set(nextMonthDay.getYear(), nextMonthDay.getMonthValue() - 1, nextMonthDay.getDayOfMonth());
        assertThat(state.dayTypeMap).containsEntry(CalendarUiState.dateKey(cal), CoreDayTypes.OFFICE);
        // Doesn't count toward the requested month's quota, though.
        assertThat(state.missingDays).isEqualTo(state.requiredDays);
    }

    @Test
    public void compute_allEventsGetAMarker() {
        List<Day> days = new ArrayList<>();
        days.add(new Day(LocalDate.of(YEAR, MONTH, 1), CoreDayTypes.OFFICE));
        days.add(new Day(LocalDate.of(YEAR, MONTH, 2), CoreDayTypes.OFFICE));
        days.add(new Day(LocalDate.of(YEAR, MONTH, 4), CoreDayTypes.HOLIDAY)); // Saturday

        CalendarUiState state = CalendarUiState.compute(YEAR, MONTH, days, DEFAULT_QUOTA_RATIO, markerDrawables());

        assertThat(state.events).hasSize(3);
    }

    @Test
    public void compute_requiredDaysIsSixtyPercentOfWeekdays() {
        List<Day> days = new ArrayList<>();

        CalendarUiState state = CalendarUiState.compute(YEAR, MONTH, days, DEFAULT_QUOTA_RATIO, markerDrawables());

        assertThat(state.requiredDays).isEqualTo(requiredDays(DEFAULT_QUOTA_RATIO));
    }

    /**
     * Equivalence check against the pre-refactor formula
     * (round(weekdays*0.6) - nonWeekendHolidays, compared against
     * officeDays+wfaDays+verifiedOfficeDays): a weekday holiday used to
     * reduce the target directly. Every marked day now adds to the presence
     * side unconditionally (countsAsPresent() was removed — no type ever
     * returned false from it) — the resulting "missing" number is the same
     * either way. See specs/001-day-model-refactor/research.md for the
     * algebra and spec.md SC-002/SC-003.
     */
    @Test
    public void compute_missingDaysMatchesThePreRefactorFormula_withAWeekdayHolidayAndSomeOfficeDays() {
        List<Day> days = new ArrayList<>();
        days.add(new Day(LocalDate.of(YEAR, MONTH, 1), CoreDayTypes.HOLIDAY)); // Wednesday
        days.add(new Day(LocalDate.of(YEAR, MONTH, 6), CoreDayTypes.OFFICE));
        days.add(new Day(LocalDate.of(YEAR, MONTH, 7), CoreDayTypes.OFFICE));

        CalendarUiState state = CalendarUiState.compute(YEAR, MONTH, days, DEFAULT_QUOTA_RATIO, markerDrawables());

        int oldRequired = requiredDays(DEFAULT_QUOTA_RATIO) - 1; // minus the one weekday holiday
        int oldAttended = 2; // the two OfficeDay markings (WFA/verified would have added here too, pre-refactor)
        int oldMissing = oldRequired - oldAttended;

        assertThat(state.missingDays).isEqualTo(oldMissing);
    }

    @Test
    public void compute_dayTypeMapUsesZeroIndexedMonthLikeCalendar() {
        List<Day> days = new ArrayList<>();
        days.add(new Day(LocalDate.of(YEAR, MONTH, 15), CoreDayTypes.OFFICE));

        CalendarUiState state = CalendarUiState.compute(YEAR, MONTH, days, DEFAULT_QUOTA_RATIO, markerDrawables());

        String key = String.format("%d-%d-%d", YEAR, MONTH - 1, 15);
        assertThat(state.dayTypeMap).containsEntry(key, CoreDayTypes.OFFICE);
    }

    @Test
    public void compute_emptyMonthHasMissingDaysEqualToRequiredDays() {
        CalendarUiState state = CalendarUiState.compute(YEAR, MONTH, new ArrayList<>(), DEFAULT_QUOTA_RATIO, markerDrawables());

        assertThat(state.missingDays).isEqualTo(state.requiredDays);
    }

    // --- specs/003-configurable-quota/: requiredDays must track whatever
    // ratio the caller passes in, not a value baked into CalendarUiState.

    @Test
    public void compute_zeroQuota_requiresNoDays() {
        CalendarUiState state = CalendarUiState.compute(YEAR, MONTH, new ArrayList<>(), 0.0D, markerDrawables());

        assertThat(state.requiredDays).isEqualTo(0);
        assertThat(state.missingDays).isEqualTo(0);
    }

    @Test
    public void compute_fullQuota_requiresEveryWorkingDay() {
        CalendarUiState state = CalendarUiState.compute(YEAR, MONTH, new ArrayList<>(), 1.0D, markerDrawables());

        assertThat(state.requiredDays).isEqualTo(requiredDays(1.0D));
    }

    @Test
    public void compute_customQuota_matchesTheGivenRatioNotTheOldDefault() {
        CalendarUiState state = CalendarUiState.compute(YEAR, MONTH, new ArrayList<>(), 0.8D, markerDrawables());

        assertThat(state.requiredDays).isEqualTo(requiredDays(0.8D));
        assertThat(state.requiredDays).isNotEqualTo(requiredDays(DEFAULT_QUOTA_RATIO));
    }

    /** A day whose type has no entry in the marker lookup is skipped, not crashed on. */
    @Test
    public void compute_dayWithNoMarkerEntry_isSkippedInEventsButStillCountsAsPresent() {
        List<Day> days = new ArrayList<>();
        days.add(new Day(LocalDate.of(YEAR, MONTH, 6), com.jwerba.checkin.model.DayTypeId.custom("unknown")));

        CalendarUiState state = CalendarUiState.compute(YEAR, MONTH, days, DEFAULT_QUOTA_RATIO, markerDrawables());

        assertThat(state.events).isEmpty();
        assertThat(state.missingDays).isEqualTo(requiredDays(DEFAULT_QUOTA_RATIO) - 1);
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
