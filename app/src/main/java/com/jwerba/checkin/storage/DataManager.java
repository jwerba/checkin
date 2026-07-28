package com.jwerba.checkin.storage;

import android.content.Context;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.Transformations;

import com.jwerba.checkin.model.Day;
import com.jwerba.checkin.model.registry.DayTypeRegistry;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;

public class DataManager {
    private static DataManager ourInstance = null;

    /**
     * Sentinel value for {@link #applySelection(LocalDate, String)} meaning
     * "remove this day's marking" — mirrors DayTypeActivity.ACTION_CLEAR.
     * Kept as a plain matching string literal rather than a cross-layer
     * constant reference, same pragmatic style already used for the
     * "dayType"/"date" Intent extra keys between MainActivity/DayTypeActivity.
     */
    public static final String CLEAR_SELECTION = "clear";

    private final Object lock = new Object();
    private boolean isDirty = true;
    private List<Day> inMemoryList = new ArrayList<>();

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final DayDao dayDao;
    private final DayTypeRegistry dayTypeRegistry;

    public static synchronized DataManager getInstance(Context context) {
        if (ourInstance == null) {
            ourInstance = new DataManager(context.getApplicationContext());
        }
        return ourInstance;
    }

    private DataManager(Context context) {
        this.dayDao = CheckinDatabase.getInstance(context).dayDao();
        this.dayTypeRegistry = new DayTypeRegistry();
    }

    public List<Day> get(int year, int month) {
        return getAll().stream()
                .filter(d -> d.getDate().getYear() == year && d.getDate().getMonthValue() == month)
                .collect(Collectors.toList());
    }

    public List<Day> getAll() {
        synchronized (lock) {
            if (isDirty) {
                inMemoryList = runOnExecutor(this::loadAllFromDb);
                isDirty = false;
            }
            return inMemoryList;
        }
    }

    /**
     * Reactive counterpart to {@link #getAll()}: emits whenever the
     * underlying Room table changes, regardless of which thread/component
     * wrote it, so observers don't need to manually re-fetch after a write.
     */
    public LiveData<List<Day>> getAllLiveData() {
        return Transformations.map(dayDao.observeAll(), this::toDays);
    }

    /**
     * Applies a selection coming from the day-type picker: either a stable
     * day-type id (marks the day with that type) or {@link #CLEAR_SELECTION}
     * (removes any marking for that date). An unrecognized, non-clear
     * selection is ignored rather than persisted (FR-007/FR-010 fallback —
     * shouldn't happen since the picker only offers known types).
     */
    public void applySelection(LocalDate date, String selection) {
        if (CLEAR_SELECTION.equals(selection)) {
            clear(date);
            return;
        }
        dayTypeRegistry.resolve(selection, date, null).ifPresent(this::add);
    }

    public void add(Day day) {
        runOnExecutor(() -> {
            writeToDb(day);
            return null;
        });
        synchronized (lock) {
            isDirty = true;
        }
    }

    /** Removes any persisted marking for {@code date}; a no-op if there was none. */
    public void clear(LocalDate date) {
        runOnExecutor(() -> {
            dayDao.deleteById(date.toEpochDay());
            return null;
        });
        synchronized (lock) {
            isDirty = true;
        }
    }

    private List<Day> loadAllFromDb() {
        return toDays(dayDao.getAll());
    }

    private List<Day> toDays(List<DayEntity> entities) {
        List<Day> days = new ArrayList<>();
        for (DayEntity entity : entities) {
            dayTypeRegistry.resolve(entity.type, LocalDate.ofEpochDay(entity.id), null)
                    .ifPresent(days::add);
        }
        return days;
    }

    private void writeToDb(Day day) {
        DayEntity entity = new DayEntity();
        entity.id = day.getDate().toEpochDay();
        entity.type = day.getTypeId().toStableId();
        dayDao.upsert(entity);
    }

    /**
     * Runs {@code task} on the single background executor and blocks the
     * caller until it finishes, keeping the same "data is visible right
     * after add()" behavior the old synchronous SQLiteOpenHelper calls had,
     * while satisfying Room's no-main-thread-queries requirement.
     */
    private <T> T runOnExecutor(Callable<T> task) {
        try {
            return executor.submit(task).get();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException(e);
        } catch (ExecutionException e) {
            Throwable cause = e.getCause() != null ? e.getCause() : e;
            throw new RuntimeException(cause);
        }
    }
}
