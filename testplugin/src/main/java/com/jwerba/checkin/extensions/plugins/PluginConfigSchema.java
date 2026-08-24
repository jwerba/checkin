package com.jwerba.checkin.extensions.plugins;

import java.util.ArrayList;
import java.util.List;

// specs/008-plugin-ui-extensions/: stub de COMPILACIÓN — ver Plugin.java
// (spec 006 T007) para la explicación de por qué esta copia es segura en
// runtime.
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
