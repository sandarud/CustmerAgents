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

package org.wso2.iot.agent.events.listeners;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.app.admin.DevicePolicyManager;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.os.Build;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.wso2.iot.agent.activities.BackgroundActivity;
import org.wso2.iot.agent.api.ApplicationManager;
import org.wso2.iot.agent.services.AgentDeviceAdminReceiver;
import org.wso2.iot.agent.services.AgentForegroundService;
import org.wso2.iot.agent.services.AgentStartupReceiver;
import org.wso2.iot.agent.services.AppLockService;
import org.wso2.iot.agent.services.ApplicationStateListenerService;
import org.wso2.iot.agent.utils.AppManagementRequestUtil;
import org.wso2.iot.agent.utils.CommonUtils;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/**
 * Listening to application state changes such as an app getting installed, uninstalled,
 * upgraded and data cleared.
 */
public class ApplicationUpdatesReceiver extends BroadcastReceiver {

    private static final String TAG = ApplicationUpdatesReceiver.class.getSimpleName();

    @Override
    public void onReceive(Context context, final Intent intent) {
        if (intent == null || intent.getAction() == null) {
            Log.w(TAG, "Invalid app state intent");
            return;
        }

        Log.w(TAG, "onReceive agent" + intent.getAction());
        if (Intent.ACTION_PACKAGE_REPLACED.equals(intent.getAction())) {
            String packageName = intent.getData().getEncodedSchemeSpecificPart();
            if (Constants.AGENT_PACKAGE.equals(packageName)) {
                Intent broadcastIntent = new Intent(context, AgentStartupReceiver.class);
                broadcastIntent.setAction(Constants.AGENT_UPDATED_BROADCAST_ACTION);
                context.sendBroadcast(broadcastIntent);
            }
        }


        if (Intent.ACTION_PACKAGE_REMOVED.equals(intent.getAction())) {
            CommonUtils.addRestrictionWithPreference(context, Constants.PreferenceFlag.USER_RESTRICTIONS_LIST,
                    Constants.Operation.DISALLOW_UNINSTALL_APPS);
            boolean disallowInstall = Preference
                    .isValueInStringSet(context, Constants.PreferenceFlag.USER_RESTRICTIONS_LIST,
                            Constants.Operation.DISALLOW_INSTALL_APPS);
            boolean disallowUnknownInstall = Preference
                    .isValueInStringSet(context, Constants.PreferenceFlag.USER_RESTRICTIONS_LIST,
                            Constants.Operation.DISALLOW_INSTALL_UNKNOWN_SOURCES);
            if (disallowInstall){
                CommonUtils.addRestrictionWithPreference(context, Constants.PreferenceFlag.USER_RESTRICTIONS_LIST,
                        Constants.Operation.DISALLOW_INSTALL_APPS);
            }
            if (disallowUnknownInstall){
                CommonUtils.addRestrictionWithPreference(context, Constants.PreferenceFlag.USER_RESTRICTIONS_LIST,
                        Constants.Operation.DISALLOW_INSTALL_UNKNOWN_SOURCES);
            }
        }

        if (Intent.ACTION_PACKAGE_ADDED.equals(intent.getAction())) {
            if (Preference.hasPreferenceKey(context, Constants.Operation.ALLOW_WHITE_LISTED_APPS_ONLY)
                    && Preference.getBoolean(context, Constants.Operation.ALLOW_WHITE_LISTED_APPS_ONLY) &&
                    Preference.getStringSet(context, Constants.ALLOWED_APP_LIST) != null) {
                Set<String> allowedAppList = new HashSet<>(Preference.getStringSet(context, Constants.ALLOWED_APP_LIST));
                Set<String> defaultApps = Preference.getStringSet(context, Constants.PreferenceFlag.DEFAULT_APP_LIST_STORED);
                String packageName = intent.getData().getEncodedSchemeSpecificPart();
                if (packageName != null && !packageName.equals(Constants.AGENT_PACKAGE)
                        && allowedAppList != null && !allowedAppList.contains(packageName)
                        && defaultApps != null && !defaultApps.contains(packageName)) {
                    ApplicationManager applicationManager = new ApplicationManager(context);
                    DevicePolicyManager devicePolicyManager = (DevicePolicyManager) context
                            .getSystemService(Context.DEVICE_POLICY_SERVICE);
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP &&
                            (devicePolicyManager.isDeviceOwnerApp(Constants.AGENT_PACKAGE) ||
                                    CommonUtils.hasPermission(context, android.Manifest.permission.DELETE_PACKAGES))) {
                        boolean disallowUninstall = Preference
                                .isValueInStringSet(context, Constants.PreferenceFlag.USER_RESTRICTIONS_LIST,
                                        Constants.Operation.DISALLOW_UNINSTALL_APPS);
                        boolean disallowInstall = Preference
                                .isValueInStringSet(context, Constants.PreferenceFlag.USER_RESTRICTIONS_LIST,
                                        Constants.Operation.DISALLOW_INSTALL_APPS);
                        boolean disallowUnknownInstall = Preference
                                .isValueInStringSet(context, Constants.PreferenceFlag.USER_RESTRICTIONS_LIST,
                                        Constants.Operation.DISALLOW_INSTALL_UNKNOWN_SOURCES);
                        if (disallowUninstall) {
                            Log.i(TAG, "Temporarily disabling all uninstall restrictions.");
                            CommonUtils.getDevicePolicyManager(context).clearUserRestriction(CommonUtils
                                    .getComponentName(context), CommonUtils.getPolicyKey(Constants
                                    .Operation.DISALLOW_UNINSTALL_APPS));
                        }
                        if (disallowInstall) {
                            Log.i(TAG, "Temporarily disabling all install restrictions.");
                            CommonUtils.getDevicePolicyManager(context).clearUserRestriction(CommonUtils
                                    .getComponentName(context), CommonUtils.getPolicyKey(Constants
                                    .Operation.DISALLOW_INSTALL_APPS));
                        }
                        if (disallowUnknownInstall) {
                            Log.i(TAG, "Temporarily disabling all unknown location install restrictions.");
                            CommonUtils.getDevicePolicyManager(context).clearUserRestriction(CommonUtils
                                    .getComponentName(context), CommonUtils.getPolicyKey(Constants
                                    .Operation.DISALLOW_INSTALL_UNKNOWN_SOURCES));
                        }
                        if (CommonUtils.isAppRemoveBlocked(context, packageName)) {
                            CommonUtils.setAppRemovableStatus(context, packageName, false);
                        }
                        applicationManager.silentlyUninstallApplication(packageName);
                    }
                }
            }
            if (!Preference.getString(context, Constants.PreferenceFlag.SHARED_PREF_REG_TYPE)
                    .equals(Constants.OWNERSHIP_COSU)) {
                applyEnforcement(intent.getData().getEncodedSchemeSpecificPart(), context);
            }
        }

