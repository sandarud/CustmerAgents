/*
 * Copyright (c) 2018, WSO2 Inc. (http://www.wso2.org) All Rights Reserved.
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

package org.wso2.iot.agent.services;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.os.IBinder;
import android.util.Log;

import com.google.firebase.messaging.FirebaseMessagingService;
import com.google.firebase.messaging.RemoteMessage;

import org.wso2.iot.agent.R;
import org.wso2.iot.agent.utils.CommonUtils;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;

/**
 * IntentService responsible for handling FCM messages.
 */
public class FCMMessagingService extends FirebaseMessagingService {

    private static final String TAG = FCMMessagingService.class.getName();
    private volatile AgentForegroundService agentForegroundService;
    private volatile boolean mServiceBound = false;
    private Intent agentServiceIntent;

    private final ServiceConnection mServiceConnection = new ServiceConnection() {

        @Override
        public void onServiceDisconnected(ComponentName name) {
            mServiceBound = false;
        }

        @Override
        public void onServiceConnected(ComponentName name, IBinder service) {
            AgentForegroundService.LocalBinder localBinder = (AgentForegroundService.LocalBinder) service;
            agentForegroundService = localBinder.getService();
            mServiceBound = true;
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();
        if (Constants.DEBUG_MODE_ENABLED) {
            Log.d(TAG, "FCM messaging service created");
        }
        agentServiceIntent = new Intent(this, AgentForegroundService.class);
        if (Preference.getBoolean(this, Constants.PreferenceFlag.REGISTERED)) {
            bindService(agentServiceIntent, mServiceConnection, Context.BIND_AUTO_CREATE);
        }
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        if (mServiceBound) {
            unbindService(mServiceConnection);
            mServiceBound = false;
        }
        Log.d(TAG, "FCM messaging service ended");
    }

    @Override
    public void onNewToken(String mToken) {
        super.onNewToken(mToken);
        if (Constants.DEBUG_MODE_ENABLED) {
            Log.d(TAG, "FCM Token: " + mToken);
        }
        Preference.putString(this, Constants.FCM_REG_ID, mToken);
    }

    @Override
    public void onMessageReceived(RemoteMessage message) {
        Log.i(TAG, "New FCM notification. Message id: " + message.getMessageId());
        syncMessages();
        if (Constants.SYSTEM_APP_ENABLED && Preference.getBoolean(this,
                getResources().getString(R.string.firmware_upgrade_retry_pending))) {
            Preference.putBoolean(this,
                    getResources().getString(R.string.firmware_upgrade_retry_pending), false);
            CommonUtils.callSystemApp(this, Constants.Operation.UPGRADE_FIRMWARE, null, null);
        }
    }

    private synchronized void syncMessages() {
        if (Preference.getBoolean(this, Constants.PreferenceFlag.REGISTERED)) {
            if (mServiceBound) {
                agentForegroundService.requestImmediateSync();
            } else {
                bindService(agentServiceIntent, mServiceConnection, Context.BIND_AUTO_CREATE);
                syncMessages();
            }
        }
    }

}
