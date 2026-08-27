package com.jwerba.checkin.extensions.plugins;

import static com.google.common.truth.Truth.assertThat;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.view.View;

import androidx.lifecycle.Observer;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;

import com.jwerba.checkin.plugins.myplugin.MyPlugin;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

/**
 * specs/008-plugin-ui-extensions/. Sigue el mismo precedente que
 * PluginLifecycleEventsTest (spec 007): singletons reales, sin mocks,
 * limpieza explícita en {@link #cleanUp()}.
 */
@RunWith(AndroidJUnit4.class)
public class PluginUiExtensionsTest {

    private final Context context = ApplicationProvider.getApplicationContext();
    private final PluginManager pluginManager = PluginManager.getInstance(context);

    private final List<String> registeredIds = new ArrayList<>();

    @After
    public void cleanUp() {
        for (String id : registeredIds) {
            pluginManager.unregisterPlugin(id);
        }
        registeredIds.clear();
    }

    private static class FakePlugin extends BasePlugin {
        private final String id;

        FakePlugin(String id) {
            this.id = id;
        }

        @Override
        protected PluginManifest createManifest() {
            return new PluginManifest(id, "Fake " + id, "1.0.0");
        }
    }

    private static class BadgeAndCardPlugin extends FakePlugin {
        BadgeAndCardPlugin(String id) {
            super(id);
        }

        @Override
        public Drawable getCalendarBadge(LocalDate date) {
            return new android.graphics.drawable.ColorDrawable(0xFF000000);
        }

        @Override
        public View getHomeCardView(Context context) {
            return new View(context);
        }
    }

    private static class ThrowingUiPlugin extends FakePlugin {
        ThrowingUiPlugin(String id) {
            super(id);
        }

        @Override
        public Drawable getCalendarBadge(LocalDate date) {
            throw new RuntimeException("boom-badge");
        }

        @Override
        public View getHomeCardView(Context context) {
            throw new RuntimeException("boom-card");
        }
    }

    private void register(Plugin plugin) {
        pluginManager.registerPlugin(plugin);
        registeredIds.add(plugin.getId());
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

    /** T016 — collect() aísla el fallo de un plugin sin afectar a otros (research.md #6). */
    @Test
    public void collect_isolatesAFailingPluginFromTheRest() {
        register(new FakePlugin("collect-healthy"));
        register(new FakePlugin("collect-broken"));

        List<String> results = pluginManager.collect(plugin -> {
            if (plugin.getId().equals("collect-broken")) {
                throw new RuntimeException("boom");
            }
            return plugin.getId().equals("collect-healthy") ? "ok" : null;
        });

        assertThat(results).containsExactly("ok");
    }

    /**
     * T020, US1. Verifica el contrato de datos que `MainActivity.buildPluginRow()`
     * usa para decidir fila clickeable vs. texto plano (FR-001/FR-002/FR-003)
     * — el renderizado visual real y el click en sí se verifican a mano en
     * `quickstart.md` Escenario 1/2 (este proyecto no tiene precedente de
     * tests dirigidos por Espresso/ActivityScenario, mismo criterio ya
     * aplicado en spec 007 para las Activities de tipos de día).
     */
    @Test
    public void pluginWithActivityDeclaration_exposesItViaManifest() {
        MyPlugin plugin = new MyPlugin();
        register(plugin);

        List<PluginManifest.ActivityDeclaration> activities = plugin.getManifest().getActivities();

        assertThat(activities).isNotEmpty();
        assertThat(activities.get(0).getClassName())
                .isEqualTo("com.jwerba.checkin.plugins.myplugin.MyPluginConfigActivity");
        assertThat(activities.get(0).getTitle()).isNotEmpty();
    }

    /** T020, US1/FR-003 — regresión: sin ActivityDeclaration ni configSchema, ninguna fila clickeable. */
    @Test
    public void pluginWithoutAnyUiDeclaration_hasNoActivitiesNorConfigSchema() {
        FakePlugin plugin = new FakePlugin("plain-plugin");
        register(plugin);

        assertThat(plugin.getManifest().getActivities()).isEmpty();
        assertThat(plugin.getManifest().getConfigSchema()).isNull();
    }

    /**
     * T025, US2. `MyPlugin.onEnable()` persiste "hoy" en PluginData
     * (research.md #12) — `getCalendarBadge()` refleja eso, y solo eso, sin
     * afectar ningún otro día.
     */
    @Test
    public void myPlugin_getCalendarBadge_reflectsOnlyWhatItPersistedItself() {
        MyPlugin plugin = new MyPlugin();
        register(plugin); // onEnable() ya escribió PluginData para hoy

        Drawable todayBadge = plugin.getCalendarBadge(LocalDate.now());
        Drawable otherDayBadge = plugin.getCalendarBadge(LocalDate.now().plusDays(10));

        assertThat(todayBadge).isNotNull();
        assertThat(otherDayBadge).isNull();
    }

    /**
     * T025, US2. `invalidateCalendarBadges()` dispara un tick en la señal
     * que `MainActivity` observa directamente (research.md #11) — sin
     * pasar por `MainViewModel`/`PluginManager.notifyDaysLoaded` ni tocar
     * ningún dato de `Day`/`DayType`.
     */
    @Test
    public void invalidateCalendarBadges_ticksTheSignal_independentlyOfAnyDayData() {
        List<Integer> ticks = new ArrayList<>();
        Observer<Integer> observer = ticks::add;
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() ->
                pluginManager.getCalendarInvalidationSignal().observeForever(observer));

        try {
            PluginContext pluginContext = new PluginContext(context, pluginManager);
            pluginContext.invalidateCalendarBadges();

            waitFor(() -> !ticks.isEmpty());

            assertThat(ticks).isNotEmpty();
        } finally {
            InstrumentationRegistry.getInstrumentation().runOnMainSync(() ->
                    pluginManager.getCalendarInvalidationSignal().removeObserver(observer));
        }
    }

