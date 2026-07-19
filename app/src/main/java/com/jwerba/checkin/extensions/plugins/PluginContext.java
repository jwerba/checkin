package com.jwerba.checkin.extensions.plugins;

import android.content.Context;
import com.jwerba.checkin.storage.DataManager;

/**
 * Implementación concreta del contexto de plugin
 */
public class PluginContext {
    private final Context applicationContext;
    private final PluginManager pluginManager;

    public PluginContext(Context applicationContext, PluginManager pluginManager) {
        this.applicationContext = applicationContext;
        this.pluginManager = pluginManager;
    }

    public Context getApplicationContext() {
        return applicationContext;
    }

    public PluginManager getPluginManager() {
        return pluginManager;
    }

    public DataManager getDataManager() {
        return DataManager.getInstance(applicationContext);
    }
}
