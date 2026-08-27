package com.jwerba.checkin.extensions.plugins.detection;

import android.content.Context;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.work.Data;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import com.jwerba.checkin.extensions.plugins.Plugin;
import com.jwerba.checkin.extensions.plugins.PluginManager;

/**
 * Worker genérico y reutilizable por cualquier plugin de detección — no
 * pertenece a ningún plugin en particular (specs/009-detection-plugin-base/,
 * research.md #3, #8): WorkManager solo resuelve {@code Worker}s compilados
 * en el APK base, misma restricción de plataforma que ya bloqueaba que un
 * plugin externo trajera su propia {@code Activity} (spec 006/008). Vive en
 * este sub-paquete ({@code extensions.plugins.detection}), no en
 * {@code extensions.plugins} — es parte del sub-framework de detección, no
 * del SDK universal (specs/010-geolocation-plugin/, corrección
 * post-implementación).
 */
public class DetectionPluginWorker extends Worker {

    private static final String TAG = "DetectionPluginWorker";
    static final String KEY_PLUGIN_ID = "pluginId";
    private static final String WORK_NAME_PREFIX = "detection-plugin-";

    public DetectionPluginWorker(@NonNull Context context, @NonNull WorkerParameters params) {
        super(context, params);
    }

    public static String workName(String pluginId) {
        return WORK_NAME_PREFIX + pluginId;
    }

    @NonNull
    @Override
    public Result doWork() {
        String pluginId = getInputData().getString(KEY_PLUGIN_ID);
        Log.i(TAG, "doWork() start, pluginId=" + pluginId);
        if (pluginId == null) {
            return Result.success();
        }
        Plugin plugin = PluginManager.getInstance(getApplicationContext()).getPlugin(pluginId);
        Log.i(TAG, "resolved plugin=" + plugin + " isDetectionCapable=" + (plugin instanceof DetectionCapable));
        if (!(plugin instanceof DetectionCapable)) {
            // Plugin desinstalado/deshabilitado desde que se programó este
            // chequeo, o ya no implementa DetectionCapable — no hay ningún
            // trabajo pendiente que hacer, no es un error (research.md #3).
            return Result.success();
        }
        try {
            ((DetectionCapable) plugin).checkPresence();
        } catch (RuntimeException e) {
            // Una excepción acá quedaba silenciada por completo antes de este
            // fix: WorkManager la atrapaba, marcaba el work como fallido, y
            // reintentaba con backoff sin ningún log visible — el chequeo de
            // este plugin podía no correr nunca sin que nada lo indicara.
            Log.e(TAG, "checkPresence() falló para el plugin " + pluginId, e);
        }
        return Result.success();
    }

    public static Data inputData(String pluginId) {
        return new Data.Builder().putString(KEY_PLUGIN_ID, pluginId).build();
    }
}
