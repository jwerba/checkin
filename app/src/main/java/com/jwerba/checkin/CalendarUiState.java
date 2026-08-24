package com.jwerba.checkin;

import android.graphics.drawable.Drawable;

import com.applandeo.materialcalendarview.EventDay;
import com.jwerba.checkin.model.Day;
import com.jwerba.checkin.model.DayTypeId;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Snapshot of everything the calendar screen needs to render for a given
 * month, computed from the full set of persisted {@link Day}s.
 *
 * requiredDays/missingDays follow the definition the product settled on
 * (specs/001-day-model-refactor/spec.md FR-004): requiredDays is a flat
 * round(workingDays * 0.6) target, and missingDays is that target minus the
 * count of marked days in the month — every day type counts toward that sum
 * (specs/005-configurable-day-types/ removed {@code countsAsPresent()}
 * entirely, since no day type ever returned {@code false} from it), which is
 * what makes missingDays come out numerically equivalent to the
 * pre-refactor formula that instead subtracted holidays directly from the
 * target (see specs/001-day-model-refactor/research.md for the equivalence).
 *
 * Stays deliberately {@code Context}-free (specs/003-configurable-quota/) —
 * the caller resolves each day type's marker {@link Drawable} up front (see
 * {@link com.jwerba.checkin.activities.DayTypeMarkerFactory}) and passes the
 * lookup in, rather than this class touching resources itself.
 */
public class CalendarUiState {

    public final List<EventDay> events;
    public final int requiredDays;
    public final int missingDays;
    public final Map<String, DayTypeId> dayTypeMap;

    /**
     * specs/008-plugin-ui-extensions/: el mismo marcador ya usado para
     * construir cada {@link EventDay} en {@link #events}, indexado por
     * {@link #dateKey}. Necesario porque {@code EventDay.imageDrawable} es
     * {@code internal} en la librería (Kotlin) — no hay forma de leerlo de
     * vuelta desde Java una vez construido el EventDay, así que quien
     * necesite componer algo encima (un badge de plugin,
     * MainActivity.renderCalendarEvents()) necesita el Drawable original
     * por otro lado.
     */
    public final Map<String, Drawable> markersByDateKey;

    private CalendarUiState(List<EventDay> events, int requiredDays, int missingDays,
                             Map<String, DayTypeId> dayTypeMap, Map<String, Drawable> markersByDateKey) {
        this.events = events;
        this.requiredDays = requiredDays;
        this.missingDays = missingDays;
        this.dayTypeMap = dayTypeMap;
        this.markersByDateKey = markersByDateKey;
    }

    /**
     * @param markerDrawables lookup from a day type's {@code stableId}
     *                        (DayTypeId#toStableId()) to its already-composed
     *                        marker Drawable — built by the caller (which has
     *                        Context), see
     *                        DayTypeMarkerFactory#createMarker.
     */
    public static CalendarUiState compute(int year, int month, List<Day> allDays, double quotaRatio,
                                           Map<String, Drawable> markerDrawables) {
        int presentDays = (int) allDays.stream()
                .filter(d -> d.getDate().getYear() == year && d.getDate().getMonthValue() == month)
                .count();

        // Markers/dayTypeMap are built from ALL days, not just the requested
        // month: the calendar grid also renders leading/trailing days from
        // adjacent months (e.g. early August while viewing July), and those
        // cells need their marker too — only the quota math above stays
        // scoped to the exact month being viewed.
        Map<String, DayTypeId> dayTypeMap = new HashMap<>();
        Map<String, Drawable> markersByDateKey = new HashMap<>();
        List<EventDay> events = new ArrayList<>();
        for (Day day : allDays) {
            Calendar cal = localDateToCalendar(day.getDate());
            dayTypeMap.put(dateKey(cal), day.getTypeId());
            Drawable marker = markerDrawables.get(day.getTypeId().toStableId());
            if (marker != null) {
                events.add(new EventDay(cal, marker));
                markersByDateKey.put(dateKey(cal), marker);
            }
        }

        int requiredDays = getExpectedPresenceDays(year, month, quotaRatio);
        int missingDays = requiredDays - presentDays;

        return new CalendarUiState(events, requiredDays, missingDays, dayTypeMap, markersByDateKey);
    }

    public static String dateKey(Calendar cal) {
        return String.format("%d-%d-%d",
                cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH));
    }

    /**
     * quotaRatio is the configured quota (specs/003-configurable-quota/) as a
     * 0.0-1.0 fraction — this class stays Context-free so it keeps running as
     * a fast host-JVM test; the caller (MainViewModel) is responsible for
     * reading the configured percentage.
     *
     * Public (not private) so specs/007-plugin-lifecycle-events/'s
     * plugin-facing "Stats" query (a different package, extensions.plugins)
     * can reuse this exact calculation instead of reimplementing it (SC-006,
     * research.md #8) — single source of truth for the quota math.
     */
    public static int getExpectedPresenceDays(int year, int month, double quotaRatio) {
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
