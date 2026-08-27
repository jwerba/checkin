package com.jwerba.checkin.plugins.geodetection;

import androidx.annotation.Nullable;

import com.jwerba.checkin.extensions.plugins.PluginDataRecord;

import org.json.JSONException;
import org.json.JSONObject;

/**
 * DTO de una geofence + su (de)serialización JSON dentro del {@code payload}
 * de un {@link PluginDataRecord} — specs/009-detection-plugin-base/,
 * research.md #5. {@code id} es el {@code recordId} del registro, no forma
 * parte del JSON serializado.
 */
public class GeofencePayload {

    private static final String KEY_NAME = "name";
    private static final String KEY_LAT = "lat";
    private static final String KEY_LNG = "lng";
    private static final String KEY_RADIUS = "radiusMeters";

    public final String id;
    @Nullable
    public final String name;
    public final double lat;
    public final double lng;
    public final double radiusMeters;

    public GeofencePayload(String id, @Nullable String name, double lat, double lng, double radiusMeters) {
        this.id = id;
        this.name = name;
        this.lat = lat;
        this.lng = lng;
        this.radiusMeters = radiusMeters;
    }

    public String toJson() {
        try {
            JSONObject json = new JSONObject();
            json.put(KEY_NAME, name == null ? JSONObject.NULL : name);
            json.put(KEY_LAT, lat);
            json.put(KEY_LNG, lng);
            json.put(KEY_RADIUS, radiusMeters);
            return json.toString();
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    public static GeofencePayload fromJson(String id, String json) {
        try {
            JSONObject obj = new JSONObject(json);
            String name = obj.isNull(KEY_NAME) ? null : obj.getString(KEY_NAME);
            return new GeofencePayload(id, name, obj.getDouble(KEY_LAT), obj.getDouble(KEY_LNG),
                    obj.getDouble(KEY_RADIUS));
        } catch (JSONException e) {
            throw new IllegalArgumentException("Invalid geofence payload: " + json, e);
        }
    }

    public static GeofencePayload fromRecord(PluginDataRecord record) {
        return fromJson(record.recordId, record.payload);
    }

    /** FR-008: radio > 0, lat en [-90,90], lng en [-180,180]. Sin radio máximo. */
    public enum ValidationError {
        NONE, INVALID_RADIUS, INVALID_LAT, INVALID_LNG
    }

    public static ValidationError validate(double lat, double lng, double radiusMeters) {
        if (Double.isNaN(radiusMeters) || Double.isInfinite(radiusMeters) || radiusMeters <= 0) {
            return ValidationError.INVALID_RADIUS;
        }
        if (Double.isNaN(lat) || lat < -90 || lat > 90) {
            return ValidationError.INVALID_LAT;
        }
        if (Double.isNaN(lng) || lng < -180 || lng > 180) {
            return ValidationError.INVALID_LNG;
        }
        return ValidationError.NONE;
    }
}
