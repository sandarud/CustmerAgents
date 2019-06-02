/*
 * Copyright (c) 2016, WSO2 Inc. (http://www.wso2.org) All Rights Reserved.
 *
 * WSO2 Inc. licenses this file to you under the Apache License,
 * Version 2.0 (the "License"); you may not use this file except
 * in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied. See the License for the
 * specific language governing permissions and limitations
 * under the License.
 *
 *  Copyright (c) 2018, Entgra (Pvt) Ltd. (http://entgra.io) All Rights Reserved.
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

package org.wso2.iot.agent.events;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

import org.wso2.iot.agent.services.ApplicationStateListenerService;
import org.wso2.iot.agent.utils.Constants;

/**
 * All the events added must be registered and started through this class.
 */
public class EventRegistry {

    private static final String TAG = EventRegistry.class.getSimpleName();

    private final Context context;
    public static boolean eventListeningStarted = false;

    /**
     * This constructor is used to initiate context which is kept statically to avoid passing
     * context around.
     *
     * @param context Application context.
     */
    public EventRegistry(Context context) {
        this.context = context;
    }

    /**
     * Registering events and starting happen here.
     */
    public void register() {
        eventListeningStarted = true;
        // First, check if event listening is enabled. If so, check each event is enabled and
        // Start event listening.
        if (Constants.EventListeners.EVENT_LISTENING_ENABLED) {
            if (Constants.EventListeners.APPLICATION_STATE_LISTENER) {
                Intent serviceIntent = new Intent(context, ApplicationStateListenerService.class);
                context.startService(serviceIntent);
            }
            if (Constants.EventListeners.RUNTIME_STATE_LISTENER) {
                // If the event is running on a scheduled polling, it is only necessary to schedule
                // the alarm manager. If the same DEFAULT_START_TIME and DEFAULT_INTERVAL
                // can be used for any new event, there is no need to create a new
                // scheduled alarm here.
                startAlarm();
            }

        }
    }

    private void startAlarm() {
        Intent alarmIntent = new Intent(context, EventAlarmReceiver.class);
        alarmIntent.putExtra(Constants.EventListeners.REQUEST_CODE, Constants.EventListeners.DEFAULT_LISTENER_CODE);
        PendingIntent recurringAlarmIntent = PendingIntent.getBroadcast(context,
                Constants.EventListeners.DEFAULT_LISTENER_CODE, alarmIntent, PendingIntent.FLAG_CANCEL_CURRENT);
        AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (alarmManager != null) {
            alarmManager.setRepeating(AlarmManager.RTC_WAKEUP, Constants.EventListeners.DEFAULT_START_TIME,
                    Constants.EventListeners.DEFAULT_INTERVAL, recurringAlarmIntent);
        } else {
            Log.e(TAG, "Alarm manager unavailable");
        }
    }
}
