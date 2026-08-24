package com.jwerba.checkin.extensions.plugins;

import java.util.ArrayList;
import java.util.List;

/**
 * Manifiesto que contiene metadatos del plugin
 */
public class PluginManifest {
    private String id;
    private String name;
    private String version;
    private String description;
    private String author;
    private List<String> requiredPermissions;

    private List<ActivityDeclaration> activities;
    private List<ServiceDeclaration> services;

    /**
     * specs/008-plugin-ui-extensions/: esquema de configuración para un
     * plugin externo (no puede traer su propia Activity — ver
     * contracts/plugin-ui-contract.md). {@code null} si el plugin no
     * declara ninguna configuración por este camino (puede tener
     * {@link #activities} en su lugar, o ninguna de las dos).
     */
    private PluginConfigSchema configSchema;

    public PluginManifest() {
        this.requiredPermissions = new ArrayList<>();
        this.activities = new ArrayList<>();
        this.services = new ArrayList<>();
    }

    public PluginManifest(String id, String name, String version) {
        this();
        this.id = id;
        this.name = name;
        this.version = version;
    }

    // Getters y Setters
    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getVersion() {
        return version;
    }

    public void setVersion(String version) {
        this.version = version;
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


    public List<ActivityDeclaration> getActivities() {
        return activities;
    }

    public void setActivities(List<ActivityDeclaration> activities) {
        this.activities = activities;
    }

    public List<ServiceDeclaration> getServices() {
        return services;
    }

    public void setServices(List<ServiceDeclaration> services) {
        this.services = services;
    }

    public PluginConfigSchema getConfigSchema() {
        return configSchema;
    }

    public void setConfigSchema(PluginConfigSchema configSchema) {
        this.configSchema = configSchema;
    }

    // Clases internas para declaraciones

    public static class ActivityDeclaration {
        private String id;
        private String className;
        private String title;
        private int iconRes;

        public ActivityDeclaration() {
        }

        public ActivityDeclaration(String id, String className, String title, int iconRes) {
            this.id = id;
            this.className = className;
            this.title = title;
            this.iconRes = iconRes;
        }

        public String getId() {
            return id;
        }

        public void setId(String id) {
            this.id = id;
        }

        public String getClassName() {
            return className;
        }

        public void setClassName(String className) {
            this.className = className;
        }

        public String getTitle() {
            return title;
        }

        public void setTitle(String title) {
            this.title = title;
        }

        public int getIconRes() {
            return iconRes;
        }

        public void setIconRes(int iconRes) {
            this.iconRes = iconRes;
        }
    }

    public static class ServiceDeclaration {
        private String id;
        private String className;

        public ServiceDeclaration() {
        }

        public ServiceDeclaration(String id, String className) {
            this.id = id;
            this.className = className;
        }

        public String getId() {
            return id;
        }

        public void setId(String id) {
            this.id = id;
        }

        public String getClassName() {
            return className;
        }

        public void setClassName(String className) {
            this.className = className;
        }
    }
}
