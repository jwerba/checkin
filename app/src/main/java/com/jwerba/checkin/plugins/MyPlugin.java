package com.jwerba.checkin.plugins;

import com.jwerba.checkin.extensions.plugins.BasePlugin;
import com.jwerba.checkin.extensions.plugins.PluginManifest;

public class MyPlugin extends BasePlugin {
    @Override
    protected PluginManifest createManifest() {
        PluginManifest manifest = new PluginManifest(
                "mi-plugin-id",  // ID único
                "Mi Plugin",      // Nombre
                "1.0.0"          // Versión
        );
        manifest.setDescription("Descripción del plugin");
        manifest.setAuthor("Tu Nombre");
        return manifest;
    }
}
