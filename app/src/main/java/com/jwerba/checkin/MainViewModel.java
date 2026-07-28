package com.jwerba.checkin;

import android.content.Context;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.jwerba.checkin.model.Day;
import com.jwerba.checkin.settings.ConfigurationSettings;
import com.jwerba.checkin.storage.DataManager;

import java.time.LocalDate;
import java.util.List;

import javax.inject.Inject;

import dagger.hilt.android.lifecycle.HiltViewModel;
import dagger.hilt.android.qualifiers.ApplicationContext;

@HiltViewModel
public class MainViewModel extends ViewModel {

    private final DataManager dataManager;
    private final Context context;
    private final MutableLiveData<int[]> currentPage = new MutableLiveData<>();
    private final MediatorLiveData<CalendarUiState> uiState = new MediatorLiveData<>();

    @Inject
    public MainViewModel(DataManager dataManager, @ApplicationContext Context context) {
        this.dataManager = dataManager;
        this.context = context;
        LiveData<List<Day>> allDays = dataManager.getAllLiveData();
        uiState.addSource(currentPage, page -> recompute(page, allDays.getValue()));
        uiState.addSource(allDays, days -> recompute(currentPage.getValue(), days));
    }

    private void recompute(int[] page, List<Day> allDays) {
        if (page == null || allDays == null) {
            return;
        }
        // Read fresh on every recompute (not cached) so a quota change made in
        // GeneralActivity takes effect without restarting the app — see
        // MainActivity.onResume(), which re-triggers this via onCalendarPageChanged.
        int quotaPercent = ConfigurationSettings.getInstance().getQuotaPercent(context);
        double quotaRatio = quotaPercent / 100.0;
        uiState.setValue(CalendarUiState.compute(page[0], page[1], allDays, quotaRatio));
    }

    public LiveData<CalendarUiState> getUiState() {
        return uiState;
    }

    public void onCalendarPageChanged(int year, int month) {
        currentPage.setValue(new int[]{year, month});
    }

    /**
     * {@code selection} is either a stable day-type id (e.g. "core.office")
     * or {@link DataManager#CLEAR_SELECTION} — see DataManager.applySelection.
     * No manual refresh needed either way: the write goes through Room,
     * whose LiveData (wired in the constructor above) re-emits on its own and
     * flows back through recompute().
     */
    public void onDateDetailsChanged(LocalDate date, String selection) {
        dataManager.applySelection(date, selection);
    }
}
