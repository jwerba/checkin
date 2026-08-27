package com.jwerba.checkin.plugins.myplugin;

import android.os.Bundle;
import android.widget.EditText;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;

import com.jwerba.checkin.R;
import com.jwerba.checkin.extensions.plugins.PluginSettingsStore;

/**
 * Pantalla de configuración de ejemplo de {@link MyPlugin} —
 * specs/008-plugin-ui-extensions/ User Story 1. Existe para poder verificar
 * end-to-end que un plugin interno puede declarar y abrir su propia
 * Activity real desde el drawer (research.md #9) — no es parte del
 * contrato del core, es el mismo rol que cumplió `FixturePlugin` para
 * spec 006.
 */
public class MyPluginConfigActivity extends AppCompatActivity {

    private static final String FIELD_KEY = "note";

    private final PluginSettingsStore settingsStore = new PluginSettingsStore();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_my_plugin_config);

        Toolbar toolbar = findViewById(R.id.toolbar_my_plugin_config);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }

        EditText noteField = findViewById(R.id.edit_text_my_plugin_note);
        noteField.setText(settingsStore.getString(this, MyPlugin.ID, FIELD_KEY, ""));
        noteField.addTextChangedListener(new android.text.TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(android.text.Editable s) {
                settingsStore.setString(MyPluginConfigActivity.this, MyPlugin.ID, FIELD_KEY, s.toString());
            }
        });
    }
}
