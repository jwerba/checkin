package com.jwerba.checkin.plugins.geodetection;

import android.Manifest;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;
import com.google.android.gms.tasks.CancellationTokenSource;
import com.jwerba.checkin.R;
import com.jwerba.checkin.extensions.plugins.PluginManager;

import java.util.Locale;
import java.util.UUID;

/**
 * Alta de un geofence (sin edición, spec.md Clarifications) —
 * specs/009-detection-plugin-base/ US1. Coordenadas a mano o vía "Aquí"
 * ({@link FusedLocationProviderClient}, no {@code GeofencingClient} — esa
 * parte, evaluar geofences contra ubicación real, es 11c-ii).
 */
public class GeofenceFormActivity extends AppCompatActivity {

    private GeoDetectionPlugin plugin;
    private FusedLocationProviderClient fusedLocationClient;

    private EditText nameEditText;
    private EditText latEditText;
    private EditText lngEditText;
    private EditText radiusEditText;
    private TextView errorText;

    private final ActivityResultLauncher<String> locationPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (granted) {
                    fetchCurrentLocation();
                } else {
                    Toast.makeText(this, R.string.geofence_form_location_permission_denied, Toast.LENGTH_LONG).show();
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_geofence_form);

        plugin = (GeoDetectionPlugin) PluginManager.getInstance(this).getPlugin(GeoDetectionPlugin.ID);
        if (plugin == null) {
            finish();
            return;
        }
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this);

        Toolbar toolbar = findViewById(R.id.toolbar_geofence_form);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }

        nameEditText = findViewById(R.id.edit_text_geofence_name);
        latEditText = findViewById(R.id.edit_text_geofence_lat);
        lngEditText = findViewById(R.id.edit_text_geofence_lng);
        radiusEditText = findViewById(R.id.edit_text_geofence_radius);
        errorText = findViewById(R.id.text_view_geofence_form_error);

        findViewById(R.id.button_use_current_location).setOnClickListener(v -> onUseCurrentLocationClicked());
        findViewById(R.id.button_save_geofence).setOnClickListener(v -> onSaveClicked());
    }

    private void onUseCurrentLocationClicked() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED) {
            fetchCurrentLocation();
        } else {
            locationPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION);
        }
    }

    private void fetchCurrentLocation() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            // El usuario pudo haber revocado el permiso entre el check y acá
            // (research.md no lo exige, pero es una guarda barata).
            return;
        }
        CancellationTokenSource cancellationTokenSource = new CancellationTokenSource();
        fusedLocationClient.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY,
                        cancellationTokenSource.getToken())
                .addOnSuccessListener(location -> {
                    if (location != null) {
                        fillCoordinates(location.getLatitude(), location.getLongitude());
                    } else {
                        fetchLastLocationFallback();
                    }
                })
                // getCurrentLocation() pide un fix FRESCO — puede fallar con mala señal o si
                // el proveedor no está transmitiendo activamente. Antes de rendirse, probar
                // con la última ubicación conocida (lectura de caché, no pide un fix nuevo).
                .addOnFailureListener(e -> fetchLastLocationFallback());
    }

    private void fetchLastLocationFallback() {
        fusedLocationClient.getLastLocation()
                .addOnSuccessListener(location -> {
                    if (location != null) {
                        fillCoordinates(location.getLatitude(), location.getLongitude());
                    } else {
                        Toast.makeText(this, R.string.geofence_form_location_unavailable, Toast.LENGTH_SHORT).show();
                    }
                })
                .addOnFailureListener(e ->
                        Toast.makeText(this, R.string.geofence_form_location_unavailable, Toast.LENGTH_SHORT).show());
    }

    private void fillCoordinates(double lat, double lng) {
        latEditText.setText(String.format(Locale.US, "%.6f", lat));
        lngEditText.setText(String.format(Locale.US, "%.6f", lng));
    }

    private void onSaveClicked() {
        errorText.setVisibility(View.GONE);

        Double lat = parseDouble(latEditText.getText().toString());
        Double lng = parseDouble(lngEditText.getText().toString());
        Double radius = parseDouble(radiusEditText.getText().toString());

        if (radius == null || GeofencePayload.validate(lat != null ? lat : Double.NaN,
                lng != null ? lng : Double.NaN, radius) == GeofencePayload.ValidationError.INVALID_RADIUS) {
            showError(R.string.geofence_form_error_radius);
            return;
        }
        if (lat == null || GeofencePayload.validate(lat, 0, radius) == GeofencePayload.ValidationError.INVALID_LAT) {
            showError(R.string.geofence_form_error_lat);
            return;
        }
        if (lng == null || GeofencePayload.validate(lat, lng, radius) == GeofencePayload.ValidationError.INVALID_LNG) {
            showError(R.string.geofence_form_error_lng);
            return;
        }

        String name = nameEditText.getText().toString().trim();
        String id = UUID.randomUUID().toString();
        GeofencePayload payload = new GeofencePayload(id, name.isEmpty() ? null : name, lat, lng, radius);
        plugin.getGeofenceStore().put(GeoDetectionPlugin.RECORD_TYPE_GEOFENCE, id, null, payload.toJson());
        finish();
    }

    private void showError(int messageRes) {
        errorText.setText(messageRes);
        errorText.setVisibility(View.VISIBLE);
    }

    private static Double parseDouble(String text) {
        try {
            return Double.valueOf(text.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
