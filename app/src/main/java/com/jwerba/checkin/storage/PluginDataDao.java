package com.jwerba.checkin.storage;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import java.util.List;

@Dao
public interface PluginDataDao {

    /**
     * Replaces by the unique index (pluginId, recordType, recordId) — same
     * upsert-via-REPLACE pattern already used by {@link DayDao}/{@link DayTypeDao}.
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void upsert(PluginDataEntity entity);

    @Query("SELECT * FROM plugin_data WHERE pluginId = :pluginId AND date = :date")
    List<PluginDataEntity> getByDate(String pluginId, long date);

    @Query("SELECT * FROM plugin_data WHERE pluginId = :pluginId AND recordType = :recordType")
    List<PluginDataEntity> getByType(String pluginId, String recordType);

    @Query("DELETE FROM plugin_data WHERE pluginId = :pluginId AND recordType = :recordType AND recordId = :recordId")
    void deleteById(String pluginId, String recordType, String recordId);
}
