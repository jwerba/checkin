package com.jwerba.checkin.extensions.plugins;

import android.content.Context;

import androidx.annotation.Nullable;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;

import com.jwerba.checkin.CalendarUiState;
import com.jwerba.checkin.activities.DayTypeNames;
import com.jwerba.checkin.extensions.plugins.detection.DetectionPluginWorker;
import com.jwerba.checkin.settings.ConfigurationSettings;
import com.jwerba.checkin.storage.CheckinDatabase;
import com.jwerba.checkin.storage.DataManager;
import com.jwerba.checkin.storage.DayTypeDao;
import com.jwerba.checkin.storage.DayTypeEntity;
import com.jwerba.checkin.storage.RoomIo;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Implementación concreta del contexto de plugin
 */
public class PluginContext {
    private final Context applicationContext;
    private final PluginManager pluginManager;

    /**
     * specs/008-plugin-ui-extensions/: seteado por
     * {@code PluginManager#registerPlugin} recién DESPUÉS de
     * {@code plugin.initialize(this)}, porque {@code plugin.getId()} no es
     * confiable hasta que ese initialize() termina (el id viene del
     * manifest que el propio initialize() arma) — construir el
     * PluginContext ya con el id no era posible sin invertir ese orden.
     */
    private String pluginId = "";

    public PluginContext(Context applicationContext, PluginManager pluginManager) {
        this.applicationContext = applicationContext;
        this.pluginManager = pluginManager;
    }

    void setPluginId(String pluginId) {
        this.pluginId = pluginId;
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

    /**
     * specs/008-plugin-ui-extensions/research.md #11. Dispará esto cuando,
     * por tu propio evento, decidas que tu respuesta a
     * {@code Plugin#getCalendarBadge} cambió para alguna fecha — el
     * calendario se redibuja solo, sin que tengas que saber nada de
     * {@code MainActivity}/{@code MainViewModel}.
     */
    public void invalidateCalendarBadges() {
        pluginManager.invalidateCalendarBadges();
    }

    /**
     * specs/008-plugin-ui-extensions/research.md #13. Tu propio espacio
     * aislado para guardar datos estructurados — nunca podés leer ni
     * escribir los de otro plugin (tu {@code pluginId} ya viene
     * incorporado). Para configuración simple, preferí en cambio
     * {@link PluginConfigSchema}/{@code PluginSettingsStore}.
     */
    public PluginDataStore getPluginData() {
        return new PluginDataStore(pluginId, CheckinDatabase.getInstance(applicationContext).pluginDataDao());
    }

    /**
     * specs/009-detection-plugin-base/research.md #3. Programa el chequeo
     * periódico de este plugin (invoca {@link Plugin#checkPresence()} cada
     * ~15 min, el piso de WorkManager) — independiente del cronograma de
     * cualquier otro plugin de detección, ya que el trabajo encolado queda
     * nombrado por {@code pluginId}. Llamarlo más de una vez es seguro
     * (idempotente, política {@code KEEP}); no hace falta "desprogramar" —
     * un plugin desinstalado/deshabilitado simplemente deja de resolverse
     * la próxima vez que {@link DetectionPluginWorker} lo busque.
     */
    public void schedulePeriodicDetectionCheck() {
        PeriodicWorkRequest workRequest = new PeriodicWorkRequest.Builder(
                DetectionPluginWorker.class,
                PeriodicWorkRequest.MIN_PERIODIC_INTERVAL_MILLIS,
                TimeUnit.MILLISECONDS)
                .setInputData(DetectionPluginWorker.inputData(pluginId))
                .build();
        WorkManager.getInstance(applicationContext).enqueueUniquePeriodicWork(
                DetectionPluginWorker.workName(pluginId), ExistingPeriodicWorkPolicy.KEEP, workRequest);
    }
}
