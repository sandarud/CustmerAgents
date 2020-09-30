/*
 * Copyright (C) 2020. Entgra (Pvt) Ltd, https://entgra.io
 * All Rights Reserved.
 *
 * Unauthorized copying/redistribution of this file, via any medium
 * is strictly prohibited.
 * Proprietary and confidential.
 *
 * Licensed under the Entgra Commercial License,
 * Version 1.0 (the "License");
 * you may not use this file except in compliance with the License.
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied.  See the License for the
 * specific language governing permissions and limitations
 * under the License.
 *
 * You may obtain a copy of the License at
 * https://entgra.io/licenses/entgra-commercial/1.0
 */

package org.wso2.iot.agent.services.geofencing;

import android.Manifest;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.util.Log;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.core.app.ActivityCompat;

import com.google.android.gms.location.Geofence;
import com.google.android.gms.location.GeofencingClient;
import com.google.android.gms.location.GeofencingRequest;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.tasks.OnFailureListener;
import com.google.android.gms.tasks.OnSuccessListener;
import com.google.android.gms.tasks.Task;

import org.wso2.iot.agent.beans.GeofenceData;
import org.wso2.iot.agent.beans.Operation;
import org.wso2.iot.agent.utils.Constants;

import java.util.ArrayList;
import java.util.List;

public class GeofenceRequestManager {
    private static final String TAG = GeofenceRequestManager.class.getSimpleName();
    private final Context context;
    private GeofencingClient geofencingClient;
    private List<Geofence> geoFenceList = new ArrayList<>();
    private PendingIntent geoFencePendingIntent;

    public GeofenceRequestManager(Context context) {
        geofencingClient = LocationServices.getGeofencingClient(context);
        this.context = context;
    }

    public boolean createGeoFences(List<GeofenceData> geofenceList) {
        if (geofenceList != null && !geofenceList.isEmpty()) {
            for (GeofenceData geofenceData : geofenceList) {
                configureGeoFence(geofenceData);
            }
            addGeoFences();
        }
        return true; //TODO handle
    }


    private void configureGeoFence(GeofenceData geofenceData) {
        if (geofenceData != null) {
            Geofence fence = new Geofence.Builder()
                    .setRequestId(geofenceData.getName())
                    .setCircularRegion(geofenceData.getLongitude(), geofenceData.getLatitude(),
                                       geofenceData.getRadius())
                    .setExpirationDuration(Geofence.NEVER_EXPIRE)
                    .setTransitionTypes(Geofence.GEOFENCE_TRANSITION_ENTER |
                                        Geofence.GEOFENCE_TRANSITION_EXIT |
                                        Geofence.GEOFENCE_TRANSITION_DWELL)
                    .setLoiteringDelay(3000)
                    .build();
            geoFenceList.add(fence);
        }
    }

    private void addGeoFences() {
        if (!geoFenceList.isEmpty()) {
            if (ActivityCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
                return;
                //TODO handle
            }
            for (Geofence geofence : geoFenceList) {
                geofencingClient
                        .addGeofences(getGeoFencingRequest(geofence), getGeoFencePendingIntent())
                        .addOnSuccessListener(new OnSuccessListener<Void>() {
                            @Override
                            public void onSuccess(Void aVoid) {
                                Toast.makeText(context, "Added", Toast.LENGTH_LONG).show();
                            }
                        }).addOnFailureListener(new OnFailureListener() {
                    @Override
                    public void onFailure(@NonNull Exception e) {
                        Toast.makeText(context, "Failed", Toast.LENGTH_LONG).show();
                    }
                });
            }
        }
    }

    private GeofencingRequest getGeoFencingRequest(Geofence geofence) {
        GeofencingRequest.Builder builder = new GeofencingRequest.Builder();
        builder.setInitialTrigger(GeofencingRequest.INITIAL_TRIGGER_EXIT);
        builder.addGeofence(geofence);
        return builder.build();
    }

    private PendingIntent getGeoFencePendingIntent() {
        Intent intent = new Intent(context, GeofenceTransitionIntentService.class);
        geoFencePendingIntent = PendingIntent.getBroadcast(context, 0, intent,
                                                         PendingIntent.FLAG_UPDATE_CURRENT);
        return geoFencePendingIntent;
    }
}
