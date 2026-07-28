package com.jwerba.checkin.settings;

import static org.junit.Assert.assertThrows;

import org.junit.Test;

/**
 * Only exercises the range validation, which specs/003-configurable-quota/
 * requires to happen before setQuotaPercent ever touches Context — that's
 * what lets this run as a fast host-JVM test with a null Context instead of
 * needing instrumentation. Persistence itself is covered by the instrumented
 * ConfigurationSettingsTest in app/src/androidTest.
 */
public class ConfigurationSettingsTest {

    @Test
    public void setQuotaPercent_belowZero_throwsWithoutTouchingContext() {
        assertThrows(IllegalArgumentException.class,
                () -> ConfigurationSettings.getInstance().setQuotaPercent(null, -1));
    }

    @Test
    public void setQuotaPercent_above100_throwsWithoutTouchingContext() {
        assertThrows(IllegalArgumentException.class,
                () -> ConfigurationSettings.getInstance().setQuotaPercent(null, 150));
    }
}
