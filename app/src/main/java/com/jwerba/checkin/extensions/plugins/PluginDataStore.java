package com.jwerba.checkin.extensions.plugins;

import androidx.annotation.Nullable;

import com.jwerba.checkin.storage.PluginDataDao;
import com.jwerba.checkin.storage.PluginDataEntity;
import com.jwerba.checkin.storage.RoomIo;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Plugin-facing wrapper over {@link PluginDataDao} with the calling
 * plugin's {@code pluginId} already baked in — a plugin can never read or
 * write another plugin's rows by mistake (specs/008-plugin-ui-extensions/
 * research.md #13). Exposed via {@code PluginContext#getPluginData()}.
 */
public class PluginDataStore {

    private final String pluginId;
    private final PluginDataDao dao;

    PluginDataStore(String pluginId, PluginDataDao dao) {
        this.pluginId = pluginId;
        this.dao = dao;
    }

    public void put(String recordType, String recordId, @Nullable LocalDate date, String payload) {
        PluginDataEntity entity = new PluginDataEntity();
        entity.pluginId = pluginId;
        entity.recordType = recordType;
        entity.recordId = recordId;
        entity.date = date != null ? date.toEpochDay() : null;
        entity.payload = payload;
        RoomIo.runVoid(() -> dao.upsert(entity));
    }

    public List<PluginDataRecord> getByDate(LocalDate date) {
        return RoomIo.run(() -> toRecords(dao.getByDate(pluginId, date.toEpochDay())));
    }

    public List<PluginDataRecord> getByType(String recordType) {
        return RoomIo.run(() -> toRecords(dao.getByType(pluginId, recordType)));
    }

    public void remove(String recordType, String recordId) {
        RoomIo.runVoid(() -> dao.deleteById(pluginId, recordType, recordId));
    }

    private List<PluginDataRecord> toRecords(List<PluginDataEntity> entities) {
        List<PluginDataRecord> records = new ArrayList<>();
        for (PluginDataEntity entity : entities) {
            LocalDate date = entity.date != null ? LocalDate.ofEpochDay(entity.date) : null;
            records.add(new PluginDataRecord(entity.recordType, entity.recordId, date, entity.payload));
        }
        return records;
    }
}
