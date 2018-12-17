/*
 * Copyright (c) 2018, Entgra (pvt) Ltd. (http://entgra.io)
 *
 * All Rights Reserved.
 *
 * Entgra (pvt) Ltd. licenses this file to you under the Apache License,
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
 *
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

package org.wso2.iot.agent.services;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.IBinder;
import android.util.Log;

import org.wso2.iot.agent.utils.Constants;

import java.util.Calendar;

/**
 * This Service class used to
 * Register Call Broadcast Listener and
 * Alarm to Clean up expired Recordings
 */
public class IncomingOutgoingCallRecorderService extends Service {

    private static final String TAG = IncomingOutgoingCallRecorderService.class.getName();
    private static final String ACTION_IN = "android.intent.action.PHONE_STATE";
    private static final String ACTION_OUT = "android.intent.action.NEW_OUTGOING_CALL";

    @Override
    public IBinder onBind(Intent arg0) {
        // TODO Auto-generated method stub
        return null;
    }

    @Override
    public void onDestroy() {
        if (Constants.DEBUG_MODE_ENABLED) {
            Log.d(TAG, "destroy");
        }
        Intent i = new Intent(IncomingOutgoingCallRecorderService.this,
                IncomingOutgoingCallRecorderService.class);
        startService(i);
        super.onDestroy();
    }

    @Override
    public void onCreate() {
        if (Constants.DEBUG_MODE_ENABLED) {
            Log.d(TAG, "onCreate");
        }
        AlarmManager alarmManager = (AlarmManager) this.getSystemService(Context.ALARM_SERVICE);
        if (alarmManager != null) {
            Intent intent = new Intent(this, CleanupTaskAlarm.class);
            PendingIntent alarmIntent = PendingIntent.getBroadcast(this, 0, intent, 0);
            // Set the alarm to start at 00:00 PM
            Calendar calendar = Calendar.getInstance();
            calendar.setTimeInMillis(System.currentTimeMillis());
            calendar.set(Calendar.HOUR_OF_DAY, 0);
            calendar.set(Calendar.MINUTE, 0);
            // Repeat Every day
            alarmManager.setRepeating(AlarmManager.RTC_WAKEUP, calendar.getTimeInMillis(),
                    AlarmManager.INTERVAL_DAY, alarmIntent);
        }
        super.onCreate();
    }

    /**
     * Register Call Broadcast Listener
     *
     * @return START_NOT_STICKY
     **/
    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        final IntentFilter filter = new IntentFilter();
        filter.addAction(ACTION_OUT);
        filter.addAction(ACTION_IN);
        CallBroadcastReceiver callBroadcastReceiver = new CallBroadcastReceiver();
        this.registerReceiver(callBroadcastReceiver, filter);
        if (Constants.DEBUG_MODE_ENABLED) {
            Log.d(TAG, "onStartCommand : register receiver CallBroadcastReceiver for trigger incoming and " +
                    "outgoing calls");
        }
        return START_NOT_STICKY;
    }
}
