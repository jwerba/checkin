package com.jwerba.checkin.extensions.plugins;

import android.content.Context;
import android.util.Log;

import androidx.annotation.Nullable;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

import dalvik.system.DexClassLoader;

/**
 * Pasada B (specs/006-plugin-loading/research.md #2): por cada carpeta ya
 * instalada en {@code getFilesDir()/plugins/} (una por plugin — ver
 * {@link PluginInstaller}), lee el `entryClass` cacheado en
 * `.installed.properties` (nunca vuelve a tocar el `.apk` original, que ya no
 * existe), carga el `.apk` copiado con {@link DexClassLoader}, instancia el
 * plugin por reflection y lo registra en {@link PluginManager}. El fallo de
 * una carpeta individual (caché corrupto, clase no encontrada, no implementa
 * {@link Plugin}, excepción de instanciación) se aísla — FR-007/FR-008 — y no
 * interrumpe el procesamiento del resto.
 */
public class ExternalPluginLoader {

    private static final String TAG = "ExternalPluginLoader";
    private static final String OPTIMIZED_DEX_SUBDIR_PREFIX = "plugin-dex-";

    private final Context context;
    private final PluginInstaller installer;
    private final PluginManager pluginManager;

    public ExternalPluginLoader(Context context, PluginManager pluginManager) {
        this.context = context.getApplicationContext();
        this.installer = new PluginInstaller(context);
        this.pluginManager = pluginManager;
    }

    /** Instala cualquier `.apk` nuevo (Pasada A) y después carga todas las carpetas ya instaladas (Pasada B). */
    public void loadAll() {
        installer.installNewArchives();

        File pluginsDir = installer.pluginsDir();
        File[] entries = pluginsDir.listFiles();
        if (entries == null) {
            return;
        }

        for (File folder : entries) {
            if (folder.isDirectory() && !folder.getName().startsWith(".staging-")) {
                loadFromFolder(folder);
            }
        }
    }

    private void loadFromFolder(File folder) {
        try {
            String entryClass = readCachedEntryClass(folder);
            if (entryClass == null) {
                Log.w(TAG, "Skipping plugin folder with missing/corrupt cache: " + folder.getName());
                return;
            }

            File apkFile = new File(folder, PluginInstaller.INSTALLED_APK_FILENAME);
            if (!apkFile.exists()) {
                Log.w(TAG, "Skipping plugin folder with missing apk: " + folder.getName());
                return;
            }

            File optimizedDir = new File(context.getCodeCacheDir(), OPTIMIZED_DEX_SUBDIR_PREFIX + folder.getName());
            if (!optimizedDir.exists() && !optimizedDir.mkdirs()) {
                Log.e(TAG, "Could not create dex optimization directory for: " + folder.getName());
                return;
            }

            DexClassLoader classLoader = new DexClassLoader(
                    apkFile.getAbsolutePath(),
                    optimizedDir.getAbsolutePath(),
                    null,
                    context.getClassLoader());

            Class<?> loadedClass = classLoader.loadClass(entryClass);
            if (!Plugin.class.isAssignableFrom(loadedClass)) {
                Log.w(TAG, "Plugin entry class does not implement Plugin: " + entryClass);
                return;
            }

            Plugin plugin = (Plugin) loadedClass.getDeclaredConstructor().newInstance();
            pluginManager.registerPlugin(plugin);

        } catch (Exception e) {
            Log.e(TAG, "Error loading plugin from folder: " + folder.getName(), e);
        }
    }

    @Nullable
    private String readCachedEntryClass(File folder) {
        File cacheFile = new File(folder, PluginInstaller.CACHE_FILENAME);
        if (!cacheFile.exists()) {
            return null;
        }
        try (InputStream in = new FileInputStream(cacheFile)) {
            Properties props = new Properties();
            props.load(in);
            return props.getProperty(PluginInstaller.CACHE_KEY_ENTRY_CLASS);
        } catch (IOException e) {
            return null;
        }
    }
}
