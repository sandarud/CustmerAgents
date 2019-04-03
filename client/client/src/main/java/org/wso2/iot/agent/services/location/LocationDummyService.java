/*
 *  Copyright (c) 2018, Entgra (Pvt) Ltd. (http://www.wso2.org) All Rights Reserved.
 *
 *  Entgra (Pvt) Ltd licenses this file to you under the Apache License,
 *  Version 2.0 (the "License"); you may not use this file except
 *  in compliance with the License.
 *  You may obtain a copy of the License at
 *
 *  http://www.apache.org/licenses/LICENSE-2.0
 *
 *  Unless required by applicable law or agreed to in writing,
 *  software distributed under the License is distributed on an
 *  "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 *  KIND, either express or implied. See the License for the
 *  specific language governing permissions and limitations
 *  under the License.
 */

package org.wso2.iot.agent.services.location;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.IBinder;
import android.support.annotation.RequiresApi;
import android.support.v4.app.NotificationCompat;
import android.util.Log;

import org.wso2.iot.agent.utils.CommonUtils;

/**
 * This is a dummy service to workaround the background service creation restrictions.
 * With Android O, it is no longer allowed for a background application to create background
 * service. However when the device is rebooted, the agent application has a Boot_completed receiver
 * called AgentStartupReceiver. Since location service needs to be initiated at boot completion,
 * LocationService is initiated here with startService. However this throws an exception starting
 * from Android O. In order to create a service from background, Android now requires a call to
 * startForegroundService which put a notification to the notification tray area. To over come this,
 * A Dummy service is created a which is a foreground service invoked by startForegroundService
 * and as soon as the onCreate of LocationDummyService is called, a new background service is created
 * and the foreground service is destroyed with stopSelf. This will get rid of the notification and
 * creates a background service.
 */
@RequiresApi(api = Build.VERSION_CODES.O)
public class LocationDummyService extends Service {

    private static final String TAG = LocationDummyService.class.getSimpleName();
    private static final String CHANNEL_ID = "CHANNEL_ID_01";
    private static final int SERVICE_ID = 1;

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        Log.i(TAG, "Creating location dummy service");
        Notification notification = new NotificationCompat.Builder(this, CHANNEL_ID)
                .setContentTitle("Agent app is running")
                .setContentText("Agent app is running in background").build();
        startForeground(SERVICE_ID, notification);
        if (CommonUtils.isServiceNotRunning(this, LocationService.class)) {
            Intent serviceIntent = new Intent(this, LocationService.class);
            this.startService(serviceIntent);
            stopSelf();
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        return super.onStartCommand(intent, flags, startId);
    }

    @Override
    public void onDestroy() {
        Log.i(TAG, "Destroying location dummy service");
        super.onDestroy();
    }
}
