package com.jwerba.checkin.settings;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.preference.PreferenceManager;

public class ConfigurationSettings {
    private static ConfigurationSettings ourInstance = null;
    public static final String SSID = "pref_user_ssid";
    public static final String QUOTA_PERCENT = "pref_quota_percent";
    public static final int DEFAULT_QUOTA_PERCENT = 60;

    private ConfigurationSettings(){}
    public static ConfigurationSettings getInstance() {
        if(ourInstance == null) {
            ourInstance = new ConfigurationSettings();
        }
        return ourInstance;
    }

    private String get( Context context, String key){
        SharedPreferences preferences = PreferenceManager.getDefaultSharedPreferences(context);
        return preferences.getString(key, "");
    }

    public String getSsid(Context context){
        return get(context, SSID);
    }

    /** Monthly office quota, as a whole percentage (0-100). See specs/003-configurable-quota/. */
    public int getQuotaPercent(Context context) {
        SharedPreferences preferences = PreferenceManager.getDefaultSharedPreferences(context);
        return preferences.getInt(QUOTA_PERCENT, DEFAULT_QUOTA_PERCENT);
    }

    /**
     * Validates before touching {@code context} at all, so the range check
     * can be unit-tested on the host JVM without a real Context (see
     * specs/003-configurable-quota/tasks.md T008).
     */
    public void setQuotaPercent(Context context, int percent) {
        if (percent < 0 || percent > 100) {
            throw new IllegalArgumentException("Quota percent must be between 0 and 100, was " + percent);
        }
        SharedPreferences.Editor editor = PreferenceManager.getDefaultSharedPreferences(context).edit();
        editor.putInt(QUOTA_PERCENT, percent);
        editor.apply();
    }

}
