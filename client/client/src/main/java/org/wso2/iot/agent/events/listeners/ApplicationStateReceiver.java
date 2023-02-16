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

import android.app.admin.DevicePolicyManager;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.os.Build;
import android.os.Bundle;
import android.util.Log;

import org.wso2.iot.agent.activities.BackgroundActivity;
import org.wso2.iot.agent.beans.AlternateAppInstall;
import org.wso2.iot.agent.services.AgentDeviceAdminReceiver;
import org.wso2.iot.agent.services.AgentForegroundService;
import org.wso2.iot.agent.services.ApplicationStateListenerService;
import org.wso2.iot.agent.services.operation.util.AlternateAppInstaller;
import org.wso2.iot.agent.utils.AppManagementRequestUtil;
import org.wso2.iot.agent.utils.CommonUtils;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/**
 * Listening to application state changes such as an app getting installed, uninstalled,
 * upgraded and data cleared.
 */
public class ApplicationStateReceiver extends BroadcastReceiver {

    private static final String TAG = ApplicationStateReceiver.class.getSimpleName();

    @Override
    public void onReceive(Context context, final Intent intent) {
        if (intent == null || intent.getAction() == null) {
            Log.w(TAG, "Invalid app state intent");
            return;
        }

        Log.w(TAG, "onReceive agent" + intent.getAction());
        if (Constants.ALTERNATE_APP_INSTALL_RESULT_ACTION.equals(intent.getAction())
                && intent.hasExtra(PackageInstaller.EXTRA_STATUS)) {
            Bundle extras = intent.getExtras();
            int operationId = Preference.getInt(context, Constants
                    .PreferenceFlag.APP_ALTERNATE_INSTALL_OPERATION);
            AlternateAppInstall appInstall = AlternateAppInstaller.getByID(context, String
                    .valueOf(operationId));
            if (appInstall != null) {
                if (PackageInstaller.STATUS_SUCCESS == extras.getInt(PackageInstaller.EXTRA_STATUS)) {
                    AlternateAppInstaller.updateProgress(context, appInstall.getId(), Constants
                            .AppState.INSTALLATION_TRIGGERED, Constants.AppState.INSTALLED);
                } else if (extras.getInt(PackageInstaller.EXTRA_STATUS) > PackageInstaller.STATUS_SUCCESS) {
                    // All failures
                    AlternateAppInstaller.updateProgress(context, appInstall.getId(),
                            "Failure: " + extras.getInt(PackageInstaller.EXTRA_STATUS),
                            Constants.AppState.INSTALL_FAILED);
                }
                CommonUtils.addRestrictionWithPreference(context, Constants.PreferenceFlag.USER_RESTRICTIONS_LIST,
                        Constants.Operation.DISALLOW_INSTALL_APPS);
            }
            notifyServer(context);
        } else if (Constants.APPLICATION_PACKAGE_INSTALL_RESULT_ACTION.equals(intent.getAction())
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

}
