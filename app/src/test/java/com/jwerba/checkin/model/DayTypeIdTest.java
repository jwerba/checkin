package com.jwerba.checkin.model;

import static com.google.common.truth.Truth.assertThat;

import org.junit.Test;

import java.time.LocalDate;

public class DayTypeIdTest {

    @Test
    public void coreId_composesWithTheCorePrefix() {
        assertThat(DayTypeId.core("office").toStableId()).isEqualTo("core.office");
    }

    @Test
    public void pluginId_composesWithThePluginsPrefixAndNamespace() {
        DayTypeId id = DayTypeId.plugin("travel", "worktravel");

        assertThat(id.toStableId()).isEqualTo("plugins.travel.worktravel");
    }

    @Test
    public void equals_isBasedOnTheComposedStableId() {
        assertThat(DayTypeId.core("office")).isEqualTo(DayTypeId.core("office"));
        assertThat(DayTypeId.core("office")).isNotEqualTo(DayTypeId.core("holiday"));
    }

    @Test
    public void officeDay_hasTheExpectedTypeIdAndCountsAsPresent() {
        OfficeDay day = new OfficeDay(LocalDate.of(2026, 7, 6));

        assertThat(day.getTypeId()).isEqualTo(DayTypeId.core("office"));
        assertThat(day.countsAsPresent()).isTrue();
    }

    @Test
    public void holidayDay_hasTheExpectedTypeIdAndCountsAsPresent() {
        HolidayDay day = new HolidayDay(LocalDate.of(2026, 7, 9));

        assertThat(day.getTypeId()).isEqualTo(DayTypeId.core("holiday"));
        assertThat(day.countsAsPresent()).isTrue();
    }
}
