package com.jwerba.checkin;

import static com.jwerba.checkin.model.DayType.HOLIDAY_DAY;
import static com.jwerba.checkin.model.DayType.OFFICE_DAY;
import static com.jwerba.checkin.model.DayType.VERIFIED_OFFICE_DAY;
import static com.jwerba.checkin.model.DayType.WFA_DAY;

import android.content.Context;

import com.applandeo.materialcalendarview.EventDay;
import com.jwerba.checkin.model.Day;
import com.jwerba.checkin.model.DayType;
import com.jwerba.checkin.storage.DataManager;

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

public class MainController
{
    private final MainView view;
    private final Context context;
    private Map<String, DayType> dayTypeMap = new HashMap<>();
    private List<Day> days = new ArrayList<>();
    public MainController(MainView view, Context context){
        this.view = view;
        this.context = context;
    }

    public void onDayClicked(EventDay eventDay){
        DayType type = DayType.REGULAR_DAY;
        if (eventDay != null) {
            Calendar cal = eventDay.getCalendar();
            String dateKey = String.format("%d-%d-%d",
                    cal.get(Calendar.YEAR),
                    cal.get(Calendar.MONTH),
                    cal.get(Calendar.DAY_OF_MONTH));
            type = dayTypeMap.getOrDefault(dateKey, DayType.REGULAR_DAY);
        }
        this.view.showDayDetails(eventDay, type);
    }
    public void onCalendarPageChanged(int year, int month){
        this.days =  DataManager.getInstance(this.context).get(year, month);
        Set<Day> holidays = getHolidays(days);
        Set<Day> office = getOfficeDays(days);
        Set<Day> verifiedOffice = getDays(days, VERIFIED_OFFICE_DAY);
        Set<Day> wfa = getWFADays(days);
        Set<Day> nonWeekendHolidays = getMonWeekendHolidays(new ArrayList<>(holidays));
        Set<Day> nonWeekendWFA = getNonWeekendWFA(new ArrayList<>(wfa));
        int requiredDays = getWorkingDays(year, month);
        requiredDays = requiredDays - nonWeekendHolidays.size();
        dayTypeMap.clear();
        List<EventDay> events = new ArrayList<>();
        for (Day d : holidays) {
            LocalDate date = d.getDate();
            Calendar cal = localDateToCalendar(date);
            String dateKey = String.format("%d-%d-%d",
                    cal.get(Calendar.YEAR),
                    cal.get(Calendar.MONTH),
                    cal.get(Calendar.DAY_OF_MONTH));
            dayTypeMap.put(dateKey, HOLIDAY_DAY);
            events.add(new EventDay(cal, R.drawable.nonworking));
        }
        for (Day d : office) {
            LocalDate date = d.getDate();
            Calendar cal = localDateToCalendar(date);
            String dateKey = String.format("%d-%d-%d",
                    cal.get(Calendar.YEAR),
                    cal.get(Calendar.MONTH),
                    cal.get(Calendar.DAY_OF_MONTH));
            dayTypeMap.put(dateKey, OFFICE_DAY);
            events.add(new EventDay(cal, R.drawable.office));
        }
        for (Day d : verifiedOffice) {
            LocalDate date = d.getDate();
            Calendar cal = localDateToCalendar(date);
            String dateKey = String.format("%d-%d-%d",
                    cal.get(Calendar.YEAR),
                    cal.get(Calendar.MONTH),
                    cal.get(Calendar.DAY_OF_MONTH));
            dayTypeMap.put(dateKey, VERIFIED_OFFICE_DAY);
            events.add(new EventDay(cal, R.drawable.office_verified));
        }
        for (Day d : wfa) {
            LocalDate date = d.getDate();
            Calendar cal = localDateToCalendar(date);
            String dateKey = String.format("%d-%d-%d",
                    cal.get(Calendar.YEAR),
                    cal.get(Calendar.MONTH),
                    cal.get(Calendar.DAY_OF_MONTH));
            dayTypeMap.put(dateKey, WFA_DAY);
            events.add(new EventDay(cal, R.drawable.wfa));
        }
        this.view.showEvents(events);
        this.view.showStatistics(requiredDays, nonWeekendHolidays.size(), office.size(), wfa.size(), verifiedOffice.size());
    }

    private int getWorkingDays(int year, int month) {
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

    private Set<Day> getNonWeekendWFA(List<Day> wfa) {
        return wfa.stream().filter(d -> d.getDate().getDayOfWeek() != DayOfWeek.SUNDAY && d.getDate().getDayOfWeek() != DayOfWeek.SATURDAY).collect(Collectors.toSet());
    }

    private Set<Day> getMonWeekendHolidays(List<Day> days) {
        return days.stream().filter(d -> d.getDate().getDayOfWeek() != DayOfWeek.SUNDAY && d.getDate().getDayOfWeek() != DayOfWeek.SATURDAY).collect(Collectors.toSet());
    }

    private Set<Day> getWFADays(List<Day> days) {
        return days.stream().filter(d -> d.getDayType() == WFA_DAY).collect(Collectors.toSet());
    }

    private Set<Day> getOfficeDays(List<Day> days) {
        return days.stream().filter(d -> d.getDayType() == OFFICE_DAY).collect(Collectors.toSet());
    }

    private Set<Day> getDays(List<Day> days, DayType type) {
        return days.stream().filter(d -> d.getDayType() == type).collect(Collectors.toSet());
    }

    private Set<Day> getHolidays(List<Day> days) {
        return days.stream().filter(d -> d.getDayType() == HOLIDAY_DAY).collect(Collectors.toSet());
    }


    private Calendar localDateToCalendar(LocalDate date) {
        Calendar calendar = Calendar.getInstance();
        calendar.set(Calendar.YEAR, date.getYear());
        calendar.set(Calendar.MONTH, date.getMonthValue() - 1);
        calendar.set(Calendar.DAY_OF_MONTH, date.getDayOfMonth());
        return calendar;
    }

    public void onDateDetailsChanged(Day day) {
        DataManager.getInstance(this.context).add(day);
        onCalendarPageChanged(day.getDate().getYear(), day.getDate().getMonthValue());
    }
}
