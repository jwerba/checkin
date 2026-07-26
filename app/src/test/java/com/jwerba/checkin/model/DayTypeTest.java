package com.jwerba.checkin.model;

import static com.google.common.truth.Truth.assertThat;

import org.junit.Test;

public class DayTypeTest {

    @Test
    public void fromId_roundTripsForEveryKnownId() {
        for (DayType type : DayType.values()) {
            assertThat(DayType.fromId(type.getId())).isEqualTo(type);
        }
    }

    @Test
    public void fromId_unknownIdDefaultsToRegularDay() {
        assertThat(DayType.fromId(99)).isEqualTo(DayType.REGULAR_DAY);
        assertThat(DayType.fromId(-1)).isEqualTo(DayType.REGULAR_DAY);
    }

    @Test
    public void getId_matchesTheStoredPersistenceValueForEachType() {
        assertThat(DayType.OFFICE_DAY.getId()).isEqualTo(0);
        assertThat(DayType.WFA_DAY.getId()).isEqualTo(1);
        assertThat(DayType.HOLIDAY_DAY.getId()).isEqualTo(2);
        assertThat(DayType.VERIFIED_OFFICE_DAY.getId()).isEqualTo(3);
        assertThat(DayType.REGULAR_DAY.getId()).isEqualTo(-1);
    }
}
