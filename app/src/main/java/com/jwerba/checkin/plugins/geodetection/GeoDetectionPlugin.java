package com.jwerba.checkin.plugins.geodetection;

import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.location.Location;
import android.util.Log;

import androidx.annotation.Nullable;

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;
import com.google.android.gms.tasks.CancellationTokenSource;
import com.google.android.gms.tasks.Tasks;
import com.jwerba.checkin.R;
import com.jwerba.checkin.extensions.plugins.BasePlugin;
import com.jwerba.checkin.extensions.plugins.DayTypeInfo;
import com.jwerba.checkin.extensions.plugins.PluginDataRecord;
import com.jwerba.checkin.extensions.plugins.PluginDataStore;
import com.jwerba.checkin.extensions.plugins.PluginManifest;
import com.jwerba.checkin.extensions.plugins.PluginSettingsStore;
import com.jwerba.checkin.extensions.plugins.detection.DetectionCapable;
import com.jwerba.checkin.extensions.plugins.detection.DetectionCheckResult;
import com.jwerba.checkin.model.Day;
import com.jwerba.checkin.model.DayTypeId;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Plugin de Geolocalización — shell registrado desde spec 009
 * (`specs/009-detection-plugin-base/`), comportamiento real de detección
 * agregado en specs/010-geolocation-plugin/. Implementa
 * {@link DetectionCapable} explícitamente (no un default de {@code Plugin})
 * — declarar esta interfaz es la forma en que este plugin en particular dice
 * "yo hago detección", sin implicar que cualquier plugin lo haga.
 */
public class GeoDetectionPlugin extends BasePlugin implements DetectionCapable {

    public static final String ID = "geo-detection";
    public static final String RECORD_TYPE_GEOFENCE = "geofence";
    static final String RECORD_TYPE_HISTORY = "geo-detection-history";

    private static final String SETTINGS_KEY_DAY_TYPE = "dayTypeId";
    private static final String SETTINGS_KEY_CONFIRM_MODE = "confirmMode";

    private final PluginSettingsStore settingsStore = new PluginSettingsStore();

    @Override
    protected PluginManifest createManifest() {
        PluginManifest manifest = new PluginManifest(ID, "Geolocalización", "1.0.0");
        manifest.setDescription("Detecta presencia en oficina por geolocalización (geofences).");
        // specs/009-detection-plugin-base/ US1: fila clickeable en el
        // drawer, abre la gestión de geofences (mismo patrón que MyPlugin,
        // spec 008).
        manifest.setActivities(Collections.singletonList(new PluginManifest.ActivityDeclaration(
                "geofences",
                "com.jwerba.checkin.plugins.geodetection.GeofencesActivity",
                "Geolocalización",
                R.drawable.ic_location)));
        return manifest;
    }

    /**
     * specs/010-geolocation-plugin/ research.md #7: recién tiene sentido
     * programar el chequeo periódico ahora que {@link #checkPresence()} hace
     * algo real (spec 009 no lo llamaba porque hubiera sido un chequeo que
     * nunca detecta nada).
     */
    @Override
    public void onEnable() {
        super.onEnable();
        getPluginContext().schedulePeriodicDetectionCheck();
    }

    /**
     * Punto de entrada para {@code GeofencesActivity} (que no es el propio
     * {@code Plugin}, así que no tiene acceso directo a
     * {@code PluginContext}) — {@link PluginDataStore} sigue siendo
     * inalcanzable para cualquier otro código fuera de este plugin.
     */
    public PluginDataStore getGeofenceStore() {
        return getPluginContext().getPluginData();
    }

    // --- Configuración (data-model.md, FR-007/FR-008) ---

    @Nullable
    public String getConfiguredDayTypeId() {
        return settingsStore.getString(
                getPluginContext().getApplicationContext(), ID, SETTINGS_KEY_DAY_TYPE, null);
    }

    public void setConfiguredDayTypeId(String dayTypeId) {
        settingsStore.setString(
                getPluginContext().getApplicationContext(), ID, SETTINGS_KEY_DAY_TYPE, dayTypeId);
    }

    /** Default {@code true} — "confirmar antes de marcar" es el modo por defecto (spec.md US1). */
    public boolean isConfirmModeEnabled() {
        return settingsStore.getBoolean(
                getPluginContext().getApplicationContext(), ID, SETTINGS_KEY_CONFIRM_MODE, true);
    }

    public void setConfirmModeEnabled(boolean enabled) {
        settingsStore.setBoolean(
                getPluginContext().getApplicationContext(), ID, SETTINGS_KEY_CONFIRM_MODE, enabled);
    }

    /** Passthrough — {@code GeofencesActivity} no tiene acceso directo a {@code PluginContext}. */
    public List<DayTypeInfo> getAvailableDayTypes() {
        return getPluginContext().getDayTypes();
    }

    // --- Historial de detección (data-model.md, research.md #3/#6) ---

    boolean hasHistoryForToday() {
        return hasHistoryFor(LocalDate.now());
    }

    private boolean hasHistoryFor(LocalDate date) {
        for (PluginDataRecord record : getPluginContext().getPluginData().getByDate(date)) {
            if (record.recordType.equals(RECORD_TYPE_HISTORY)) {
                return true;
            }
        }
        return false;
    }

