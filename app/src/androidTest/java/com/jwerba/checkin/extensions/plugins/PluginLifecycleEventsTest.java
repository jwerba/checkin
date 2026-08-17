package com.jwerba.checkin.extensions.plugins;

import static com.google.common.truth.Truth.assertThat;

import android.content.Context;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.jwerba.checkin.CalendarUiState;
import com.jwerba.checkin.MainViewModel;
import com.jwerba.checkin.model.CoreDayTypes;
import com.jwerba.checkin.model.Day;
import com.jwerba.checkin.model.DayTypeId;
import com.jwerba.checkin.settings.ConfigurationSettings;
import com.jwerba.checkin.storage.CheckinDatabase;
import com.jwerba.checkin.storage.DataManager;
import com.jwerba.checkin.storage.DayDao;
import com.jwerba.checkin.storage.DayEntity;
import com.jwerba.checkin.storage.DayTypeDao;
import com.jwerba.checkin.storage.DayTypeEntity;

import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BooleanSupplier;
import java.util.stream.Collectors;

/**
 * specs/007-plugin-lifecycle-events/. Sigue el mismo precedente que
 * DataManagerTest/DayTypeDaoTest de este proyecto: singletons reales
 * (disco/SharedPreferences), fechas/ids muy lejanos limpiados en
 * {@link #cleanUp()}, sin mocks.
 *
 * Para los avisos de tipos de día (US8/US9/US10) se invoca directamente la
 * misma secuencia que las Activities reales ya disparan
 * (DayTypeFormActivity.onSaveClicked()/DayTypesActivity.onDeleteClicked()),
 * en vez de manejar la UI real — este proyecto no tiene precedente de tests
 * dirigidos por Espresso/ActivityScenario; la verificación de que esas
 * Activities disparan la secuencia en el lugar correcto es responsabilidad
 * de quickstart.md (Principio II de la constitución, paso manual en
 * dispositivo real).
 */
@RunWith(AndroidJUnit4.class)
public class PluginLifecycleEventsTest {

    private static final LocalDate FAR_FUTURE_DATE = LocalDate.of(2098, 6, 15);

    private final Context context = ApplicationProvider.getApplicationContext();
    private final PluginManager pluginManager = PluginManager.getInstance(context);
    private final DataManager dataManager = DataManager.getInstance(context);
    private final DayTypeDao dayTypeDao = CheckinDatabase.getInstance(context).dayTypeDao();
    private final DayDao dayDao = CheckinDatabase.getInstance(context).dayDao();
    private final PluginContext pluginContext = new PluginContext(context, pluginManager);

    private final List<RecordingPlugin> registered = new ArrayList<>();

    @After
    public void cleanUp() {
        for (RecordingPlugin plugin : registered) {
            pluginManager.unregisterPlugin(plugin.id);
        }
        dayDao.deleteById(FAR_FUTURE_DATE.toEpochDay());
    }

    private RecordingPlugin register(String id) {
        RecordingPlugin plugin = new RecordingPlugin(id);
        pluginManager.registerPlugin(plugin);
        registered.add(plugin);
        // Descarta el catch-up de FR-005 si un test anterior ya había
        // cacheado un mes — cada test solo le interesa lo que ÉL dispara.
        plugin.events.clear();
        return plugin;
    }

