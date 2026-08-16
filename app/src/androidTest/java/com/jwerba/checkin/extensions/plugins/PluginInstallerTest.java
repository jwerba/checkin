package com.jwerba.checkin.extensions.plugins;

import static com.google.common.truth.Truth.assertThat;

import android.content.Context;
import android.content.res.AssetManager;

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

/**
 * Instala fixtures `.apk` reales (`app/src/androidTest/assets/`, generadas por
 * el módulo `:testplugin` — ver specs/006-plugin-loading/tasks.md T007) contra
 * el directorio real de plugins de la app, limpiándolo antes/después de cada
 * test para aislamiento (mismo patrón que el resto de los tests instrumentados
 * de este proyecto).
 */
@RunWith(AndroidJUnit4.class)
public class PluginInstallerTest {

    private final Context context = ApplicationProvider.getApplicationContext();
    private PluginInstaller installer;
    private File pluginsDir;

    @Before
    public void setUp() {
        installer = new PluginInstaller(context);
        pluginsDir = installer.pluginsDir();
        deleteRecursively(pluginsDir);
        pluginsDir.mkdirs();
    }

    @After
    public void tearDown() {
        deleteRecursively(pluginsDir);
    }

    /** SC-002: instalar deja una carpeta con el .apk copiado (solo lectura) + caché, y borra el original. */
    @Test
    public void installNewArchives_validApk_createsFolderAndDeletesOriginal() throws IOException {
        copyAsset("test-plugin.apk", new File(pluginsDir, "mi-plugin.apk"));

        installer.installNewArchives();

        File installed = new File(pluginsDir, "mi-plugin");
        assertThat(installed.isDirectory()).isTrue();

        File apk = new File(installed, "plugin.apk");
        assertThat(apk.exists()).isTrue();
        assertThat(apk.canWrite()).isFalse();

        File cache = new File(installed, ".installed.properties");
        assertThat(cache.exists()).isTrue();

        assertThat(new File(pluginsDir, "mi-plugin.apk").exists()).isFalse();
    }

    /** FR-006: directorio vacío no produce errores. */
    @Test
    public void installNewArchives_emptyDirectory_doesNotError() {
        installer.installNewArchives();

        assertThat(pluginsDir.exists()).isTrue();
        assertThat(pluginsDir.listFiles()).isEmpty();
    }

    /** FR-007: un .apk válido pero sin el <meta-data> de entryClass se descarta sin crear ninguna carpeta. */
    @Test
    public void installNewArchives_apkWithoutEntryClass_isSkippedSafely() throws IOException {
        copyAsset("test-plugin-no-entryclass.apk", new File(pluginsDir, "sin-entry.apk"));

        installer.installNewArchives();

        assertThat(new File(pluginsDir, "sin-entry").exists()).isFalse();
    }

    /** FR-007/SC-003: un archivo que no es un .apk real se descarta sin crashear ni crear ninguna carpeta. */
    @Test
    public void installNewArchives_corruptFile_isSkippedSafely() throws IOException {
        copyAsset("test-plugin-corrupt.apk", new File(pluginsDir, "corrupto.apk"));

        installer.installNewArchives();

        assertThat(new File(pluginsDir, "corrupto").exists()).isFalse();
    }

    /** research.md #2 "Reinstalación": mismo nombre de archivo pisa la instalación anterior, sin duplicados. */
    @Test
    public void installNewArchives_reinstallWithSameName_overwritesPreviousInstallation() throws IOException {
        copyAsset("test-plugin.apk", new File(pluginsDir, "mi-plugin.apk"));
        installer.installNewArchives();
        File installed = new File(pluginsDir, "mi-plugin");
        assertThat(installed.exists()).isTrue();

        copyAsset("test-plugin.apk", new File(pluginsDir, "mi-plugin.apk"));
        installer.installNewArchives();

        int miPluginFolders = 0;
        File[] entries = pluginsDir.listFiles();
        for (File entry : entries) {
            if (entry.isDirectory() && entry.getName().equals("mi-plugin")) {
                miPluginFolders++;
            }
        }
        assertThat(miPluginFolders).isEqualTo(1);
        assertThat(new File(installed, "plugin.apk").exists()).isTrue();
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
