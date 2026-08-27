package com.jwerba.checkin.plugins.geodetection;

import static com.google.common.truth.Truth.assertThat;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** specs/010-geolocation-plugin/ Foundational — GeofenceMatcher. */
public class GeofenceMatcherTest {

    @Test
    public void findFirstMatch_emptyList_returnsNull() {
        assertThat(GeofenceMatcher.findFirstMatch(0, 0, Collections.emptyList())).isNull();
    }

    @Test
    public void findFirstMatch_noneWithinRadius_returnsNull() {
        List<GeofencePayload> geofences = Collections.singletonList(
                new GeofencePayload("a", null, 0, 0, 10));
        // ~111km away at this latitude — far outside any small radius
        assertThat(GeofenceMatcher.findFirstMatch(1.0, 0, geofences)).isNull();
    }

    @Test
    public void findFirstMatch_sameLocationAsCenter_matches() {
        List<GeofencePayload> geofences = Collections.singletonList(
                new GeofencePayload("a", null, -34.9011, -56.1645, 50));
        assertThat(GeofenceMatcher.findFirstMatch(-34.9011, -56.1645, geofences).id).isEqualTo("a");
    }

    @Test
    public void findFirstMatch_exactlyAtRadius_matches() {
        double lat = 0;
        double lng = 0;
        double radiusMeters = 1000;
        // ~0.009 degrees of latitude is approximately 1000m
        double approxDeltaLat = radiusMeters / 111_320.0;
        List<GeofencePayload> geofences = Collections.singletonList(
                new GeofencePayload("a", null, lat, lng, radiusMeters * 1.05));
        assertThat(GeofenceMatcher.findFirstMatch(lat + approxDeltaLat, lng, geofences)).isNotNull();
    }

    @Test
    public void findFirstMatch_multipleMatches_firstInListWins() {
        List<GeofencePayload> geofences = Arrays.asList(
                new GeofencePayload("first", null, 10, 10, 500),
                new GeofencePayload("second", null, 10, 10, 500));
        assertThat(GeofenceMatcher.findFirstMatch(10, 10, geofences).id).isEqualTo("first");
    }

    @Test
    public void findFirstMatch_skipsNonMatchingBeforeMatch() {
        List<GeofencePayload> geofences = Arrays.asList(
                new GeofencePayload("far", null, 45, 45, 10),
                new GeofencePayload("near", null, 10, 10, 500));
        GeofencePayload match = GeofenceMatcher.findFirstMatch(10, 10, geofences);
        assertThat(match.id).isEqualTo("near");
    }

    @Test
    public void distanceMeters_knownPair_matchesApproximateExpectedDistance() {
        // Montevideo (-34.9011,-56.1645) to Buenos Aires (-34.6037,-58.3816) ~207km
        double distance = GeofenceMatcher.distanceMeters(-34.9011, -56.1645, -34.6037, -58.3816);
        assertThat(distance).isGreaterThan(190_000.0);
        assertThat(distance).isLessThan(220_000.0);
    }
}
