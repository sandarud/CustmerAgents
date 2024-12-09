/*
 *
 *  Copyright (c) 2015, WSO2 Inc. (http://www.wso2.org) All Rights Reserved.
 *
 *  Licensed under the Apache License, Version 2.0 (the "License");
 *  you may not use this file except in compliance with the License.
 *  You may obtain a copy of the License at
 *
 *  http://www.apache.org/licenses/LICENSE-2.0
 *
 *  Unless required by applicable law or agreed to in writing, software
 *  distributed under the License is distributed on an "AS IS" BASIS,
 *  WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *  See the License for the specific language governing permissions and
 *  limitations under the License.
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

import android.app.WallpaperManager;
import android.app.admin.DevicePolicyManager;
import android.app.admin.WifiSsidPolicy;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.pm.PackageManager;
import android.content.res.Resources;
import android.net.wifi.WifiSsid;
import android.os.Build;
import android.os.Bundle;
import android.os.IBinder;
import android.os.RemoteException;
import android.text.TextUtils;
import android.util.Log;

import androidx.annotation.RequiresApi;

import com.google.gson.Gson;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.wso2.iot.agent.AndroidAgentException;
import org.wso2.iot.agent.R;
import org.wso2.iot.agent.activities.OpenVPNPermissionActivity;
import org.wso2.iot.agent.api.ApplicationManager;
import org.wso2.iot.agent.api.WiFiConfig;
import org.wso2.iot.agent.beans.AppRestriction;
import org.wso2.iot.agent.beans.DataUsagePolicyApp;
import org.wso2.iot.agent.beans.DeviceAppInfo;
import org.wso2.iot.agent.beans.Operation;
import org.wso2.iot.agent.beans.WifiProfile;
import org.wso2.iot.agent.beans.ScreenUsagePolicyApp;
import org.wso2.iot.agent.file.secure.folder.FileMonitorService;
import org.wso2.iot.agent.services.operation.OperationManager;
import org.wso2.iot.agent.services.operation.OperationManagerFactory;
import org.wso2.iot.agent.services.operation.OperationProcessor;
import org.wso2.iot.agent.utils.CommonUtils;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.PayloadParseUtil;
import org.wso2.iot.agent.utils.Preference;

import java.io.File;
import java.io.IOException;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import io.entgra.entgrabrowser.BrowserAidlInterface;

/**
 * This class is used to revoke the existing policy on the device.
 */
public class PolicyRevokeHandler {

    private static final String TAG = PolicyRevokeHandler.class.getSimpleName();
    private final Context context;
    private final DevicePolicyManager devicePolicyManager;
    private final Resources resources;
    private final ComponentName deviceAdmin;
    private final ApplicationManager applicationManager;
    private BrowserAidlInterface service;
    private RemoteServiceConnection serviceConnection;
    private boolean browserServiceAvailable;

    public PolicyRevokeHandler(Context context) {
        this.context = context;
        this.resources = context.getResources();
        this.devicePolicyManager =
                (DevicePolicyManager) context.getSystemService(Context.DEVICE_POLICY_SERVICE);
        this.deviceAdmin = new ComponentName(context, AgentDeviceAdminReceiver.class);
        this.applicationManager = new ApplicationManager(context.getApplicationContext());/* Get matching OperationManager from the Factory */
    }

