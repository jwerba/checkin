package com.jwerba.checkin.storage;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/**
 * Backs the "plugin_data" table — specs/008-plugin-ui-extensions/research.md
 * #13. A generic, core-provided table any plugin can write structured
 * records into (multiple rows, filterable by date), separate from
 * {@code PluginSettingsStore} (SharedPreferences, single value per config
 * field). {@code payload} is opaque to the core — the plugin serializes
 * whatever it needs (e.g. JSON) — and {@code recordType}/{@code recordId}
 * are entirely plugin-defined, scoped by {@code pluginId} so two plugins
 * never collide.
 */
@Entity(tableName = "plugin_data",
        indices = {@Index(value = {"pluginId", "recordType", "recordId"}, unique = true)})
public class PluginDataEntity {

    @PrimaryKey(autoGenerate = true)
    public long id;

    @NonNull
    public String pluginId = "";

    @NonNull
    public String recordType = "";

    @NonNull
    public String recordId = "";

    @Nullable
    public Long date;

    @NonNull
    public String payload = "";
}
