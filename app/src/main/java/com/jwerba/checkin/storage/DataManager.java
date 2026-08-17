package com.jwerba.checkin.storage;

import android.content.Context;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.Transformations;

import com.jwerba.checkin.extensions.plugins.PluginManager;
import com.jwerba.checkin.model.Day;
import com.jwerba.checkin.model.DayTypeId;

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
    private final Context context;

    public static synchronized DataManager getInstance(Context context) {
        if (ourInstance == null) {
            ourInstance = new DataManager(context.getApplicationContext());
        }
        return ourInstance;
    }

    private DataManager(Context context) {
        this.context = context;
        this.dayDao = CheckinDatabase.getInstance(context).dayDao();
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
     * {@code toDays} runs on whichever thread delivers the LiveData value
     * (the main thread) — it must stay pure computation, no Room access
     * (see {@link #toDays}).
     */
    public LiveData<List<Day>> getAllLiveData() {
        return Transformations.map(dayDao.observeAll(), this::toDays);
    }

    /**
     * Applies a selection coming from the day-type picker: either a stable
     * day-type id (marks the day with that type) or {@link #CLEAR_SELECTION}
     * (removes any marking for that date). {@code selection} always came
     * from a real row the picker just displayed (specs/005-configurable-day-types/
     * DayTypeActivity), and the foreign key on {@link DayEntity#type} rejects
     * anything that doesn't reference an existing "day_types" row at write
     * time — so no separate existence check is needed here.
     */
    public void applySelection(LocalDate date, String selection) {
        if (CLEAR_SELECTION.equals(selection)) {
            clear(date);
            return;
        }
        add(new Day(date, DayTypeId.fromStableId(selection), null));
    }

    public void add(Day day) {
        PluginManager pluginManager = PluginManager.getInstance(context);
        pluginManager.notifyBeforeDayChanged(day.getDate());
        runOnExecutor(() -> {
            writeToDb(day);
            return null;
        });
        synchronized (lock) {
            isDirty = true;
        }
        pluginManager.notifyDayChanged(day.getDate(), day.getTypeId());
        pluginManager.notifyAfterDayChanged(day.getDate(), day.getTypeId());
    }

    /** Removes any persisted marking for {@code date}; a no-op if there was none. */
    public void clear(LocalDate date) {
        PluginManager pluginManager = PluginManager.getInstance(context);
        pluginManager.notifyBeforeDayChanged(date);
        runOnExecutor(() -> {
            dayDao.deleteById(date.toEpochDay());
            return null;
        });
        synchronized (lock) {
            isDirty = true;
        }
        // specs/007-plugin-lifecycle-events/ FR-003: newType == null significa
        // que la marca se borró.
        pluginManager.notifyDayChanged(date, null);
        pluginManager.notifyAfterDayChanged(date, null);
    }

    private List<Day> loadAllFromDb() {
        return toDays(dayDao.getAll());
    }

    /**
     * Pure conversion, no Room access — every persisted {@code type} is
     * guaranteed by the "day_types" foreign key to be well-formed
     * (specs/005-configurable-day-types/), so this never needs to look
     * anything up, only parse the stableId back into a {@link DayTypeId}.
     */
    private List<Day> toDays(List<DayEntity> entities) {
        List<Day> days = new ArrayList<>();
        for (DayEntity entity : entities) {
            days.add(new Day(LocalDate.ofEpochDay(entity.id), DayTypeId.fromStableId(entity.type), null));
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
