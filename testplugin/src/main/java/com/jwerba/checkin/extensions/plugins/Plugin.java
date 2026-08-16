package com.jwerba.checkin.extensions.plugins;

// specs/006-plugin-loading/ T007: stub de COMPILACIÓN, no la interfaz real de
// :app. Idéntica en forma a app/src/main/java/com/jwerba/checkin/extensions/plugins/Plugin.java
// a propósito (debe ser type-compatible), pero es una copia porque este módulo
// no depende de :app. En runtime, DexClassLoader resuelve este nombre de clase
// contra el classloader padre (la app real) ANTES de mirar este .dex —
// delegación parent-first estándar de Java/Android — así que esta copia queda
// completamente shadowed/no usada una vez cargado el plugin dentro de la app.
public interface Plugin {
    String getId();

    String getName();

    String getVersion();

    void initialize(PluginContext context);

    void onEnable();

    void onDisable();

    boolean isEnabled();

    PluginManifest getManifest();
}
