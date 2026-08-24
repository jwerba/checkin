package com.jwerba.checkin.extensions.plugins;

/**
 * Un campo de configuración declarado por un plugin externo — renderizado
 * por {@code PluginConfigActivity} (specs/008-plugin-ui-extensions/), ya
 * que un plugin externo no puede traer su propia Activity (ver
 * contracts/plugin-ui-contract.md).
 */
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
