package com.jwerba.checkin.activities;

import android.os.Bundle;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;

import com.google.android.material.slider.Slider;

import com.jwerba.checkin.R;
import com.jwerba.checkin.settings.ConfigurationSettings;

/**
 * Lets the user view and edit the monthly office quota percentage via a
 * slider (specs/004-visual-identity/) — used to be an EditText + Save button
 * (specs/003-configurable-quota/), and read-only before that
 * (specs/002-home-drawer-ui/). Extends AppCompatActivity with its own plain
 * Toolbar (theme is AppTheme.NoActionBar, same pattern as MainActivity) so
 * the app bar stays transparent like the approved mockup, instead of the
 * theme's automatic colorPrimary-filled DarkActionBar.
 */
public class GeneralActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_general);

        Toolbar toolbar = findViewById(R.id.toolbar_general);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }

        Slider slider = findViewById(R.id.slider_quota);
        TextView valueLabel = findViewById(R.id.text_view_quota_value);

        int currentPercent = ConfigurationSettings.getInstance().getQuotaPercent(this);
        slider.setValue(currentPercent);
        valueLabel.setText(getString(R.string.quota_percent_format, currentPercent));

        slider.addOnChangeListener((s, value, fromUser) ->
                valueLabel.setText(getString(R.string.quota_percent_format, (int) value)));

        slider.addOnSliderTouchListener(new Slider.OnSliderTouchListener() {
            @Override
            public void onStartTrackingTouch(Slider slider) {
                // No-op — persistence happens on release, see onStopTrackingTouch.
            }

            @Override
            public void onStopTrackingTouch(Slider slider) {
                ConfigurationSettings.getInstance().setQuotaPercent(GeneralActivity.this, (int) slider.getValue());
            }
        });
    }
}
