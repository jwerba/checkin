package com.jwerba.checkin.activities;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;

import com.jwerba.checkin.R;
import com.jwerba.checkin.extensions.plugins.DayTypeInfo;
import com.jwerba.checkin.extensions.plugins.Plugin;
import com.jwerba.checkin.extensions.plugins.PluginConfigField;
import com.jwerba.checkin.extensions.plugins.PluginConfigSchema;
import com.jwerba.checkin.extensions.plugins.PluginContext;
import com.jwerba.checkin.extensions.plugins.PluginManager;
import com.jwerba.checkin.extensions.plugins.PluginSettingsStore;

import java.util.ArrayList;
import java.util.List;

/**
 * Pantalla genérica de configuración — specs/008-plugin-ui-extensions/
 * User Story 4. Un plugin externo (o interno, si prefiere esto a traer su
 * propia Activity) declara un {@link PluginConfigSchema} y esta Activity
 * lo renderiza: no hay ninguna Activity por plugin, solo esta, parametrizada
 * por {@link #EXTRA_PLUGIN_ID} (FR-007).
 */
public class PluginConfigActivity extends AppCompatActivity {

    public static final String EXTRA_PLUGIN_ID = "pluginId";

    private final PluginSettingsStore settingsStore = new PluginSettingsStore();

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_plugin_config);

        String pluginId = getIntent().getStringExtra(EXTRA_PLUGIN_ID);
        PluginManager pluginManager = PluginManager.getInstance(this);
        Plugin plugin = pluginId != null ? pluginManager.getPlugin(pluginId) : null;

        Toolbar toolbar = findViewById(R.id.toolbar_plugin_config);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setTitle(plugin != null ? plugin.getName() : "");
        }

        if (plugin == null || plugin.getManifest().getConfigSchema() == null) {
            finish();
            return;
        }

        PluginConfigSchema schema = plugin.getManifest().getConfigSchema();
        LinearLayout fieldsContainer = findViewById(R.id.layout_plugin_config_fields);
        for (PluginConfigField field : schema.getFields()) {
            fieldsContainer.addView(buildFieldRow(pluginId, field));
        }
    }

    private View buildFieldRow(String pluginId, PluginConfigField field) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);
        int marginBottom = Math.round(20 * getResources().getDisplayMetrics().density);
        LinearLayout.LayoutParams rowParams =
                new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        rowParams.bottomMargin = marginBottom;
        row.setLayoutParams(rowParams);

        TextView label = new TextView(this);
        label.setText(field.label);
        label.setTextSize(14);
        row.addView(label);

        switch (field.type) {
            case NUMBER:
                row.addView(buildTextField(pluginId, field, true));
                break;
            case DAY_TYPE:
                row.addView(buildDayTypeField(pluginId, field));
                break;
            case TEXT:
            default:
                row.addView(buildTextField(pluginId, field, false));
                break;
        }
        return row;
    }

    private View buildTextField(String pluginId, PluginConfigField field, boolean numeric) {
        EditText editText = new EditText(this);
        editText.setInputType(numeric
                ? android.text.InputType.TYPE_CLASS_NUMBER
                : android.text.InputType.TYPE_CLASS_TEXT);
        editText.setText(settingsStore.getString(this, pluginId, field.key, ""));
        editText.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                settingsStore.setString(PluginConfigActivity.this, pluginId, field.key, s.toString());
            }
        });
        return editText;
    }

    private View buildDayTypeField(String pluginId, PluginConfigField field) {
        PluginContext pluginContext = new PluginContext(this, PluginManager.getInstance(this));
        List<DayTypeInfo> dayTypes = pluginContext.getDayTypes();
        List<String> labels = new ArrayList<>();
        for (DayTypeInfo dayType : dayTypes) {
            labels.add(dayType.name);
        }

        Spinner spinner = new Spinner(this);
        spinner.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, labels));

        String savedStableId = settingsStore.getString(this, pluginId, field.key, "");
        for (int i = 0; i < dayTypes.size(); i++) {
            if (dayTypes.get(i).stableId.equals(savedStableId)) {
                spinner.setSelection(i);
                break;
            }
        }

        spinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (position >= 0 && position < dayTypes.size()) {
                    settingsStore.setString(PluginConfigActivity.this, pluginId, field.key, dayTypes.get(position).stableId);
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });

        return spinner;
    }
}
