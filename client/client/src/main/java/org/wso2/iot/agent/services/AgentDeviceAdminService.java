/*
 * Copyright (C) 2021. Entgra (Pvt) Ltd, https://entgra.io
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

import android.app.admin.DeviceAdminService;
import android.content.Intent;
import android.os.Build;
import android.os.Handler;
import android.util.Log;

import androidx.annotation.RequiresApi;

import org.wso2.iot.agent.AgentLogSender;
import org.wso2.iot.agent.utils.CommonUtils;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;

import java.util.Timer;
import java.util.TimerTask;

@RequiresApi(api = Build.VERSION_CODES.O)
public class AgentDeviceAdminService extends DeviceAdminService {

    private final String TAG = AgentDeviceAdminService.class.getSimpleName();
    private final static int INTERVAL = 1000 * 60 * 30; // Repeat every 30 minutes
    private final static int START_DELAY = 1000 * 60 * 10; // Start after one minute

    private Handler handler = new Handler();
    private Timer timer = null;
    private TimerTask timerTask;

    @Override
    public void onCreate() {
        super.onCreate();
        Log.d(TAG, "Starting service");
        AgentLogSender.log(this, "on create");
        timer = new Timer();

        timerTask = new TimerTask() {
            public void run() {
                handler.post(() -> {
                    Log.d(TAG, "Checking enrollment service");
                    if (Preference.getBoolean(AgentDeviceAdminService.this, Constants.PreferenceFlag.REGISTERED)
                            && CommonUtils.isServiceNotRunning(AgentDeviceAdminService.this,
                            NetworkInfoService.class)) {
                        Log.d(TAG, "Starting enrollment service");
                        Intent intent = new Intent(AgentDeviceAdminService.this,
                                AgentForegroundService.class);
                        intent.setAction(Constants.AGENT_FOREGROUND_START_ACTION);
                        startForegroundService(intent);
                    }
                });
            }
        };
        timer.schedule(timerTask, START_DELAY, INTERVAL);
    }
}
