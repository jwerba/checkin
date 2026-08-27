package com.jwerba.checkin.plugins.geodetection;

import static com.google.common.truth.Truth.assertThat;

import android.Manifest;
import android.app.NotificationManager;
import android.content.Context;
import android.os.Build;
import android.service.notification.StatusBarNotification;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.jwerba.checkin.extensions.plugins.DayTypeInfo;
import com.jwerba.checkin.extensions.plugins.PluginManager;
import com.jwerba.checkin.extensions.plugins.detection.DetectionCheckResult;
import com.jwerba.checkin.storage.DataManager;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * specs/010-geolocation-plugin/ US1/US2 — {@code GeoDetectionPlugin.evaluateLocation()}
 * end-to-end (Room/PluginData/notificaciones reales, sin mocks — mismo precedente que
 * {@code PluginUiExtensionsTest}/{@code DetectionPluginWorkerTest}, spec 008/009).
 */
@RunWith(AndroidJUnit4.class)
public class GeoDetectionPluginTest {

    private static final double GEOFENCE_LAT = -34.9011;
    private static final double GEOFENCE_LNG = -56.1645;
    private static final double GEOFENCE_RADIUS = 100.0;

    private final Context context = ApplicationProvider.getApplicationContext();
    private final PluginManager pluginManager = PluginManager.getInstance(context);
    private final NotificationManager notificationManager =
            (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
    private GeoDetectionPlugin plugin;
    private String geofenceId;
    private String dayTypeId;
    /**
     * Solo true en los tests que efectivamente escriben algo en "hoy" (marcan el día o
     * escriben historial) — evita que {@link #tearDown()} borre una marca/historial real
     * del dispositivo cuando el test en cuestión nunca tocó la fecha de hoy (bug real
     * encontrado: corriendo connectedAndroidTest sobre un dispositivo con uso real, esto
     * borró la marca "Office" y el historial de detección reales del usuario).
     */
    private boolean touchedToday;

    @Before
    public void setUp() {
        grantPostNotificationsIfNeeded();
        plugin = new GeoDetectionPlugin();
        pluginManager.registerPlugin(plugin);
        cancelPendingConfirmation();

        geofenceId = UUID.randomUUID().toString();
        GeofencePayload geofence = new GeofencePayload(
                geofenceId, "Oficina de prueba", GEOFENCE_LAT, GEOFENCE_LNG, GEOFENCE_RADIUS);
        plugin.getGeofenceStore().put(GeoDetectionPlugin.RECORD_TYPE_GEOFENCE, geofenceId, null, geofence.toJson());

        List<DayTypeInfo> dayTypes = plugin.getAvailableDayTypes();
        dayTypeId = dayTypes.isEmpty() ? null : dayTypes.get(0).stableId;
    }

    /**
     * `connectedAndroidTest` reinstala la app en cada corrida (sin permisos runtime
     * otorgados) — sin esto, las notificaciones no se muestran (`NotificationManagerCompat`
     * las descarta en silencio sin este permiso, API 33+) y los asserts de
     * {@link #hasActiveConfirmationNotification()} fallarían pese a que el código de
     * producción es correcto.
     */
    private void grantPostNotificationsIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            InstrumentationRegistry.getInstrumentation().getUiAutomation()
                    .grantRuntimePermission(context.getPackageName(), Manifest.permission.POST_NOTIFICATIONS);
        }
    }

    @After
    public void tearDown() {
        plugin.getGeofenceStore().remove(GeoDetectionPlugin.RECORD_TYPE_GEOFENCE, geofenceId);
        if (touchedToday) {
            // Tests que confirman/marcan automáticamente dejan "hoy" marcado en el
            // calendario real (Room, sin mocks) — se limpia para no ensuciar el
            // dispositivo entre corridas. Acotado a los tests que realmente
            // escribieron algo en "hoy" (ver javadoc de touchedToday).
            LocalDate today = LocalDate.now();
            plugin.getGeofenceStore().remove(GeoDetectionPlugin.RECORD_TYPE_HISTORY, today.toString());
            DataManager.getInstance(context).clear(today);
        }
        cancelPendingConfirmation();
        pluginManager.unregisterPlugin(GeoDetectionPlugin.ID);
    }

    private void cancelPendingConfirmation() {
        notificationManager.cancel(GeoNotifier.NOTIFICATION_ID);
    }

    /**
     * {@code NotificationManagerCompat.notify()} no garantiza que la notificación ya esté
     * visible vía {@code getActiveNotifications()} en el instante en que retorna — bug real
     * encontrado corriendo este test aislado (fallaba 100% de las veces fuera de la suite
     * completa): un solo chequeo inmediato es una carrera. Reintenta con un timeout corto
     * en vez de asumir que el post es instantáneo.
     */
    private boolean hasActiveConfirmationNotification() {
        long deadline = System.currentTimeMillis() + 2000;
        while (true) {
            for (StatusBarNotification notification : notificationManager.getActiveNotifications()) {
                if (notification.getId() == GeoNotifier.NOTIFICATION_ID) {
                    return true;
                }
            }
            if (System.currentTimeMillis() >= deadline) {
                return false;
            }
            try {
                Thread.sleep(50);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return false;
            }
        }
    }

    /** FR-015. */
    @Test
    public void evaluateLocation_noDayTypeConfigured_doesNothing() {
        plugin.setConfiguredDayTypeId(null);

        DetectionCheckResult result = plugin.evaluateLocation(GEOFENCE_LAT, GEOFENCE_LNG);

        assertThat(result.detected).isFalse();
        assertThat(hasActiveConfirmationNotification()).isFalse();
        assertThat(plugin.hasHistoryForToday()).isFalse();
    }

    /** US1, acceptance scenario 1/2 (parte 1: la notificación aparece, el día no se marca todavía). */
    @Test
    public void evaluateLocation_confirmMode_matchingGeofence_showsNotificationWithoutMarking() {
        assumeDayTypeAvailable();
        plugin.setConfiguredDayTypeId(dayTypeId);
        plugin.setConfirmModeEnabled(true);

        DetectionCheckResult result = plugin.evaluateLocation(GEOFENCE_LAT, GEOFENCE_LNG);

        assertThat(result.detected).isTrue();
        assertThat(hasActiveConfirmationNotification()).isTrue();
        assertThat(plugin.hasHistoryForToday()).isFalse();
    }

    /** US1, acceptance scenario 2 (parte 2: confirmar la notificación marca el día). */
    @Test
    public void confirmingNotification_marksDayAndWritesHistory() {
        assumeDayTypeAvailable();
        plugin.setConfiguredDayTypeId(dayTypeId);
        plugin.setConfirmModeEnabled(true);
        plugin.evaluateLocation(GEOFENCE_LAT, GEOFENCE_LNG);
        assertThat(hasActiveConfirmationNotification()).isTrue();

        new GeoConfirmationReceiver().onReceive(context,
                GeoConfirmationReceiver.buildIntent(context, LocalDate.now(), dayTypeId));
        touchedToday = true;

        assertThat(plugin.hasHistoryForToday()).isTrue();
        assertThat(hasActiveConfirmationNotification()).isFalse();
    }

    /** US1, acceptance scenario 3: ya confirmado hoy → no se vuelve a notificar. */
    @Test
    public void evaluateLocation_alreadyHandledToday_doesNotNotifyAgain() {
        assumeDayTypeAvailable();
        plugin.setConfiguredDayTypeId(dayTypeId);
        plugin.setConfirmModeEnabled(true);
        plugin.writeHistory(LocalDate.now(), dayTypeId);
        touchedToday = true;

        DetectionCheckResult result = plugin.evaluateLocation(GEOFENCE_LAT, GEOFENCE_LNG);

        assertThat(result.detected).isFalse();
        assertThat(hasActiveConfirmationNotification()).isFalse();
    }

    /** US2, acceptance scenario 1/2: modo automático marca directo, sin notificación. */
    @Test
    public void evaluateLocation_autoMode_matchingGeofence_marksDirectlyNoNotification() {
        assumeDayTypeAvailable();
        plugin.setConfiguredDayTypeId(dayTypeId);
        plugin.setConfirmModeEnabled(false);

        DetectionCheckResult result = plugin.evaluateLocation(GEOFENCE_LAT, GEOFENCE_LNG);
        touchedToday = true;

        assertThat(result.detected).isTrue();
        assertThat(plugin.hasHistoryForToday()).isTrue();
        assertThat(hasActiveConfirmationNotification()).isFalse();
    }

    /** US3, acceptance scenario 1/2: la configuración persiste entre instancias (simula un reinicio). */
    @Test
    public void configuration_survivesNewPluginInstance() {
        assumeDayTypeAvailable();
        plugin.setConfiguredDayTypeId(dayTypeId);
        plugin.setConfirmModeEnabled(false);

        // Desregistra la instancia actual y registra una completamente nueva bajo el mismo
        // ID — simula un reinicio real: `freshInstance` nunca vio los setters de arriba,
        // solo puede leer lo que sobrevivió en SharedPreferences.
        pluginManager.unregisterPlugin(GeoDetectionPlugin.ID);
        GeoDetectionPlugin freshInstance = new GeoDetectionPlugin();
        pluginManager.registerPlugin(freshInstance);

        assertThat(freshInstance.getConfiguredDayTypeId()).isEqualTo(dayTypeId);
        assertThat(freshInstance.isConfirmModeEnabled()).isFalse();

        pluginManager.unregisterPlugin(GeoDetectionPlugin.ID);
        pluginManager.registerPlugin(plugin);
    }

    private void assumeDayTypeAvailable() {
        assertThat(dayTypeId).isNotNull();
    }
}
