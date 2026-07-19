package com.jwerba.checkin;

import static com.jwerba.checkin.model.DayType.HOLIDAY_DAY;
import static com.jwerba.checkin.model.DayType.OFFICE_DAY;
import static com.jwerba.checkin.model.DayType.VERIFIED_OFFICE_DAY;
import static com.jwerba.checkin.model.DayType.WFA_DAY;

import com.applandeo.materialcalendarview.EventDay;
import com.jwerba.checkin.model.Day;
import com.jwerba.checkin.model.DayType;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Snapshot of everything the calendar screen needs to render for a given
 * month, computed from the full set of persisted {@link Day}s. Logic ported
 * from the old MainController.onCalendarPageChanged, now recomputed
 * reactively by MainViewModel instead of being pushed imperatively to a
 * MainView.
 */
public class CalendarUiState {

    public final List<EventDay> events;
    public final int requiredDays;
    public final int nonWeekendHolidays;
    public final int officeDays;
    public final int wfaDays;
    public final int verifiedOfficeDays;
    public final Map<String, DayType> dayTypeMap;

    private CalendarUiState(List<EventDay> events, int requiredDays, int nonWeekendHolidays,
                             int officeDays, int wfaDays, int verifiedOfficeDays,
                             Map<String, DayType> dayTypeMap) {
        this.events = events;
        this.requiredDays = requiredDays;
        this.nonWeekendHolidays = nonWeekendHolidays;
        this.officeDays = officeDays;
        this.wfaDays = wfaDays;
        this.verifiedOfficeDays = verifiedOfficeDays;
        this.dayTypeMap = dayTypeMap;
    }

    public static CalendarUiState compute(int year, int month, List<Day> allDays) {
        List<Day> days = allDays.stream()
                .filter(d -> d.getDate().getYear() == year && d.getDate().getMonthValue() == month)
                .collect(Collectors.toList());

        Set<Day> holidays = filterByType(days, HOLIDAY_DAY);
        Set<Day> office = filterByType(days, OFFICE_DAY);
        Set<Day> verifiedOffice = filterByType(days, VERIFIED_OFFICE_DAY);
        Set<Day> wfa = filterByType(days, WFA_DAY);
        Set<Day> nonWeekendHolidays = nonWeekend(holidays);

        int requiredDays = getWorkingDays(year, month) - nonWeekendHolidays.size();

        Map<String, DayType> dayTypeMap = new HashMap<>();
        List<EventDay> events = new ArrayList<>();
        addEvents(events, dayTypeMap, holidays, HOLIDAY_DAY, R.drawable.nonworking);
        addEvents(events, dayTypeMap, office, OFFICE_DAY, R.drawable.office);
        addEvents(events, dayTypeMap, verifiedOffice, VERIFIED_OFFICE_DAY, R.drawable.office_verified);
        addEvents(events, dayTypeMap, wfa, WFA_DAY, R.drawable.wfa);

        return new CalendarUiState(events, requiredDays, nonWeekendHolidays.size(),
                office.size(), wfa.size(), verifiedOffice.size(), dayTypeMap);
    }

    public static String dateKey(Calendar cal) {
        return String.format("%d-%d-%d",
                cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH));
    }

    private static void addEvents(List<EventDay> events, Map<String, DayType> dayTypeMap,
                                   Set<Day> days, DayType type, int drawable) {
        for (Day d : days) {
            Calendar cal = localDateToCalendar(d.getDate());
            dayTypeMap.put(dateKey(cal), type);
            events.add(new EventDay(cal, drawable));
        }
    }

    private static Set<Day> filterByType(List<Day> days, DayType type) {
        return days.stream().filter(d -> d.getDayType() == type).collect(Collectors.toSet());
    }

    private static Set<Day> nonWeekend(Set<Day> days) {
        return days.stream()
                .filter(d -> d.getDate().getDayOfWeek() != DayOfWeek.SUNDAY && d.getDate().getDayOfWeek() != DayOfWeek.SATURDAY)
                .collect(Collectors.toSet());
    }

    private static int getWorkingDays(int year, int month) {
        int workingDays = 0;
        LocalDate indexDate = LocalDate.of(year, month, 1);
        while (indexDate.getMonthValue() == month) {
            if (indexDate.getDayOfWeek() != DayOfWeek.SUNDAY && indexDate.getDayOfWeek() != DayOfWeek.SATURDAY) {
                workingDays++;
            }
            indexDate = indexDate.plus(1, ChronoUnit.DAYS);
        }
        return (int) Math.round(workingDays * 0.6D);
    }

    private static Calendar localDateToCalendar(LocalDate date) {
        Calendar calendar = Calendar.getInstance();
        calendar.set(Calendar.YEAR, date.getYear());
        calendar.set(Calendar.MONTH, date.getMonthValue() - 1);
        calendar.set(Calendar.DAY_OF_MONTH, date.getDayOfMonth());
        return calendar;
    }
}
