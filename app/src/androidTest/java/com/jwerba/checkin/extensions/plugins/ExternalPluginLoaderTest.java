package com.jwerba.checkin.extensions.plugins;

import static com.google.common.truth.Truth.assertThat;

import android.content.Context;
import android.content.res.AssetManager;
import android.graphics.drawable.Drawable;
import android.view.View;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.time.LocalDate;

/**
 * DexClassLoader real cargando el fixture `.apk` (T007) desde una carpeta ya
 * instalada. PluginManager es un singleton real sin reset hook (ver
 * CLAUDE.md) — cada test desregistra el plugin del fixture en tearDown para
 * no filtrar estado entre tests.
 */
@RunWith(AndroidJUnit4.class)
public class ExternalPluginLoaderTest {

    private static final String FIXTURE_PLUGIN_ID = "fixture-plugin-id";

    private final Context context = ApplicationProvider.getApplicationContext();
    private PluginManager pluginManager;
    private ExternalPluginLoader loader;
    private File pluginsDir;

    @Before
    public void setUp() {
        pluginManager = PluginManager.getInstance(context);
        loader = new ExternalPluginLoader(context, pluginManager);
        pluginsDir = new PluginInstaller(context).pluginsDir();
        deleteRecursively(pluginsDir);
        pluginsDir.mkdirs();
    }

    @After
    public void tearDown() {
        deleteRecursively(pluginsDir);
        pluginManager.unregisterPlugin(FIXTURE_PLUGIN_ID);
    }

    /** SC-002: instala y carga un plugin externo real, quedando registrado con su identidad verdadera. */
    @Test
    public void loadAll_installsAndLoadsAValidExternalPlugin() throws IOException {
        copyAsset("test-plugin.apk", new File(pluginsDir, "mi-plugin.apk"));

        loader.loadAll();

        assertThat(pluginManager.isPluginLoaded(FIXTURE_PLUGIN_ID)).isTrue();
        assertThat(pluginManager.getPlugin(FIXTURE_PLUGIN_ID).getName()).isEqualTo("Fixture Plugin");
        assertThat(pluginManager.getPlugin(FIXTURE_PLUGIN_ID).getVersion()).isEqualTo("1.0.0");
    }

    /** FR-008/SC-004: una carpeta con caché ausente/corrupto se aísla, sin interrumpir la carga del resto. */
    @Test
    public void loadAll_folderWithMissingCache_isSkippedWithoutStoppingOthers() throws IOException {
        copyAsset("test-plugin.apk", new File(pluginsDir, "mi-plugin.apk"));
        loader.loadAll();
        assertThat(pluginManager.isPluginLoaded(FIXTURE_PLUGIN_ID)).isTrue();

        File brokenFolder = new File(pluginsDir, "broken-plugin");
        brokenFolder.mkdirs();
        new File(brokenFolder, "plugin.apk").createNewFile(); // sin .installed.properties

        pluginManager.unregisterPlugin(FIXTURE_PLUGIN_ID);
        loader.loadAll();

        assertThat(pluginManager.isPluginLoaded(FIXTURE_PLUGIN_ID)).isTrue();
    }

    /**
     * T035, specs/008-plugin-ui-extensions/ User Story 5: el mismo mecanismo
     * de badge/tarjeta/config que un plugin interno (MyPlugin, US2/US3/US4)
     * funciona igual para uno cargado por reflection vía DexClassLoader —
     * research.md #4, sin ningún código extra en el core para esto.
     */
    @Test
    public void loadAll_externalPlugin_supportsCalendarBadgeHomeCardAndConfigSchema() throws IOException {
        copyAsset("test-plugin.apk", new File(pluginsDir, "mi-plugin.apk"));

        loader.loadAll();
        Plugin plugin = pluginManager.getPlugin(FIXTURE_PLUGIN_ID);

        assertThat(plugin.getManifest().getConfigSchema()).isNotNull();
        assertThat(plugin.getManifest().getConfigSchema().getFields()).hasSize(3);

        Drawable todayBadge = plugin.getCalendarBadge(LocalDate.now());
        Drawable otherDayBadge = plugin.getCalendarBadge(LocalDate.now().plusDays(30));
        assertThat(todayBadge).isNotNull();
        assertThat(otherDayBadge).isNull();

        View card = plugin.getHomeCardView(context);
        assertThat(card).isNotNull();
    }

    private void copyAsset(String assetName, File dest) throws IOException {
        // Los assets de test viven en el .apk de instrumentación
        // (com.jwerba.checkin.test), no en el de la app bajo test — hay que
        // usar el Context de instrumentación, no ApplicationProvider.
        AssetManager assets = InstrumentationRegistry.getInstrumentation().getContext().getAssets();
        try (InputStream in = assets.open(assetName); OutputStream out = new FileOutputStream(dest)) {
            byte[] buffer = new byte[8192];
            int read;
            while ((read = in.read(buffer)) != -1) {
                out.write(buffer, 0, read);
            }
        }
    }

    private void deleteRecursively(File file) {
        if (file == null || !file.exists()) {
            return;
        }
        File[] children = file.listFiles();
        if (children != null) {
            for (File child : children) {
                deleteRecursively(child);
            }
        }
        file.delete();
    }
}
