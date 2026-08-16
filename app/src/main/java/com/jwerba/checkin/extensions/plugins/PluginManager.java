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
     * Registra un plugin programáticamente (o externo, vía ExternalPluginLoader).
     *
     * initialize() corre ANTES del chequeo de duplicados — antes de este fix,
     * getId() se consultaba antes de initialize(), un orden que ya era
     * inconsistente incluso antes del bug de BasePlugin (el id nunca podía ser
     * confiable en ese punto). Ver specs/006-plugin-loading/research.md #6.
     *
     * Una excepción durante initialize()/onEnable() de un plugin individual
     * queda aislada acá (FR-008): ese plugin no se registra, pero no se
     * propaga al llamador, así que el resto del proceso de carga (interno o
     * externo) puede seguir con los demás plugins.
     */
    public void registerPlugin(Plugin plugin) {
        try {
            PluginContext pluginContext = new PluginContext(context, this);
            plugin.initialize(pluginContext);

            if (loadedPlugins.containsKey(plugin.getId())) {
                Log.w(TAG, "Plugin already registered: " + plugin.getId());
                return;
            }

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