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

import android.app.AlarmManager;
import android.app.IntentService;
import android.app.PendingIntent;
import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.text.TextUtils;
import android.util.Log;

import androidx.annotation.Nullable;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.wso2.iot.agent.AndroidAgentException;
import org.wso2.iot.agent.R;
import org.wso2.iot.agent.api.ApplicationManager;
import org.wso2.iot.agent.events.beans.ApplicationStatus;
import org.wso2.iot.agent.events.beans.EventPayload;
import org.wso2.iot.agent.events.listeners.AlertEventListener;
import org.wso2.iot.agent.events.publisher.HttpDataPublisher;
import org.wso2.iot.agent.utils.CommonUtils;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashSet;
import java.util.Set;

public class ApplicationStateListenerService extends IntentService implements AlertEventListener {

    private static final String TAG = ApplicationStateListenerService.class.getSimpleName();

    public ApplicationStateListenerService() {
        super(TAG);
    }

    @Override
    protected void onHandleIntent(@Nullable Intent intent) {
        String status = null;
        ApplicationStatus applicationState;
        if (intent == null || intent.getAction() == null || intent.getData() == null) {
            Log.w(TAG, "Invalid app state intent");
            return;
        }
        switch (intent.getAction()) {
            case Intent.ACTION_PACKAGE_ADDED:
                if (Preference.hasPreferenceKey(this, Constants.Operation.ALLOW_WHITE_LISTED_APPS_ONLY)
                        && Preference.getBoolean(this, Constants.Operation.ALLOW_WHITE_LISTED_APPS_ONLY) &&
                        Preference.getStringSet(this, Constants.ALLOWED_APP_LIST) != null) {
                    Set<String> allowedAppList = new HashSet<>(Preference.getStringSet(this, Constants.ALLOWED_APP_LIST));
                    String packageName = intent.getData().getEncodedSchemeSpecificPart();
                    if (allowedAppList != null && !allowedAppList.contains(packageName)) {
                        ApplicationManager applicationManager = new ApplicationManager(this);
                        DevicePolicyManager devicePolicyManager = (DevicePolicyManager) this
                                .getSystemService(Context.DEVICE_POLICY_SERVICE);
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP &&
                                (devicePolicyManager.isDeviceOwnerApp(Constants.AGENT_PACKAGE) ||
                                        CommonUtils.hasPermission(this, android.Manifest.permission.DELETE_PACKAGES))) {
                            boolean disallowUninstall = Preference
                                    .isValueInStringSet(this, Constants.PreferenceFlag.USER_RESTRICTIONS_LIST,
                                            Constants.Operation.DISALLOW_UNINSTALL_APPS);
                            boolean disallowInstall = Preference
                                    .isValueInStringSet(this, Constants.PreferenceFlag.USER_RESTRICTIONS_LIST,
                                            Constants.Operation.DISALLOW_INSTALL_APPS);
                            boolean disallowUnknownInstall = Preference
                                    .isValueInStringSet(this, Constants.PreferenceFlag.USER_RESTRICTIONS_LIST,
                                            Constants.Operation.DISALLOW_INSTALL_UNKNOWN_SOURCES);
                            if (disallowUninstall) {
                                Log.i(TAG, "Temporarily disabling all uninstall restrictions.");
                                CommonUtils.getDevicePolicyManager(this).clearUserRestriction(CommonUtils
                                        .getComponentName(this), CommonUtils.getPolicyKey(Constants
                                        .Operation.DISALLOW_UNINSTALL_APPS));
                            }
                            if (disallowInstall) {
                                Log.i(TAG, "Temporarily disabling all install restrictions.");
                                CommonUtils.getDevicePolicyManager(this).clearUserRestriction(CommonUtils
                                        .getComponentName(this), CommonUtils.getPolicyKey(Constants
                                        .Operation.DISALLOW_INSTALL_APPS));
                            }
                            if (disallowUnknownInstall) {
                                Log.i(TAG, "Temporarily disabling all unknown location install restrictions.");
                                CommonUtils.getDevicePolicyManager(this).clearUserRestriction(CommonUtils
                                        .getComponentName(this), CommonUtils.getPolicyKey(Constants
                                        .Operation.DISALLOW_INSTALL_UNKNOWN_SOURCES));
                            }
                            if (CommonUtils.isAppRemoveBlocked(this, packageName)) {
                                CommonUtils.setAppRemovableStatus(this, packageName, false);
                            }
                            applicationManager.silentlyUninstallApplication(packageName);
                        }
                    }
                }
                if (!Preference.getString(this, Constants.PreferenceFlag.SHARED_PREF_REG_TYPE)
                        .equals(Constants.OWNERSHIP_COSU)) {
                    applyEnforcement(intent.getData().getEncodedSchemeSpecificPart());
                }
                break;
            case Intent.ACTION_PACKAGE_REMOVED:
                status = "removed";
                break;
            case Intent.ACTION_PACKAGE_REPLACED:
                status = "upgraded";
                break;
            case Intent.ACTION_PACKAGE_DATA_CLEARED:
                status = "dataCleared";
                break;
            default:
                Log.i(TAG, "Invalid intent received");
        }
        if (status != null) {
            String packageName = intent.getData().getEncodedSchemeSpecificPart();
            applicationState = new ApplicationStatus();
            applicationState.setState(status);
            applicationState.setPackageName(packageName);
            try {
                String appState = CommonUtils.toJSON(applicationState);
                publishEvent(appState, Constants.EventListeners.APPLICATION_STATE);
                if (Constants.DEBUG_MODE_ENABLED) {
                    Log.d(TAG, appState);
                }
            } catch (AndroidAgentException e) {
                Log.e(TAG, "Could not convert to JSON");
            }
            if (Intent.ACTION_PACKAGE_REPLACED.equals(intent.getAction()) &&
                    Constants.AGENT_PACKAGE.equals(packageName)) {
                Intent broadcastIntent = new Intent(this, AgentStartupReceiver.class);
                broadcastIntent.setAction(Constants.AGENT_UPDATED_BROADCAST_ACTION);
                sendBroadcast(broadcastIntent);
            }
        }
    }

    @Override
    public void startListening() {
    }

    @Override
    public void stopListening() {
    }

    @Override
    public void publishEvent(String payload, String type) {
        if (Constants.EventListeners.EVENT_LISTENING_ENABLED) {
            if (Constants.EventListeners.APPLICATION_STATE_LISTENER) {
                EventPayload eventPayload = new EventPayload();
                eventPayload.setPayload(payload);
                eventPayload.setType(type);
                HttpDataPublisher httpDataPublisher = new HttpDataPublisher(this);
                httpDataPublisher.publish(eventPayload);
            }
        }
    }

    /**
     * This method will check if the app just installed is allowed if a app white-listing policy is enforced.
     */
    private void applyEnforcement(String packageName) {
        DevicePolicyManager devicePolicyManager;
        ComponentName cdmfDeviceAdmin;
        devicePolicyManager = (DevicePolicyManager) getSystemService(Context.DEVICE_POLICY_SERVICE);
        cdmfDeviceAdmin = AgentDeviceAdminReceiver.getComponentName(this);
        String appPackageName;
        JSONObject app;
        String permissionName;
        boolean isAllowed = true;
        String whiteListAppsPref = Preference.getString(this, Constants.AppRestriction.WHITE_LIST_APPS);
        String blackListAppsPref = Preference.getString(this, Constants.AppRestriction.BLACK_LIST_APPS);

        String restrictionList = null;
        if (!TextUtils.isEmpty(whiteListAppsPref)) {
            restrictionList = whiteListAppsPref;
        } else if (!TextUtils.isEmpty(blackListAppsPref)) {
            restrictionList = blackListAppsPref;
        }

        if (restrictionList != null) {
            try {
                JSONArray appRestrictions = new JSONArray(restrictionList);
                for (int i = 0; i < appRestrictions.length(); i++) {
                    app = new JSONObject(appRestrictions.getString(i));
                    appPackageName = app.getString(Constants.AppRestriction.PACKAGE_NAME);
                    if (appPackageName.equals(packageName)) {
                        permissionName = app.getString(Constants.AppRestriction.RESTRICTION_TYPE);
                        if (permissionName.equals(Constants.AppRestriction.WHITE_LIST)) {
                            isAllowed = true;
                            break;
                        } else {
                            isAllowed = false;
                            break;
                        }
                    }
                }
                if (!isAllowed) {
                    String disallowedApps = Preference.getString(this, Constants.AppRestriction.DISALLOWED_APPS);
                    disallowedApps = disallowedApps + Constants.COMMA_SYMBOL + packageName;
                    Preference.putString(this, Constants.AppRestriction.DISALLOWED_APPS, disallowedApps);
                    if (devicePolicyManager != null) {
                        //Calls devicePolicyManager if the agent is profile-owner or device-owner.
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP &&
                                (devicePolicyManager.isProfileOwnerApp(cdmfDeviceAdmin.getPackageName())
                                        || devicePolicyManager.isDeviceOwnerApp(cdmfDeviceAdmin.getPackageName()))) {
                            devicePolicyManager.setApplicationHidden(cdmfDeviceAdmin, packageName, true);
                        } else {
                            ArrayList<String> restrictedApps = new ArrayList<>();
                            restrictedApps.add(packageName);

                            Intent restrictionIntent = new Intent(this, AppLockService.class);
                            restrictionIntent.setAction(Constants.APP_LOCK_SERVICE);
                            restrictionIntent.putStringArrayListExtra(
                                    Constants.AppRestriction.APP_LIST, restrictedApps);
                            PendingIntent pendingIntent;
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                pendingIntent = PendingIntent.getService(this, 0,
                                        restrictionIntent, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
                            } else {
                                pendingIntent = PendingIntent.getService(this, 0,
                                        restrictionIntent, PendingIntent.FLAG_UPDATE_CURRENT);
                            }
                            AlarmManager alarmManager = (AlarmManager) getSystemService(Context.ALARM_SERVICE);
                            Calendar calendar = Calendar.getInstance();
                            calendar.setTimeInMillis(System.currentTimeMillis());
                            calendar.add(Calendar.SECOND, 1); // First time
                            if (alarmManager != null) {
                                alarmManager.setRepeating(AlarmManager.RTC_WAKEUP, calendar.getTimeInMillis(),
                                        Constants.APP_MONITOR_FREQUENCY, pendingIntent);
                            }
                            startService(restrictionIntent);
                        }
                    } else if (Constants.SYSTEM_APP_ENABLED) {
                        CommonUtils.callSystemApp(this, Constants.Operation.APP_RESTRICTION,
                                "false", packageName);
                    }
                }
            } catch (JSONException e) {
                Log.e(TAG, "Invalid JSON format..");
            }
        }
    }

}
