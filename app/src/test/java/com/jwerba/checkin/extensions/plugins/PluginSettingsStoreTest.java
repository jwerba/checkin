package com.jwerba.checkin.extensions.plugins;

import static com.google.common.truth.Truth.assertThat;

import org.junit.Test;

/**
 * Pure logic only — actual SharedPreferences read/write needs a real
 * Context (same tradeoff as ConfigurationSettingsTest, which only unit
 * tests the range check before touching Context).
 */
public class PluginSettingsStoreTest {

    @Test
    public void buildKey_namespacesByPluginId() {
        assertThat(PluginSettingsStore.buildKey("plugin-a", "ssid")).isEqualTo("plugin.plugin-a.ssid");
        assertThat(PluginSettingsStore.buildKey("plugin-b", "ssid")).isEqualTo("plugin.plugin-b.ssid");
    }

    @Test
    public void buildKey_differentPluginsWithSameFieldKey_produceDifferentRealKeys() {
        String keyA = PluginSettingsStore.buildKey("plugin-a", "threshold");
        String keyB = PluginSettingsStore.buildKey("plugin-b", "threshold");

        assertThat(keyA).isNotEqualTo(keyB);
    }
}
