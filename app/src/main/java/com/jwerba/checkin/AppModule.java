package com.jwerba.checkin;

import android.content.Context;

import com.jwerba.checkin.storage.CheckinDatabase;
import com.jwerba.checkin.storage.DataManager;
import com.jwerba.checkin.storage.DayTypeDao;

import javax.inject.Singleton;

import dagger.Module;
import dagger.Provides;
import dagger.hilt.InstallIn;
import dagger.hilt.android.qualifiers.ApplicationContext;
import dagger.hilt.components.SingletonComponent;

/**
 * DataManager/DetectionStrategyManager keep their own manually-managed
 * singletons (getInstance(Context)) rather than an @Inject constructor,
 * because PluginContext still calls DataManager.getInstance(...) directly
 * (the plugin subsystem is frozen — see roadmap Fase 2). These @Provides
 * methods just let Hilt-managed classes (e.g. MainViewModel) obtain the
 * same singleton instances without depending on that static API directly.
 */
@Module
@InstallIn(SingletonComponent.class)
public class AppModule {

    @Provides
    @Singleton
    public DataManager provideDataManager(@ApplicationContext Context context) {
        return DataManager.getInstance(context);
    }

    @Provides
    @Singleton
    public DetectionStrategyManager provideDetectionStrategyManager(@ApplicationContext Context context) {
        return DetectionStrategyManager.getInstance(context);
    }

    @Provides
    @Singleton
    public DayTypeDao provideDayTypeDao(@ApplicationContext Context context) {
        return CheckinDatabase.getInstance(context).dayTypeDao();
    }
}