        if (Constants.APPLICATION_PACKAGE_INSTALL_RESULT_ACTION.equals(intent.getAction())
                && intent.hasExtra(PackageInstaller.EXTRA_STATUS)) {
            Log.i(TAG, "Silent app install result received");
            Bundle extras = intent.getExtras();
            if (PackageInstaller.STATUS_SUCCESS == extras.getInt(PackageInstaller.EXTRA_STATUS)) {
                AppManagementRequestUtil.completeInstallation(context);
                notifyServer(context);
            } else if (PackageInstaller.STATUS_PENDING_USER_ACTION == extras.getInt(PackageInstaller.EXTRA_STATUS)) {
                Intent appInstaller = new Intent(context, BackgroundActivity.class);
                appInstaller.putExtra(Intent.EXTRA_INTENT, (Bundle) intent.getParcelableExtra(Intent.EXTRA_INTENT));
                appInstaller.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                appInstaller.putExtra(Constants.OPERATION_ID, extras.getInt(Constants.OPERATION_ID));
                appInstaller.putExtra(Constants.EXTRA_PACKAGE_NAME, extras.getString(Constants.EXTRA_PACKAGE_NAME));
                appInstaller.putExtra(Constants.EXTRA_ACTION, intent.getAction());
                context.startActivity(appInstaller);
            } else {
                CommonUtils.addRestrictionWithPreference(context, Constants.PreferenceFlag.USER_RESTRICTIONS_LIST,
                        Constants.Operation.DISALLOW_INSTALL_APPS);
                Preference.putString(context, Constants.PreferenceFlag.APP_INSTALL_STATUS,
                        Constants.AppState.INSTALL_FAILED);
                Log.e(TAG, "Silent app installation failed.");
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                    String msg = "Cause: " + extras.getString(PackageInstaller.EXTRA_STATUS_MESSAGE);
                    Preference.putString(context, Constants.PreferenceFlag.APP_INSTALL_FAILED_MESSAGE, msg);
                    Log.e(TAG, msg);
                }
                updateAppDrawer(context, extras.getString(Constants.EXTRA_PACKAGE_NAME),
                        intent.getAction());
                notifyServer(context);
            }
        } else if (Constants.APPLICATION_PACKAGE_UNINSTALL_RESULT_ACTION.equals(intent.getAction())
                && intent.hasExtra(PackageInstaller.EXTRA_STATUS)) {
            Log.i(TAG, "Silent app uninstall result received");
            Bundle extras = intent.getExtras();
            if (PackageInstaller.STATUS_SUCCESS == extras.getInt(PackageInstaller.EXTRA_STATUS)) {
                Preference.putString(context, Constants.PreferenceFlag.APP_UNINSTALL_STATUS,
                        Constants.AppState.UNINSTALLED);
                CommonUtils.addRestrictionWithPreference(context, Constants.PreferenceFlag.USER_RESTRICTIONS_LIST,
                        Constants.Operation.DISALLOW_UNINSTALL_APPS);
                boolean disallowInstall = Preference
                        .isValueInStringSet(context, Constants.PreferenceFlag.USER_RESTRICTIONS_LIST,
                                Constants.Operation.DISALLOW_INSTALL_APPS);
                boolean disallowUnknownInstall = Preference
                        .isValueInStringSet(context, Constants.PreferenceFlag.USER_RESTRICTIONS_LIST,
                                Constants.Operation.DISALLOW_INSTALL_UNKNOWN_SOURCES);
                if (disallowInstall){
                    CommonUtils.addRestrictionWithPreference(context, Constants.PreferenceFlag.USER_RESTRICTIONS_LIST,
                            Constants.Operation.DISALLOW_INSTALL_APPS);
                }
                if (disallowUnknownInstall){
                    CommonUtils.addRestrictionWithPreference(context, Constants.PreferenceFlag.USER_RESTRICTIONS_LIST,
                            Constants.Operation.DISALLOW_INSTALL_UNKNOWN_SOURCES);
                }
                notifyServer(context);
            } else if (PackageInstaller.STATUS_PENDING_USER_ACTION == extras.getInt(PackageInstaller.EXTRA_STATUS)) {
                Intent appUnInstaller = new Intent(context, BackgroundActivity.class);
                appUnInstaller.putExtra(Intent.EXTRA_INTENT, (Bundle) intent.getParcelableExtra(Intent.EXTRA_INTENT));
                appUnInstaller.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                appUnInstaller.putExtra(Constants.OPERATION_ID, extras.getInt(Constants.OPERATION_ID));
                appUnInstaller.putExtra(Constants.EXTRA_PACKAGE_NAME, extras.getString(Constants.EXTRA_PACKAGE_NAME));
                appUnInstaller.putExtra(Constants.EXTRA_ACTION, intent.getAction());
                context.startActivity(appUnInstaller);
            } else {
                Preference.putString(context, Constants.PreferenceFlag.APP_UNINSTALL_STATUS,
                        Constants.AppState.UNINSTALL_FAILED);
                CommonUtils.addRestrictionWithPreference(context, Constants.PreferenceFlag.USER_RESTRICTIONS_LIST,
                        Constants.Operation.DISALLOW_UNINSTALL_APPS);
                boolean disallowInstall = Preference
                        .isValueInStringSet(context, Constants.PreferenceFlag.USER_RESTRICTIONS_LIST,
                                Constants.Operation.DISALLOW_INSTALL_APPS);
                boolean disallowUnknownInstall = Preference
                        .isValueInStringSet(context, Constants.PreferenceFlag.USER_RESTRICTIONS_LIST,
                                Constants.Operation.DISALLOW_INSTALL_UNKNOWN_SOURCES);
                if (disallowInstall){
                    CommonUtils.addRestrictionWithPreference(context, Constants.PreferenceFlag.USER_RESTRICTIONS_LIST,
                            Constants.Operation.DISALLOW_INSTALL_APPS);
                }
                if (disallowUnknownInstall){
                    CommonUtils.addRestrictionWithPreference(context, Constants.PreferenceFlag.USER_RESTRICTIONS_LIST,
                            Constants.Operation.DISALLOW_INSTALL_UNKNOWN_SOURCES);
                }
                Log.e(TAG, "Silent app uninstalling failed.");
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                    String msg = "Cause: " + extras.getString(PackageInstaller.EXTRA_STATUS_MESSAGE);
                    Preference.putString(context, Constants.PreferenceFlag.APP_UNINSTALL_FAILED_MESSAGE, msg);
                    Log.e(TAG, msg);
                }
                updateAppDrawer(context, extras.getString(Constants.EXTRA_PACKAGE_NAME),
                        intent.getAction());
                notifyServer(context);
            }
        } if (Constants.VPN_PACKAGE_INSTALL_RESULT_ACTION.equals(intent.getAction())
                && intent.hasExtra(PackageInstaller.EXTRA_STATUS)) {
            CommonUtils.setAppRemovableStatus(context, Constants.FIREWALL.FIREWALL_PACKAGE, true);
            if (!Preference.getBoolean(context, Constants.PreferenceFlag.FIREWALL_INSTALLATION_COMPLETED)) {
                Intent firewallIntent = context
                        .getPackageManager().getLaunchIntentForPackage(Constants.FIREWALL.FIREWALL_PACKAGE);
                context.startActivity(firewallIntent);
            }

            Preference.putBoolean(context, Constants.PreferenceFlag.FIREWALL_INSTALLATION_COMPLETED, true);
        } else if (intent.getData() != null) {
            Intent applicationStatusIntent = new Intent(context, ApplicationStateListenerService.class);
            applicationStatusIntent.setData(intent.getData());
            applicationStatusIntent.setAction(intent.getAction());
            context.startService(applicationStatusIntent);
        } else {
            Log.w(TAG, "Invalid app state intent");
        }
    }

    private void notifyServer(Context context) {
        Preference.putBoolean(context, Constants.PreferenceFlag.CHANGE_OF_INSTALLED_APPS, true);
        Intent serviceIntent = new Intent(context, AgentForegroundService.class);
        serviceIntent.setAction(Constants.NOTIFY_APP_CHANGE);
        context.startService(serviceIntent);
    }

    private void updateAppDrawer(Context context, String packageName, String action) {
        if (Constants.OWNERSHIP_COSU
                .equals(Preference.getString(context, Constants.PreferenceFlag.SHARED_PREF_REG_TYPE))) {
            Set<String> updatedItems = new HashSet<>(Collections.singletonList(Constants.AGENT_PACKAGE));
            Set<String> existingItems = Preference.getStringSet(context, Constants.KIOSK_ITEMS);
            if (existingItems == null) {
                existingItems = new HashSet<>();
            }
            if (Constants.APPLICATION_PACKAGE_INSTALL_RESULT_ACTION.equals(action)) {
                existingItems.remove(packageName);
            } else if (Constants.APPLICATION_PACKAGE_UNINSTALL_RESULT_ACTION.equals(action)) {
                existingItems.add(packageName);
            }
            updatedItems.addAll(existingItems);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                DevicePolicyManager devicePolicyManager =
                        (DevicePolicyManager) context.getSystemService(Context.DEVICE_POLICY_SERVICE);
                ComponentName cdmDeviceAdmin = new ComponentName(context, AgentDeviceAdminReceiver.class);
                devicePolicyManager.setLockTaskPackages(cdmDeviceAdmin, updatedItems.toArray(new String[0]));
            }
            updatedItems.remove(Constants.AGENT_PACKAGE);
            Preference.putStringSet(context, Constants.KIOSK_ITEMS, updatedItems);
        }
    }

    /**
     * This method will check if the app just installed is allowed if a app white-listing policy is enforced.
     */
    private void applyEnforcement(String packageName, Context context) {
        DevicePolicyManager devicePolicyManager;
        ComponentName cdmfDeviceAdmin;
        devicePolicyManager = (DevicePolicyManager) context.getSystemService(Context.DEVICE_POLICY_SERVICE);
        cdmfDeviceAdmin = AgentDeviceAdminReceiver.getComponentName(context);
        String appPackageName;
        JSONObject app;
        String permissionName;
        boolean isAllowed = true;
        String whiteListAppsPref = Preference.getString(context, Constants.AppRestriction.WHITE_LIST_APPS);
        String blackListAppsPref = Preference.getString(context, Constants.AppRestriction.BLACK_LIST_APPS);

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
                    String disallowedApps = Preference.getString(context, Constants.AppRestriction.DISALLOWED_APPS);
                    disallowedApps = disallowedApps + Constants.COMMA_SYMBOL + packageName;
                    Preference.putString(context, Constants.AppRestriction.DISALLOWED_APPS, disallowedApps);
                    if (devicePolicyManager != null) {
                        //Calls devicePolicyManager if the agent is profile-owner or device-owner.
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP &&
                                (devicePolicyManager.isProfileOwnerApp(cdmfDeviceAdmin.getPackageName())
                                        || devicePolicyManager.isDeviceOwnerApp(cdmfDeviceAdmin.getPackageName()))) {
                            devicePolicyManager.setApplicationHidden(cdmfDeviceAdmin, packageName, true);
                        } else {
                            ArrayList<String> restrictedApps = new ArrayList<>();
                            restrictedApps.add(packageName);

                            Intent restrictionIntent = new Intent(context, AppLockService.class);
                            restrictionIntent.setAction(Constants.APP_LOCK_SERVICE);
                            restrictionIntent.putStringArrayListExtra(
                                    Constants.AppRestriction.APP_LIST, restrictedApps);
                            PendingIntent pendingIntent;
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                pendingIntent = PendingIntent.getService(context, 0,
                                        restrictionIntent, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
                            } else {
                                pendingIntent = PendingIntent.getService(context, 0,
                                        restrictionIntent, PendingIntent.FLAG_UPDATE_CURRENT);
                            }
                            AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
                            Calendar calendar = Calendar.getInstance();
                            calendar.setTimeInMillis(System.currentTimeMillis());
                            calendar.add(Calendar.SECOND, 1); // First time
                            if (alarmManager != null) {
                                alarmManager.setRepeating(AlarmManager.RTC_WAKEUP, calendar.getTimeInMillis(),
                                        Constants.APP_MONITOR_FREQUENCY, pendingIntent);
                            }
                            context.startService(restrictionIntent);
                        }
                    } else if (Constants.SYSTEM_APP_ENABLED) {
                        CommonUtils.callSystemApp(context, Constants.Operation.APP_RESTRICTION,
                                "false", packageName);
                    }
                }
            } catch (JSONException e) {
                Log.e(TAG, "Invalid JSON format..");
            }
        }
    }
}