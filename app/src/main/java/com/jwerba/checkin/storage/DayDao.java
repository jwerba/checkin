package com.jwerba.checkin.storage;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import java.util.List;

@Dao
public interface DayDao {

    @Query("SELECT * FROM dates")
    List<DayEntity> getAll();

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void upsert(DayEntity entity);

    @Query("DELETE FROM dates WHERE id = :id")
    void deleteById(long id);
}
