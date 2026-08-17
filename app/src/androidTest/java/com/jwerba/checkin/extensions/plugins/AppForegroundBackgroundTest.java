package com.jwerba.checkin.extensions.plugins;

import static com.google.common.truth.Truth.assertThat;

import android.content.Context;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * specs/007-plugin-lifecycle-events/ User Story 5 (FR-004). Verifica el
 * dispatch de {@code PluginManager.notifyAppForegrounded()}/
 * {@code notifyAppBackgrounded()} directamente — la integración real con
 * {@code ProcessLifecycleOwner} (research.md #3, wireada en
 * CheckinApplication.onCreate()) no es determinística de testear vía
 * ActivityScenario (el proceso de test puede ya estar "started" por una
 * Activity de un test anterior, o por la propia instrumentación) y este
 * proyecto no tiene precedente de tests dirigidos por Espresso — se verifica
 * en dispositivo real vía quickstart.md Escenario 6 (Principio II).
 */
@RunWith(AndroidJUnit4.class)
public class AppForegroundBackgroundTest {

    private final Context context = ApplicationProvider.getApplicationContext();
    private final PluginManager pluginManager = PluginManager.getInstance(context);

    private static class CountingPlugin extends BasePlugin {
        final String id;
        final AtomicInteger foregroundCount = new AtomicInteger();
        final AtomicInteger backgroundCount = new AtomicInteger();

        CountingPlugin(String id) {
            this.id = id;
        }

        @Override
        protected PluginManifest createManifest() {
            return new PluginManifest(id, "Counting Plugin", "1.0.0");
        }

        @Override
        public void onAppForegrounded() {
            foregroundCount.incrementAndGet();
        }

        @Override
        public void onAppBackgrounded() {
            backgroundCount.incrementAndGet();
        }
    }

    private CountingPlugin plugin;

    @After
    public void cleanUp() {
        if (plugin != null) {
            pluginManager.unregisterPlugin(plugin.id);
        }
    }

    @Test
    public void notifyAppForegroundedAndBackgrounded_reachEveryRegisteredPlugin() {
        plugin = new CountingPlugin("test-foreground-background");
        pluginManager.registerPlugin(plugin);

        pluginManager.notifyAppBackgrounded();
        pluginManager.notifyAppForegrounded();
        pluginManager.notifyAppBackgrounded();
        pluginManager.notifyAppForegrounded();
        pluginManager.notifyAppBackgrounded();

        assertThat(plugin.backgroundCount.get()).isEqualTo(3);
        assertThat(plugin.foregroundCount.get()).isEqualTo(2);
    }
}
