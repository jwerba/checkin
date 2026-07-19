package com.jwerba.checkin.geolocation;

import static android.widget.Toast.LENGTH_SHORT;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.Log;
import android.widget.Toast;

import com.google.android.gms.location.Geofence;
import com.google.android.gms.location.GeofenceStatusCodes;
import com.google.android.gms.location.GeofencingEvent;
import com.jwerba.checkin.strategies.GeoFencingDetectionStrategy;

public class GeofenceBroadcastReceiver extends BroadcastReceiver {

    private static final String TAG = "GeofenceBroadcastReceiver";

    public GeofenceBroadcastReceiver(){

    }

    public void onReceive(Context context, Intent intent) {
        GeofencingEvent geofencingEvent = GeofencingEvent.fromIntent(intent);
        if (geofencingEvent == null) {
            Log.e(TAG, "onReceive: intent did not contain a GeofencingEvent, ignoring");
            return;
        }
        if (geofencingEvent.hasError()) {
            String errorMessage = GeofenceStatusCodes.getStatusCodeString(geofencingEvent.getErrorCode());
            Log.e(TAG, errorMessage);
            return;
        }

        // Get the transition type.
        int geofenceTransition = geofencingEvent.getGeofenceTransition();
        if (Geofence.GEOFENCE_TRANSITION_ENTER == geofenceTransition) {
            GeoFencingDetectionStrategy.setInsideGeofence(context, true);
            Toast.makeText(context, "entering_geofence", LENGTH_SHORT).show();
        } else if (Geofence.GEOFENCE_TRANSITION_EXIT == geofenceTransition) {
            GeoFencingDetectionStrategy.setInsideGeofence(context, false);
            Toast.makeText(context, "exiting_geofence", LENGTH_SHORT).show();
        }
    }
}
