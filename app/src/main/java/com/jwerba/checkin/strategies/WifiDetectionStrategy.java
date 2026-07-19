package com.jwerba.checkin.strategies;

import android.content.Context;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;

import com.jwerba.checkin.settings.ConfigurationSettings;

import java.util.Collections;
import java.util.HashMap;

public class WifiDetectionStrategy implements DetectionStrategy {
    private final String defaultExpectedSSID;
    private final Context context;


    public WifiDetectionStrategy(Context context, String defaultExpectedSSID) {
        this.defaultExpectedSSID = defaultExpectedSSID;
        this.context = context;
    }

    @Override
    public DetectionResult check() {
        String expectedSSID = ConfigurationSettings.getInstance().getSsid(this.context);
        if (expectedSSID == null || expectedSSID.trim().isEmpty()) {
            expectedSSID = this.defaultExpectedSSID;
        }
        expectedSSID = expectedSSID.trim();

        final WifiManager wifiManager = (WifiManager) this.context.getSystemService(Context.WIFI_SERVICE);
        if (wifiManager == null) {
            return new DetectionResult(this.getClass(), false, Collections.emptyMap());
        }
        WifiInfo info = wifiManager.getConnectionInfo();
        String ssid = info == null ? null : info.getSSID();
        if (ssid == null) {
            return new DetectionResult(this.getClass(), false, Collections.emptyMap());
        }
        ssid = ssid.replace("\"", "").trim();

        if (expectedSSID.equals(ssid)) {
            HashMap<String, String> additionalInfo = new HashMap<>();
            additionalInfo.put("ssid", ssid);
            return new DetectionResult(this.getClass(), true, Collections.unmodifiableMap(additionalInfo));
        }
        return new DetectionResult(this.getClass(), false, Collections.emptyMap());
    }
}
