package com.jwerba.checkin;

import com.applandeo.materialcalendarview.EventDay;
import com.jwerba.checkin.model.DayType;

import java.util.List;

public interface MainView {

    void showWifiName(String name);
    void showStatistics(int requiredDays, int nonWeekendHolidays, int officeDays, int wfaDays, int verifiedOfficeDays);

    void showEvents(List<EventDay> events);

    void showDayDetails(EventDay eventDay, DayType type);
}
