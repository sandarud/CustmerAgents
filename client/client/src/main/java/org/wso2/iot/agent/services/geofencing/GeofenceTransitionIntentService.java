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

import android.annotation.Nullable;
import android.app.IntentService;
import android.content.Context;
import android.content.Intent;
import android.util.Log;
import android.widget.Toast;

import com.google.android.gms.location.Geofence;
import com.google.android.gms.location.GeofencingEvent;

import org.wso2.iot.agent.utils.Constants;

import java.util.List;

public class GeofenceTransitionIntentService extends IntentService {
    private static final String TAG = GeofenceTransitionIntentService.class.getSimpleName();
    /**
     * Creates an IntentService.  Invoked by your subclass's constructor.
     */
    public GeofenceTransitionIntentService() {
        super(GeofenceTransitionIntentService.class.getName());
    }

    @Override
    protected void onHandleIntent(@Nullable Intent intent) {
        if (intent != null) {
            if (intent.hasExtra(Constants.GeoFence.FENCE_ID)) {
                int fenceId = intent.getIntExtra(Constants.GeoFence.FENCE_ID, -1);

            }
            GeofencingEvent geofencingEvent = GeofencingEvent.fromIntent(intent);
            if (geofencingEvent.hasError()) {
                /*String errorMessage = GeofenceErrorMessages.getErrorString(this,
                                                                          geofencingEvent.getErrorCode());
                Log.e(TAG, errorMessage);*/
                //TODO
                return;
            }

            // Get the transition type.
            int geofenceTransition = geofencingEvent.getGeofenceTransition();

            // Test that the reported transition was of interest.
            if (geofenceTransition == Geofence.GEOFENCE_TRANSITION_ENTER) {

                /*// Get the geofences that were triggered. A single event can trigger
                // multiple geofences.
                List<Geofence> triggeringGeofences = geofencingEvent.getTriggeringGeofences();

                // Get the transition details as a String.
                String geofenceTransitionDetails = getGeofenceTransitionDetails(
                        this,
                        geofenceTransition,
                        triggeringGeofences
                );

                // Send notification and log the transition details.
                sendNotification(geofenceTransitionDetails);
                Log.i(TAG, geofenceTransitionDetails);*/

                Toast.makeText(this, "Entered to the geofence Hell yeah", Toast.LENGTH_LONG).show();
                Log.i(TAG, "Entered to location");
            } else if (geofenceTransition == Geofence.GEOFENCE_TRANSITION_EXIT) {
                Toast.makeText(this, "Exit from the geofence Hell Yeah", Toast.LENGTH_LONG).show();
                Log.i(TAG, "Exited from location");
            } else {
                Toast.makeText(this, "Error", Toast.LENGTH_LONG).show();
            }
        }
    }

    private void sendNotification(String geofenceTransitionDetails) {

    }

    private String getGeofenceTransitionDetails(Context context,
                                                int geofenceTransition, List<Geofence> triggeringGeofences) {
        return null;
    }
}
