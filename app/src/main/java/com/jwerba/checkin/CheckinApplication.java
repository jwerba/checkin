package com.jwerba.checkin;

import android.app.Application;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.lifecycle.DefaultLifecycleObserver;
import androidx.lifecycle.LifecycleOwner;
import androidx.lifecycle.ProcessLifecycleOwner;

import com.jwerba.checkin.extensions.plugins.ExternalPluginLoader;
import com.jwerba.checkin.extensions.plugins.PluginManager;
import com.jwerba.checkin.plugins.geodetection.GeoDetectionPlugin;
import com.jwerba.checkin.plugins.myplugin.MyPlugin;

import dagger.hilt.android.HiltAndroidApp;

@HiltAndroidApp
public class CheckinApplication extends Application {

    private static final String TAG = "CheckinApplication";

    @Override
    public void onCreate() {
        super.onCreate();
        // specs/007-plugin-lifecycle-events/ FR-004, research.md #3:
        // ProcessLifecycleOwner da un único par de eventos a nivel de toda
        // la app (no por Activity) — ON_START/ON_STOP mapean a
        // primer/segundo plano real, ignorando la navegación interna entre
        // Activities de la propia app.
        ProcessLifecycleOwner.get().getLifecycle().addObserver(new DefaultLifecycleObserver() {
            @Override
            public void onStart(@NonNull LifecycleOwner owner) {
                PluginManager.getInstance(CheckinApplication.this).notifyAppForegrounded();
            }

            @Override
            public void onStop(@NonNull LifecycleOwner owner) {
                PluginManager.getInstance(CheckinApplication.this).notifyAppBackgrounded();
            }
        });
        loadPlugins();
    }

    /**
     * Registrado acá (no en {@code MainActivity.onCreate()}, donde vivía hasta
     * specs/010-geolocation-plugin/) porque {@code PluginManager} es un singleton puramente
     * en memoria, sin persistencia propia: cada proceso nuevo arranca sin ningún plugin
     * registrado. Si el registro sólo ocurriera en {@code MainActivity}, un chequeo
     * periódico de {@code DetectionPluginWorker} disparado por WorkManager en un proceso
     * que Android mató y volvió a levantar (algo normal y frecuente en Android, no hace
     * falta que el usuario "cierre" la app) encontraría {@code PluginManager} vacío y no
     * detectaría nada, en silencio — exactamente el bug real reportado ("si no tengo
     * abierta la app no funciona la geodetección"). {@code Application#onCreate()} corre
     * garantizado en todo arranque de proceso, sea por abrir la app o porque WorkManager
     * necesitó el proceso solo para correr un Worker.
     */
    private void loadPlugins() {
        PluginManager pluginManager = PluginManager.getInstance(this);
        pluginManager.registerPlugin(new MyPlugin());
        pluginManager.registerPlugin(new GeoDetectionPlugin());
        new ExternalPluginLoader(this, pluginManager).loadAll();
        Log.i(TAG, "Plugins loaded: " + pluginManager.getAllPlugins().size());
    }
}