    private void waitFor(BooleanSupplier condition) {
        long deadline = System.currentTimeMillis() + 5000;
        while (System.currentTimeMillis() < deadline) {
            if (condition.getAsBoolean()) {
                return;
            }
            try {
                Thread.sleep(50);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
        }
    }

    private void runOnMain(Runnable r) {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(r::run);
    }

    /** T010, US1. */
    @Test
    public void mainViewModel_notifiesDaysLoaded_forVisibleMonth() {
        RecordingPlugin plugin = register("test-daysloaded");

        androidx.lifecycle.Observer<CalendarUiState> observer = state -> {
        };
        MainViewModel[] holder = new MainViewModel[1];
        runOnMain(() -> {
            holder[0] = new MainViewModel(dataManager, dayTypeDao, pluginManager, context);
            // Activa la cadena de MediatorLiveData — sin al menos un
            // observador activo, addSource() nunca se suscribe de verdad
            // (ver research/data-model: recompute() no corre si nadie mira
            // getUiState()).
            holder[0].getUiState().observeForever(observer);
            holder[0].onCalendarPageChanged(2098, 6);
        });

        try {
            // recompute() depende de que Room entregue su primer valor de
            // LiveData de forma asíncrona — a diferencia de CalendarChanged
            // (síncrono, ver el test siguiente), acá sí hace falta esperar.
            waitFor(() -> plugin.events.contains("onDaysLoaded"));

            assertThat(plugin.events).contains("onDaysLoaded");
            assertThat(plugin.lastDaysLoadedMonth).isEqualTo(new CalendarMonth(2098, 6));
        } finally {
            // Sin esto, el observer queda vivo para siempre y sigue
            // disparando onDaysLoaded en tests futuros ante cualquier
            // escritura de datos — encontrado por una falla real de
            // contaminación entre tests durante la implementación.
            runOnMain(() -> holder[0].getUiState().removeObserver(observer));
        }
    }

    /** T020, US2 — no necesita observeForever: el trío se dispara síncronamente
     * dentro de onCalendarPageChanged(), independiente del Mediator/recompute(). */
    @Test
    public void mainViewModel_notifiesCalendarChangedTrio_onRealNavigation() {
        RecordingPlugin plugin = register("test-calendarchanged");

        runOnMain(() -> {
            MainViewModel vm = new MainViewModel(dataManager, dayTypeDao, pluginManager, context);
            vm.onCalendarPageChanged(2098, 7); // primera vez: sin mes anterior, sin trío
            vm.onCalendarPageChanged(2098, 7); // mismo mes de nuevo (ej. onResume): tampoco dispara
            vm.onCalendarPageChanged(2098, 8); // navegación real
        });

        List<String> calendarEvents = plugin.events.stream()
                .filter(e -> e.contains("CalendarChanged"))
                .collect(Collectors.toList());
        assertThat(calendarEvents).containsExactly(
                "onBeforeCalendarChanged", "onCalendarChanged", "onAfterCalendarChanged").inOrder();
    }

    /** T023, US3. */
    @Test
    public void dataManager_notifiesDayChangedTrio_onMarkChangeAndClear() {
        RecordingPlugin plugin = register("test-daychanged");

        dataManager.add(new Day(FAR_FUTURE_DATE, CoreDayTypes.OFFICE));
        assertThat(plugin.events).containsExactly(
                "onBeforeDayChanged", "onDayChanged", "onAfterDayChanged").inOrder();
        assertThat(plugin.lastDayChangedDate).isEqualTo(FAR_FUTURE_DATE);
        assertThat(plugin.lastDayChangedType).isEqualTo(CoreDayTypes.OFFICE);

        plugin.events.clear();
        dataManager.add(new Day(FAR_FUTURE_DATE, CoreDayTypes.HOLIDAY));
        assertThat(plugin.events).containsExactly(
                "onBeforeDayChanged", "onDayChanged", "onAfterDayChanged").inOrder();
        assertThat(plugin.lastDayChangedType).isEqualTo(CoreDayTypes.HOLIDAY);

        plugin.events.clear();
        dataManager.clear(FAR_FUTURE_DATE);
        assertThat(plugin.events).containsExactly(
                "onBeforeDayChanged", "onDayChanged", "onAfterDayChanged").inOrder();
        assertThat(plugin.lastDayChangedType).isNull();
    }

    /** T018, US4. */
    @Test
    public void pluginContext_getDayTypes_matchesRealCatalog() {
        List<DayTypeInfo> types = pluginContext.getDayTypes();
        List<DayTypeEntity> raw = dayTypeDao.getAll();

        assertThat(types).hasSize(raw.size());
        assertThat(types.stream().map(t -> t.stableId).collect(Collectors.toList())).containsExactlyElementsIn(
                raw.stream().map(e -> e.stableId).collect(Collectors.toList()));
    }

    /** T027, US6. */
    @Test
    public void pluginContext_getQuotaPercent_matchesConfigurationSettings() {
        int original = ConfigurationSettings.getInstance().getQuotaPercent(context);
        try {
            ConfigurationSettings.getInstance().setQuotaPercent(context, 42);
            assertThat(pluginContext.getQuotaPercent()).isEqualTo(42);
        } finally {
            ConfigurationSettings.getInstance().setQuotaPercent(context, original);
        }
    }

    /** T029, US7. */
    @Test
    public void pluginContext_getStats_matchesCalendarUiStateCalculation_forExplicitMonth() {
        int quotaPercent = ConfigurationSettings.getInstance().getQuotaPercent(context);
        double quotaRatio = quotaPercent / 100.0;
        int expectedRequired = CalendarUiState.getExpectedPresenceDays(2098, 6, quotaRatio);

        MonthStats stats = pluginContext.getStats(new CalendarMonth(2098, 6));

        assertThat(stats.requiredDays).isEqualTo(expectedRequired);
    }

    /** T029, US7 — mes por defecto (research.md #7). */
    @Test
    public void pluginContext_getStats_defaultsToLastVisibleMonth_whenNullPassed() {
        pluginManager.notifyDaysLoaded(new CalendarMonth(2098, 6), new ArrayList<>());

        MonthStats explicit = pluginContext.getStats(new CalendarMonth(2098, 6));
        MonthStats implicit = pluginContext.getStats(null);

        assertThat(implicit.requiredDays).isEqualTo(explicit.requiredDays);
        assertThat(implicit.missingDays).isEqualTo(explicit.missingDays);
    }

    /** T031, US8 — misma secuencia que DayTypeFormActivity.onSaveClicked() cuando isNewType (T033). */
    @Test
    public void dayTypeCreated_dispatchesTrio_withCorrectPayload() {
        RecordingPlugin plugin = register("test-daytypecreated");
        String stableId = "custom.test-created-" + UUID.randomUUID();
        try {
            DayTypeEntity entity = new DayTypeEntity();
            entity.stableId = stableId;
            entity.name = "Test Type";
            entity.iconRef = "preset:plane";
            entity.deletable = true;
            DayTypeInfo info = new DayTypeInfo(stableId, "Test Type", "preset:plane", true);

            pluginManager.notifyBeforeDayTypeCreated();
            dayTypeDao.upsert(entity);
            pluginManager.notifyDayTypeCreated(info);
            pluginManager.notifyAfterDayTypeCreated(info);

            assertThat(plugin.events).containsExactly(
                    "onBeforeDayTypeCreated", "onDayTypeCreated", "onAfterDayTypeCreated").inOrder();
            assertThat(plugin.lastDayTypeInfo.stableId).isEqualTo(stableId);
        } finally {
            dayTypeDao.deleteById(stableId);
        }
    }

    /** T034, US9 — misma secuencia que DayTypeFormActivity.onSaveClicked() cuando !isNewType (T036). */
    @Test
    public void dayTypeModified_dispatchesSingleEvent_noBeforeAfter() {
        RecordingPlugin plugin = register("test-daytypemodified");
        String stableId = "custom.test-modified-" + UUID.randomUUID();
        DayTypeEntity entity = new DayTypeEntity();
        entity.stableId = stableId;
        entity.name = "Original";
        entity.iconRef = "preset:plane";
        entity.deletable = true;
        dayTypeDao.upsert(entity);
        try {
            plugin.events.clear();
            entity.name = "Editado";
            entity.iconRef = "preset:umbrella";
            DayTypeInfo info = new DayTypeInfo(stableId, "Editado", "preset:umbrella", true);

            dayTypeDao.upsert(entity);
            pluginManager.notifyDayTypeModified(info);

            assertThat(plugin.events).containsExactly("onDayTypeModified");
        } finally {
            dayTypeDao.deleteById(stableId);
        }
    }

    /** T037a, US10 — sin días marcados. */
    @Test
    public void dayTypeDeleted_dispatchesTrio_forTypeWithNoMarkedDays() {
        RecordingPlugin plugin = register("test-daytypedeleted-empty");
        String stableId = "custom.test-deleted-empty-" + UUID.randomUUID();
        DayTypeEntity entity = new DayTypeEntity();
        entity.stableId = stableId;
        entity.name = "To Delete";
        entity.iconRef = "preset:plane";
        entity.deletable = true;
        dayTypeDao.upsert(entity);

        plugin.events.clear();
        pluginManager.notifyBeforeDayTypeDeleted(stableId);
        dayTypeDao.deleteById(stableId);
        pluginManager.notifyDayTypeDeleted(stableId);
        pluginManager.notifyAfterDayTypeDeleted(stableId);

        assertThat(plugin.events).containsExactly(
                "onBeforeDayTypeDeleted", "onDayTypeDeleted", "onAfterDayTypeDeleted").inOrder();
    }

    /**
     * T037b, US10/FR-016 — el test que responde a la pregunta original de
     * /speckit-clarify: el borrado en cascada de días de un tipo eliminado
     * NO dispara ningún DayChanged.
     */
    @Test
    public void dayTypeDeleted_withCascade_firesOnlyTheTrio_neverDayChanged() {
        RecordingPlugin plugin = register("test-daytypedeleted-cascade");
        String stableId = "custom.test-cascade-" + UUID.randomUUID();
        DayTypeEntity entity = new DayTypeEntity();
        entity.stableId = stableId;
        entity.name = "Con Cascada";
        entity.iconRef = "preset:plane";
        entity.deletable = true;
        dayTypeDao.upsert(entity);

        // Marca varios días con este tipo directo por DAO (no por
        // DataManager.add()) para no ensuciar el conteo con el DayChanged de
        // la marca en sí — solo interesa qué pasa durante el BORRADO.
        List<LocalDate> markedDates = new ArrayList<>();
        for (int day = 1; day <= 7; day++) {
            LocalDate date = LocalDate.of(2097, 3, day);
            markedDates.add(date);
            DayEntity dayEntity = new DayEntity();
            dayEntity.id = date.toEpochDay();
            dayEntity.type = stableId;
            dayDao.upsert(dayEntity);
        }

        try {
            plugin.events.clear();

            pluginManager.notifyBeforeDayTypeDeleted(stableId);
            dayTypeDao.deleteById(stableId); // dispara el FK ON DELETE CASCADE
            pluginManager.notifyDayTypeDeleted(stableId);
            pluginManager.notifyAfterDayTypeDeleted(stableId);

            assertThat(plugin.events).containsExactly(
                    "onBeforeDayTypeDeleted", "onDayTypeDeleted", "onAfterDayTypeDeleted").inOrder();

            // Confirma que el cascade realmente pasó — si no, este test no probaría nada.
            List<DayEntity> remaining = dayDao.getAll();
            for (LocalDate date : markedDates) {
                boolean stillExists = remaining.stream().anyMatch(e -> e.id == date.toEpochDay());
                assertThat(stillExists).isFalse();
            }
        } finally {
            for (LocalDate date : markedDates) {
                dayDao.deleteById(date.toEpochDay());
            }
        }
    }

    private static class RecordingPlugin extends BasePlugin {
        final String id;
        final List<String> events = new CopyOnWriteArrayList<>();
        CalendarMonth lastDaysLoadedMonth;
        LocalDate lastDayChangedDate;
        DayTypeId lastDayChangedType;
        DayTypeInfo lastDayTypeInfo;

        RecordingPlugin(String id) {
            this.id = id;
        }

        @Override
        protected PluginManifest createManifest() {
            return new PluginManifest(id, "Recording Plugin", "1.0.0");
        }

        @Override
        public void onDaysLoaded(CalendarMonth month, List<Day> days) {
            lastDaysLoadedMonth = month;
            events.add("onDaysLoaded");
        }

        @Override
        public void onBeforeCalendarChanged(CalendarMonth outgoing) {
            events.add("onBeforeCalendarChanged");
        }

        @Override
        public void onCalendarChanged(CalendarMonth incoming) {
            events.add("onCalendarChanged");
        }

        @Override
        public void onAfterCalendarChanged(CalendarMonth incoming) {
            events.add("onAfterCalendarChanged");
        }

        @Override
        public void onBeforeDayChanged(LocalDate date) {
            events.add("onBeforeDayChanged");
        }

        @Override
        public void onDayChanged(LocalDate date, DayTypeId newType) {
            lastDayChangedDate = date;
            lastDayChangedType = newType;
            events.add("onDayChanged");
        }

        @Override
        public void onAfterDayChanged(LocalDate date, DayTypeId newType) {
            events.add("onAfterDayChanged");
        }

        @Override
        public void onBeforeDayTypeCreated() {
            events.add("onBeforeDayTypeCreated");
        }

        @Override
        public void onDayTypeCreated(DayTypeInfo type) {
            lastDayTypeInfo = type;
            events.add("onDayTypeCreated");
        }

        @Override
        public void onAfterDayTypeCreated(DayTypeInfo type) {
            events.add("onAfterDayTypeCreated");
        }

        @Override
        public void onDayTypeModified(DayTypeInfo type) {
            lastDayTypeInfo = type;
            events.add("onDayTypeModified");
        }

        @Override
        public void onBeforeDayTypeDeleted(String stableId) {
            events.add("onBeforeDayTypeDeleted");
        }

        @Override
        public void onDayTypeDeleted(String stableId) {
            events.add("onDayTypeDeleted");
        }

        @Override
        public void onAfterDayTypeDeleted(String stableId) {
            events.add("onAfterDayTypeDeleted");
        }
    }
}
