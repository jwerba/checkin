package com.jwerba.checkin.settings;

import static com.google.common.truth.Truth.assertThat;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.preference.PreferenceManager;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * Needs a real Context/SharedPreferences, unlike the range-validation tests
 * in app/src/test — see specs/003-configurable-quota/tasks.md T009/T010.
 */
@RunWith(AndroidJUnit4.class)
public class ConfigurationSettingsTest {

    private final Context context = ApplicationProvider.getApplicationContext();

    @Before
    @After
    public void clearQuotaPreference() {
        PreferenceManager.getDefaultSharedPreferences(context)
                .edit()
                .remove(ConfigurationSettings.QUOTA_PERCENT)
                .apply();
    }

    /** specs/003-configurable-quota/ US2: survives being read back outside the in-memory singleton. */
    @Test
    public void setQuotaPercent_persistsToDiskNotJustInMemory() {
        ConfigurationSettings.getInstance().setQuotaPercent(context, 75);

        SharedPreferences rawPreferences = PreferenceManager.getDefaultSharedPreferences(context);
        assertThat(rawPreferences.getInt(ConfigurationSettings.QUOTA_PERCENT, -1)).isEqualTo(75);
    }

    /** specs/003-configurable-quota/ US3: default of 60 when never configured. */
    @Test
    public void getQuotaPercent_withNoStoredValue_returnsSixty() {
        assertThat(ConfigurationSettings.getInstance().getQuotaPercent(context)).isEqualTo(60);
    }
}
