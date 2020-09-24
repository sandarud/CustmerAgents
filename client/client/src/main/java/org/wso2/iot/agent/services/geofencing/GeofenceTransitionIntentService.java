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
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.Log;
import android.widget.Toast;

import com.google.android.gms.location.Geofence;
import com.google.android.gms.location.GeofenceStatusCodes;
import com.google.android.gms.location.GeofencingEvent;

import org.wso2.iot.agent.AndroidAgentException;
import org.wso2.iot.agent.R;
import org.wso2.iot.agent.activities.BackgroundActivity;
import org.wso2.iot.agent.services.operation.OperationProcessor;
import org.wso2.iot.agent.utils.CommonUtils;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;

import java.util.List;
import java.util.Set;

public class GeofenceTransitionIntentService extends BroadcastReceiver {
    private static final String TAG = GeofenceTransitionIntentService.class.getSimpleName();
    /**
     * Creates an IntentService.  Invoked by your subclass's constructor.
     */
    private OperationProcessor operationProcessor;
    @Override
    public void onReceive(Context context, Intent intent) {
        GeofencingEvent geofencingEvent = GeofencingEvent.fromIntent(intent);
        if (geofencingEvent.hasError()) {
            String errorMessage = GeofenceStatusCodes.getStatusCodeString(geofencingEvent.getErrorCode());
            Log.e(TAG, errorMessage);
            return;
        }

        int geofenceTransition = geofencingEvent.getGeofenceTransition();
        if (geofenceTransition == Geofence.GEOFENCE_TRANSITION_ENTER) {
            List<Geofence> triggeringGeofences = geofencingEvent.getTriggeringGeofences();
            // Get the transition details as a String.
            Intent intent2 = new Intent(context, BackgroundActivity.class);
            CommonUtils.displayNotification(context,
                                            R.drawable.data_encryption_96,
                                            "Entered Geo fence",
                                            "You've entered to a geofence",
                                            intent2,
                                            Constants.GeoFence.GEOFENCE_NOTIFICATION_TAG,
                                            100);
            Log.i(TAG, "++++++++Enter+++++");
        } else if (geofenceTransition == Geofence.GEOFENCE_TRANSITION_EXIT) {
            List<Geofence> triggeringGeofences = geofencingEvent.getTriggeringGeofences();
            // Get the transition details as a String.
            Log.i(TAG, "=====++++++++EXITED+++++=====");
            Intent intent2 = new Intent(context, BackgroundActivity.class);
            CommonUtils.displayNotification(context,
                                            R.drawable.data_encryption_96,
                                            "Exited from geofence",
                                            "You've exited from a geofence",
                                            intent2,
                                            Constants.GeoFence.GEOFENCE_NOTIFICATION_TAG,
                                            100);
        } else if (geofenceTransition == Geofence.GEOFENCE_TRANSITION_DWELL) {
            List<Geofence> triggeringGeofences = geofencingEvent.getTriggeringGeofences();
            // Get the transition details as a String.
            Log.i(TAG, "=====++++++++Dwelling+++++=====");
            Intent intent2 = new Intent(context, BackgroundActivity.class);
            CommonUtils.displayNotification(context,
                                            R.drawable.data_encryption_96,
                                            "Dwelling",
                                            "You've dwelling in a geofence",
                                            intent2,
                                            Constants.GeoFence.GEOFENCE_NOTIFICATION_TAG,
                                            100);
        }
    }

    /*@Override
    protected void onHandleIntent(Intent intent) {

    }*/
}
