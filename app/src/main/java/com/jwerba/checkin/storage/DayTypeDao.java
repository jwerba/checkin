package com.jwerba.checkin.storage;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import java.util.List;

@Dao
public interface DayTypeDao {

    @Query("SELECT * FROM day_types")
    List<DayTypeEntity> getAll();

    @Query("SELECT * FROM day_types")
    LiveData<List<DayTypeEntity>> observeAll();

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void upsert(DayTypeEntity entity);

    /**
     * Callers MUST verify the target row has {@code deletable == true}
     * before invoking this — see
     * specs/005-configurable-day-types/research.md #4. Cascade-deleting the
     * associated {@code dates} rows is handled by the {@code ON DELETE
     * CASCADE} foreign key declared on {@link DayEntity#type}, not by
     * application code here.
     */
    @Query("DELETE FROM day_types WHERE stableId = :stableId")
    void deleteById(String stableId);
}
