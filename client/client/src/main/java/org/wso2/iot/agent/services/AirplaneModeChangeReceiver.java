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
import android.os.Build;
import android.os.UserManager;
import android.util.Log;
import android.widget.Toast;

import androidx.annotation.RequiresApi;

import org.wso2.iot.agent.R;
import org.wso2.iot.agent.activities.LockActivity;
import org.wso2.iot.agent.utils.CommonUtils;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;

public class AirplaneModeChangeReceiver extends BroadcastReceiver {

    private static final String TAG = AirplaneModeChangeReceiver.class.getSimpleName();

    @Override
    public void onReceive(Context context, Intent intent) {
        if (Preference.hasPreferenceKey(context, Constants.PreferenceFlag.DISALLOW_TURN_ON_AIRPLANE_MODE) &&
                Preference.getBoolean(context, Constants.PreferenceFlag.DISALLOW_TURN_ON_AIRPLANE_MODE) &&
                !Preference.getBoolean(context, Constants.POLICY_PASSWORD_IS_DEVICE_LOCKED)){
            if (CommonUtils.isAirplaneModeOn(context)) {
                Toast.makeText(context, R.string.toast_message_turn_off_airplane_mode, Toast.LENGTH_LONG)
                        .show();
                DevicePolicyManager devicePolicyManager = (DevicePolicyManager) context
                        .getSystemService(Context.DEVICE_POLICY_SERVICE);
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                    // Setting Agent App to Lock Task mode
                    devicePolicyManager.setLockTaskPackages(AgentDeviceAdminReceiver.getComponentName(context),
                            new String[] { Constants.AGENT_PACKAGE });

                    // Disallowing Safe Boot
                    setUserRestriction(devicePolicyManager, LocationUpdateReceiver.getComponentName(context),
                            UserManager.DISALLOW_SAFE_BOOT, true);
                }
                Log.w(TAG, "Device Locked");
                Log.d(TAG,"airplane mode lock enabled");
                Preference.putBoolean(context, Constants.POLICY_PASSWORD_IS_DEVICE_LOCKED, true);
                Preference.putString(context,Constants.PreferenceFlag.DEVICE_LOCK_TYPE,Constants.Operation.DISALLOW_AIRPLANE_MODE);
                Preference.putBoolean(context,Constants.PreferenceFlag.LOCATION_LOCK_ENABLED,true);
                Intent lockIntent = new Intent(context, LockActivity.class);
                lockIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                lockIntent.putExtra(Constants.PreferenceFlag.DEVICE_LOCK_TYPE,Constants.Operation.DISALLOW_AIRPLANE_MODE);
                context.startActivity(lockIntent);

            } else if (Preference.getBoolean(context, Constants.POLICY_PASSWORD_IS_DEVICE_LOCKED)){
                Log.d(TAG,"airplane mode lock disabled");
                Preference.putBoolean(context,Constants.PreferenceFlag.LOCATION_LOCK_ENABLED,false);
                Preference.putInt(context, Constants.PreferenceFlag.DEVICE_LOCK_TIME, Constants.APP_LOCK_TIME);
                Intent changeLockTask = new Intent(Constants.PreferenceCOSUProfile.LOCK_TASK_MODE_CHANGE);
                context.sendBroadcast(changeLockTask);
                Intent checkRestriction = new Intent(context, CheckRestriction.class);
                context.stopService(checkRestriction);
            }
        }
    }
    /**
     * Generates a {@link ComponentName} that is used throughout the app.
     *
     * @return a {@link ComponentName}
     */
    public static ComponentName getComponentName(Context context) {
        return new ComponentName(context.getApplicationContext(), AgentDeviceAdminReceiver.class);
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
