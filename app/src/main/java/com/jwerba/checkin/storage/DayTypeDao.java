package com.jwerba.checkin.storage;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import java.util.List;

@Dao
public interface DayTypeDao {

    /**
     * Explicit, stable ordering — not just the table's default rowid order —
     * because {@link #upsert} uses {@code OnConflictStrategy.REPLACE}, which
     * makes SQLite delete-then-reinsert the row on every edit (a new
     * rowid), silently reordering an un-sorted query's results (e.g.
     * editing Office's icon would otherwise bump it to the end of the
     * list, after every custom type). Office/Holiday always sort first, in
     * that fixed order (only two protected stableIds ever exist); custom
     * types follow alphabetically by name.
     */
    String ORDER_BY_CORE_FIRST_THEN_NAME =
            "ORDER BY CASE stableId WHEN 'core.office' THEN 0 WHEN 'core.holiday' THEN 1 ELSE 2 END, name ASC";

    @Query("SELECT * FROM day_types " + ORDER_BY_CORE_FIRST_THEN_NAME)
    List<DayTypeEntity> getAll();

    @Query("SELECT * FROM day_types " + ORDER_BY_CORE_FIRST_THEN_NAME)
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
