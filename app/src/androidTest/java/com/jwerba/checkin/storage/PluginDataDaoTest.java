package com.jwerba.checkin.storage;

import static com.google.common.truth.Truth.assertThat;

import android.content.Context;

import androidx.room.Room;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.List;

/**
 * Runs against a fresh in-memory Room database — same pattern as
 * DayTypeDaoTest, never touches real device data.
 */
@RunWith(AndroidJUnit4.class)
public class PluginDataDaoTest {

    private CheckinDatabase db;
    private PluginDataDao pluginDataDao;

    @Before
    public void createDb() {
        Context context = ApplicationProvider.getApplicationContext();
        db = Room.inMemoryDatabaseBuilder(context, CheckinDatabase.class).build();
        pluginDataDao = db.pluginDataDao();
    }

    @After
    public void closeDb() {
        db.close();
    }

    private PluginDataEntity entity(String pluginId, String recordType, String recordId, Long date, String payload) {
        PluginDataEntity entity = new PluginDataEntity();
        entity.pluginId = pluginId;
        entity.recordType = recordType;
        entity.recordId = recordId;
        entity.date = date;
        entity.payload = payload;
        return entity;
    }

    @Test
    public void upsert_thenGetByType_returnsTheInsertedRow() {
        pluginDataDao.upsert(entity("plugin-a", "detection", "rec-1", 20653L, "{\"ssid\":\"office\"}"));

        List<PluginDataEntity> all = pluginDataDao.getByType("plugin-a", "detection");

        assertThat(all).hasSize(1);
        assertThat(all.get(0).recordId).isEqualTo("rec-1");
        assertThat(all.get(0).payload).isEqualTo("{\"ssid\":\"office\"}");
    }

    @Test
    public void upsert_withSameKeyReplacesTheExistingRow() {
        pluginDataDao.upsert(entity("plugin-a", "detection", "rec-1", 20653L, "first"));
        pluginDataDao.upsert(entity("plugin-a", "detection", "rec-1", 20653L, "second"));

        List<PluginDataEntity> all = pluginDataDao.getByType("plugin-a", "detection");

        assertThat(all).hasSize(1);
        assertThat(all.get(0).payload).isEqualTo("second");
    }

    @Test
    public void getByDate_returnsOnlyRowsForThatDate() {
        pluginDataDao.upsert(entity("plugin-a", "detection", "rec-1", 20653L, "day-1"));
        pluginDataDao.upsert(entity("plugin-a", "detection", "rec-2", 20654L, "day-2"));

        List<PluginDataEntity> forDay1 = pluginDataDao.getByDate("plugin-a", 20653L);

        assertThat(forDay1).hasSize(1);
        assertThat(forDay1.get(0).payload).isEqualTo("day-1");
    }

    @Test
    public void twoPlugins_withTheSameRecordType_neverCollide() {
        pluginDataDao.upsert(entity("plugin-a", "detection", "rec-1", null, "from-a"));
        pluginDataDao.upsert(entity("plugin-b", "detection", "rec-1", null, "from-b"));

        List<PluginDataEntity> aRows = pluginDataDao.getByType("plugin-a", "detection");
        List<PluginDataEntity> bRows = pluginDataDao.getByType("plugin-b", "detection");

        assertThat(aRows).hasSize(1);
        assertThat(aRows.get(0).payload).isEqualTo("from-a");
        assertThat(bRows).hasSize(1);
        assertThat(bRows.get(0).payload).isEqualTo("from-b");
    }

    @Test
    public void deleteById_removesOnlyTheMatchingRow() {
        pluginDataDao.upsert(entity("plugin-a", "detection", "rec-1", null, "keep"));
        pluginDataDao.upsert(entity("plugin-a", "detection", "rec-2", null, "delete-me"));

        pluginDataDao.deleteById("plugin-a", "detection", "rec-2");
        List<PluginDataEntity> remaining = pluginDataDao.getByType("plugin-a", "detection");

        assertThat(remaining).hasSize(1);
        assertThat(remaining.get(0).recordId).isEqualTo("rec-1");
    }
}