    /**
     * Revokes EMM policy on the device.
     *
     * @param operation - Operation object.
     */
    public void revokeExistingPolicy(Operation operation)
            throws AndroidAgentException {

        if (Constants.SYSTEM_APP_ENABLED) {
            switch (operation.getCode()) {
                case Constants.Operation.CAMERA:
                    revokeCameraPolicy(operation);
                    break;
                case Constants.Operation.BACKUP_SERVICE:
                    revokeBackupPolicy(operation);
                    break;
                case Constants.Operation.WIFI_RESTRICTIONS:
                    revokeWifiRestrictions();
                    break;
                case Constants.Operation.INSTALL_APPLICATION:
                    revokeInstallAppPolicy(operation);
                    break;
                case Constants.Operation.ENCRYPT_STORAGE:
                    revokeEncryptPolicy(operation);
                    break;
                case Constants.Operation.PASSCODE_POLICY:
                    if (Build.VERSION_CODES.Q < Build.VERSION.SDK_INT) {
                        revokePasswordPolicy(devicePolicyManager);
                    }
                    break;
                case Constants.Operation.WIFI:
                    revokeWifiPolicy(operation);
                    break;
                case Constants.Operation.APN:
                    revokeAPNPolicy();
                    break;
                case Constants.Operation.COSU_PROFILE_POLICY:
                    revokeCOSUProfilePolicy(operation);
                    break;
                case Constants.Operation.DISALLOW_ADJUST_VOLUME:
                case Constants.Operation.DISALLOW_CONFIG_BLUETOOTH:
                case Constants.Operation.DISALLOW_CONFIG_CELL_BROADCASTS:
                case Constants.Operation.DISALLOW_CONFIG_CREDENTIALS:
                case Constants.Operation.DISALLOW_CONFIG_MOBILE_NETWORKS:
                case Constants.Operation.DISALLOW_CONFIG_TETHERING:
                case Constants.Operation.DISALLOW_CONFIG_VPN:
                case Constants.Operation.DISALLOW_CONFIG_WIFI:
                case Constants.Operation.DISALLOW_CONFIG_APN:
                case Constants.Operation.DISALLOW_APPS_CONTROL:
                case Constants.Operation.DISALLOW_CREATE_WINDOWS:
                case Constants.Operation.DISALLOW_CROSS_PROFILE_COPY_PASTE:
                case Constants.Operation.DISALLOW_DEBUGGING_FEATURES:
                case Constants.Operation.DISALLOW_FACTORY_RESET:
                case Constants.Operation.DISALLOW_ADD_USER:
                case Constants.Operation.DISALLOW_INSTALL_APPS:
                case Constants.Operation.DISALLOW_MODIFY_ACCOUNTS:
                case Constants.Operation.DISALLOW_MOUNT_PHYSICAL_MEDIA:
                case Constants.Operation.DISALLOW_NETWORK_RESET:
                case Constants.Operation.DISALLOW_OUTGOING_BEAM:
                case Constants.Operation.DISALLOW_OUTGOING_CALLS:
                case Constants.Operation.DISALLOW_REMOVE_USER:
                case Constants.Operation.DISALLOW_SAFE_BOOT:
                case Constants.Operation.DISALLOW_SHARE_LOCATION:
                case Constants.Operation.DISALLOW_SMS:
                case Constants.Operation.DISALLOW_UNINSTALL_APPS:
                case Constants.Operation.DISALLOW_UNMUTE_MICROPHONE:
                case Constants.Operation.DISALLOW_USB_FILE_TRANSFER:
                case Constants.Operation.DISALLOW_SET_WALLPAPER:
                case Constants.Operation.DISALLOW_SET_USER_ICON:
                case Constants.Operation.DISALLOW_REMOVE_MANAGEMENT_PROFILE:
                case Constants.Operation.DISALLOW_AUTOFILL:
                case Constants.Operation.DISALLOW_BLUETOOTH:
                case Constants.Operation.DISALLOW_BLUETOOTH_SHARING:
                case Constants.Operation.DISALLOW_DATA_ROAMING:
                case Constants.Operation.ALLOW_PARENT_PROFILE_APP_LINKING:
                case Constants.Operation.ENSURE_VERIFY_APPS:
                case Constants.Operation.AUTO_TIME:
                case Constants.Operation.ENABLE_ADMIN:
                case Constants.Operation.SET_SCREEN_CAPTURE_DISABLED:
                case Constants.Operation.SET_STATUS_BAR_DISABLED:
                    CommonUtils.callSystemApp(context, operation.getCode(),
                            Boolean.toString(false), null);
                    break;
                case Constants.Operation.APP_RESTRICTION:
                    revokeAppRestrictionPolicy(operation);
                    break;
                case Constants.Operation.ACCOUNT_RESTRICTION:
                    revokeAccountRestrictionPolicy();
                    break;
                case Constants.Operation.DISALLOW_CONFIG_LOCATION:
                case Constants.Operation.DISALLOW_AIRPLANE_MODE:
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        CommonUtils.callSystemApp(context, operation.getCode(), Boolean.toString(false), null);
                    } else if (operation.getCode().equals(Constants.Operation.DISALLOW_AIRPLANE_MODE)){
                        revokeDisallowAirplaneMode();
                    }else {
                        Preference.removePreference(context, Constants.PreferenceFlag.DISALLOW_TURN_OFF_LOCATION);
                        Preference.removePreference(context, Constants.PreferenceFlag.DEVICE_LOCK_TYPE);
                    }
                    break;
                case Constants.Operation.DISALLOW_DISABLE_MOBILE_DATA:
                    revokeDisallowDisableMobileData();
                    break;
                case Constants.Operation.DISALLOW_CHANGE_DEFAULT_SIM:
                    revokeChangeDefaultSIM();
                    break;
                case Constants.Operation.DISALLOW_INSTALL_UNKNOWN_SOURCES:
                    boolean isUnknownSourcesDisallowed = Preference.getBoolean(context,
                            Constants.PreferenceFlag.DISALLOW_UNKNOWN_SOURCES);
                    if (isUnknownSourcesDisallowed) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                            Preference.putBoolean(context,
                                    Constants.PreferenceFlag.DISALLOW_UNKNOWN_SOURCES, false);
                            CommonUtils.allowUnknownSourcesForProfile(context, true);
                        }
                    }
                    break;
                case Constants.Operation.RUNTIME_PERMISSION_POLICY:
                    revokeRunTimePermissionPolicyOperation();
                    break;
                case Constants.Operation.INPUT_METHODS:
                    revokeBlockInput();
                    break;
                case Constants.Operation.SECURE_FOLDER_CONFIG:
                    revokeSecureFolderConfig();
                    break;
                default:
                    Log.e(TAG, "Operation code: " + operation.getCode() + " is not supported");
                    //throw new AndroidAgentException("Invalid operation code received");
            }
        } else {
            switch (operation.getCode()) {
                case Constants.Operation.CAMERA:
                    if(Build.VERSION.SDK_INT < Build.VERSION_CODES.Q  || CommonUtils.isDeviceOrProfileOwner(context)) {
                        revokeCameraPolicy(operation);
                    }
                    break;
                case Constants.Operation.BACKUP_SERVICE:
                    revokeBackupPolicy(operation);
                    break;
                case Constants.Operation.WIFI_RESTRICTIONS:
                    revokeWifiRestrictions();
                    break;
                case Constants.Operation.INSTALL_APPLICATION:
                    revokeInstallAppPolicy(operation);
                    break;
                case Constants.Operation.ENCRYPT_STORAGE:
                    revokeEncryptPolicy(operation);
                    break;
                case Constants.Operation.PASSCODE_POLICY:
                    revokePasswordPolicy(devicePolicyManager);
                    if (getParentDevicePolicyManager() != null) {
                        revokePasswordPolicy(getParentDevicePolicyManager());
                    }
                    break;
                case Constants.Operation.WIFI:
                    revokeWifiPolicy(operation);
                    //to clear the shared preference when wifi policy revoking
                    Intent serviceIntent = new Intent(context, AgentForegroundService.class);
                    serviceIntent.setAction(Constants.Operation.FORCE_CONNECT_TO_WIFI_UNREGISTER_ACTION);
                    context.startService(serviceIntent);
                    Preference.removePreference(context, Constants.PreferenceFlag.AUTHORIZED_SSID);
                    if (Preference.hasPreferenceKey(context,
                            Constants.PreferenceFlag.WIFI_PASSWORD)){
                        Preference.removePreference(context, Constants.PreferenceFlag.WIFI_PASSWORD);
                    }
                    break;
                case Constants.Operation.GLOBAL_PROXY:
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                        revokeGlobalProxyPolicy();
                    }
                    break;
                case Constants.Operation.APP_RESTRICTION:
                    revokeAppRestrictionPolicy(operation);
                    break;
                case Constants.Operation.ACCOUNT_RESTRICTION:
                    revokeAccountRestrictionPolicy();
                    break;
                case Constants.Operation.VPN:
                    revokeVPNPolicy(operation);
                    break;
                case Constants.Operation.APN:
                    revokeAPNPolicy();
                case Constants.Operation.DISALLOW_ADJUST_VOLUME:
                case Constants.Operation.DISALLOW_SMS:
                case Constants.Operation.DISALLOW_CONFIG_CELL_BROADCASTS:
                case Constants.Operation.DISALLOW_CONFIG_BLUETOOTH:
                case Constants.Operation.DISALLOW_CONFIG_MOBILE_NETWORKS:
                case Constants.Operation.DISALLOW_CONFIG_TETHERING:
                case Constants.Operation.DISALLOW_CONFIG_WIFI:
                case Constants.Operation.DISALLOW_SAFE_BOOT:
                case Constants.Operation.DISALLOW_OUTGOING_CALLS:
                case Constants.Operation.DISALLOW_MOUNT_PHYSICAL_MEDIA:
                case Constants.Operation.DISALLOW_CREATE_WINDOWS:
                case Constants.Operation.DISALLOW_FACTORY_RESET:
                case Constants.Operation.DISALLOW_REMOVE_USER:
                case Constants.Operation.DISALLOW_ADD_USER:
                case Constants.Operation.DISALLOW_NETWORK_RESET:
                case Constants.Operation.DISALLOW_USB_FILE_TRANSFER:
                case Constants.Operation.DISALLOW_UNMUTE_MICROPHONE:
                case Constants.Operation.DISALLOW_BLUETOOTH:
                case Constants.Operation.DISALLOW_BLUETOOTH_SHARING:
                case Constants.Operation.DISALLOW_DATA_ROAMING:
                    revokeDeviceOwnerRestrictionPolicy(operation);
                    break;
                case Constants.Operation.DISALLOW_INSTALL_APPS:
                case Constants.Operation.DISALLOW_CONFIG_CREDENTIALS:
                case Constants.Operation.DISALLOW_CONFIG_VPN:
                case Constants.Operation.DISALLOW_APPS_CONTROL:
                case Constants.Operation.DISALLOW_CROSS_PROFILE_COPY_PASTE:
                case Constants.Operation.DISALLOW_DEBUGGING_FEATURES:
                case Constants.Operation.DISALLOW_MODIFY_ACCOUNTS:
                case Constants.Operation.DISALLOW_OUTGOING_BEAM:
                case Constants.Operation.DISALLOW_SHARE_LOCATION:
                case Constants.Operation.DISALLOW_UNINSTALL_APPS:
                case Constants.Operation.DISALLOW_SET_WALLPAPER:
                case Constants.Operation.DISALLOW_SET_USER_ICON:
                case Constants.Operation.DISALLOW_REMOVE_MANAGEMENT_PROFILE:
                case Constants.Operation.DISALLOW_AUTOFILL:
                case Constants.Operation.ALLOW_PARENT_PROFILE_APP_LINKING:
                case Constants.Operation.ENSURE_VERIFY_APPS:
                    revokeOwnersRestrictionPolicy(operation);
                    break;
                case Constants.Operation.DISALLOW_INSTALL_UNKNOWN_SOURCES:
                    boolean isUnknownSourcesDisallowed = Preference.getBoolean(context,
                            Constants.PreferenceFlag.DISALLOW_UNKNOWN_SOURCES);
                    if (isUnknownSourcesDisallowed) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                            Preference.putBoolean(context,
                                    Constants.PreferenceFlag.DISALLOW_UNKNOWN_SOURCES, false);
                            CommonUtils.allowUnknownSourcesForProfile(context, true);
                        }
                    }
                    break;
                case Constants.Operation.DISALLOW_DISABLE_MOBILE_DATA:
                    revokeDisallowDisableMobileData();
                    break;
                case Constants.Operation.DISALLOW_CHANGE_DEFAULT_SIM:
                    revokeChangeDefaultSIM();
                    break;
                case Constants.Operation.SET_USB_DATA_SIGNALING_ENABLED:
                    revokeUsbDataSignalingEnabled();
                    break;
                case Constants.Operation.ALLOW_WHITE_LISTED_APPS_ONLY:
                    Preference.removePreference(context, Constants.Operation.ALLOW_WHITE_LISTED_APPS_ONLY);
                    break;
                case Constants.Operation.DISALLOW_CONFIG_LOCATION:
                case Constants.Operation.DISALLOW_AIRPLANE_MODE:
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        revokeOwnersRestrictionPolicy(operation);
                    } else if (operation.getCode().equals(Constants.Operation.DISALLOW_AIRPLANE_MODE)){
                        revokeDisallowAirplaneMode();
                    } else {
                        Preference.removePreference(context, Constants.PreferenceFlag.DISALLOW_TURN_OFF_LOCATION);
                        Preference.removePreference(context, Constants.PreferenceFlag.DEVICE_LOCK_TYPE);
                    }
                    break;

                case Constants.Operation.AUTO_TIME:
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                        revokeAutoTimeRestrictionPolicy();
                    }
                    break;
                case Constants.Operation.SET_SCREEN_CAPTURE_DISABLED:
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                        revokeScreenCaptureDisabledPolicy();
                    }
                    break;
                case Constants.Operation.SET_STATUS_BAR_DISABLED:
                    revokeStatusBarDisabledPolicy();
                    break;
                case Constants.Operation.COSU_PROFILE_POLICY:
                    revokeCOSUProfilePolicy(operation);
                    break;
                case Constants.Operation.WORK_PROFILE:
                    revokeWorkProfile(operation);
                    break;
                case Constants.Operation.INSTALL_CERT:
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                        revokeCertificate(operation);
                    }
                    break;
                case Constants.Operation.DISPLAY_MESSAGE_CONFIGURATION:
                    revokeDisplayMessage();
                    break;
                case Constants.Operation.APP_USAGE:
                    revokeAppUsageConfigurationPolicy(operation);
                    break;
                case Constants.Operation.SECURE_BROWSER:
                    revokeSecureBrowser(context);
                    break;
                case Constants.Operation.DEVICE_THEME_WALLPAPER:
                    revokeDeviceThemeWallpaper();
                    break;
                case Constants.Operation.DEVICE_THEME_AUDIO:
                    break;
                case Constants.Operation.USER_PERIPHERALS:
                    revokeUserPeripheralsPolicy();
                    break;
                case Constants.Operation.ENTERPRISE_FACTORY_RESET_PROTECTION:
                    revokeEnterpriseFactoryResetProtection();
                    break;
                case Constants.Operation.INPUT_METHODS:
                    revokeBlockInput();
                    break;
                case Constants.Operation.SECURE_FOLDER_CONFIG:
                    revokeSecureFolderConfig();
                    break;
                default:
                    Log.e(TAG, "Operation code: " + operation.getCode() + " is not supported");
                    //throw new AndroidAgentException("Invalid operation code received");
            }
        }
    }

    private void revokeSecureFolderConfig() {
        Log.d(TAG, "revokeSecureFolderConfig");
        Preference.removePreference(context, Constants.PreferenceFlag.SECURE_FOLDER_POLICY);
        Intent intent = new Intent(context, FileMonitorService.class);
        intent.setAction(Constants.SecureFolder.CHANGE_FOLDER_POLICY);
        context.startService(intent);
    }

    private void revokeBlockInput() {
        if (CommonUtils.isDeviceOrProfileOwner(context) && Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            CommonUtils.getDevicePolicyManager(context)
                    .setPermittedInputMethods(CommonUtils.getComponentName(context), null);
        }
    }

    private void
    revokeDisallowDisableMobileData() {
        Preference.removePreference(context, Constants.PreferenceFlag.DISALLOW_TURN_OFF_MOBILE_DATA);
        Preference.removePreference(context, Constants.PreferenceFlag.DEVICE_LOCK_TYPE);
        if (!Preference.hasPreferenceKey(context, Constants.PreferenceFlag.AUTHORIZED_SSID) && !Preference
                .hasPreferenceKey(context, Constants.PreferenceFlag.DISALLOW_TURN_ON_AIRPLANE_MODE)) {
            Intent serviceIntent = new Intent(context, AgentForegroundService.class);
            serviceIntent.setAction(Constants.Operation.FORCE_CONNECT_TO_WIFI_UNREGISTER_ACTION);
            context.startService(serviceIntent);
        }
    }
    private void revokeChangeDefaultSIM() {
        Preference.removePreference(context, Constants.PreferenceFlag.DISALLOW_CHANGE_DEFAULT_SIM_CARD);
    }

    private void revokeDisallowAirplaneMode() {
        Preference.removePreference(context, Constants.PreferenceFlag.DISALLOW_TURN_ON_AIRPLANE_MODE);
        Preference.removePreference(context, Constants.PreferenceFlag.DEVICE_LOCK_TYPE);
        if (!Preference.hasPreferenceKey(context, Constants.PreferenceFlag.AUTHORIZED_SSID) && !Preference
                .hasPreferenceKey(context, Constants.PreferenceFlag.DISALLOW_TURN_OFF_MOBILE_DATA)) {
            Intent serviceIntent = new Intent(context, AgentForegroundService.class);
            serviceIntent.setAction(Constants.Operation.FORCE_CONNECT_TO_WIFI_UNREGISTER_ACTION);
            context.startService(serviceIntent);
        }

    }

    @RequiresApi(api = Build.VERSION_CODES.LOLLIPOP)
    private void revokeCertificate(Operation operation) {
        try {
            JSONObject payload = new JSONObject(operation.getPayLoad().toString());
            JSONArray certList = payload.getJSONArray(Constants.Operation.CERT_LIST);
            if (certList != null && certList.length() > 0) {
                for (int i = 0; i < certList.length(); i++) {
                    JSONObject certObject = certList.getJSONObject(i);
                    if (devicePolicyManager != null && (devicePolicyManager.
                            isProfileOwnerApp(Constants.AGENT_PACKAGE) || devicePolicyManager.
                            isDeviceOwnerApp(Constants.AGENT_PACKAGE))) {
                        String content = certObject.getString(Constants.Operation.CERT_CONTENT);
                        if (content != null && !content.isEmpty()) {
                            byte[] certBuffer = content.getBytes();
                            if (devicePolicyManager.hasCaCertInstalled(deviceAdmin, certBuffer)) {
                                devicePolicyManager.uninstallCaCert(deviceAdmin, certBuffer);
                            }
                        }
                    }
                }
            }

        } catch (JSONException e) {
            Log.e(TAG, "Cannot parse JSON payload");
        }
    }

    private void revokeVPNPolicy(Operation operation) {
        JSONObject vpnData;
        String vpnType;
        try {
            vpnData = new JSONObject(operation.getPayLoad().toString());
            vpnType = vpnData.getString(Constants.VPN_TYPE_KEY);
            if (vpnType == null) {
                Log.e(TAG, "VPN type is not defined");
                return;
            }
        } catch (JSONException e) {
            Log.e(TAG, "Invalid JSON format.", e);
            return;
        }

        switch (vpnType) {
            case "OpenVPN":
                if (!CommonUtils.isAppInstalled(context, Constants.OPENVPN_APP_ID)) {
                    Log.w(TAG, "OpenVPN application not found");
                    return;
                }
                disconnectOpenVPN();
                break;
            default:
                Log.w(TAG, "Not a known VPN type: " + vpnType);
        }
        disableAlwaysOnVpnPackage(); // disables the restriction if it is set
    }

    private void disconnectOpenVPN() {
        Intent permissionIntent = new Intent(context, OpenVPNPermissionActivity.class);
        permissionIntent.putExtra(Constants.OPENVPN_DISCONNECT_KEY, true);
        permissionIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        context.startActivity(permissionIntent);
    }

    /**
     * This method is used to remove an existing always-on VPN configuration.
     */
    private void disableAlwaysOnVpnPackage() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            if (devicePolicyManager.isProfileOwnerApp(Constants.AGENT_PACKAGE)) {
                try {
                    devicePolicyManager.setAlwaysOnVpnPackage(deviceAdmin, null, false);
                } catch (PackageManager.NameNotFoundException e) {
                    // this will never happen since null is used to clear the restriction
                }
            }
        }
    }

    private void revokeWorkProfile(Operation operation) {
        String enableSystemAppsData;
        String hideSystemAppsData;
        String showSystemAppsData;
        String googlePlayAppsData;
        try {
            JSONObject profileData = new JSONObject(operation.getPayLoad().toString());
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                if (!profileData.isNull(Constants.INTENT_EXTRA_ENABLE_SYSTEM_APPS)) {
                    enableSystemAppsData = (String) profileData.get(Constants.INTENT_EXTRA_ENABLE_SYSTEM_APPS);
                    String[] systemAppList = enableSystemAppsData.split(resources.getString(
                            R.string.split_delimiter));
                    for (String packageName : systemAppList) {
                        setApplicationHidden(packageName, true);
                    }
                }
                if (!profileData.isNull(Constants.INTENT_EXTRA_HIDE_SYSTEM_APPS)) {
                    hideSystemAppsData = (String) profileData.get(Constants.INTENT_EXTRA_HIDE_SYSTEM_APPS);
                    String[] systemAppList = hideSystemAppsData.split(resources.getString(
                            R.string.split_delimiter));
                    for (String packageName : systemAppList) {
                        setApplicationHidden(packageName, false);
                    }
                }
                if (!profileData.isNull(Constants.INTENT_EXTRA_UN_HIDE_APPS)) {
                    showSystemAppsData = (String) profileData.get(Constants.INTENT_EXTRA_UN_HIDE_APPS);
                    String[] systemAppList = showSystemAppsData.split(resources.getString(
                            R.string.split_delimiter));
                    for (String packageName : systemAppList) {
                        setApplicationHidden(packageName, true);
                    }
                }
            }
            if (!profileData.isNull(Constants.INTENT_EXTRA_PLAY_APPS)) {
                googlePlayAppsData = (String) profileData.get(Constants.INTENT_EXTRA_PLAY_APPS);
                String[] systemAppList = googlePlayAppsData.split(resources.getString(
                        R.string.split_delimiter));
                for (String packageName : systemAppList) {
                    uninstallGooglePlayApps(packageName);
                }
            }
        } catch (JSONException e) {
            Log.e(TAG, "Error in revoking work profile configuration policy.", e);
        }
    }

    private void uninstallGooglePlayApps(String packageName) {
        try {
            applicationManager.uninstallApplication(packageName, null, null);
        } catch (AndroidAgentException e) {
            Log.e(TAG, "Error while trying to uninstall app for revoke work profile policy.", e);
        }
    }

    @RequiresApi(api = Build.VERSION_CODES.LOLLIPOP)
    private void setApplicationHidden(String packageName, boolean isHidden) {
        if (devicePolicyManager.isProfileOwnerApp(Constants.AGENT_PACKAGE) ||
                devicePolicyManager.isDeviceOwnerApp(Constants.AGENT_PACKAGE)) {
            devicePolicyManager.setApplicationHidden(deviceAdmin, packageName, isHidden);
        }
    }

    /**
     * Revokes camera policy on the device.
     *
     * @param operation - Operation object.
     */
    private void revokeCameraPolicy(org.wso2.iot.agent.beans.Operation operation) {
        if (!operation.isEnabled() && (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q  || CommonUtils.isDeviceOrProfileOwner(context))) {
            devicePolicyManager.setCameraDisabled(deviceAdmin, false);
        }
    }

    /**
     * Revoke APN policy on the device
     */
    private void revokeAPNPolicy() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            if (devicePolicyManager.isDeviceOwnerApp(deviceAdmin.getPackageName())) {
                int apnIdNumber = Preference.getInt(context,
                        Constants.PreferenceFlag.APN_ID_NUMBER);
                devicePolicyManager.removeOverrideApn(deviceAdmin, apnIdNumber);
                Preference.removePreference(context, Constants.PreferenceFlag.APN_ID_NUMBER);
                Log.i(TAG, "apn shared preference removed");
                Log.i(TAG, "apn " + apnIdNumber + " removed");
            } else {
                Log.e(TAG, "Need the Device Owner permissions to revoke the APN policy");
            }
        } else {
            Log.e(TAG, "APN policy is supported Android 9 upwards only");
        }
    }

    /**
     * Revokes backup policy on the device.
     *
     * @param operation - Operation object.
     */
    private void revokeBackupPolicy(Operation operation) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                && devicePolicyManager.isDeviceOwnerApp(Constants.AGENT_PACKAGE)
                        ) {
            devicePolicyManager.setBackupServiceEnabled(deviceAdmin, false);
        } else {
            Log.w(TAG, "Operation " + operation.getCode() + " not supported for lower SDK versions.");
        }
    }

    /**
     * Revokes install app policy on the device (Particular app in the policy should be removed).
     *
     * @param operation - Operation object.
     */
    private void revokeInstallAppPolicy(org.wso2.iot.agent.beans.Operation operation) throws AndroidAgentException {

        String appIdentifier = null;

        try {
            JSONObject appData = new JSONObject(operation.getPayLoad().toString());

            if (!appData.isNull(Constants.APP_IDENTIFIER)) {
                appIdentifier = appData.getString(Constants.APP_IDENTIFIER);
            }

            if (CommonUtils.isAppInstalled(context, appIdentifier)) {
                applicationManager.uninstallApplication(appIdentifier, null, null);
            }

        } catch (JSONException e) {
            throw new AndroidAgentException("Invalid JSON format.", e);
        }
    }

    /**
     * Revoke app restriction policy (black list or white list).
     *
     * @param operation - Operation object
     * @throws AndroidAgentException on error in revocation
     */
    private void revokeAppRestrictionPolicy(org.wso2.iot.agent.beans.Operation operation)
            throws AndroidAgentException {

        AppRestriction appRestriction =
                CommonUtils.getAppRestrictionTypeAndList(operation, null, null);
        if (Constants.AppRestriction.BLACK_LIST.equals(appRestriction.getRestrictionType()) ||
                Constants.AppRestriction.WHITE_LIST.equals(appRestriction.getRestrictionType())) {
            Preference.removePreference(context,Constants.ALLOWED_APP_LIST);
            String disallowedApps = Preference.
                    getString(context, Constants.AppRestriction.DISALLOWED_APPS);
            if (disallowedApps != null) {
                String[] disallowedAppsArray = disallowedApps.split(Constants.COMMA_SYMBOL);
                //Enabling previously hidden apps due to App white-list restriction.
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP &&
                        (devicePolicyManager.isProfileOwnerApp(Constants.AGENT_PACKAGE) ||
                                devicePolicyManager.isDeviceOwnerApp(Constants.AGENT_PACKAGE))) {
                    for (String appName : disallowedAppsArray) {
                        devicePolicyManager.setApplicationHidden(deviceAdmin, appName, false);
                    }
                } else if (Constants.SYSTEM_APP_ENABLED) {
                    for (String appName : disallowedAppsArray) {
                        CommonUtils.callSystemApp(context, operation.getCode(), "true", appName);
                    }
                }
                //Clean persisted app lists.
                Preference.putString(this.context, Constants.AppRestriction.DISALLOWED_APPS, "");
                Preference.putString(this.context, Constants.AppRestriction.BLACK_LIST_APPS, "");
                Preference.putString(this.context, Constants.AppRestriction.WHITE_LIST_APPS, "");
            }
        }
    }

    /**
     * Revoke account restriction policy (limit).
     *
     * @throws AndroidAgentException on error in revocation
     */
    private void revokeAccountRestrictionPolicy() {
        Preference.removePreference(context, Constants.PreferenceFlag.ACCOUNT_RESTRICTION_PAYLOAD);
        Intent serviceIntent = new Intent(context, AgentForegroundService.class);
        serviceIntent.setAction(Constants.PreferenceFlag.ACCOUNT_UPDATE_LISTENER_UNREGISTER_ACTION);
        context.startService(serviceIntent);
    }

    /**
     * Revokes device encrypt policy on the device (Device external storage encryption).
     *
     * @param operation - Operation object.
     */
    private void revokeEncryptPolicy(Operation operation) {

        boolean encryptStatus = (devicePolicyManager.getStorageEncryptionStatus() != DevicePolicyManager.
                ENCRYPTION_STATUS_UNSUPPORTED && (devicePolicyManager.getStorageEncryptionStatus() == DevicePolicyManager.
                ENCRYPTION_STATUS_ACTIVE || devicePolicyManager.getStorageEncryptionStatus() == DevicePolicyManager.
                ENCRYPTION_STATUS_ACTIVATING));

        if (operation.isEnabled() && encryptStatus) {
            devicePolicyManager.setStorageEncryption(deviceAdmin, false);
        }
    }

    /* Retrieve parent profile devicePolicyManager. */
    public DevicePolicyManager getParentDevicePolicyManager() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N
                && devicePolicyManager.isProfileOwnerApp(Constants.AGENT_PACKAGE)) {
            return devicePolicyManager.getParentProfileInstance(deviceAdmin);
        }
        return null;
    }

    /**
     * Revokes screen lock password policy on the device.
     */
    private void revokePasswordPolicy(DevicePolicyManager devicePolicyManager) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q
                || CommonUtils.isDeviceOrProfileOwner(context)) {
            devicePolicyManager.setPasswordQuality(deviceAdmin, DevicePolicyManager.PASSWORD_QUALITY_COMPLEX);
            devicePolicyManager.setMaximumFailedPasswordsForWipe(deviceAdmin, 0);
            devicePolicyManager.setPasswordExpirationTimeout(deviceAdmin, 0);
            devicePolicyManager.setPasswordMinimumLength(deviceAdmin, 0);
            devicePolicyManager.setPasswordMinimumLetters(deviceAdmin, 0);
            devicePolicyManager.setPasswordMinimumSymbols(deviceAdmin, 0);
            devicePolicyManager.setPasswordMinimumNumeric(deviceAdmin, 0);
            devicePolicyManager.setMaximumTimeToLock(deviceAdmin, 0);
        }
    }

    /**
     * Revokes Wifi policy on the device (Particular wifi configuration in the policy should be disabled).
     *
     * @param operation - Operation object.
     */
    private void revokeWifiPolicy(org.wso2.iot.agent.beans.Operation operation) throws AndroidAgentException {
        //to clear the shared preference when wifi policy revoking
        Intent serviceIntent = new Intent(context, AgentForegroundService.class);
        serviceIntent.setAction(Constants.Operation.FORCE_CONNECT_TO_WIFI_UNREGISTER_ACTION);
        context.startService(serviceIntent);
        Preference.removePreference(context, Constants.PreferenceFlag.AUTHORIZED_SSID);
        if (Preference.hasPreferenceKey(context,
                Constants.PreferenceFlag.WIFI_PASSWORD)){
            Preference.removePreference(context, Constants.PreferenceFlag.WIFI_PASSWORD);
        }
        String SSID = null;
        try {
            JSONObject wifiData = new JSONObject(operation.getPayLoad().toString());
            if (!wifiData.isNull(Constants.INTENT_EXTRA_SSID)) {
                SSID = (String) wifiData.get(Constants.INTENT_EXTRA_SSID);
            }

            WiFiConfig config = new WiFiConfig(context.getApplicationContext());
            if (config.findWifiConfigurationBySsid(SSID)) {
                config.removeWifiConfigurationBySsid(SSID);
            }
        } catch (JSONException e) {
            throw new AndroidAgentException("Invalid JSON format.", e);
        }
    }

    /**
     * Revokes Wifi SSID Allow list Block list policy on the device
     */
    private void revokeWifiRestrictions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            devicePolicyManager.setWifiSsidPolicy(null);
        }
    }

    /**
     * Revokes global proxy policy on the device
     */
    @RequiresApi(api = Build.VERSION_CODES.LOLLIPOP)
    private void revokeGlobalProxyPolicy() {
        if (devicePolicyManager.isDeviceOwnerApp(Constants.AGENT_PACKAGE)) {
            devicePolicyManager.setRecommendedGlobalProxy(deviceAdmin, null);
        }
    }

    /**
     * Revokes Restriction policy on the device (Particular wifi configuration in the policy should be disabled).
     *
     * @param operation - Operation object.
     */
    private void revokeOwnersRestrictionPolicy(Operation operation) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP
                && (devicePolicyManager.isDeviceOwnerApp(Constants.AGENT_PACKAGE) ||
                devicePolicyManager.isProfileOwnerApp(Constants.AGENT_PACKAGE))) {
            if (!Constants.Operation.DISALLOW_AIRPLANE_MODE.equals(operation.getCode())) {
                devicePolicyManager.clearUserRestriction(deviceAdmin, CommonUtils.getPolicyKey(operation.getCode()));
                Preference.removeFromStringSet(context, Constants.PreferenceFlag
                        .USER_RESTRICTIONS_LIST, operation.getCode());
            }
        }
    }

    private void revokeDeviceOwnerRestrictionPolicy(Operation operation) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP
                && devicePolicyManager.isDeviceOwnerApp(Constants.AGENT_PACKAGE)) {
            devicePolicyManager.clearUserRestriction(deviceAdmin, CommonUtils.getPolicyKey(operation.getCode()));
            Preference.removeFromStringSet(context, Constants.PreferenceFlag
                    .USER_RESTRICTIONS_LIST, operation.getCode());
        }
    }

    @RequiresApi(api = Build.VERSION_CODES.LOLLIPOP)
    private void revokeScreenCaptureDisabledPolicy() {
        if (devicePolicyManager.isDeviceOwnerApp(Constants.AGENT_PACKAGE) ||
                devicePolicyManager.isProfileOwnerApp(Constants.AGENT_PACKAGE)) {
            if (devicePolicyManager.getScreenCaptureDisabled(deviceAdmin)) {
                devicePolicyManager.setScreenCaptureDisabled(deviceAdmin, false);
            }
        }
    }

    private void revokeStatusBarDisabledPolicy() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            if (devicePolicyManager.isDeviceOwnerApp(Constants.AGENT_PACKAGE)) {
                devicePolicyManager.setStatusBarDisabled(deviceAdmin, false);
            }
        }
    }

    @RequiresApi(api = Build.VERSION_CODES.LOLLIPOP)
    private void revokeAutoTimeRestrictionPolicy() {
        if (devicePolicyManager.isDeviceOwnerApp(Constants.AGENT_PACKAGE)) {
            devicePolicyManager.setAutoTimeRequired(deviceAdmin, false);
        }
    }

    private void revokeCOSUProfilePolicy(Operation operation) throws AndroidAgentException {
        try {
            JSONObject COSUProfileData = new JSONObject(operation.getPayLoad().toString());
            int lockDownTime = Preference.getInt(context, Constants.PreferenceCOSUProfile.FREEZE_TIME);
            int releaseTime = Preference.getInt(context, Constants.PreferenceCOSUProfile.RELEASE_TIME);
            String deviceFreezeTime = null;
            String deviceReleaseTime = null;
            int payloadLockTime = 0;
            int payloadReleaseTime = 0;
            if (COSUProfileData.has(Constants.COSUProfilePolicy.deviceFreezeTime)) {
                deviceFreezeTime = COSUProfileData
                        .getString(Constants.COSUProfilePolicy.deviceFreezeTime);
            }
            if (COSUProfileData.has(Constants.COSUProfilePolicy.deviceReleaseTime)) {
                deviceReleaseTime = COSUProfileData
                        .getString(Constants.COSUProfilePolicy.deviceReleaseTime);
            }
            if (!TextUtils.isEmpty(deviceFreezeTime)) {
                payloadLockTime = Integer.parseInt(COSUProfileData.
                        get(Constants.COSUProfilePolicy.deviceFreezeTime).toString());
            }
            if (!TextUtils.isEmpty(deviceReleaseTime)) {
                payloadReleaseTime = Integer.parseInt(COSUProfileData.
                        get(Constants.COSUProfilePolicy.deviceReleaseTime).toString());
            }
            if ((payloadLockTime == lockDownTime) && (payloadReleaseTime == releaseTime) &&
                    Preference.getBoolean(context, Constants.PreferenceCOSUProfile.ENABLE_LOCKDOWN)) {
                Preference.putBoolean(context, Constants.PreferenceCOSUProfile.ENABLE_LOCKDOWN, false);
            }
            if (Preference.getStringSet(context, Constants.KIOSK_APP_LIST_APPROVED) != null) {
                Set<String> existingItems = Preference.getStringSet(context, Constants.KIOSK_ITEMS);
                Set<String> approvedItems = Preference.getStringSet(context, Constants.KIOSK_APP_LIST_APPROVED);
                existingItems.removeAll(approvedItems);
            }

        } catch (JSONException e) {
            throw new AndroidAgentException("Invalid JSON format.", e);
        }
    }

    private void revokeRunTimePermissionPolicyOperation() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            if (devicePolicyManager.isDeviceOwnerApp(Constants.AGENT_PACKAGE) ||
                    devicePolicyManager.isProfileOwnerApp(Constants.AGENT_PACKAGE)) {
                devicePolicyManager.setPermissionPolicy(deviceAdmin, DevicePolicyManager.PERMISSION_POLICY_PROMPT);
                Preference.putString(context, Constants.RuntimePermissionPolicy.PERMITTED_APP_DATA, "");
            }
        }
    }

    private void revokeDisplayMessage() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            if (devicePolicyManager.isDeviceOwnerApp(deviceAdmin.getPackageName())) {
                devicePolicyManager.setDeviceOwnerLockScreenInfo(deviceAdmin, null);
            }
            devicePolicyManager.setLongSupportMessage(deviceAdmin, null);
            devicePolicyManager.setShortSupportMessage(deviceAdmin, null);
        }
    }

    private void revokeAppUsageConfigurationPolicy(Operation operation) {
        JSONObject operationData;
        String operationPayload = operation.getPayLoad().toString();
        boolean enableHideAppsMeteredConnection = false;
        boolean enableHideAppsNetworkUsage = false;
        try {
            operationData = new JSONObject(operationPayload);
            if (operationData.getBoolean(Constants.NETWORK_USAGE_ENABLE)) {
                JSONArray applicationsUsageTimePayload = operationData
                        .getJSONArray(Constants.NETWORK_USAGE_TABLE_DATA);
                revokeDataUsagePerAppPerNetwork(context, applicationsUsageTimePayload, enableHideAppsNetworkUsage);
            }
            if (operationData.getBoolean(Constants.BLOCK_METERED_CONNECTION)) {
                JSONArray meteredConnectionBlockPayload = operationData.
                        getJSONArray(Constants.BLOCK_METERED_CONNECTION_TABLE_DATA);
                revokeMeteredConnectionBlacklist(context, meteredConnectionBlockPayload, enableHideAppsMeteredConnection);
            }
            if (operationData.getBoolean(Constants.SCREEN_USAGE_TRACK_ENABLE)) {
                JSONArray screenUsageBlockPayload = operationData.
                        getJSONArray(Constants.SCREEN_USAGE_TABLE_DATA);
                revokeScreenUsagePerAppPerNetwork(context, screenUsageBlockPayload);
            }
            Preference.removePreference(context, Constants.PreferenceFlag
                    .APP_USAGE_TIME_POLICY_PAYLOAD);
        } catch (JSONException e) {
            Log.e(TAG, "Invalid App usage policy");
        }
    }

    private void revokeScreenUsagePerAppPerNetwork(Context context, JSONArray screenUsageBlockPayload) {
        List<String> appListInPolicy = new ArrayList<>();
        ArrayList<ScreenUsagePolicyApp> screenUsagePolicyAppList = PayloadParseUtil
                .getScreenUsagePolicyAppList(screenUsageBlockPayload.toString());
        ArrayList<DeviceAppInfo> installedApps = new ArrayList<>(applicationManager
                .getInstalledApps().values());
        List<String> installedAppsPackageNames = new ArrayList<>();
        for(DeviceAppInfo app : installedApps) {
            installedAppsPackageNames.add(app.getPackagename());
        }
        for (int i = 0; i < screenUsageBlockPayload.length(); i++) {
            JSONObject jsonobject = null;
            try {
                String policyAppName;
                jsonobject = screenUsageBlockPayload.getJSONObject(i);
                policyAppName = jsonobject.getString(Constants.APP_USAGE_PACKAGE_NAME);
                if(installedAppsPackageNames.contains(policyAppName)){
                    appListInPolicy.add(policyAppName);
                }
            } catch (JSONException e) {
                String msg = String.valueOf(e);
                Log.e(TAG, "Error occured while adding apps from policy" + msg);
            }
        }
        revokeHideViolatedApps(appListInPolicy, false);
    }

    private void revokeDataUsagePerAppPerNetwork(Context context, JSONArray applicationsUsageTimePayload, boolean enableHideAppsNetworkUsage) {
        List<String> appListInPolicy = new ArrayList<>();
        ArrayList<DataUsagePolicyApp> appUsagePolicyAppList = PayloadParseUtil
                .getAppUsagePolicyAppList(applicationsUsageTimePayload.toString());
        ArrayList<DeviceAppInfo> installedApps = new ArrayList<>(applicationManager
                .getInstalledApps().values());
        List<String> installedAppsPackageNames = new ArrayList<>();
        for(DeviceAppInfo app : installedApps) {
            installedAppsPackageNames.add(app.getPackagename());
        }
        for (int i = 0; i < applicationsUsageTimePayload.length(); i++) {
            JSONObject jsonobject = null;
            try {
                String policyAppName;
                jsonobject = applicationsUsageTimePayload.getJSONObject(i);
                policyAppName = jsonobject.getString(Constants.APP_USAGE_PACKAGE_NAME);
                appListInPolicy.add(policyAppName);
            } catch (JSONException e) {
                String msg = String.valueOf(e);
                Log.e(TAG, "Error occured while revoking apps from policy" + msg);
            }
        }
        for (DataUsagePolicyApp dataUsagePolicyApp : appUsagePolicyAppList) {
            switch (dataUsagePolicyApp.getNetworkType()) {
                case Constants.WIFI_SIMPLE:
                    Preference.removePreference(context, Constants.PreferenceFlag.WIFI_BLOCKED_PACKAGES);
                    revokeHideViolatedApps(appListInPolicy, false);
                    break;
                case Constants.MOBILE_SIMPLE:
                    revokeMeteredConnectionBlacklist(context, applicationsUsageTimePayload, enableHideAppsNetworkUsage);
                    revokeHideViolatedApps(appListInPolicy, false);
                    break;
                case Constants.WIFI_AND_MOBILE_SIMPLE:
                    Preference.removePreference(context, Constants.PreferenceFlag.WIFI_BLOCKED_PACKAGES);
                    revokeMeteredConnectionBlacklist(context, applicationsUsageTimePayload, enableHideAppsNetworkUsage);
                    revokeHideViolatedApps(appListInPolicy, false);
                    break;
            }
        }
    }

    private List<String> revokeMeteredConnectionBlacklist(Context context, JSONArray meteredConnectionBlockPayload, boolean enableHideAppsMeteredConnection) {
        List<String> appListInPolicy = new ArrayList<>();
        List<String> revokeRestrictedPackages= new ArrayList<>();
        List<String> unableToRevokeRestrictPackages = new ArrayList<>();
        for (int i = 0; i < meteredConnectionBlockPayload.length(); i++) {
            JSONObject jsonobject = null;
            try {
                jsonobject = meteredConnectionBlockPayload.getJSONObject(i);
                appListInPolicy.add(jsonobject.getString(Constants.APP_USAGE_PACKAGE_NAME));
            } catch (JSONException e) {
                String msg = String.valueOf(e);
                Log.e(TAG, "Error occured while adding apps to a list" + msg);
            }
        }
        if (devicePolicyManager != null) {
            revokeRestrictedPackages.add(Constants.METERED_DATA_APP_PKG);
            ComponentName cdmDeviceAdmin = AgentDeviceAdminReceiver.getComponentName(context);
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    unableToRevokeRestrictPackages = devicePolicyManager.setMeteredDataDisabledPackages(cdmDeviceAdmin, revokeRestrictedPackages);
                    Log.i(TAG, "Restriction applied for metered connection" + revokeRestrictedPackages);
                }
            } catch (SecurityException e) {
                String msg = String.valueOf(e);
                Log.e(TAG, "Error occured while revoking apps from metered connection" + msg);
            }
        }
        revokeHideViolatedApps(appListInPolicy, false);
        Log.i(TAG, "Unable to block apps" + unableToRevokeRestrictPackages);
        // Return the list of package names that could not be restricted
        return unableToRevokeRestrictPackages;
    }

    private List<String> revokeHideViolatedApps(List<String> packageList, boolean suspended) {
        List<String> unableToRevokeSuspendPackages = new ArrayList<>();
        if (devicePolicyManager != null) {
            ComponentName cdmDeviceAdmin = AgentDeviceAdminReceiver.getComponentName(context);
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                    String[] unableToSuspendArray = devicePolicyManager.setPackagesSuspended(cdmDeviceAdmin, packageList.toArray(new String[0]), suspended);
                    unableToRevokeSuspendPackages = Arrays.asList(unableToSuspendArray);
                    Log.i(TAG, "Packages suspension applied: " + packageList);
                }
            } catch (SecurityException e) {
                String msg = String.valueOf(e);
                Log.e(TAG, "Error occured while revoking suspended apps" + msg);
            }
        }
        Log.i(TAG, "Unable to suspend packages: " + unableToRevokeSuspendPackages);
        // Return the list of package names that could not be suspended
        return unableToRevokeSuspendPackages;
    }