    /**
     * T029, US3. `MyPlugin.getHomeCardView()` devuelve un `View` real; un
     * plugin sin override (default no-op) devuelve `null` — mismo
     * contrato que `MainActivity.renderPluginHomeCards()` usa vía
     * `collect()` (que ya descarta los `null`, T016).
     */
    @Test
    public void homeCardView_myPluginReturnsAView_defaultPluginReturnsNull() {
        MyPlugin withCard = new MyPlugin();
        FakePlugin withoutCard = new FakePlugin("no-home-card");

        assertThat(withCard.getHomeCardView(context)).isNotNull();
        assertThat(withoutCard.getHomeCardView(context)).isNull();
    }

    /**
     * T036 — convivencia: dos plugins con badge/tarjeta para el mismo día
     * no se pisan (Edge Cases), y el orden de `getAllPlugins()` respeta el
     * orden de registro (research.md #10, Clarifications: tarjetas
     * apiladas en ese orden).
     */
    @Test
    public void twoPlugins_bothContributingTheSameDay_neitherOverwritesTheOther() {
        register(new BadgeAndCardPlugin("coexist-first"));
        register(new BadgeAndCardPlugin("coexist-second"));

        List<Drawable> badges = pluginManager.collect(plugin -> plugin.getCalendarBadge(LocalDate.now()));
        List<View> cards = pluginManager.collect(plugin -> plugin.getHomeCardView(context));

        assertThat(badges).hasSize(2);
        assertThat(cards).hasSize(2);
    }

    @Test
    public void getAllPlugins_preservesRegistrationOrder() {
        register(new FakePlugin("order-first"));
        register(new FakePlugin("order-second"));
        register(new FakePlugin("order-third"));

        List<String> ids = new ArrayList<>();
        for (Plugin plugin : pluginManager.getAllPlugins()) {
            ids.add(plugin.getId());
        }

        int firstIndex = ids.indexOf("order-first");
        int secondIndex = ids.indexOf("order-second");
        int thirdIndex = ids.indexOf("order-third");
        assertThat(firstIndex).isLessThan(secondIndex);
        assertThat(secondIndex).isLessThan(thirdIndex);
    }

    /** T037 — FR-010/SC-004: un plugin que falla en getCalendarBadge()/getHomeCardView() no afecta a los demás. */
    @Test
    public void collect_isolatesFailuresInCalendarBadgeAndHomeCardView() {
        register(new ThrowingUiPlugin("throwing-ui"));
        register(new BadgeAndCardPlugin("healthy-ui"));

        List<Drawable> badges = pluginManager.collect(plugin -> plugin.getCalendarBadge(LocalDate.now()));
        List<View> cards = pluginManager.collect(plugin -> plugin.getHomeCardView(context));

        assertThat(badges).hasSize(1);
        assertThat(cards).hasSize(1);
    }
}
