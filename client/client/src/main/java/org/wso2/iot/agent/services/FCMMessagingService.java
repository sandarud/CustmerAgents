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

package org.wso2.iot.agent.services;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.os.IBinder;
import android.os.RemoteException;
import android.util.Log;

import androidx.annotation.NonNull;

import com.google.firebase.messaging.FirebaseMessagingService;
import com.google.firebase.messaging.RemoteMessage;

import org.wso2.iot.agent.IAgentServiceInterface;
import org.wso2.iot.agent.utils.CommonUtils;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;

/**
 * IntentService responsible for handling FCM messages.
 */
public class FCMMessagingService extends FirebaseMessagingService {

    private static final String TAG = FCMMessagingService.class.getName();
    private volatile IAgentServiceInterface agentForegroundService;
    private volatile boolean mServiceBound = false;
    private Intent agentServiceIntent;

    private final ServiceConnection mServiceConnection = new ServiceConnection() {

        @Override
        public void onServiceDisconnected(ComponentName name) {
            mServiceBound = false;
        }

        @Override
        public void onServiceConnected(ComponentName name, IBinder service) {
            agentForegroundService = IAgentServiceInterface.Stub.asInterface((IBinder) service);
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
    public void onNewToken(@NonNull String mToken) {
        super.onNewToken(mToken);
        if (Constants.DEBUG_MODE_ENABLED) {
            Log.d(TAG, "FCM Token: " + mToken);
        }
        Intent provisioningIntent = new Intent(Constants.FCM_BROADCAST_ACTION);
        sendBroadcast(provisioningIntent);
        Preference.putString(this, Constants.FCM_REG_ID, mToken);
    }

    @Override
    public void onMessageReceived(RemoteMessage message) {
        Log.i(TAG, "New FCM notification. Message id: " + message.getMessageId());
        syncMessages();
        if (Constants.SYSTEM_APP_ENABLED && Preference.getBoolean(this,
                Constants.PreferenceFlag.FIRMWARE_UPGRADE_RETRY_PENDING)) {
            Preference.putBoolean(this,
                    Constants.PreferenceFlag.FIRMWARE_UPGRADE_RETRY_PENDING, false);
            CommonUtils.callSystemApp(this, Constants.Operation.UPGRADE_FIRMWARE, null, null);
        }
    }

    private synchronized void syncMessages() {
        if (Preference.getBoolean(this, Constants.PreferenceFlag.REGISTERED)) {
            if (mServiceBound) {
                try {
                    agentForegroundService.requestImmediateSync();
                } catch (RemoteException e) {
                    Log.e(TAG, "Remote exception thrown for agent foreground service.", e);
                }
            } else {
                bindService(agentServiceIntent, mServiceConnection, Context.BIND_AUTO_CREATE);
                syncMessages();
            }
        }
    }

    /**
     * Handle https://firebase.google.com/docs/reference/android/com/google/firebase/messaging/FirebaseMessagingService#onDeletedMessages()
     */
    @Override
    public void onDeletedMessages() {
        super.onDeletedMessages();
        syncMessages();
    }
}