//    private void revokeAppUsageTimeConfigurationPolicy(Operation operation) throws AndroidAgentException {
//
//        if (Preference.hasPreferenceKey(context,Constants.PreferenceFlag.DATA_USAGE_BLOCKED_APPS)){
//            Preference.removePreference(context,Constants.PreferenceFlag.DATA_USAGE_BLOCKED_APPS);
//        }else {
//            try {
//                JSONObject appUsage = new JSONObject(operation.getPayLoad().toString());
//
//                if (appUsage.getBoolean(Constants.SCREEN_USAGE_ENABLE)) {
//                    Preference.removePreference(context, Constants.PreferenceFlag.VIOLATE_APPS_DATA);
//                    Preference.removePreference(context, Constants.PreferenceFlag.DETECT_FOREGROUND_EVENT);
//                    String blockedAppsList = Preference.
//                            getString(context, Constants.PreferenceFlag.BLOCK_SCREEN_VIOLATE_APPS);
//                    if (blockedAppsList != null) {
//                        String blockedApps = blockedAppsList.replaceAll(Constants.LIST_SYMBOL,
//                                                                        "$1");
//                        String[] violatedApps = blockedApps.split(", ");
//                        //Enabling previously hidden apps due to revoking the app usage.
//                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP &&
//                            (devicePolicyManager.isDeviceOwnerApp(Constants.AGENT_PACKAGE)) &&
//                            !Preference.getBoolean(context, Constants.PreferenceFlag.CHECK_POLICY_VIOLATION_REVOKE)) {
//                            for (String appName : violatedApps) {
//                                devicePolicyManager.setApplicationHidden(deviceAdmin, appName, false);
//                            }
//                            Preference.putString(context, Constants.PreferenceFlag.BLOCK_SCREEN_VIOLATE_APPS,null);
//                        }
//                    }
//                }
//                if (appUsage.getBoolean(Constants.NETWORK_USAGE_ENABLE)) {
//                    Preference.removePreference(context, Constants.PreferenceFlag.VIOLATE_DATA_USAGE_APPS);
//                    String blockedAppsList = Preference.
//                            getString(context, Constants.PreferenceFlag.BLOCK_DATA_VIOLATE_APPS);
//                    if (blockedAppsList != null) {
//                        String blockedApps = blockedAppsList.replaceAll(Constants.LIST_SYMBOL,
//                                                                        "$1");
//                        String[] violatedApps = blockedApps.split(", ");
//
//                        //Enabling previously hidden apps due to revoking the app usage.
//                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP &&
//                            (devicePolicyManager.isDeviceOwnerApp(Constants.AGENT_PACKAGE)) &&
//                            !Preference.getBoolean(context,
//                                                   Constants.PreferenceFlag.CHECK_POLICY_VIOLATION_REVOKE)) {
//                            for (String appName : violatedApps) {
//                                devicePolicyManager.setApplicationHidden(deviceAdmin, appName,
//                                                                         false);
//                            }
//                            Preference.putString(context, Constants.PreferenceFlag.BLOCK_DATA_VIOLATE_APPS,
//                                                 null);
//                        }
//                    }
//                }
//                if (appUsage.getBoolean(Constants.GLOBAL_SCREEN_USAGE_ENABLE)) {
//                    String globalScreenUsageViolatedList = Preference.
//                            getString(context, Constants.PreferenceFlag.GLOBAL_SCREEN_USAGE_VIOLATE_LIST);
//                    if (globalScreenUsageViolatedList != null) {
//                        String blockedApps = globalScreenUsageViolatedList.replaceAll(Constants.LIST_SYMBOL,
//                                                                                      "$1");
//                        String[] violatedApps = blockedApps.split(", ");
//                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP &&
//                            devicePolicyManager.isDeviceOwnerApp(Constants.AGENT_PACKAGE) &&
//                            !Preference.getBoolean(context,
//                                                   Constants.PreferenceFlag.CHECK_POLICY_VIOLATION_REVOKE)) {
//                            for (String packages : violatedApps) {
//                                devicePolicyManager.setApplicationHidden(deviceAdmin, packages,
//                                                                         false);
//                            }
//                            Preference.removePreference(context, Constants.PreferenceFlag.GLOBAL_SCREEN_USAGE_VIOLATE_LIST);
//                        }
//                    }
//                }
//
//                if (!Preference.getBoolean(context,
//                                           Constants.PreferenceFlag.CHECK_POLICY_VIOLATION_REVOKE)) {
//                    Intent serviceIntent = new Intent(context, AgentForegroundService.class);
//                    serviceIntent.setAction(Constants.PreferenceFlag.APP_USAGE_TIME_UNREGISTER_ACTION);
//                    context.startService(serviceIntent);
//
//                    Intent intent = new Intent(context, AppUsageTimeAlarmService.class);
//                    intent.setAction(Constants.PreferenceFlag.REGISTER_KEY);
//                    PendingIntent pendingIntent = PendingIntent.getService(context, 0,
//                                                                           intent,
//                                                                           PendingIntent.FLAG_UPDATE_CURRENT);
//                    AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
//                    alarmManager.cancel(pendingIntent);
//                }
//                Preference.putBoolean(context, Constants.PreferenceFlag.CHECK_POLICY_VIOLATION_REVOKE,
//                                      false);
//
//            } catch (JSONException e) {
//                throw new AndroidAgentException("Invalid JSON format.", e);
//            }
//        }
//    }

    private boolean revokeSecureBrowser(Context context) {
        serviceConnection = new PolicyRevokeHandler.RemoteServiceConnection();
        Intent i = new Intent(Constants.ENTGRA_BROWSER_INTENT_ACTION);
        i.setPackage(Constants.ENTGRA_BROWSER_PACKAGE);
        return context.bindService(i, serviceConnection, Context.BIND_AUTO_CREATE);
    }

    private void revokeDeviceThemeWallpaper() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            Preference.removePreference(context, Constants.PreferenceFlag.SHARED_PREF_LOCK_SCREEN_WALLPAPER_ID);
            Preference.removePreference(context, Constants.PreferenceFlag.SHARED_PREF_SYSTEM_WALLPAPER_ID);
            WallpaperManager wallpaperManager = (WallpaperManager) context.getSystemService(Context.WALLPAPER_SERVICE);
            try {
                wallpaperManager.clear(WallpaperManager.FLAG_LOCK);
                wallpaperManager.clear(WallpaperManager.FLAG_SYSTEM);
                File themeDir = new File(context.getFilesDir().getAbsolutePath() + File.separator +
                        Constants.DEVICE_THEME_DIRECTORY);
                if (themeDir.isDirectory()) {
                    String[] children = themeDir.list();
                    for (String child : children) {
                        new File(themeDir, child).delete();
                    }
                }
            } catch (IOException e) {
                Log.e(TAG, "could not clear the wallpapers " + e.getMessage());
            }
        }
    }

    class RemoteServiceConnection implements ServiceConnection {
        public void onServiceConnected(ComponentName name, IBinder boundService) {
            service = BrowserAidlInterface.Stub.asInterface((IBinder) boundService);
            try {
                service.setBrowserProperties("");
                context.unbindService(serviceConnection);
            } catch (RemoteException e) {
                Log.e(TAG, "could not bind to service " + e.getMessage());
            }
        }
        public void onServiceDisconnected(ComponentName name) {
            service = null;
        }
    }

    private void revokeUserPeripheralsPolicy() {
        Preference.removePreference(context, Constants.PreferenceFlag.USER_PERIPHERALS_PAYLOAD);
        Intent serviceIntent = new Intent(context, AgentForegroundService.class);
        serviceIntent.setAction(Constants.PreferenceFlag.BLUETOOTH_RECEIVER_UNREGISTER_ACTION);
        context.startService(serviceIntent);
    }

    /**
     * Revoke enterprise factory reset protection
     */
    private void revokeEnterpriseFactoryResetProtection() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            if (CommonUtils.isPlayServicesAvailable(context)) {
                if (devicePolicyManager.isDeviceOwnerApp(deviceAdmin.getPackageName())) {
                    Bundle settings = new Bundle();
                    settings.putBoolean(
                            Constants.ENTERPRISE_FACTORY_RESET_PROTECTION_ADMIN_DISABLE, true);
                    devicePolicyManager.setApplicationRestrictions(deviceAdmin,
                            Constants.ANDROID_GMS_PACKAGE, settings);
                    Intent broadcastIntent = new Intent(
                            Constants.ANDROID_GMS_FRP_CONFIG_CHANGED_INTENT_ACTION);
                    broadcastIntent.setPackage(Constants.ANDROID_GMS_PACKAGE);
                    broadcastIntent.addFlags(Intent.FLAG_RECEIVER_FOREGROUND);
                    context.sendBroadcast(broadcastIntent);
                    Log.i(TAG, "Revoked Enterprise Factory Reset Protection policy");
                } else {
                    Log.e(TAG, "Requires Device Owner permissions to revoke Enterprise " +
                            "Factory Reset Protection policy");
                }
            } else {
                Log.e(TAG, "Enterprise Factory Reset Protection policy only supported in " +
                        "Google Android devices");
            }
        } else {
            Log.e(TAG, "Enterprise Factory Reset Protection policy only support " +
                    "Android 5 and onwards");
        }
    }
    /**
     * Revokes USB data signaling enabling policy on the device
     */
    private void revokeUsbDataSignalingEnabled() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (devicePolicyManager.canUsbDataSignalingBeDisabled()) {
                devicePolicyManager.setUsbDataSignalingEnabled(true);
                Log.i(TAG,"USB Signaling revoked");
            }
        }
    }
}
