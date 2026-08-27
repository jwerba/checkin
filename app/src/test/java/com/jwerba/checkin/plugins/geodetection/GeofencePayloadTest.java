package com.jwerba.checkin.plugins.geodetection;

import static com.google.common.truth.Truth.assertThat;

import org.junit.Test;

/** specs/009-detection-plugin-base/ US1 — round-trip JSON y validación FR-008. */
public class GeofencePayloadTest {

    @Test
    public void toJson_fromJson_roundTripsWithName() {
        GeofencePayload original = new GeofencePayload("id-1", "Oficina", -34.9, -56.2, 150.0);
        GeofencePayload parsed = GeofencePayload.fromJson("id-1", original.toJson());

        assertThat(parsed.id).isEqualTo("id-1");
        assertThat(parsed.name).isEqualTo("Oficina");
        assertThat(parsed.lat).isEqualTo(-34.9);
        assertThat(parsed.lng).isEqualTo(-56.2);
        assertThat(parsed.radiusMeters).isEqualTo(150.0);
    }

    @Test
    public void toJson_fromJson_roundTripsWithoutName() {
        GeofencePayload original = new GeofencePayload("id-2", null, 1.0, 2.0, 50.0);
        GeofencePayload parsed = GeofencePayload.fromJson("id-2", original.toJson());

        assertThat(parsed.name).isNull();
    }

    @Test
    public void validate_rejectsZeroOrNegativeRadius() {
        assertThat(GeofencePayload.validate(0, 0, 0))
                .isEqualTo(GeofencePayload.ValidationError.INVALID_RADIUS);
        assertThat(GeofencePayload.validate(0, 0, -5))
                .isEqualTo(GeofencePayload.ValidationError.INVALID_RADIUS);
    }

    @Test
    public void validate_acceptsAnyPositiveRadius_noUpperBound() {
        assertThat(GeofencePayload.validate(0, 0, 1_000_000))
                .isEqualTo(GeofencePayload.ValidationError.NONE);
    }

    @Test
    public void validate_rejectsLatOutOfRange() {
        assertThat(GeofencePayload.validate(90.1, 0, 10))
                .isEqualTo(GeofencePayload.ValidationError.INVALID_LAT);
        assertThat(GeofencePayload.validate(-90.1, 0, 10))
                .isEqualTo(GeofencePayload.ValidationError.INVALID_LAT);
    }

    @Test
    public void validate_rejectsLngOutOfRange() {
        assertThat(GeofencePayload.validate(0, 180.1, 10))
                .isEqualTo(GeofencePayload.ValidationError.INVALID_LNG);
        assertThat(GeofencePayload.validate(0, -180.1, 10))
                .isEqualTo(GeofencePayload.ValidationError.INVALID_LNG);
    }

    @Test
    public void validate_acceptsBoundaryValues() {
        assertThat(GeofencePayload.validate(90, 180, 1))
                .isEqualTo(GeofencePayload.ValidationError.NONE);
        assertThat(GeofencePayload.validate(-90, -180, 1))
                .isEqualTo(GeofencePayload.ValidationError.NONE);
    }
}
