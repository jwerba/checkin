package com.jwerba.checkin.extensions.plugins;

import android.content.Context;

import androidx.annotation.Nullable;

import com.jwerba.checkin.CalendarUiState;
import com.jwerba.checkin.activities.DayTypeNames;
import com.jwerba.checkin.settings.ConfigurationSettings;
import com.jwerba.checkin.storage.CheckinDatabase;
import com.jwerba.checkin.storage.DataManager;
import com.jwerba.checkin.storage.DayTypeDao;
import com.jwerba.checkin.storage.DayTypeEntity;
import com.jwerba.checkin.storage.RoomIo;

import java.util.ArrayList;
import java.util.List;

/**
 * Implementación concreta del contexto de plugin
 */
public class PluginContext {
    private final Context applicationContext;
    private final PluginManager pluginManager;

    public PluginContext(Context applicationContext, PluginManager pluginManager) {
        this.applicationContext = applicationContext;
        this.pluginManager = pluginManager;
    }

    public Context getApplicationContext() {
        return applicationContext;
    }

    public PluginManager getPluginManager() {
        return pluginManager;
    }

    public DataManager getDataManager() {
        return DataManager.getInstance(applicationContext);
    }

    /**
     * FR-010. Snapshot puntual del catálogo de tipos de día (core + custom)
     * — no un aviso recurrente, ver data-model.md.
     */
    public List<DayTypeInfo> getDayTypes() {
        DayTypeDao dayTypeDao = CheckinDatabase.getInstance(applicationContext).dayTypeDao();
        List<DayTypeEntity> entities = RoomIo.run(dayTypeDao::getAll);
        List<DayTypeInfo> result = new ArrayList<>();
        for (DayTypeEntity entity : entities) {
            String name = DayTypeNames.resolve(applicationContext, entity);
            result.add(new DayTypeInfo(entity.stableId, name, entity.iconRef, entity.deletable));
        }
        return result;
    }

    /** FR-011. % de presencialidad objetivo configurado actualmente. */
    public int getQuotaPercent() {
        return ConfigurationSettings.getInstance().getQuotaPercent(applicationContext);
    }

    /**
     * FR-012. Días requeridos/faltantes para {@code month}; si es
     * {@code null}, usa el mes actualmente visible en el calendario
     * (research.md #7). Reutiliza {@link CalendarUiState#getExpectedPresenceDays}
     * — nunca reimplementa el cálculo de cuota (research.md #8, SC-006).
     */
    public MonthStats getStats(@Nullable CalendarMonth month) {
        CalendarMonth target = month != null ? month : pluginManager.getLastVisibleMonth();
        if (target == null) {
            return new MonthStats(0, 0);
        }
        int quotaPercent = getQuotaPercent();
        double quotaRatio = quotaPercent / 100.0;
        int requiredDays = CalendarUiState.getExpectedPresenceDays(target.year, target.month, quotaRatio);
        int presentDays = getDataManager().get(target.year, target.month).size();
        return new MonthStats(requiredDays, requiredDays - presentDays);
    }
}
