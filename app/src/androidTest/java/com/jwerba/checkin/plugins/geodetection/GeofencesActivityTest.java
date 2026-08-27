package com.jwerba.checkin.plugins.geodetection;

import static com.google.common.truth.Truth.assertThat;

import android.content.Context;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.jwerba.checkin.extensions.plugins.PluginDataRecord;
import com.jwerba.checkin.extensions.plugins.PluginDataStore;
import com.jwerba.checkin.extensions.plugins.PluginManager;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * specs/009-detection-plugin-base/ US1 — CRUD de geofences vía
 * {@link GeoDetectionPlugin#getGeofenceStore()} (persistencia real, no
 * mocks — mismo precedente de "sin Espresso/ActivityScenario" que
 * {@code PluginUiExtensionsTest}, spec 008: se verifica el mecanismo que
 * las Activities usan, no la UI en sí, que se prueba a mano en
 * quickstart.md).
 */
@RunWith(AndroidJUnit4.class)
public class GeofencesActivityTest {

    private final Context context = ApplicationProvider.getApplicationContext();
    private final PluginManager pluginManager = PluginManager.getInstance(context);
    private final List<String> createdIds = new ArrayList<>();
    private GeoDetectionPlugin plugin;

    @Before
    public void setUp() {
        plugin = new GeoDetectionPlugin();
        pluginManager.registerPlugin(plugin);
    }

    @After
    public void tearDown() {
        // El storage real (device Room DB, sin mocks) sobrevive entre
        // corridas — sin esto, assertions de tamaño exacto se romperían en
        // la segunda ejecución.
        for (String id : createdIds) {
            plugin.getGeofenceStore().remove(GeoDetectionPlugin.RECORD_TYPE_GEOFENCE, id);
        }
        createdIds.clear();
        pluginManager.unregisterPlugin(GeoDetectionPlugin.ID);
    }

    private String createGeofence(String name, double lat, double lng, double radius) {
        String id = UUID.randomUUID().toString();
        GeofencePayload payload = new GeofencePayload(id, name, lat, lng, radius);
        plugin.getGeofenceStore().put(GeoDetectionPlugin.RECORD_TYPE_GEOFENCE, id, null, payload.toJson());
        createdIds.add(id);
        return id;
    }

    @Test
    public void createdGeofence_appearsInList() {
        String id = createGeofence("Oficina", -34.9, -56.2, 150.0);

        List<PluginDataRecord> records = plugin.getGeofenceStore().getByType(GeoDetectionPlugin.RECORD_TYPE_GEOFENCE);
        assertThat(records).hasSize(1);
        GeofencePayload loaded = GeofencePayload.fromRecord(records.get(0));
        assertThat(loaded.id).isEqualTo(id);
        assertThat(loaded.name).isEqualTo("Oficina");
    }

    @Test
    public void deletedGeofence_disappearsFromList() {
        String id = createGeofence(null, 1.0, 2.0, 50.0);

        plugin.getGeofenceStore().remove(GeoDetectionPlugin.RECORD_TYPE_GEOFENCE, id);
        createdIds.remove(id);

        assertThat(plugin.getGeofenceStore().getByType(GeoDetectionPlugin.RECORD_TYPE_GEOFENCE)).isEmpty();
    }
}