    void writeHistory(LocalDate date, String dayTypeId) {
        getPluginContext().getPluginData().put(RECORD_TYPE_HISTORY, date.toString(), date, dayTypeId);
    }

    /** Marca el día y deja historial — usado tanto por el modo automático como por {@link GeoConfirmationReceiver}. */
    void markDay(LocalDate date, String dayTypeId) {
        getPluginContext().getDataManager().add(new Day(date, DayTypeId.fromStableId(dayTypeId)));
        writeHistory(date, dayTypeId);
    }

    // --- Detección real (specs/010-geolocation-plugin/) ---

    private static final String TAG = "GeoDetectionPlugin";
    private static final long LOCATION_TIMEOUT_SECONDS = 20;

    @Override
    public DetectionCheckResult checkPresence() {
        Location location = fetchCurrentLocationBlocking();
        if (location == null) {
            Log.i(TAG, "sin ubicación disponible (ni fresca ni cacheada), no hace nada este ciclo");
            return DetectionCheckResult.notDetected();
        }
        return evaluateLocation(location.getLatitude(), location.getLongitude());
    }

    @Nullable
    private Location fetchCurrentLocationBlocking() {
        FusedLocationProviderClient client =
                LocationServices.getFusedLocationProviderClient(getPluginContext().getApplicationContext());
        CancellationTokenSource cancellationTokenSource = new CancellationTokenSource();
        try {
            return Tasks.await(
                    client.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, cancellationTokenSource.getToken()),
                    LOCATION_TIMEOUT_SECONDS, TimeUnit.SECONDS);
        } catch (ExecutionException | InterruptedException | TimeoutException | SecurityException e) {
            // getCurrentLocation() pide un fix FRESCO — puede no resolver a tiempo con mala
            // señal (adentro de una oficina, justo el caso que este plugin necesita) o si el
            // proveedor no está transmitiendo activamente. Fallback a la última ubicación
            // conocida (lectura de caché, no pide un fix nuevo — casi siempre disponible al
            // instante) antes de rendirse del todo.
            Log.w(TAG, "getCurrentLocation() no resolvió a tiempo, probando getLastLocation()", e);
            return fetchLastLocationBlocking(client);
        }
    }

    @Nullable
    private Location fetchLastLocationBlocking(FusedLocationProviderClient client) {
        try {
            Location location = Tasks.await(client.getLastLocation(), LOCATION_TIMEOUT_SECONDS, TimeUnit.SECONDS);
            Log.i(TAG, "getLastLocation() -> " + location);
            return location;
        } catch (ExecutionException | InterruptedException | TimeoutException | SecurityException e) {
            // Ni fix fresco ni última ubicación conocida disponible — "nada que evaluar este
            // ciclo" (research.md #1), no un error.
            Log.w(TAG, "getLastLocation() tampoco resolvió", e);
            return null;
        }
    }

    /**
     * Toda la lógica real de detección, separada de {@link #checkPresence()} para poder
     * testearse con coordenadas fijas sin depender del GPS real (tasks.md, "Seam de
     * testabilidad").
     */
    DetectionCheckResult evaluateLocation(double lat, double lng) {
        Log.i(TAG, "evaluateLocation(" + lat + ", " + lng + ")");
        String dayTypeId = getConfiguredDayTypeId();
        if (dayTypeId == null) {
            Log.i(TAG, "sin DayType configurado, no hace nada (FR-015)");
            return DetectionCheckResult.notDetected(); // FR-015
        }
        if (hasHistoryForToday()) {
            Log.i(TAG, "ya se manejó hoy, no hace nada");
            return DetectionCheckResult.notDetected(); // research.md #3 / US1 acceptance scenario 3
        }

        List<GeofencePayload> geofences = new ArrayList<>();
        for (PluginDataRecord record : getGeofenceStore().getByType(RECORD_TYPE_GEOFENCE)) {
            geofences.add(GeofencePayload.fromRecord(record));
        }
        Log.i(TAG, "geofences guardadas: " + geofences.size());
        GeofencePayload match = GeofenceMatcher.findFirstMatch(lat, lng, geofences); // FR-012
        if (match == null) {
            Log.i(TAG, "ninguna geofence coincide");
            return DetectionCheckResult.notDetected();
        }
        Log.i(TAG, "coincide geofence " + match.id + " — modo confirmar=" + isConfirmModeEnabled());

        LocalDate today = LocalDate.now();
        if (isConfirmModeEnabled()) {
            GeoNotifier.show(getPluginContext().getApplicationContext(), match, today, dayTypeId); // FR-002
        } else {
            markDay(today, dayTypeId); // FR-005
        }
        return DetectionCheckResult.detected();
    }

    @Override
    public Drawable getCalendarBadge(LocalDate date) {
        return hasHistoryFor(date) ? buildBadgeDrawable() : null;
    }

    private Drawable buildBadgeDrawable() {
        GradientDrawable badge = new GradientDrawable();
        badge.setShape(GradientDrawable.OVAL);
        badge.setColor(0xFF2E7D32); // verde — distinto del rojo de ejemplo de MyPlugin
        badge.setSize(16, 16);
        return badge;
    }
}
