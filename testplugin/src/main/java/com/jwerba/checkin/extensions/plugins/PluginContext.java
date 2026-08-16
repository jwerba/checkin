package com.jwerba.checkin.extensions.plugins;

import android.content.Context;

// specs/006-plugin-loading/ T007: stub MÍNIMO de COMPILACIÓN — deliberadamente
// no tiene getDataManager()/getApplicationContext()/getPluginManager() (la
// versión real depende de com.jwerba.checkin.storage.DataManager, que
// arrastraría Room/CheckinDatabase — innecesario acá, ya que
// BasePlugin.initialize() solo guarda esta referencia, nunca llama ningún
// método de ella). Shadowed en runtime por la clase real de la app (ver
// Plugin.java).
public class PluginContext {
    public PluginContext(Context applicationContext, PluginManager pluginManager) {
    }
}
