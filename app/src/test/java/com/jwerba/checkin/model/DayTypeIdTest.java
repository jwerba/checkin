package com.jwerba.checkin.model;

import static com.google.common.truth.Truth.assertThat;
import static org.junit.Assert.assertThrows;

import org.junit.Test;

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
    public void customId_composesWithTheCustomPrefix() {
        DayTypeId id = DayTypeId.custom("a1b2c3");

        assertThat(id.toStableId()).isEqualTo("custom.a1b2c3");
    }

    @Test
    public void equals_isBasedOnTheComposedStableId() {
        assertThat(DayTypeId.core("office")).isEqualTo(DayTypeId.core("office"));
        assertThat(DayTypeId.core("office")).isNotEqualTo(DayTypeId.core("holiday"));
    }

    @Test
    public void fromStableId_roundTripsCoreIds() {
        DayTypeId id = DayTypeId.core("holiday");

        assertThat(DayTypeId.fromStableId(id.toStableId())).isEqualTo(id);
    }

    @Test
    public void fromStableId_roundTripsCustomIds() {
        DayTypeId id = DayTypeId.custom("a1b2c3");

        assertThat(DayTypeId.fromStableId(id.toStableId())).isEqualTo(id);
    }

    @Test
    public void fromStableId_roundTripsPluginIds() {
        DayTypeId id = DayTypeId.plugin("travel", "worktravel");

        assertThat(DayTypeId.fromStableId(id.toStableId())).isEqualTo(id);
    }

    @Test
    public void fromStableId_rejectsAnUnrecognizedNamespace() {
        assertThrows(IllegalArgumentException.class, () -> DayTypeId.fromStableId("unknown.office"));
    }
}
