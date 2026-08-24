package com.jwerba.checkin.extensions.plugins;

// specs/008-plugin-ui-extensions/: stub de COMPILACIÓN — ver Plugin.java
// (spec 006 T007) para la explicación de por qué esta copia es segura en
// runtime (shadowed por la clase real de la app vía delegación
// parent-first de DexClassLoader).
public class PluginConfigField {

    public enum Type {
        TEXT, NUMBER, DAY_TYPE
    }

    public final String key;
    public final String label;
    public final Type type;

    public PluginConfigField(String key, String label, Type type) {
        this.key = key;
        this.label = label;
        this.type = type;
    }
}
