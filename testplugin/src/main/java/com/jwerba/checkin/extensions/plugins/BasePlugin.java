package com.jwerba.checkin.extensions.plugins;

// specs/006-plugin-loading/ T007: stub de COMPILACIÓN — ver Plugin.java para la
// explicación de por qué esta copia es segura (shadowed en runtime por la
// clase real de la app vía delegación parent-first de DexClassLoader).
public abstract class BasePlugin implements Plugin {

    PluginContext pluginContext;
    PluginManifest pluginManifest;
    private boolean enabled;

    @Override
    public String getId() {
        return pluginManifest != null ? pluginManifest.getId() : "";
    }

    @Override
    public String getName() {
        return pluginManifest != null ? pluginManifest.getName() : "";
    }

    @Override
    public String getVersion() {
        return pluginManifest != null ? pluginManifest.getVersion() : "";
    }

    @Override
    public void initialize(PluginContext context) {
        this.pluginContext = context;
        this.pluginManifest = createManifest();
    }

    @Override
    public void onEnable() {
        this.enabled = true;
    }

    @Override
    public void onDisable() {
        this.enabled = false;
    }

    @Override
    public boolean isEnabled() {
        return enabled;
    }

    @Override
    public PluginManifest getManifest() {
        return this.pluginManifest;
    }

    protected abstract PluginManifest createManifest();
}
