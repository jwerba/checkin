package com.jwerba.checkin.plugins.geodetection;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import androidx.core.app.NotificationManagerCompat;

import com.jwerba.checkin.extensions.plugins.PluginManager;

import java.time.LocalDate;

/**
 * Recibe la acción "Sí, confirmo" de la notificación de {@link GeoNotifier} — marca el
 * día, escribe el historial, y cancela la notificación. specs/010-geolocation-plugin/
 * research.md #4.
 */
public class GeoConfirmationReceiver extends BroadcastReceiver {

    static final String EXTRA_DATE = "date";
    static final String EXTRA_DAY_TYPE_ID = "dayTypeId";

    static Intent buildIntent(Context context, LocalDate date, String dayTypeId) {
        Intent intent = new Intent(context, GeoConfirmationReceiver.class);
        intent.putExtra(EXTRA_DATE, date.toString());
        intent.putExtra(EXTRA_DAY_TYPE_ID, dayTypeId);
        return intent;
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        String dateExtra = intent.getStringExtra(EXTRA_DATE);
        String dayTypeId = intent.getStringExtra(EXTRA_DAY_TYPE_ID);
        NotificationManagerCompat.from(context).cancel(GeoNotifier.NOTIFICATION_ID);
        if (dateExtra == null || dayTypeId == null) {
            return;
        }
        GeoDetectionPlugin plugin =
                (GeoDetectionPlugin) PluginManager.getInstance(context).getPlugin(GeoDetectionPlugin.ID);
        if (plugin != null) {
            plugin.markDay(LocalDate.parse(dateExtra), dayTypeId);
        }
    }
}
