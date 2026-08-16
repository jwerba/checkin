package com.jwerba.checkin.extensions.plugins;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.util.Log;

import androidx.annotation.Nullable;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Properties;
import java.util.UUID;

/**
 * Pasada A (specs/006-plugin-loading/research.md #2): instala cualquier `.apk`
 * suelto encontrado en la raíz de {@code getFilesDir()/plugins/} — lee su
 * {@code entryClass} declarado (research.md #3), copia el `.apk` completo a una
 * carpeta de staging (research.md #1: se descubrió generando un fixture real
 * que un `.apk` puede tener varios `classes.dex` — copiar el archivo entero y
 * dejar que {@link dalvik.system.DexClassLoader} resuelva el multidex es más
 * simple y robusto que extraer un único `classes.dex`), marca ese `.apk` de
 * solo lectura (research.md #4), escribe el caché interno
 * {@code .installed.properties}, y solo entonces borra el `.apk` original. Una
 * reinstalación con el mismo nombre de archivo pisa la carpeta anterior.
 */
public class PluginInstaller {

    private static final String TAG = "PluginInstaller";
    private static final String PLUGINS_DIR_NAME = "plugins";
    private static final String STAGING_PREFIX = ".staging-";
    private static final String META_DATA_ENTRY_CLASS = "com.jwerba.checkin.plugin.entryClass";

    static final String INSTALLED_APK_FILENAME = "plugin.apk";
    static final String CACHE_FILENAME = ".installed.properties";
    static final String CACHE_KEY_ENTRY_CLASS = "entryClass";

    private final Context context;

    public PluginInstaller(Context context) {
        this.context = context.getApplicationContext();
    }

    public File pluginsDir() {
        return new File(context.getFilesDir(), PLUGINS_DIR_NAME);
    }

    /** Instala cada `.apk` suelto encontrado en la raíz del directorio de plugins. */
    public void installNewArchives() {
        File pluginsDir = pluginsDir();
        if (!pluginsDir.exists() && !pluginsDir.mkdirs()) {
            Log.e(TAG, "Could not create plugins directory: " + pluginsDir);
            return;
        }

        File[] files = pluginsDir.listFiles();
        if (files == null) {
            return;
        }
        for (File file : files) {
            if (file.isFile() && file.getName().endsWith(".apk")) {
                installArchive(file);
            }
        }
    }

    private void installArchive(File apkFile) {
        String entryClass = readEntryClass(apkFile);
        if (entryClass == null) {
            Log.w(TAG, "Skipping invalid plugin archive (missing entryClass metadata): " + apkFile.getName());
            return;
        }

        File pluginsDir = pluginsDir();
        File staging = new File(pluginsDir, STAGING_PREFIX + UUID.randomUUID());

        try {
            if (!staging.mkdirs()) {
                Log.e(TAG, "Could not create staging directory for " + apkFile.getName());
                return;
            }

            File stagedApk = new File(staging, INSTALLED_APK_FILENAME);
            copyFile(apkFile, stagedApk);
            if (!stagedApk.setReadOnly()) {
                Log.w(TAG, "Could not mark plugin apk read-only: " + stagedApk);
            }

            writeCache(staging, entryClass);

            File target = new File(pluginsDir, stripApkExtension(apkFile.getName()));
            if (target.exists()) {
                // Reinstalación con el mismo nombre: pisa la instalación anterior.
                deleteRecursively(target);
            }

            if (!staging.renameTo(target)) {
                Log.e(TAG, "Could not move staged plugin into place: " + target.getName());
                deleteRecursively(staging);
                return;
            }

            if (!apkFile.delete()) {
                Log.w(TAG, "Installed plugin but could not delete original archive: " + apkFile);
            }

            Log.i(TAG, "Installed plugin archive: " + target.getName());
        } catch (Exception e) {
            Log.e(TAG, "Error installing plugin archive: " + apkFile.getName(), e);
            deleteRecursively(staging);
        }
    }

    @Nullable
    private String readEntryClass(File apkFile) {
        try {
            PackageManager pm = context.getPackageManager();
            PackageInfo info = pm.getPackageArchiveInfo(apkFile.getAbsolutePath(), PackageManager.GET_META_DATA);
            if (info == null || info.applicationInfo == null || info.applicationInfo.metaData == null) {
                return null;
            }
            return info.applicationInfo.metaData.getString(META_DATA_ENTRY_CLASS);
        } catch (Exception e) {
            Log.w(TAG, "Could not read plugin archive metadata: " + apkFile.getName(), e);
            return null;
        }
    }

    private void writeCache(File directory, String entryClass) throws IOException {
        Properties props = new Properties();
        props.setProperty(CACHE_KEY_ENTRY_CLASS, entryClass);
        try (OutputStream out = new FileOutputStream(new File(directory, CACHE_FILENAME))) {
            props.store(out, null);
        }
    }

    private void copyFile(File source, File dest) throws IOException {
        try (InputStream in = new FileInputStream(source); OutputStream out = new FileOutputStream(dest)) {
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

    private String stripApkExtension(String filename) {
        return filename.substring(0, filename.length() - ".apk".length());
    }
}
