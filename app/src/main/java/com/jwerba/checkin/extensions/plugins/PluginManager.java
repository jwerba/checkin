package com.jwerba.checkin.extensions.plugins;

import android.content.Context;
import android.util.Log;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.jwerba.checkin.model.Day;
import com.jwerba.checkin.model.DayTypeId;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Manager central que gestiona todos los plugins
 */
public class PluginManager {
    private static final String TAG = "PluginManager";
    private static PluginManager INSTANCE;

    private final Context context;
    // LinkedHashMap (no HashMap): specs/008-plugin-ui-extensions/research.md
    // #10 — el orden de registro tiene que ser una garantía real, no un
    // accidente de implementación, para que "las tarjetas de home se
    // apilan en orden de registro" (Clarifications) se cumpla siempre.
    private final Map<String, Plugin> loadedPlugins;

    /**
     * Último mes/días reportados por {@link #notifyDaysLoaded}, cacheados
     * para dos propósitos (specs/007-plugin-lifecycle-events/research.md
     * #7): reproducirle {@code onDaysLoaded} a un plugin que se registra
     * tarde (FR-005), y servir de mes por defecto para
     * {@code PluginContext#getStats} (FR-012). Solo se escriben desde
     * {@link #notifyDaysLoaded}, nunca desde otro lado.
     */
    private CalendarMonth lastVisibleMonth;
    private List<Day> lastDaysLoaded;

    /**
     * specs/008-plugin-ui-extensions/research.md #11: un plugin dispara
     * esto (vía {@code PluginContext#invalidateCalendarBadges()}) cuando,
     * por su propio evento, decide que su respuesta a
     * {@code getCalendarBadge()} cambió. MainActivity la observa
     * directamente — nunca pasa por MainViewModel/recompute() de cuota.
     * El valor en sí no importa, solo que cambió.
     */
    private final MutableLiveData<Integer> calendarInvalidationSignal = new MutableLiveData<>();
    private int calendarInvalidationCount = 0;

    private PluginManager(Context context) {
        this.context = context.getApplicationContext();
        this.loadedPlugins = new LinkedHashMap<>();
    }

    public static synchronized PluginManager getInstance(Context context) {
        if (INSTANCE == null) {
            INSTANCE = new PluginManager(context);
        }
        return INSTANCE;
    }

    /**
     * Registra un plugin programáticamente (o externo, vía ExternalPluginLoader).
     *
     * initialize() corre ANTES del chequeo de duplicados — antes de este fix,
     * getId() se consultaba antes de initialize(), un orden que ya era
     * inconsistente incluso antes del bug de BasePlugin (el id nunca podía ser
     * confiable en ese punto). Ver specs/006-plugin-loading/research.md #6.
     *
     * Una excepción durante initialize()/onEnable() de un plugin individual
     * queda aislada acá (FR-008): ese plugin no se registra, pero no se
     * propaga al llamador, así que el resto del proceso de carga (interno o
     * externo) puede seguir con los demás plugins.
     */
    public void registerPlugin(Plugin plugin) {
        try {
            PluginContext pluginContext = new PluginContext(context, this);
            plugin.initialize(pluginContext);
            // specs/008-plugin-ui-extensions/: recién acá plugin.getId() es
            // confiable (initialize() ya armó el manifest) — ver comentario
            // en PluginContext sobre por qué esto no se pudo hacer en el
            // constructor.
            pluginContext.setPluginId(plugin.getId());

            if (loadedPlugins.containsKey(plugin.getId())) {
                Log.w(TAG, "Plugin already registered: " + plugin.getId());
                return;
            }

            plugin.onEnable();

            loadedPlugins.put(plugin.getId(), plugin);
            Log.i(TAG, "Plugin registered: " + plugin.getId() + " v" + plugin.getVersion());

            // specs/007-plugin-lifecycle-events/ FR-005: un plugin que se
            // registra después del primer onDaysLoaded no debe perdérselo.
            if (lastVisibleMonth != null && lastDaysLoaded != null) {
                try {
                    plugin.onDaysLoaded(lastVisibleMonth, lastDaysLoaded);
                } catch (Exception e) {
                    Log.e(TAG, "Plugin onDaysLoaded catch-up failed: " + plugin.getId(), e);
                }
            }

        } catch (Exception e) {
            Log.e(TAG, "Error registering plugin: " + plugin.getId(), e);
        }
    }

    /**
     * Desregistra un plugin
     */
    public void unregisterPlugin(String pluginId) {
        Plugin plugin = loadedPlugins.get(pluginId);
        if (plugin != null) {
            plugin.onDisable();
            loadedPlugins.remove(pluginId);
            Log.i(TAG, "Plugin unregistered: " + pluginId);
        }
    }

    /**
     * Obtiene un plugin por su ID
     */
    public Plugin getPlugin(String pluginId) {
        return loadedPlugins.get(pluginId);
    }

    /**
     * Obtiene todos los plugins cargados
     */
    public List<Plugin> getAllPlugins() {
        return new ArrayList<>(loadedPlugins.values());
    }

    /**
     * Verifica si un plugin está cargado
     */
    public boolean isPluginLoaded(String pluginId) {
        return loadedPlugins.containsKey(pluginId);
    }

    /**
     * Verifica si un plugin está habilitado
     */
    public boolean isPluginEnabled(String pluginId) {
        Plugin plugin = loadedPlugins.get(pluginId);
        return plugin != null && plugin.isEnabled();
    }

