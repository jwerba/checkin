package com.jwerba.checkin.testplugin;

import com.jwerba.checkin.extensions.plugins.BasePlugin;
import com.jwerba.checkin.extensions.plugins.PluginManifest;

import java.util.Arrays;

/**
 * specs/006-plugin-loading/ T007: plugin de prueba real, empaquetado como .apk
 * (ver contracts/plugin-package-format.md), usado por los tests instrumentados
 * de PluginInstaller/ExternalPluginLoader. Declara un permiso de ejemplo para
 * ejercitar FR-009/SC-005.
 */
public class FixturePlugin extends BasePlugin {
    @Override
    protected PluginManifest createManifest() {
        PluginManifest manifest = new PluginManifest("fixture-plugin-id", "Fixture Plugin", "1.0.0");
        manifest.setRequiredPermissions(Arrays.asList("fixture.permission.EXAMPLE"));
        return manifest;
    }
}
