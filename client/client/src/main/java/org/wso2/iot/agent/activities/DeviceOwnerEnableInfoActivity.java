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
package org.wso2.iot.agent.activities;

import android.annotation.SuppressLint;
import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.util.Log;
import android.widget.TextView;

import androidx.annotation.RequiresApi;
import androidx.appcompat.app.AppCompatActivity;

import org.wso2.iot.agent.AgentLogSender;
import org.wso2.iot.agent.R;
import org.wso2.iot.agent.services.AgentDeviceAdminReceiver;
import org.wso2.iot.agent.utils.CommonUtils;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;

import java.util.Timer;
import java.util.TimerTask;

/**
 * Activity that holds enrollment until user enable device
 * device owner using ADB.
 */
public class DeviceOwnerEnableInfoActivity extends AppCompatActivity {
    private static final String DISALLOW_SAFE_BOOT = "no_safe_boot";
    private static final String TAG = DeviceOwnerEnableInfoActivity.class.getSimpleName();
    private Handler handler = new Handler();
    private DevicePolicyManager devicePolicyManager;
    private ComponentName cdmDeviceAdmin;
    private Timer timer = null;

    // this will run when timer elapses
    final TimerTask ownerCheckTimer = new TimerTask() {
        @Override
        public void run() {
            // post a runnable to the handler
            // waiting until user enables the device owner using ADB
            handler.post(() -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.JELLY_BEAN_MR2) {
                    if (devicePolicyManager.isDeviceOwnerApp(cdmDeviceAdmin.getPackageName())) {
                        CommonUtils.checkFirewallRequirement(DeviceOwnerEnableInfoActivity.this);
                        CommonUtils.generateLockResetToken(DeviceOwnerEnableInfoActivity.this);
                        enableActivity();
                        Intent intent = new Intent();
                        intent.putExtra(Constants.IS_DEVICE_OWNER_ENABLED, true);
                        setResult(RESULT_OK, intent);
                        Log.d(TAG, "Device owner enabled");
                        finish();
                    }
                }
            });
        }
    };

    @SuppressLint("SetTextI18n")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_admin_enable_info);
        devicePolicyManager = (DevicePolicyManager) this.getSystemService(Context.DEVICE_POLICY_SERVICE);
        cdmDeviceAdmin = AgentDeviceAdminReceiver.getComponentName(this);
        AgentLogSender.log(this, "on create");

        timer = new Timer();
        timer.schedule(ownerCheckTimer, 0, 1000);
        TextView adminComponentTextView = findViewById(R.id.adminComponent);
        adminComponentTextView.setText(
                    this.getResources().getString(R.string.txt_enable_device_owner) + " " + this.getBasePackageName() + "/"
                            + AgentDeviceAdminReceiver.getComponentName(this).getShortClassName());
    }

    public void enableActivity() {
        if (Constants.OWNERSHIP_COSU.equals(Preference
                .getString(this, Constants.PreferenceFlag.SHARED_PREF_REG_TYPE))) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                // Setting Agent App to Lock Task mode
                devicePolicyManager.setLockTaskPackages(cdmDeviceAdmin, new String[] { Constants.AGENT_PACKAGE });
                Log.d(TAG, "Agent lock task mode enabled");

                // Disallowing Safe Boot
                setUserRestriction(devicePolicyManager, cdmDeviceAdmin, DISALLOW_SAFE_BOOT, true);
            }
            //Setting permissions
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                for (String permission : Constants.ANDROID_COSU_PERMISSIONS) {
                    devicePolicyManager.setPermissionGrantState(cdmDeviceAdmin, Constants.AGENT_PACKAGE, permission,
                            DevicePolicyManager.PERMISSION_GRANT_STATE_GRANTED);
                }
            }
        }
    }

    @RequiresApi(api = Build.VERSION_CODES.LOLLIPOP)
    private void setUserRestriction(
            DevicePolicyManager devicePolicyManager, ComponentName adminComponentName, String restriction,
            boolean disallow) {
        if (disallow) {
            devicePolicyManager.addUserRestriction(adminComponentName, restriction);
        } else {
            devicePolicyManager.clearUserRestriction(adminComponentName, restriction);
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (timer != null) {
            timer.cancel();
            ownerCheckTimer.cancel();
        }
    }
}
