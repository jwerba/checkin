package com.jwerba.checkin.storage;

import android.content.Context;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.Transformations;

import com.jwerba.checkin.model.Day;
import com.jwerba.checkin.model.DayType;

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

    private final Object lock = new Object();
    private boolean isDirty = true;
    private List<Day> inMemoryList = new ArrayList<>();

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final DayDao dayDao;

    public static synchronized DataManager getInstance(Context context) {
        if (ourInstance == null) {
            ourInstance = new DataManager(context.getApplicationContext());
        }
        return ourInstance;
    }

    private DataManager(Context context) {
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
     * wrote it (e.g. DetectionWorker running in the background), so
     * observers don't need to manually re-fetch after a write.
     */
    public LiveData<List<Day>> getAllLiveData() {
        return Transformations.map(dayDao.observeAll(), entities -> {
            List<Day> days = new ArrayList<>();
            for (DayEntity entity : entities) {
                days.add(new Day(LocalDate.ofEpochDay(entity.id), DayType.fromId(entity.type)));
            }
            return days;
        });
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

    private List<Day> loadAllFromDb() {
        List<Day> days = new ArrayList<>();
        for (DayEntity entity : dayDao.getAll()) {
            days.add(new Day(LocalDate.ofEpochDay(entity.id), DayType.fromId(entity.type)));
        }
        return days;
    }

    private void writeToDb(Day day) {
        long epochDay = day.getDate().toEpochDay();
        if (day.getDayType() == DayType.REGULAR_DAY) {
            dayDao.deleteById(epochDay);
        } else {
            DayEntity entity = new DayEntity();
            entity.id = epochDay;
            entity.type = day.getDayType().getId();
            dayDao.upsert(entity);
        }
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
