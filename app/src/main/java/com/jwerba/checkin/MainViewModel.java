package com.jwerba.checkin;

import android.content.Context;
import android.graphics.drawable.Drawable;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.jwerba.checkin.activities.DayTypeMarkerFactory;
import com.jwerba.checkin.extensions.plugins.CalendarMonth;
import com.jwerba.checkin.extensions.plugins.PluginManager;
import com.jwerba.checkin.model.Day;
import com.jwerba.checkin.settings.ConfigurationSettings;
import com.jwerba.checkin.storage.DataManager;
import com.jwerba.checkin.storage.DayTypeDao;
import com.jwerba.checkin.storage.DayTypeEntity;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.inject.Inject;

import dagger.hilt.android.lifecycle.HiltViewModel;
import dagger.hilt.android.qualifiers.ApplicationContext;

@HiltViewModel
public class MainViewModel extends ViewModel {

    private final DataManager dataManager;
    private final Context context;
    private final PluginManager pluginManager;
    private final DayTypeMarkerFactory markerFactory = new DayTypeMarkerFactory();
    private final MutableLiveData<int[]> currentPage = new MutableLiveData<>();
    private final MediatorLiveData<CalendarUiState> uiState = new MediatorLiveData<>();

    @Inject
    public MainViewModel(DataManager dataManager, DayTypeDao dayTypeDao, PluginManager pluginManager,
                          @ApplicationContext Context context) {
        this.dataManager = dataManager;
        this.context = context;
        this.pluginManager = pluginManager;
        LiveData<List<Day>> allDays = dataManager.getAllLiveData();
        LiveData<List<DayTypeEntity>> allDayTypes = dayTypeDao.observeAll();
        uiState.addSource(currentPage, page -> recompute(page, allDays.getValue(), allDayTypes.getValue()));
        uiState.addSource(allDays, days -> recompute(currentPage.getValue(), days, allDayTypes.getValue()));
        uiState.addSource(allDayTypes, types -> recompute(currentPage.getValue(), allDays.getValue(), types));
    }

    private void recompute(int[] page, List<Day> allDays, List<DayTypeEntity> allDayTypes) {
        if (page == null || allDays == null || allDayTypes == null) {
            return;
        }
        // Read fresh on every recompute (not cached) so a quota change made in
        // GeneralActivity takes effect without restarting the app — see
        // MainActivity.onResume(), which re-triggers this via onCalendarPageChanged.
        int quotaPercent = ConfigurationSettings.getInstance().getQuotaPercent(context);
        double quotaRatio = quotaPercent / 100.0;

        // Rebuilt from the current day_types rows on every recompute rather
        // than cached/diffed — the type count is small in practice and this
        // keeps the marker always in sync with the latest icon/name without
        // extra invalidation bookkeeping (specs/005-configurable-day-types/
        // research.md #6).
        Map<String, Drawable> markerDrawables = new HashMap<>();
        for (DayTypeEntity entity : allDayTypes) {
            markerDrawables.put(entity.stableId, markerFactory.createMarker(context, entity.iconRef));
        }

        uiState.setValue(CalendarUiState.compute(page[0], page[1], allDays, quotaRatio, markerDrawables));

        // specs/007-plugin-lifecycle-events/ FR-001: días del mes visible,
        // tanto la primera vez como en cada recompute posterior.
        List<Day> daysForMonth = new ArrayList<>();
        for (Day day : allDays) {
            if (day.getDate().getYear() == page[0] && day.getDate().getMonthValue() == page[1]) {
                daysForMonth.add(day);
            }
        }
        pluginManager.notifyDaysLoaded(new CalendarMonth(page[0], page[1]), daysForMonth);
    }

    public LiveData<CalendarUiState> getUiState() {
        return uiState;
    }

    public void onCalendarPageChanged(int year, int month) {
        // specs/007-plugin-lifecycle-events/ FR-002: Before/During/After
        // alrededor de un cambio REAL de mes visible. currentPage.getValue()
        // es el mes saliente — null la primera vez (al arrancar la app, no
        // hay "mes anterior" real; el mes inicial solo se anuncia vía
        // DaysLoaded, FR-001) y también reentra con el MISMO mes en cada
        // MainActivity.onResume() (ver comentario ahí) — eso no es una
        // navegación real, así que tampoco dispara el trío.
        int[] outgoing = currentPage.getValue();
        CalendarMonth incoming = new CalendarMonth(year, month);
        boolean isRealChange = outgoing != null && !incoming.equals(new CalendarMonth(outgoing[0], outgoing[1]));
        if (isRealChange) {
            pluginManager.notifyBeforeCalendarChanged(new CalendarMonth(outgoing[0], outgoing[1]));
        }
        currentPage.setValue(new int[]{year, month});
        if (isRealChange) {
            pluginManager.notifyCalendarChanged(incoming);
            pluginManager.notifyAfterCalendarChanged(incoming);
        }
    }

    /**
     * {@code selection} is either a stable day-type id (e.g. "core.office")
     * or {@link DataManager#CLEAR_SELECTION} — see DataManager.applySelection.
     * No manual refresh needed either way: the write goes through Room,
     * whose LiveData (wired in the constructor above) re-emits on its own and
     * flows back through recompute().
     */
    public void onDateDetailsChanged(LocalDate date, String selection) {
        dataManager.applySelection(date, selection);
    }
}
