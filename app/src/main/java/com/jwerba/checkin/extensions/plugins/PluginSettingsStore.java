package com.jwerba.checkin.extensions.plugins;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.preference.PreferenceManager;

/**
 * Backs the values a plugin's {@link PluginConfigSchema} fields hold —
 * specs/008-plugin-ui-extensions/. Same SharedPreferences mechanism as
 * {@code ConfigurationSettings}, namespaced by {@code pluginId} so two
 * plugins (or the app's own settings) never collide over the same field
 * {@code key} (FR-008). Deliberately narrow — a plugin needing more than a
 * handful of simple values should use {@code PluginData} instead (research.md
 * #13), not this class.
 */
public class PluginSettingsStore {

    static String buildKey(String pluginId, String key) {
        return "plugin." + pluginId + "." + key;
    }

    public String getString(Context context, String pluginId, String key, String defaultValue) {
        SharedPreferences preferences = PreferenceManager.getDefaultSharedPreferences(context);
        return preferences.getString(buildKey(pluginId, key), defaultValue);
    }

    public void setString(Context context, String pluginId, String key, String value) {
        PreferenceManager.getDefaultSharedPreferences(context).edit()
                .putString(buildKey(pluginId, key), value)
                .apply();
    }

    public boolean getBoolean(Context context, String pluginId, String key, boolean defaultValue) {
        SharedPreferences preferences = PreferenceManager.getDefaultSharedPreferences(context);
        return preferences.getBoolean(buildKey(pluginId, key), defaultValue);
    }

    public void setBoolean(Context context, String pluginId, String key, boolean value) {
        PreferenceManager.getDefaultSharedPreferences(context).edit()
                .putBoolean(buildKey(pluginId, key), value)
                .apply();
    }
}
