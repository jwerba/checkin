package com.jwerba.checkin.extensions.plugins;

public abstract class BasePlugin implements Plugin {

    PluginContext pluginContext;
    PluginManifest pluginManifest;

    @Override
    public String getId() {
        return "";
    }

    @Override
    public String getName() {
        return "";
    }

    @Override
    public String getVersion() {
        return "";
    }

    @Override
    public void initialize(PluginContext context) {
        this.pluginContext =  context;
        this.pluginManifest = createManifest();
    }

    @Override
    public void onEnable() {

    }

    @Override
    public void onDisable() {

    }

    @Override
    public boolean isEnabled() {
        return false;
    }

    @Override
    public PluginManifest getManifest() {
        return this.pluginManifest;
    }

    protected abstract PluginManifest createManifest();
}
