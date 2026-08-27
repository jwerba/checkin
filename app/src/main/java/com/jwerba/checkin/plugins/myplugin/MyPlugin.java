package com.jwerba.checkin.plugins.myplugin;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.widget.TextView;

import com.jwerba.checkin.R;
import com.jwerba.checkin.extensions.plugins.BasePlugin;
import com.jwerba.checkin.extensions.plugins.PluginDataRecord;
import com.jwerba.checkin.extensions.plugins.PluginManifest;

import java.time.LocalDate;
import java.util.Collections;
import java.util.List;

public class MyPlugin extends BasePlugin {

    public static final String ID = "mi-plugin-id";
    private static final String BADGE_RECORD_TYPE = "example-badge";

    @Override
    protected PluginManifest createManifest() {
        PluginManifest manifest = new PluginManifest(
                ID,
                "Mi Plugin",      // Nombre
                "1.0.0"          // Versión
        );
        manifest.setDescription("Descripción del plugin");
        manifest.setAuthor("Tu Nombre");
        // specs/008-plugin-ui-extensions/ User Story 1: fila clickeable en
        // el drawer, abre MyPluginConfigActivity.
        manifest.setActivities(Collections.singletonList(new PluginManifest.ActivityDeclaration(
                "config",
                "com.jwerba.checkin.plugins.myplugin.MyPluginConfigActivity",
                "Mi Plugin",
                R.drawable.ic_menu_manage)));
        return manifest;
    }

    /**
     * specs/008-plugin-ui-extensions/ User Story 2, research.md #12: ejemplo
     * end-to-end del patrón "persistir vos mismo, consultar cuando te
     * pregunten" — marca el día de hoy en PluginData al habilitarse (en
     * lugar de guardar en un campo en memoria, que se perdería en el
     * próximo reinicio) y dispara un redibujado.
     */
    @Override
    public void onEnable() {
        super.onEnable();
        LocalDate today = LocalDate.now();
        getPluginContext().getPluginData().put(BADGE_RECORD_TYPE, today.toString(), today, "detected");
        getPluginContext().invalidateCalendarBadges();
    }

    @Override
    public Drawable getCalendarBadge(LocalDate date) {
        List<PluginDataRecord> records = getPluginContext().getPluginData().getByDate(date);
        for (PluginDataRecord record : records) {
            if (record.recordType.equals(BADGE_RECORD_TYPE)) {
                return buildBadgeDrawable();
            }
        }
        return null;
    }

    /** specs/008-plugin-ui-extensions/ User Story 3: tarjeta de ejemplo, sin más contenido que confirmar el mecanismo. */
    @Override
    public View getHomeCardView(Context context) {
        TextView card = new TextView(context);
        card.setText("Mi Plugin");
        card.setBackgroundResource(R.drawable.bg_stat_tile);
        card.setTextColor(androidx.core.content.ContextCompat.getColor(context, R.color.on_surface));
        int paddingPx = Math.round(16 * context.getResources().getDisplayMetrics().density);
        card.setPadding(paddingPx, paddingPx, paddingPx, paddingPx);
        return card;
    }

    private Drawable buildBadgeDrawable() {
        GradientDrawable badge = new GradientDrawable();
        badge.setShape(GradientDrawable.OVAL);
        badge.setColor(0xFFE53935); // rojo simple — solo para verificar que el mecanismo funciona
        badge.setSize(16, 16);
        return badge;
    }
}
