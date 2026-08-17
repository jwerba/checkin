package com.jwerba.checkin;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.DefaultLifecycleObserver;
import androidx.lifecycle.LifecycleOwner;
import androidx.lifecycle.ProcessLifecycleOwner;

import com.jwerba.checkin.extensions.plugins.PluginManager;

import dagger.hilt.android.HiltAndroidApp;

@HiltAndroidApp
public class CheckinApplication extends Application {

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
    }
}
