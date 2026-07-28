package com.jwerba.checkin;

import com.applandeo.materialcalendarview.EventDay;
import com.jwerba.checkin.model.Day;
import com.jwerba.checkin.model.DayTypeId;
import com.jwerba.checkin.model.HolidayDay;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Snapshot of everything the calendar screen needs to render for a given
 * month, computed from the full set of persisted {@link Day}s.
 *
 * requiredDays/missingDays follow the definition the product settled on
 * (specs/001-day-model-refactor/spec.md FR-004): requiredDays is a flat
 * round(workingDays * 0.6) target, and missingDays is that target minus the
 * count of days where {@link Day#countsAsPresent()} is true — holidays count
 * toward that sum too (HolidayDay.countsAsPresent() == true), which is what
 * makes missingDays come out numerically equivalent to the pre-refactor
 * formula that instead subtracted holidays directly from the target (see
 * research.md for the equivalence).
 */
public class CalendarUiState {

    public final List<EventDay> events;
    public final int requiredDays;
    public final int missingDays;
    public final Map<String, DayTypeId> dayTypeMap;

    private CalendarUiState(List<EventDay> events, int requiredDays, int missingDays,
                             Map<String, DayTypeId> dayTypeMap) {
        this.events = events;
        this.requiredDays = requiredDays;
        this.missingDays = missingDays;
        this.dayTypeMap = dayTypeMap;
    }

    public static CalendarUiState compute(int year, int month, List<Day> allDays, double quotaRatio) {
        List<Day> days = allDays.stream()
                .filter(d -> d.getDate().getYear() == year && d.getDate().getMonthValue() == month)
                .collect(Collectors.toList());

        int presentDays = 0;
        Map<String, DayTypeId> dayTypeMap = new HashMap<>();
        List<EventDay> events = new ArrayList<>();
        for (Day day : days) {
            if (day.countsAsPresent()) {
                presentDays++;
            }
            Calendar cal = localDateToCalendar(day.getDate());
            dayTypeMap.put(dateKey(cal), day.getTypeId());
            events.add(new EventDay(cal, drawableFor(day)));
        }

        int requiredDays = getExpectedPresenceDays(year, month, quotaRatio);
        int missingDays = requiredDays - presentDays;

        return new CalendarUiState(events, requiredDays, missingDays, dayTypeMap);
    }

    public static String dateKey(Calendar cal) {
        return String.format("%d-%d-%d",
                cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH));
    }

    private static int drawableFor(Day day) {
        if (day instanceof HolidayDay) {
            return R.drawable.ic_day_marker_outlined;
        }
        // OfficeDay is the only other core type resolvable today; an
        // unrecognized type never reaches here (DayTypeRegistry filters it
        // out before DataManager exposes it — see FR-007).
        return R.drawable.ic_day_marker_filled;
    }

    /**
     * quotaRatio is the configured quota (specs/003-configurable-quota/) as a
     * 0.0-1.0 fraction — this class stays Context-free so it keeps running as
     * a fast host-JVM test; the caller (MainViewModel) is responsible for
     * reading the configured percentage.
     */
    private static int getExpectedPresenceDays(int year, int month, double quotaRatio) {
        int workingDays = 0;
        LocalDate indexDate = LocalDate.of(year, month, 1);
        while (indexDate.getMonthValue() == month) {
            if (indexDate.getDayOfWeek() != DayOfWeek.SUNDAY && indexDate.getDayOfWeek() != DayOfWeek.SATURDAY) {
                workingDays++;
            }
            indexDate = indexDate.plus(1, ChronoUnit.DAYS);
        }
        return (int) Math.round(workingDays * quotaRatio);
    }

    private static Calendar localDateToCalendar(LocalDate date) {
        Calendar calendar = Calendar.getInstance();
        calendar.set(Calendar.YEAR, date.getYear());
        calendar.set(Calendar.MONTH, date.getMonthValue() - 1);
        calendar.set(Calendar.DAY_OF_MONTH, date.getDayOfMonth());
        return calendar;
    }
}
