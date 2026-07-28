package com.jwerba.checkin.model.registry;

import static com.google.common.truth.Truth.assertThat;

import com.jwerba.checkin.model.Day;
import com.jwerba.checkin.model.HolidayDay;
import com.jwerba.checkin.model.OfficeDay;

import org.junit.Test;

import java.time.LocalDate;
import java.util.Optional;

public class DayTypeRegistryTest {

    private final DayTypeRegistry registry = new DayTypeRegistry();
    private final LocalDate date = LocalDate.of(2026, 7, 6);

    @Test
    public void resolve_coreOffice_returnsAnOfficeDay() {
        Optional<Day> resolved = registry.resolve("core.office", date, null);

        assertThat(resolved.isPresent()).isTrue();
        assertThat(resolved.get()).isInstanceOf(OfficeDay.class);
    }

    @Test
    public void resolve_coreHoliday_returnsAHolidayDay() {
        Optional<Day> resolved = registry.resolve("core.holiday", date, null);

        assertThat(resolved.isPresent()).isTrue();
        assertThat(resolved.get()).isInstanceOf(HolidayDay.class);
    }

    /** FR-007: an unrecognized id resolves to "nothing" rather than a fallback type. */
    @Test
    public void resolve_unrecognizedId_returnsEmpty() {
        Optional<Day> resolved = registry.resolve("plugins.travel.worktravel", date, null);

        assertThat(resolved.isPresent()).isFalse();
    }
}
