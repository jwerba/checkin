package com.jwerba.checkin.plugins.geodetection;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

import com.jwerba.checkin.R;

import java.time.LocalDate;
import java.util.Locale;

/**
 * Notificación accionable de confirmación de presencia — construida directo con
 * {@code NotificationCompat}/{@code NotificationManagerCompat} (API de plataforma), no con
 * {@code helpers.CustomNotificationBuilder} del core (specs/010-geolocation-plugin/
 * research.md #4 — un plugin no depende de helpers internos de la app anfitriona). Un solo
 * ID fijo: FR-012 garantiza que nunca hay más de una confirmación pendiente a la vez, y
 * FR-010 pide que reintentar la reemplace en vez de apilar una nueva.
 */
final class GeoNotifier {

    static final int NOTIFICATION_ID = 4271;
    private static final String CHANNEL_ID = "geo_detection_confirm";

    private GeoNotifier() {
    }

    static void show(Context context, GeofencePayload geofence, LocalDate date, String dayTypeId) {
        ensureChannel(context);

        String label = geofence.name != null && !geofence.name.trim().isEmpty()
                ? geofence.name
                : String.format(Locale.US, "%.5f, %.5f · %.0f m", geofence.lat, geofence.lng, geofence.radiusMeters);

        Intent confirmIntent = GeoConfirmationReceiver.buildIntent(context, date, dayTypeId);
        PendingIntent confirmPendingIntent = PendingIntent.getBroadcast(context, 0, confirmIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(context.getString(R.string.geo_confirmation_notification_title, label))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .addAction(0, context.getString(R.string.geo_confirmation_notification_action), confirmPendingIntent);

        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, builder.build());
    }

    private static void ensureChannel(Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return;
        }
        NotificationChannel channel = new NotificationChannel(
                CHANNEL_ID, context.getString(R.string.geo_confirmation_channel_name), NotificationManager.IMPORTANCE_HIGH);
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        manager.createNotificationChannel(channel);
    }
}
