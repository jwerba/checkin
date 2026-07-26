package com.jwerba.checkin.extensions.plugins;

/**
 * Interfaz base para todos los plugins del sistema
 */
public interface Plugin {
    /**
     * @return ID único del plugin
     */
    String getId();
    
    /**
     * @return Nombre descriptivo del plugin
     */
    String getName();
    
    /**
     * @return Versión del plugin
     */
    String getVersion();
    
    /**
     * Inicializa el plugin con el contexto proporcionado
     * @param context Contexto del plugin con acceso a servicios de la app
     */
    void initialize(PluginContext context);
    
    /**
     * Se llama cuando el plugin se habilita
     */
    void onEnable();
    
    /**
     * Se llama cuando el plugin se deshabilita
     */
    void onDisable();
    
    /**
     * @return true si el plugin está habilitado
     */
    boolean isEnabled();
    
    /**
     * @return Manifiesto del plugin con metadatos
     */
    PluginManifest getManifest();
}