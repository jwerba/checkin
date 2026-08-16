package com.jwerba.checkin.extensions.plugins;

public abstract class BasePlugin implements Plugin {

    PluginContext pluginContext;
    PluginManifest pluginManifest;
    private boolean enabled;

    /**
     * "" only if {@link #initialize} hasn't run yet — that's a real transitional
     * state, not a bug (see specs/006-plugin-loading/data-model.md "BasePlugin").
     * Before this fix, these three getters always returned "", making every
     * plugin collide under the same "" key in PluginManager.
     */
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
        this.pluginContext =  context;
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
