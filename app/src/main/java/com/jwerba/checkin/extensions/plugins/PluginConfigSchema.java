package com.jwerba.checkin.extensions.plugins;

import java.util.ArrayList;
import java.util.List;

/**
 * Esquema de configuración de un plugin externo — lista de campos que
 * {@code PluginConfigActivity} renderiza, en el orden declarado
 * (specs/008-plugin-ui-extensions/).
 */
public class PluginConfigSchema {

    private final List<PluginConfigField> fields = new ArrayList<>();

    public PluginConfigSchema addField(PluginConfigField field) {
        fields.add(field);
        return this;
    }

    public List<PluginConfigField> getFields() {
        return fields;
    }
}
