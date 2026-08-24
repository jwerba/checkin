package com.jwerba.checkin.extensions.plugins;

import java.util.ArrayList;
import java.util.List;

// specs/006-plugin-loading/ T007: stub de COMPILACIÓN — ver Plugin.java para la
// explicación de por qué esta copia es segura en runtime.
public class PluginManifest {
    private String id;
    private String name;
    private String version;
    private String description;
    private String author;
    private List<String> requiredPermissions;
    private PluginConfigSchema configSchema;

    public PluginManifest() {
        this.requiredPermissions = new ArrayList<>();
    }

    public PluginManifest(String id, String name, String version) {
        this();
        this.id = id;
        this.name = name;
        this.version = version;
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getVersion() {
        return version;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getAuthor() {
        return author;
    }

    public void setAuthor(String author) {
        this.author = author;
    }

    public List<String> getRequiredPermissions() {
        return requiredPermissions;
    }

    public void setRequiredPermissions(List<String> requiredPermissions) {
        this.requiredPermissions = requiredPermissions;
    }

    public PluginConfigSchema getConfigSchema() {
        return configSchema;
    }

    public void setConfigSchema(PluginConfigSchema configSchema) {
        this.configSchema = configSchema;
    }
}