    /**
     * FR-001. Conjunto de días del mes actualmente visible en el calendario
     * — se cachea (para FR-005 y para {@code PluginContext#getStats},
     * research.md #7) antes de despachar.
     */
    public void notifyDaysLoaded(CalendarMonth month, List<Day> days) {
        this.lastVisibleMonth = month;
        this.lastDaysLoaded = days;
        dispatch(plugin -> plugin.onDaysLoaded(month, days));
    }

    /** FR-002. Antes de que cambie el mes visible en el calendario. */
    public void notifyBeforeCalendarChanged(CalendarMonth outgoing) {
        dispatch(plugin -> plugin.onBeforeCalendarChanged(outgoing));
    }

    /** FR-002. En el momento en que cambia el mes visible. */
    public void notifyCalendarChanged(CalendarMonth incoming) {
        dispatch(plugin -> plugin.onCalendarChanged(incoming));
    }

    /** FR-002. Después de que el cambio de mes visible se completó. */
    public void notifyAfterCalendarChanged(CalendarMonth incoming) {
        dispatch(plugin -> plugin.onAfterCalendarChanged(incoming));
    }

    /** FR-003. Antes de que se marque, cambie o borre la marca de un día. */
    public void notifyBeforeDayChanged(LocalDate date) {
        dispatch(plugin -> plugin.onBeforeDayChanged(date));
    }

    /** FR-003. En el momento del cambio; {@code newType == null} si se borró la marca. */
    public void notifyDayChanged(LocalDate date, DayTypeId newType) {
        dispatch(plugin -> plugin.onDayChanged(date, newType));
    }

    /** FR-003. Después de que el cambio de día se completó. */
    public void notifyAfterDayChanged(LocalDate date, DayTypeId newType) {
        dispatch(plugin -> plugin.onAfterDayChanged(date, newType));
    }

    /** FR-004. La app completa pasó a primer plano. */
    public void notifyAppForegrounded() {
        dispatch(Plugin::onAppForegrounded);
    }

    /** FR-004. La app completa pasó a segundo plano. */
    public void notifyAppBackgrounded() {
        dispatch(Plugin::onAppBackgrounded);
    }

    /** FR-013. Antes de que se cree un tipo de día nuevo. */
    public void notifyBeforeDayTypeCreated() {
        dispatch(Plugin::onBeforeDayTypeCreated);
    }

    /** FR-013. En el momento de la creación de un tipo de día nuevo. */
    public void notifyDayTypeCreated(DayTypeInfo type) {
        dispatch(plugin -> plugin.onDayTypeCreated(type));
    }

    /** FR-013. Después de que la creación se completó. */
    public void notifyAfterDayTypeCreated(DayTypeInfo type) {
        dispatch(plugin -> plugin.onAfterDayTypeCreated(type));
    }

    /** FR-014. Aviso único (sin Before/After) al editar un tipo existente. */
    public void notifyDayTypeModified(DayTypeInfo type) {
        dispatch(plugin -> plugin.onDayTypeModified(type));
    }

    /** FR-015. Antes de que se elimine un tipo de día custom. */
    public void notifyBeforeDayTypeDeleted(String stableId) {
        dispatch(plugin -> plugin.onBeforeDayTypeDeleted(stableId));
    }

    /** FR-015. En el momento de la eliminación. */
    public void notifyDayTypeDeleted(String stableId) {
        dispatch(plugin -> plugin.onDayTypeDeleted(stableId));
    }

    /**
     * FR-015. Después de que la eliminación —incluyendo el borrado en
     * cascada de los días marcados con ese tipo— se completó. FR-016: el
     * borrado en cascada NO dispara {@link #notifyDayChanged} por cada día
     * afectado — ver research.md #6 (el cascade ocurre dentro de SQLite,
     * nunca pasa por DataManager.clear()).
     */
    public void notifyAfterDayTypeDeleted(String stableId) {
        dispatch(plugin -> plugin.onAfterDayTypeDeleted(stableId));
    }

    /**
     * Invoca {@code action} sobre cada plugin registrado, aislando
     * cualquier excepción individual (FR-006): un plugin que falla no
     * afecta a la app ni a la entrega del mismo aviso a los demás
     * plugins — specs/007-plugin-lifecycle-events/research.md #2.
     */
    private void dispatch(Consumer<Plugin> action) {
        for (Plugin plugin : loadedPlugins.values()) {
            try {
                action.accept(plugin);
            } catch (Exception e) {
                Log.e(TAG, "Plugin lifecycle callback failed: " + plugin.getId(), e);
            }
        }
    }

    /**
     * Variante de {@link #dispatch} para consultas con resultado (badges de
     * calendario, tarjetas de home) — junta un valor por plugin, aislando
     * fallos igual que {@code dispatch()} y descartando los {@code null}
     * (specs/008-plugin-ui-extensions/research.md #6).
     */
    public <T> List<T> collect(Function<Plugin, T> fn) {
        List<T> results = new ArrayList<>();
        for (Plugin plugin : loadedPlugins.values()) {
            try {
                T result = fn.apply(plugin);
                if (result != null) {
                    results.add(result);
                }
            } catch (Exception e) {
                Log.e(TAG, "Plugin UI contribution failed: " + plugin.getId(), e);
            }
        }
        return results;
    }

    /** specs/008-plugin-ui-extensions/research.md #11 — MainActivity la observa directo. */
    public LiveData<Integer> getCalendarInvalidationSignal() {
        return calendarInvalidationSignal;
    }

    void invalidateCalendarBadges() {
        calendarInvalidationCount++;
        calendarInvalidationSignal.postValue(calendarInvalidationCount);
    }

    CalendarMonth getLastVisibleMonth() {
        return lastVisibleMonth;
    }

    List<Day> getLastDaysLoaded() {
        return lastDaysLoaded;
    }
}