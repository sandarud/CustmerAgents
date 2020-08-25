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

import android.app.admin.DevicePolicyManager;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.location.LocationManager;
import android.os.Build;
import android.provider.Settings;
import android.util.Log;
import android.widget.Toast;

import androidx.annotation.RequiresApi;

import org.wso2.iot.agent.activities.LockActivity;
import org.wso2.iot.agent.utils.CommonUtils;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;

import static android.os.UserManager.DISALLOW_SAFE_BOOT;

public class NetworkConnectedReceiver extends BroadcastReceiver {

    private static final String TAG = NetworkConnectedReceiver.class.getName();

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent != null) {
            String action = intent.getAction();
            if (!"android.net.wifi.STATE_CHANGE".equals(action) &&
                    !"android.net.conn.CONNECTIVITY_CHANGE".equals(action)) {
                Log.e(TAG, "Received broadcast with spoofed action: " + action);
                return;
            }
        }
        Log.i(TAG, "Network change event triggered.");
        if (CommonUtils.isServiceNotRunning(context, NetworkSateInfoService.class)) {
            Intent serviceIntent = new Intent(context, NetworkSateInfoService.class);
            context.startService(serviceIntent);
            try {
                NetworkSateInfoService.notifyService(context);
            }catch (Exception e){
                Log.i(TAG,e.getMessage());
            }
        }else{
            try {
                NetworkSateInfoService.notifyService(context);
            }catch (Exception e){
                Log.i(TAG,e.getMessage());
            }
        }

        if(!Preference.getBoolean(context, Constants.PreferenceFlag.FRESH_BOOTUP_FLAG))	{
            if (!Preference.getBoolean(context, Constants.PreferenceFlag.REGISTERED) && CommonUtils.
                    isNetworkAvailable(context)) {
                if (Constants.AUTO_ENROLLMENT_BACKGROUND_SERVICE_ENABLED) {
                    Preference.putBoolean(context, Constants.PreferenceFlag.FRESH_BOOTUP_FLAG, true);
                    if (Constants.ACTIVATION_REQUIRED) {
                        Intent agentForegroundServiceIntent = new Intent(context, AgentForegroundService.class);
                        agentForegroundServiceIntent.setAction(Constants.AGENT_ACTIVATE_ACTION);
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            context.startForegroundService(agentForegroundServiceIntent);
                        } else {
                            context.startService(agentForegroundServiceIntent);
                        }
                    } else {
                        Intent autoEnrollIntent = new Intent(context, EnrollmentService.class);
                        context.startService(autoEnrollIntent);
                    }
                }
                CommonUtils.callSystemAppInit(context);
            }
        }
    }
}
