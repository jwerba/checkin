package com.jwerba.checkin.plugins.geodetection;

import java.util.List;

/**
 * Coincidencia de una ubicación contra geofences guardadas — función pura, sin
 * {@code android.location.Location} (stub en el runner JVM de tests, spec 009
 * research.md #5), para poder testearse rápido sin depender de Android
 * (specs/010-geolocation-plugin/research.md #2).
 */
public final class GeofenceMatcher {

    private static final double EARTH_RADIUS_METERS = 6_371_000;

    private GeofenceMatcher() {
    }

    /**
     * Primera geofence (en el orden de la lista) cuya distancia al centro sea ≤ su radio,
     * o {@code null} si ninguna coincide (FR-012, spec.md: "primera guardada", no la más
     * cercana).
     */
    public static GeofencePayload findFirstMatch(double lat, double lng, List<GeofencePayload> geofences) {
        for (GeofencePayload geofence : geofences) {
            if (distanceMeters(lat, lng, geofence.lat, geofence.lng) <= geofence.radiusMeters) {
                return geofence;
            }
        }
        return null;
    }

    /** Distancia geodésica entre dos puntos (fórmula de Haversine), en metros. */
    static double distanceMeters(double lat1, double lng1, double lat2, double lng2) {
        double lat1Rad = Math.toRadians(lat1);
        double lat2Rad = Math.toRadians(lat2);
        double deltaLat = Math.toRadians(lat2 - lat1);
        double deltaLng = Math.toRadians(lng2 - lng1);

        double a = Math.sin(deltaLat / 2) * Math.sin(deltaLat / 2)
                + Math.cos(lat1Rad) * Math.cos(lat2Rad) * Math.sin(deltaLng / 2) * Math.sin(deltaLng / 2);
        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        return EARTH_RADIUS_METERS * c;
    }
}
