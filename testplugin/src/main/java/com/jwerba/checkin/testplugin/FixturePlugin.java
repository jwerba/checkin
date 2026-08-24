package com.jwerba.checkin.testplugin;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.widget.TextView;

import com.jwerba.checkin.extensions.plugins.BasePlugin;
import com.jwerba.checkin.extensions.plugins.PluginConfigField;
import com.jwerba.checkin.extensions.plugins.PluginConfigSchema;
import com.jwerba.checkin.extensions.plugins.PluginManifest;

import java.time.LocalDate;
import java.util.Arrays;

/**
 * specs/006-plugin-loading/ T007: plugin de prueba real, empaquetado como .apk
 * (ver contracts/plugin-package-format.md), usado por los tests instrumentados
 * de PluginInstaller/ExternalPluginLoader. Declara un permiso de ejemplo para
 * ejercitar FR-009/SC-005.
 *
 * specs/008-plugin-ui-extensions/ User Story 4: además declara un
 * {@code configSchema} de ejemplo (no puede traer su propia Activity — es
 * un plugin externo) para verificar end-to-end que la pantalla genérica de
 * configuración funciona con un plugin real cargado por reflection.
 */
public class FixturePlugin extends BasePlugin {
    @Override
    protected PluginManifest createManifest() {
        PluginManifest manifest = new PluginManifest("fixture-plugin-id", "Fixture Plugin", "1.0.0");
        manifest.setRequiredPermissions(Arrays.asList("fixture.permission.EXAMPLE"));
        manifest.setConfigSchema(new PluginConfigSchema()
                .addField(new PluginConfigField("label", "Etiqueta", PluginConfigField.Type.TEXT))
                .addField(new PluginConfigField("threshold", "Umbral", PluginConfigField.Type.NUMBER))
                .addField(new PluginConfigField("defaultType", "Tipo de día por defecto", PluginConfigField.Type.DAY_TYPE)));
        return manifest;
    }

    /**
     * specs/008-plugin-ui-extensions/ User Story 5: ejemplo deliberadamente
     * simple (sin persistencia propia) — el objetivo de este plugin es
     * probar que el MISMO mecanismo de badge/tarjeta de un plugin interno
     * (spec 007's MyPlugin) funciona igual para uno externo, sin código
     * nuevo en el core (research.md #4).
     */
    @Override
    public Drawable getCalendarBadge(LocalDate date) {
        if (!date.equals(LocalDate.now())) {
            return null;
        }
        GradientDrawable badge = new GradientDrawable();
        badge.setShape(GradientDrawable.OVAL);
        badge.setColor(0xFF1E88E5);
        badge.setSize(16, 16);
        return badge;
    }

    @Override
    public View getHomeCardView(Context context) {
        TextView card = new TextView(context);
        card.setText("Fixture Plugin");
        return card;
    }
}
