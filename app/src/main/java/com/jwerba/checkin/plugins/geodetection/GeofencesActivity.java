package com.jwerba.checkin.plugins.geodetection;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.widget.CompoundButton;
import android.widget.Switch;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.jwerba.checkin.R;
import com.jwerba.checkin.extensions.plugins.DayTypeInfo;
import com.jwerba.checkin.extensions.plugins.PluginDataRecord;
import com.jwerba.checkin.extensions.plugins.PluginDataStore;
import com.jwerba.checkin.extensions.plugins.PluginManager;

import java.util.ArrayList;
import java.util.List;

/**
 * Lista de geofences del plugin de Geo — specs/009-detection-plugin-base/
 * US1. Mismo patrón que {@code DayTypesActivity} (spec 005), pero sin
 * {@code LiveData} reactivo: {@link PluginDataStore} no expone uno (spec
 * 008), así que recarga en {@link #onResume()} en su lugar.
 * specs/010-geolocation-plugin/ US3: header de configuración (tipo de día +
 * modo confirmar/automático) agregado arriba de la lista.
 */
public class GeofencesActivity extends AppCompatActivity implements GeofencesAdapter.Listener {

    private GeoDetectionPlugin plugin;
    private GeofencesAdapter adapter;
    private TextView dayTypeLabel;
    private Switch confirmModeSwitch;

    private final ActivityResultLauncher<String> notificationPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> { });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_geofences);

        plugin = (GeoDetectionPlugin) PluginManager.getInstance(this).getPlugin(GeoDetectionPlugin.ID);
        if (plugin == null) {
            finish();
            return;
        }

        Toolbar toolbar = findViewById(R.id.toolbar_geofences);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }

        RecyclerView recyclerView = findViewById(R.id.recycler_view_geofences);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        adapter = new GeofencesAdapter(this, this);
        recyclerView.setAdapter(adapter);

        setUpConfigHeader();
    }

    private void setUpConfigHeader() {
        dayTypeLabel = findViewById(R.id.text_view_geo_config_day_type);
        confirmModeSwitch = findViewById(R.id.switch_geo_config_confirm_mode);

        findViewById(R.id.row_geo_config_day_type).setOnClickListener(v -> showDayTypePicker());

        confirmModeSwitch.setChecked(plugin.isConfirmModeEnabled());
        confirmModeSwitch.setOnCheckedChangeListener((CompoundButton button, boolean checked) -> {
            plugin.setConfirmModeEnabled(checked);
            if (checked) {
                requestNotificationPermissionIfNeeded();
            }
        });
    }

    private void refreshDayTypeLabel() {
        String dayTypeId = plugin.getConfiguredDayTypeId();
        if (dayTypeId == null) {
            dayTypeLabel.setText(R.string.geo_config_day_type_label_unset);
            return;
        }
        String name = dayTypeId;
        for (DayTypeInfo info : plugin.getAvailableDayTypes()) {
            if (info.stableId.equals(dayTypeId)) {
                name = info.name;
                break;
            }
        }
        dayTypeLabel.setText(getString(R.string.geo_config_day_type_label_with_value, name));
    }

    private void showDayTypePicker() {
        List<DayTypeInfo> dayTypes = plugin.getAvailableDayTypes();
        String[] names = new String[dayTypes.size()];
        for (int i = 0; i < dayTypes.size(); i++) {
            names[i] = dayTypes.get(i).name;
        }
        new AlertDialog.Builder(this)
                .setTitle(R.string.geo_config_day_type_dialog_title)
                .setItems(names, (dialog, which) -> {
                    plugin.setConfiguredDayTypeId(dayTypes.get(which).stableId);
                    refreshDayTypeLabel();
                })
                .show();
    }

    private void requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            return;
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        reload();
        refreshDayTypeLabel();
    }

    private void reload() {
        List<PluginDataRecord> records = plugin.getGeofenceStore().getByType(GeoDetectionPlugin.RECORD_TYPE_GEOFENCE);
        List<GeofencePayload> geofences = new ArrayList<>();
        for (PluginDataRecord record : records) {
            geofences.add(GeofencePayload.fromRecord(record));
        }
        adapter.submitList(geofences);
    }

    @Override
    public void onAddClicked() {
        startActivity(new Intent(this, GeofenceFormActivity.class));
    }

    @Override
    public void onDeleteClicked(GeofencePayload geofence) {
        plugin.getGeofenceStore().remove(GeoDetectionPlugin.RECORD_TYPE_GEOFENCE, geofence.id);
        reload();
    }
}
