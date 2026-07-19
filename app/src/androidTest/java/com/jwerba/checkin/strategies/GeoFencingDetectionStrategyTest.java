package com.jwerba.checkin.strategies;

import static com.google.common.truth.Truth.assertThat;

import android.content.Context;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * Exercises the fix from Fase 1: check() used to be hardcoded to always
 * return true. It now reflects whatever GeofenceBroadcastReceiver last
 * persisted via setInsideGeofence().
 */
@RunWith(AndroidJUnit4.class)
public class GeoFencingDetectionStrategyTest {

    private final Context context = ApplicationProvider.getApplicationContext();

    @Test
    public void check_reflectsLastPersistedEnterTransition() {
        GeoFencingDetectionStrategy.setInsideGeofence(context, true);

        DetectionResult result = new GeoFencingDetectionStrategy(context).check();

        assertThat(result.isDetected()).isTrue();
    }

    @Test
    public void check_reflectsLastPersistedExitTransition() {
        GeoFencingDetectionStrategy.setInsideGeofence(context, false);

        DetectionResult result = new GeoFencingDetectionStrategy(context).check();

        assertThat(result.isDetected()).isFalse();
    }

    @Test
    public void check_neverReturnsAHardcodedConstant() {
        GeoFencingDetectionStrategy.setInsideGeofence(context, true);
        assertThat(new GeoFencingDetectionStrategy(context).check().isDetected()).isTrue();

        GeoFencingDetectionStrategy.setInsideGeofence(context, false);
        assertThat(new GeoFencingDetectionStrategy(context).check().isDetected()).isFalse();
    }
}
