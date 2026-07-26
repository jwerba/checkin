package com.jwerba.checkin.strategies;

import static com.google.common.truth.Truth.assertThat;

import android.Manifest;
import android.content.Context;
import android.content.SharedPreferences;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;

import androidx.preference.PreferenceManager;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.jwerba.checkin.settings.ConfigurationSettings;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * Exercises the fix from Fase 1: check() used to compute the current SSID
 * and then ignore it, always returning false with the real comparison
 * commented out. It now actually compares the configured SSID against the
 * device's current connection.
 *
 * The device's real SSID isn't controllable from a test, so instead of
 * asserting against a specific network name, each test configures the
 * expected SSID relative to whatever the device currently reports —
 * matching it for the "detected" case, and using an SSID that can't
 * possibly match for the "not detected" case.
 */
@RunWith(AndroidJUnit4.class)
public class WifiDetectionStrategyTest {

    private final Context context = ApplicationProvider.getApplicationContext();

    @Before
    public void grantLocationPermission() {
        // Needed on API 27+ to read the real SSID via WifiInfo.getSSID().
        InstrumentationRegistry.getInstrumentation().getUiAutomation()
                .grantRuntimePermission(context.getPackageName(), Manifest.permission.ACCESS_FINE_LOCATION);
    }

    @Test
    public void check_detectsWhenConfiguredSsidMatchesCurrentConnection() {
        String currentSsid = readCurrentSsid();
        setConfiguredSsid(currentSsid);

        DetectionResult result = new WifiDetectionStrategy(context, "unused-default").check();

        assertThat(result.isDetected()).isTrue();
    }

    @Test
    public void check_doesNotDetectWhenConfiguredSsidDoesNotMatch() {
        setConfiguredSsid("definitely-not-the-real-ssid-" + System.nanoTime());

        DetectionResult result = new WifiDetectionStrategy(context, "unused-default").check();

        assertThat(result.isDetected()).isFalse();
    }

    @Test
    public void check_fallsBackToConstructorDefaultWhenNoConfigSaved() {
        setConfiguredSsid("");
        String currentSsid = readCurrentSsid();

        DetectionResult result = new WifiDetectionStrategy(context, currentSsid).check();

        assertThat(result.isDetected()).isTrue();
    }

    private String readCurrentSsid() {
        WifiManager wifiManager = (WifiManager) context.getSystemService(Context.WIFI_SERVICE);
        WifiInfo info = wifiManager.getConnectionInfo();
        String ssid = info.getSSID();
        return ssid == null ? "" : ssid.replace("\"", "").trim();
    }

    private void setConfiguredSsid(String ssid) {
        SharedPreferences.Editor editor = PreferenceManager.getDefaultSharedPreferences(context).edit();
        editor.putString(ConfigurationSettings.SSID, ssid);
        editor.commit();
    }
}
