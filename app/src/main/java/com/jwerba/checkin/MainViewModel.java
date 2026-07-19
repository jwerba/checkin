package com.jwerba.checkin;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.jwerba.checkin.model.Day;
import com.jwerba.checkin.storage.DataManager;

import java.util.List;

import javax.inject.Inject;

import dagger.hilt.android.lifecycle.HiltViewModel;

@HiltViewModel
public class MainViewModel extends ViewModel {

    private final DataManager dataManager;
    private final MutableLiveData<int[]> currentPage = new MutableLiveData<>();
    private final MediatorLiveData<CalendarUiState> uiState = new MediatorLiveData<>();

    @Inject
    public MainViewModel(DataManager dataManager) {
        this.dataManager = dataManager;
        LiveData<List<Day>> allDays = dataManager.getAllLiveData();
        uiState.addSource(currentPage, page -> recompute(page, allDays.getValue()));
        uiState.addSource(allDays, days -> recompute(currentPage.getValue(), days));
    }

    private void recompute(int[] page, List<Day> allDays) {
        if (page == null || allDays == null) {
            return;
        }
        uiState.setValue(CalendarUiState.compute(page[0], page[1], allDays));
    }

    public LiveData<CalendarUiState> getUiState() {
        return uiState;
    }

    public void onCalendarPageChanged(int year, int month) {
        currentPage.setValue(new int[]{year, month});
    }

    public void onDateDetailsChanged(Day day) {
        // No manual refresh needed: dataManager.add() writes through Room,
        // whose LiveData (wired in the constructor above) re-emits on its
        // own and flows back through recompute().
        dataManager.add(day);
    }
}
