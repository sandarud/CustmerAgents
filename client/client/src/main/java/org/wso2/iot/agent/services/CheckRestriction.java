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

import android.app.Service;
import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.util.Log;

import androidx.annotation.RequiresApi;

import org.wso2.iot.agent.activities.LockActivity;
import org.wso2.iot.agent.utils.CommonUtils;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;

import java.util.Timer;
import java.util.TimerTask;

import static android.os.UserManager.DISALLOW_SAFE_BOOT;

public class CheckRestriction<timer> extends Service {
    private Timer timer = null;
    private TimerTask timerTask = null;
    private static final String TAG = CheckRestriction.class.getSimpleName();
    private static final long LOCK_TIMER_DELAY = 1000 * 30;
    private static final long LOCK_TIMER_PERIOD = 1000 * 10;

    @Override
    public void onCreate() {
        super.onCreate();
        startLockTimer();
    }

    private void startLockTimer() {
        String deviceLockType = Preference
                .getString(getApplicationContext(), Constants.PreferenceFlag.DEVICE_LOCK_TYPE);
        final Handler handler = new Handler();
        timer = new Timer(false);
        timerTask = new TimerTask() {
            @Override
            public void run() {
                handler.post(() -> {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.JELLY_BEAN_MR2 && !Preference
                            .getBoolean(getApplicationContext(), Constants.POLICY_PASSWORD_IS_DEVICE_LOCKED)) {
                        if (deviceLockType.equals(Constants.Operation.DISALLOW_DISABLE_MOBILE_DATA) && CommonUtils
                                .isSimAvailable(getApplicationContext()) && !isNetworkConnectionAvailable()) {
                            Log.d(TAG, "mobile data lock enabled");
                            enableDeviceLock(Constants.Operation.DISALLOW_DISABLE_MOBILE_DATA);
                        }
                        if (deviceLockType.equals(Constants.Operation.DISALLOW_AIRPLANE_MODE) && CommonUtils
                                .isAirplaneModeOn(getApplicationContext())) {
                            Log.d(TAG, "airplane mode lock enabled");
                            enableDeviceLock(Constants.Operation.DISALLOW_AIRPLANE_MODE);
                        }
                        if (deviceLockType.equals(Constants.Operation.DISALLOW_CONFIG_LOCATION) && !CommonUtils
                                .isLocationEnabled(getApplicationContext())) {
                            Log.d(TAG, "location lock enabled" + CommonUtils.isLocationEnabled(getApplicationContext()));
                            enableDeviceLock(Constants.Operation.DISALLOW_CONFIG_LOCATION);
                        }
                    }
                });
            }
        };
        timer.scheduleAtFixedRate(timerTask, LOCK_TIMER_DELAY, LOCK_TIMER_PERIOD);
    }

    private boolean isNetworkConnectionAvailable() {
        boolean haveConnectedWifi = false;
        boolean haveConnectedMobile = false;

        ConnectivityManager connectivityManager = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
        NetworkInfo[] netInfo = connectivityManager.getAllNetworkInfo();
        for (NetworkInfo networkInfoList : netInfo) {
            if (networkInfoList.isConnected()) {
                if (networkInfoList.getTypeName().equalsIgnoreCase("WIFI")) {
                    haveConnectedWifi = true;
                }
                if (networkInfoList.getTypeName().equalsIgnoreCase("MOBILE")) {
                    haveConnectedMobile = true;
                }
            }
        }
        return haveConnectedWifi || haveConnectedMobile;
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        timer.cancel();
        timerTask.cancel();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private void enableDeviceLock(String type){
        DevicePolicyManager devicePolicyManager = (DevicePolicyManager) getApplicationContext()
                .getSystemService(Context.DEVICE_POLICY_SERVICE);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            // Setting Agent App to Lock Task mode
            devicePolicyManager.setLockTaskPackages(AgentDeviceAdminReceiver.getComponentName(getApplicationContext()),
                    new String[] { Constants.AGENT_PACKAGE });

            // Disallowing Safe Boot
            setUserRestriction(devicePolicyManager, LocationUpdateReceiver.getComponentName(getApplicationContext()),
                    DISALLOW_SAFE_BOOT, true);
        }
        Log.w(TAG, "Device Locked");
        Preference.putBoolean(getApplicationContext(), Constants.POLICY_PASSWORD_IS_DEVICE_LOCKED, true);
        Intent lockIntent = new Intent(getApplicationContext(), LockActivity.class);
        lockIntent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_CLEAR_TASK | Intent.FLAG_ACTIVITY_NEW_TASK);
        lockIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        lockIntent.putExtra(Constants.PreferenceFlag.DEVICE_LOCK_TYPE, type);
        getApplicationContext().startActivity(lockIntent);
        timer.cancel();
        timerTask.cancel();
        this.stopSelf();
    }

    @RequiresApi(api = Build.VERSION_CODES.LOLLIPOP)
    private void setUserRestriction(DevicePolicyManager devicePolicyManager,
            ComponentName adminComponentName, String restriction, boolean disallow) {
        if (disallow) {
            devicePolicyManager.addUserRestriction(adminComponentName, restriction);
        } else {
            devicePolicyManager.clearUserRestriction(adminComponentName, restriction);
        }
    }
}


