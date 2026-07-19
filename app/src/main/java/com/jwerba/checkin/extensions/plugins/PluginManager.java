package com.jwerba.checkin.extensions.plugins;

import android.content.Context;
import android.util.Log;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Manager central que gestiona todos los plugins
 */
public class PluginManager {
    private static final String TAG = "PluginManager";
    private static PluginManager INSTANCE;

    private final Context context;
    private final Map<String, Plugin> loadedPlugins;

    private PluginManager(Context context) {
        this.context = context.getApplicationContext();
        this.loadedPlugins = new HashMap<>();
    }

    public static synchronized PluginManager getInstance(Context context) {
        if (INSTANCE == null) {
            INSTANCE = new PluginManager(context);
        }
        return INSTANCE;
    }

    /**
     * Registra un plugin programáticamente
     */
    public void registerPlugin(Plugin plugin) {
        try {
            if (loadedPlugins.containsKey(plugin.getId())) {
                Log.w(TAG, "Plugin already registered: " + plugin.getId());
                return;
            }

            PluginContext pluginContext = new PluginContext(context, this);
            plugin.initialize(pluginContext);
            plugin.onEnable();

            loadedPlugins.put(plugin.getId(), plugin);
            Log.i(TAG, "Plugin registered: " + plugin.getId() + " v" + plugin.getVersion());

        } catch (Exception e) {
            Log.e(TAG, "Error registering plugin: " + plugin.getId(), e);
        }
    }

    /**
     * Desregistra un plugin
     */
    public void unregisterPlugin(String pluginId) {
        Plugin plugin = loadedPlugins.get(pluginId);
        if (plugin != null) {
            plugin.onDisable();
            loadedPlugins.remove(pluginId);
            Log.i(TAG, "Plugin unregistered: " + pluginId);
        }
    }

    /**
     * Obtiene un plugin por su ID
     */
    public Plugin getPlugin(String pluginId) {
        return loadedPlugins.get(pluginId);
    }

    /**
     * Obtiene todos los plugins cargados
     */
    public List<Plugin> getAllPlugins() {
        return new ArrayList<>(loadedPlugins.values());
    }

    /**
     * Verifica si un plugin está cargado
     */
    public boolean isPluginLoaded(String pluginId) {
        return loadedPlugins.containsKey(pluginId);
    }

    /**
     * Verifica si un plugin está habilitado
     */
    public boolean isPluginEnabled(String pluginId) {
        Plugin plugin = loadedPlugins.get(pluginId);
        return plugin != null && plugin.isEnabled();
    }
}