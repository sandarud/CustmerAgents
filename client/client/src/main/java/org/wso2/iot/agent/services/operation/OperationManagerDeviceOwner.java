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

package org.wso2.iot.agent.services.operation;

import static android.content.Context.ACCOUNT_SERVICE;

import android.Manifest;
import android.accounts.Account;
import android.accounts.AccountManager;
import android.accounts.AuthenticatorException;
import android.accounts.OperationCanceledException;
import android.annotation.TargetApi;
import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.net.ProxyInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.telephony.TelephonyManager;
import android.text.TextUtils;
import android.util.Log;
import android.widget.Toast;

import androidx.annotation.RequiresApi;

import org.apache.commons.lang3.SerializationUtils;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.wso2.iot.agent.AndroidAgentException;
import org.wso2.iot.agent.R;
import org.wso2.iot.agent.activities.FullScreenNotification;
import org.wso2.iot.agent.activities.ServerConfigsActivity;
import org.wso2.iot.agent.api.DeviceInfo;
import org.wso2.iot.agent.beans.AccountRestriction;
import org.wso2.iot.agent.beans.AppRestriction;
import org.wso2.iot.agent.beans.ComplianceFeature;
import org.wso2.iot.agent.beans.Notification;
import org.wso2.iot.agent.beans.Operation;
import org.wso2.iot.agent.beans.ServerOperation;
import org.wso2.iot.agent.services.AgentDeviceAdminReceiver;
import org.wso2.iot.agent.services.AgentForegroundService;
import org.wso2.iot.agent.services.AirplaneModeChangeReceiver;
import org.wso2.iot.agent.services.LocationUpdateReceiver;
import org.wso2.iot.agent.services.NotificationService;
import org.wso2.iot.agent.services.OperationDBService;
import org.wso2.iot.agent.services.ServiceResultCallback;
import org.wso2.iot.agent.services.kiosk.KioskAlarmReceiver;
import org.wso2.iot.agent.utils.CommonUtils;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;

import java.io.IOException;
import java.security.PublicKey;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Calendar;
import java.util.List;
import java.util.Set;

@RequiresApi(api = Build.VERSION_CODES.JELLY_BEAN_MR2)
public class OperationManagerDeviceOwner extends OperationManager {
    private static final String TAG = OperationManagerDeviceOwner.class.getSimpleName();
    private final NotificationService notificationService;
    private static final String STATUS = "status";
    private final DevicePolicyManager devicePolicyManager;
    private final ComponentName cdmDeviceAdmin;
    private final Context context;

    @SuppressWarnings("WeakerAccess") //This operation manager should be able to use outside from the package.
    public OperationManagerDeviceOwner(Context context) {
        super(context);
        notificationService = super.getNotificationService();
        this.devicePolicyManager =
                (DevicePolicyManager) context.getSystemService(Context.DEVICE_POLICY_SERVICE);
        this.cdmDeviceAdmin = new ComponentName(context, AgentDeviceAdminReceiver.class);
        this.context = context;

    }

    @Override
    public void displayNotification(Operation operation) throws AndroidAgentException {
        try {
            JSONObject inputData = new JSONObject(operation.getPayLoad().toString());
            String messageTitle = inputData.getString(Constants.INTENT_EXTRA_MESSAGE_TITLE);
            String messageText = inputData.getString(Constants.INTENT_EXTRA_MESSAGE_TEXT);

            if (messageTitle != null && !messageTitle.isEmpty() &&
                    messageText != null && !messageText.isEmpty()) {
                if (messageTitle.contains("username:")) {
                    String username = messageTitle.split("username:")[1];
                    Preference.putString(context, Constants.PreferenceFlag.USERNAME_FROM_NOTIFICATION, username);
                }
                if (inputData.has(Constants.INTENT_EXTRA_IS_PRIORITIZED_MESSAGE) &&
                        inputData.getBoolean(Constants.INTENT_EXTRA_IS_PRIORITIZED_MESSAGE)) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.JELLY_BEAN_MR2) {
                        if (devicePolicyManager.isDeviceOwnerApp(cdmDeviceAdmin.getPackageName())) {
                            Preference.putString(context,
                                    Constants.INTENT_EXTRA_PRIORITIZED_MESSAGE_TITLE, messageTitle);
                            Preference.putString(context,
                                    Constants.INTENT_EXTRA_PRIORITIZED_MESSAGE_DATA, messageText);
                            Preference.putBoolean(context,Constants.IS_PRIORITIZED_NOTIFICATION_AVAILABLE,true);
                            // Setting Agent App to Lock Task mode
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                                devicePolicyManager.setLockTaskPackages(cdmDeviceAdmin, new String[]{Constants.AGENT_PACKAGE});
                            }
                            Log.w(TAG, "Device Locked");
                            Preference.putInt(context,Constants.PRIORITIZED_NOTIFICATION_OP_ID,
                                    operation.getId());
                            Intent lockIntent = new Intent(context, FullScreenNotification.class);
                            lockIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                            lockIntent.putExtra(Constants.INTENT_EXTRA_MESSAGE_TEXT, messageText);
                            lockIntent.putExtra(Constants.INTENT_EXTRA_MESSAGE_TITLE, messageTitle);
                            context.startActivity(lockIntent);
                        }
                    }
                }
                operation.setStatus(Constants.OPERATION_VALUE_PROGRESS);
                operation.setOperationResponse(notificationService.buildResponse(Notification.Status.RECEIVED));
                getResultBuilder().build(operation);
                //adding notification to the db
                notificationService.addNotification(operation.getId(), messageTitle, messageText, Notification.Status.RECEIVED);
                notificationService.showNotification(operation.getId(), messageTitle, messageText);

            } else {
                operation.setStatus(Constants.OPERATION_VALUE_ERROR);
                String errorMessage = "Message title/text is empty. Please retry with valid inputs";
                JSONObject errorResult = new JSONObject();
                errorResult.put(STATUS, errorMessage);
                operation.setOperationResponse(errorMessage);
                getResultBuilder().build(operation);
                Log.e(TAG, errorMessage);
            }
            if (Constants.DEBUG_MODE_ENABLED) {
                Log.d(TAG, "Notification received");
            }
        } catch (JSONException e) {
            operation.setStatus(Constants.OPERATION_VALUE_ERROR);
            operation.setOperationResponse("Error in parsing NOTIFICATION payload.");
            getResultBuilder().build(operation);
            throw new AndroidAgentException("Invalid JSON format.", e);
        }
    }

    /**
     * Install an Application.
     *
     * @param operation - Operation object.
     */
    @Override
    protected void installApplication(JSONObject data, org.wso2.iot.agent.beans.Operation operation) throws AndroidAgentException {
        String appUrl;
        String type;
        String name;
        String operationType;
        String schedule = null;

        try {
            if (!data.isNull(Constants.EXTRA_TYPE)) {
                type = data.getString(Constants.EXTRA_TYPE);
                JSONObject properties = data.getJSONObject("properties");

                if (type.equalsIgnoreCase(Constants.INTENT_EXTRA_ENTERPRISE)) {
                    appUrl = data.getString(Constants.EXTRA_URL);
                    if(data.has(Constants.EXTRA_SCHEDULE)){
                        schedule = data.getString(Constants.EXTRA_SCHEDULE);
                        operation.setOperationResponse("Scheduling to execute at " + schedule);
                    }
                    operation.setStatus(Constants.OPERATION_VALUE_PROGRESS);
                    getResultBuilder().build(operation);
                    String packageName = null;
                    if (data.has(Constants.APP_IDENTIFIER)) {
                        packageName = data.getString(Constants.APP_IDENTIFIER);
                        applyProperties(properties, packageName);
                    }
                    try {
                        getApplicationManager().installApp(appUrl, schedule, operation, packageName);
                    } catch (AndroidAgentException e) {
                        operation.setStatus(Constants.OPERATION_VALUE_ERROR);
                        operation.setOperationResponse(e.getMessage());
                        getResultBuilder().build(operation);
                    }
                } else if (type.equalsIgnoreCase(Constants.INTENT_EXTRA_PUBLIC)) {
                    appUrl = data.getString(Constants.APP_IDENTIFIER);
                    operation.setStatus(Constants.OPERATION_VALUE_PROGRESS);
                    getResultBuilder().build(operation);
                    applyProperties(properties, appUrl);
                    triggerGooglePlayApp(operation.getId(), appUrl);

                } else if (type.equalsIgnoreCase(Constants.WEB_APP) || type.equalsIgnoreCase(Constants.WEB_CLIP)) {
                    name = data.getString(Constants.INTENT_EXTRA_NAME);
                    appUrl = data.getString(Constants.EXTRA_URL);
                    operationType = Constants.OPERATION_INSTALL;
                    JSONObject payload = new JSONObject();
                    payload.put(Constants.INTENT_EXTRA_IDENTITY, appUrl);
                    payload.put(Constants.INTENT_EXTRA_TITLE, name);
                    payload.put(Constants.OPERATION_TYPE, operationType);
                    operation.setPayLoad(payload.toString());
                    manageWebClip(operation);

                } else {
                    operation.setStatus(Constants.OPERATION_VALUE_ERROR);
                    operation.setOperationResponse("Invalid application details provided.");
                    getResultBuilder().build(operation);
                    throw new AndroidAgentException("Invalid application details");
                }

                if (Constants.DEBUG_MODE_ENABLED) {
                    Log.d(TAG, "Application installation triggered.");
                }
            }
        } catch (JSONException e) {
            operation.setStatus(Constants.OPERATION_VALUE_ERROR);
            operation.setOperationResponse("Error in parsing APPLICATION payload.");
            getResultBuilder().build(operation);
            throw new AndroidAgentException("Invalid JSON format.", e);
        }
    }

    @Override
    public void setSystemUpdatePolicy(Operation operation) throws AndroidAgentException {
        addSystemUpdatePolicy(operation);
    }

    @Override
    public void encryptStorage(Operation operation) throws AndroidAgentException {
        boolean doEncrypt = operation.isEnabled();
        JSONObject result = new JSONObject();

        if (doEncrypt &&
                getDevicePolicyManager().getStorageEncryptionStatus() != DevicePolicyManager.ENCRYPTION_STATUS_UNSUPPORTED &&
                (getDevicePolicyManager().getStorageEncryptionStatus() == DevicePolicyManager.ENCRYPTION_STATUS_INACTIVE)) {

            getDevicePolicyManager().setStorageEncryption(getCdmDeviceAdmin(), doEncrypt);
            Intent intent = new Intent(DevicePolicyManager.ACTION_START_ENCRYPTION);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            getContext().startActivity(intent);

        } else if (!doEncrypt &&
                getDevicePolicyManager().getStorageEncryptionStatus() != DevicePolicyManager.ENCRYPTION_STATUS_UNSUPPORTED &&
                (getDevicePolicyManager().getStorageEncryptionStatus() == DevicePolicyManager.ENCRYPTION_STATUS_ACTIVE ||
                        getDevicePolicyManager().getStorageEncryptionStatus() == DevicePolicyManager.ENCRYPTION_STATUS_ACTIVATING)) {

            getDevicePolicyManager().setStorageEncryption(getCdmDeviceAdmin(), doEncrypt);
        }

        try {
            String status;
            if (getDevicePolicyManager().getStorageEncryptionStatus() !=
                    DevicePolicyManager.ENCRYPTION_STATUS_UNSUPPORTED) {
                status = Constants.PreferenceFlag.SHARED_PREF_DEFAULT_STATUS;
                result.put(Constants.OPERATION_STATUS, status);

            } else {
                status = Constants.PreferenceFlag.SHARED_PREF_FALSE_STATUS;
                result.put(Constants.OPERATION_STATUS, status);
            }
        } catch (JSONException e) {
            operation.setStatus(Constants.OPERATION_VALUE_ERROR);
            operation.setOperationResponse("Error in parsing ENCRYPT payload.");
            getResultBuilder().build(operation);
            throw new AndroidAgentException("Issue in parsing json", e);
        }
        operation.setPayLoad(result.toString());
        operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
        getResultBuilder().build(operation);
        if (Constants.DEBUG_MODE_ENABLED) {
            Log.d(TAG, "Encryption process started");
        }
    }

    @RequiresApi(api = Build.VERSION_CODES.N)
    @Override
    public void enterpriseWipe(Operation operation) {
        operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
        getResultBuilder().build(operation);

        if (CommonUtils.isDeviceOwner(context)) {
            Intent serviceIntent = new Intent(context, AgentForegroundService.class);
            serviceIntent.setAction(Constants.AGENT_FOREGROUND_START_UNENROLLMENT_ACTION);
            context.startService(serviceIntent);
        } else {
            CommonUtils.disableAdmin(getContext());
        }

        if (Constants.DEBUG_MODE_ENABLED) {
            Log.d(TAG, "Started enterprise wipe");
        }
    }

    @Override
    public void disenrollDevice(Operation operation) {
        boolean status = operation.isEnabled();
        if (status) {
            CommonUtils.disableAdmin(getContext());
        }
    }

    @RequiresApi(api = Build.VERSION_CODES.LOLLIPOP)
    @Override
    public void hideApp(Operation operation) throws AndroidAgentException {
        String packageName = null;
        try {
            JSONObject hideAppData = new JSONObject(operation.getPayLoad().toString());
            if (!hideAppData.isNull(Constants.INTENT_EXTRA_PACKAGE)) {
                packageName = (String) hideAppData.get(Constants.INTENT_EXTRA_PACKAGE);
            }

            operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
            getResultBuilder().build(operation);

            if (packageName != null && !packageName.isEmpty()) {
                getDevicePolicyManager().setApplicationHidden(getCdmDeviceAdmin(), packageName, true);
            }

            if (Constants.DEBUG_MODE_ENABLED) {
                Log.d(TAG, "App-Hide successful.");
            }
        } catch (JSONException e) {
            operation.setStatus(Constants.OPERATION_VALUE_ERROR);
            operation.setOperationResponse("Error in parsing APP_HIDE payload.");
            getResultBuilder().build(operation);
            throw new AndroidAgentException("Invalid JSON format.", e);
        }
    }

    @RequiresApi(api = Build.VERSION_CODES.LOLLIPOP)
    @Override
    public void unhideApp(Operation operation) throws AndroidAgentException {
        String packageName = null;
        try {
            JSONObject hideAppData = new JSONObject(operation.getPayLoad().toString());
            if (!hideAppData.isNull(Constants.INTENT_EXTRA_PACKAGE)) {
                packageName = (String) hideAppData.get(Constants.INTENT_EXTRA_PACKAGE);
            }

            operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
            getResultBuilder().build(operation);

            if (packageName != null && !packageName.isEmpty()) {
                getDevicePolicyManager().setApplicationHidden(getCdmDeviceAdmin(), packageName, false);
            }

            if (Constants.DEBUG_MODE_ENABLED) {
                Log.d(TAG, "App-unhide successful.");
            }
        } catch (JSONException e) {
            operation.setStatus(Constants.OPERATION_VALUE_ERROR);
            operation.setOperationResponse("Error in parsing APP_UN_HIDE payload.");
            getResultBuilder().build(operation);
            throw new AndroidAgentException("Invalid JSON format.", e);
        }
    }

    @RequiresApi(api = Build.VERSION_CODES.LOLLIPOP)
    @Override
    public void blockUninstallByPackageName(Operation operation) throws AndroidAgentException {
        String packageName = null;
        try {
            JSONObject hideAppData = new JSONObject(operation.getPayLoad().toString());
            if (!hideAppData.isNull(Constants.INTENT_EXTRA_PACKAGE)) {
                packageName = (String) hideAppData.get(Constants.INTENT_EXTRA_PACKAGE);
            }

            operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
            getResultBuilder().build(operation);

            if (packageName != null && !packageName.isEmpty()) {
                getDevicePolicyManager().setUninstallBlocked(getCdmDeviceAdmin(), packageName, true);
            }

            if (Constants.DEBUG_MODE_ENABLED) {
                Log.d(TAG, "App-Uninstall-Block successful.");
            }
        } catch (JSONException e) {
            operation.setStatus(Constants.OPERATION_VALUE_ERROR);
            operation.setOperationResponse("Error in parsing APP_BLOCK payload.");
            getResultBuilder().build(operation);
            throw new AndroidAgentException("Invalid JSON format.", e);
        }
    }

    @RequiresApi(api = Build.VERSION_CODES.LOLLIPOP)
    @Override
    public void setProfileName(Operation operation) throws AndroidAgentException {
        //sets the name of the user since the agent is the device owner.
        String profileName = null;
        try {
            JSONObject setProfileNameData = new JSONObject(operation.getPayLoad().toString());
            if (!setProfileNameData.isNull(Constants.INTENT_EXTRA_PROFILE_NAME)) {
                profileName = (String) setProfileNameData.get(Constants.INTENT_EXTRA_PROFILE_NAME);
            }

            operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
            getResultBuilder().build(operation);

            if (profileName != null && !profileName.isEmpty()) {
                getDevicePolicyManager().setProfileName(getCdmDeviceAdmin(), profileName);
            }

            if (Constants.DEBUG_MODE_ENABLED) {
                Log.d(TAG, "Profile Name is set");
            }
        } catch (JSONException e) {
            operation.setStatus(Constants.OPERATION_VALUE_ERROR);
            operation.setOperationResponse("Error in parsing PROFILE payload.");
            getResultBuilder().build(operation);
            throw new AndroidAgentException("Invalid JSON format.", e);
        }
    }

    @RequiresApi(api = Build.VERSION_CODES.LOLLIPOP)
    @Override
    public void handleDeviceOwnerRestriction(Operation operation) {
        handleOwnersRestriction(operation);
    }

    @Override
    public void passOperationToSystemApp(Operation operation) {
        if(getApplicationManager().isPackageInstalled(Constants.SYSTEM_SERVICE_PACKAGE)) {
            CommonUtils.callSystemApp(getContext(),operation.getCode(),
                    Boolean.toString(operation.isEnabled()), null);
        } else {
            if (operation.isEnabled()) {
                Log.e(TAG, "Invalid operation code received");
            }
        }
    }

    @RequiresApi(api = Build.VERSION_CODES.LOLLIPOP)
    @Override
    public void restrictAccessToApplications(Operation operation) throws AndroidAgentException {
        AppRestriction appRestriction = CommonUtils.
                getAppRestrictionTypeAndList(operation, getResultBuilder(), getContextResources());
        String[] deviceAppList = new String[0];
        ArrayList appList = (ArrayList)appRestriction.getRestrictedList();
        if (appRestriction.getDeviceAppList() != null) {
            deviceAppList = (appRestriction.getDeviceAppList()).split("\\s*,\\s*");
        }
        List<String> restrictedAppList = appRestriction.getRestrictedList();
        JSONArray appRestrictions = new JSONArray();
        for (Object appObj: appList) {
            JSONObject app = new JSONObject();
            try {
                app.put(Constants.AppRestriction.PACKAGE_NAME,appObj.toString());
                app.put(Constants.AppRestriction.
                        RESTRICTION_TYPE, appRestriction.getRestrictionType());
                appRestrictions.put(app);
            } catch (JSONException e) {
                operation.setStatus(Constants.OPERATION_VALUE_ERROR);
                operation.setOperationResponse("Error in parsing app restriction payload.");
                getResultBuilder().build(operation);
                throw new AndroidAgentException("Invalid JSON format for app restriction bundle.", e);
            }
        }

        if (Constants.AppRestriction.WHITE_LIST.equals(appRestriction.getRestrictionType())) {
            StringBuilder disallowedApps = new StringBuilder();
            Set<String> allowedApps = new HashSet<>(restrictedAppList);
            Preference.putStringSet(context,Constants.ALLOWED_APP_LIST,allowedApps);

            for (String packageName : deviceAppList) {
                if (!restrictedAppList.contains(packageName)) {
                    getDevicePolicyManager().setApplicationHidden(getCdmDeviceAdmin(), packageName, true);
                    disallowedApps.append(Constants.COMMA_SYMBOL)
                            .append(packageName);
                }
            }
            Preference.putString(getContext(),
                    Constants.AppRestriction.DISALLOWED_APPS, disallowedApps.toString());
            Preference.putString(getContext(),
                    Constants.AppRestriction.BLACK_LIST_APPS, appRestrictions.toString());

        } else if (Constants.AppRestriction.BLACK_LIST.equals(appRestriction.getRestrictionType())) {
            StringBuilder disallowedApps = new StringBuilder();
            for (String packageName : appRestriction.getRestrictedList()) {
                getDevicePolicyManager().setApplicationHidden(getCdmDeviceAdmin(), packageName, true);
                disallowedApps.append(Constants.COMMA_SYMBOL).append(packageName);
            }
            Preference.putString(getContext(),
                    Constants.AppRestriction.DISALLOWED_APPS, disallowedApps.toString());
            Preference.putString(getContext(),
                    Constants.AppRestriction.BLACK_LIST_APPS, appRestrictions.toString());
        }
        operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
        getResultBuilder().build(operation);
    }

    @Override
    public void restrictAccessToAccounts(Operation operation) throws AndroidAgentException {
        AccountRestriction accountRestriction = CommonUtils.
                getAccountRestrictedConditionList(context, operation, getResultBuilder(), getContextResources());
        if (CommonUtils.isDeviceOrProfileOwner(context)) {
            Preference.putString(context, Constants.PreferenceFlag.ACCOUNT_RESTRICTION_PAYLOAD,
                    operation.getPayLoad().toString());
            List<Account> a = accountRestriction.getDisallowAccountList();
            if (accountRestriction.getDisallowAccountList() != null)
                CommonUtils.removeAccounts(context, accountRestriction.getDisallowAccountList());
            // assume removing all disallowed accounts is not requirement for registering on account update listener
            operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
            Intent serviceIntent = new Intent(context, AgentForegroundService.class);
            serviceIntent.setAction(Constants.PreferenceFlag.ACCOUNT_UPDATE_LISTENER_REGISTER_ACTION);
            context.startService(serviceIntent);
        } else {
            operation.setStatus(Constants.OPERATION_VALUE_ERROR);
            operation.setOperationResponse("This device ownership type not supported for remove accounts of policy.");
        }
        getResultBuilder().build(operation);
    }

    @Override
    public void setPolicyBundle(Operation operation) {
        getResultBuilder().build(operation);
    }

    @Override
    public void setMonitoringPolicyBundle(Operation operation) {
        getResultBuilder().build(operation);
    }

    @RequiresApi(api = Build.VERSION_CODES.M)
    @Override
    public void setRuntimePermissionPolicy(Operation operation) throws AndroidAgentException {
        JSONObject restrictionPolicyData;
        JSONObject restrictionAppData;
        JSONArray permittedApplicationsPayload;
        String permissionName;
        int permissionType;
        String packageName;

        int defaultPermissionType;

        try {
            restrictionPolicyData = new JSONObject(operation.getPayLoad().toString());
            if (!restrictionPolicyData.isNull(
                    Constants.RuntimePermissionPolicy.DEFAULT_PERMISSION_TYPE)) {
                defaultPermissionType = restrictionPolicyData.
                        getInt(Constants.RuntimePermissionPolicy.DEFAULT_PERMISSION_TYPE);

                getDevicePolicyManager().
                        setPermissionPolicy(getCdmDeviceAdmin(), defaultPermissionType);
                Log.d(TAG, "Default runtime-permission type changed.");
            }
            if (!restrictionPolicyData.getString(Constants.RuntimePermissionPolicy.PERMITTED_APPS).isEmpty()) {
                permittedApplicationsPayload = restrictionPolicyData.getJSONArray(
                        Constants.RuntimePermissionPolicy.PERMITTED_APPS);
                for(int i = 0; i <permittedApplicationsPayload.length(); i++) {
                    restrictionAppData = new JSONObject(permittedApplicationsPayload.getString(i));
                    permissionName = restrictionAppData.
                            getString(Constants.RuntimePermissionPolicy.PERMISSION_NAME);
                    permissionType = Integer.parseInt(restrictionAppData.
                            getString(Constants.RuntimePermissionPolicy.PERMISSION_TYPE));
                    packageName = restrictionAppData.
                            getString(Constants.RuntimePermissionPolicy.PACKAGE_NAME);

                    if(!permissionName.equals(Constants.RuntimePermissionPolicy.ALL_PERMISSIONS)){
                        setAppRuntimePermission(packageName, permissionName, permissionType);
                    }
                    else {
                        setAppAllRuntimePermission(packageName, permissionType);
                    }
                }
            }
        } catch (JSONException e) {
            operation.setStatus(Constants.OPERATION_VALUE_ERROR);
            operation.setOperationResponse("Error in parsing PROFILE payload.");
            getResultBuilder().build(operation);
            throw new AndroidAgentException("Invalid JSON format.", e);
        }
    }

    @RequiresApi(api = Build.VERSION_CODES.M)
    private void setAppRuntimePermission(String packageName, String permission, int permissionType) {
        getDevicePolicyManager().
                setPermissionGrantState(getCdmDeviceAdmin(),packageName,permission,permissionType);
        Log.d(TAG,"App Permission Changed"+ packageName + " : " + permission );
    }

    @RequiresApi(api = Build.VERSION_CODES.M)
    private void setAppAllRuntimePermission(String packageName, int permissionType) {
        String[] permissionList = getContextResources().
                getStringArray(R.array.runtime_permission_list_array);
        for(String permission: permissionList){
            setAppRuntimePermission(packageName, permission, permissionType);
        }
    }

    @TargetApi(Build.VERSION_CODES.M)
    @Override
    public void setStatusBarDisabled(Operation operation) {
        boolean isEnable = operation.isEnabled();
        operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
        getResultBuilder().build(operation);
        if (isEnable) {
            getDevicePolicyManager().setStatusBarDisabled(getCdmDeviceAdmin(), true);
        }
        else {
            getDevicePolicyManager().setStatusBarDisabled(getCdmDeviceAdmin(), false);
        }
    }

    @RequiresApi(api = Build.VERSION_CODES.LOLLIPOP)
    @Override
    public void setScreenCaptureDisabled(Operation operation) {
        boolean isEnable = operation.isEnabled();
        operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
        getResultBuilder().build(operation);
        if (isEnable) {
            getDevicePolicyManager().setScreenCaptureDisabled(getCdmDeviceAdmin(), true);
        }
        else {
            getDevicePolicyManager().setScreenCaptureDisabled(getCdmDeviceAdmin(), false);
        }
    }

    @RequiresApi(api = Build.VERSION_CODES.LOLLIPOP)
    @Override
    public void setAutoTimeRequired(Operation operation) {
        boolean isEnable = operation.isEnabled();
        operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
        getResultBuilder().build(operation);
        if (isEnable) {
            getDevicePolicyManager().setAutoTimeRequired(getCdmDeviceAdmin(), true);
        }
        else {
            getDevicePolicyManager().setAutoTimeRequired(getCdmDeviceAdmin(), false);
        }
    }

    @RequiresApi(api = Build.VERSION_CODES.KITKAT)
    @Override
    public void configureCOSUProfile(Operation operation) throws AndroidAgentException {
        int releaseTime = 0;
        int freezeTime = 0;
        try {
            JSONObject payload = new JSONObject(operation.getPayLoad().toString());
            if (payload.has(Constants.COSUProfilePolicy.deviceReleaseTime) && payload.has(Constants.COSUProfilePolicy.deviceFreezeTime)) {
                String deviceReleaseTime = payload.getString(Constants.COSUProfilePolicy.deviceReleaseTime);
                String deviceFreezeTime = payload.getString(Constants.COSUProfilePolicy.deviceFreezeTime);
                if (!TextUtils.isEmpty(deviceReleaseTime)) {
                    releaseTime = Integer.parseInt(deviceReleaseTime);
                }
                if (!TextUtils.isEmpty(deviceFreezeTime)) {
                    freezeTime = Integer.parseInt(deviceFreezeTime);
                }
                Preference.
                        putInt(getContext(), Constants.PreferenceCOSUProfile.FREEZE_TIME, freezeTime);
                Preference.
                        putInt(getContext(), Constants.PreferenceCOSUProfile.RELEASE_TIME, releaseTime);

                if (!Preference.getBoolean(getContext(), Constants.PreferenceCOSUProfile.ENABLE_LOCKDOWN)) {
                    Preference.putBoolean(getContext(), Constants.PreferenceCOSUProfile.ENABLE_LOCKDOWN, true);
                    KioskAlarmReceiver kioskAlarmReceiver = new KioskAlarmReceiver();
                    kioskAlarmReceiver.startAlarm(getContext());
                }
            }
            operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
            getResultBuilder().build(operation);

        } catch (JSONException e) {
            operation.setStatus(Constants.OPERATION_VALUE_ERROR);
            operation.setOperationResponse("Error in parsing PROFILE payload.");
            getResultBuilder().build(operation);
            throw new AndroidAgentException("Invalid JSON format.", e);
        }
    }

	@RequiresApi(api = Build.VERSION_CODES.LOLLIPOP)
    @Override
	public void setRecommendedGlobalProxy(Operation operation) throws AndroidAgentException {
        try {
            JSONObject proxyInfoPayload = new JSONObject(operation.getPayLoad().toString());
            if (!proxyInfoPayload.getString(Constants.PROXY_HOST).isEmpty() && !proxyInfoPayload.getString(Constants.PROXY_PORT).isEmpty()) {
                ProxyInfo proxyInfo = this.buildProxyInfo(proxyInfoPayload,
                        proxyInfoPayload.getString(Constants.PROXY_CONFIG_TYPE));
                this.getDevicePolicyManager().setRecommendedGlobalProxy(this.getCdmDeviceAdmin(),
                        proxyInfo);
            }
        } catch (JSONException e) {
			operation.setStatus(Constants.OPERATION_VALUE_ERROR);
			operation.setOperationResponse("Error in parsing GLOBAL_PROXY payload.");
			this.getResultBuilder().build(operation);
			throw new AndroidAgentException("Invalid JSON format.", e);
		} catch (SecurityException e) {
			operation.setStatus(Constants.OPERATION_VALUE_ERROR);
			operation.setOperationResponse("Admin should be device owner to set global proxy.");
			this.getResultBuilder().build(operation);
			throw new AndroidAgentException("Admin is not the device owner.", e);
		}
	}

    @Override
    public ComplianceFeature checkWorkProfilePolicy(Operation operation, ComplianceFeature policy) {
        policy.setCompliance(true);
        return policy;
    }

    @RequiresApi(api = Build.VERSION_CODES.M)
    @Override
    public ComplianceFeature checkRuntimePermissionPolicy(Operation operation, ComplianceFeature policy) throws AndroidAgentException {
        int currentPermissionType;
        int policyPermissionType;
        try {
            JSONObject runtimePermissionData = new JSONObject(operation.getPayLoad().toString());
            if (!runtimePermissionData.isNull("defaultType")) {
                policyPermissionType = runtimePermissionData.getInt("defaultType");
                currentPermissionType = getDevicePolicyManager().getPermissionPolicy(getCdmDeviceAdmin());
                if(currentPermissionType != policyPermissionType){
                    policy.setCompliance(false);
                    policy.setMessage(getContextResources().getString(R.string.error_runtime_permission_policy));
                    return policy;
                }
            }
        } catch (JSONException e) {
            throw new AndroidAgentException("Invalid JSON format.", e);
        }
        policy.setCompliance(true);
        return policy;
    }

    @RequiresApi(api = Build.VERSION_CODES.LOLLIPOP)
    @Override
    public void setApplicationRestriction(Operation operation) throws AndroidAgentException {
        String appIdentifier = null;
        String appRestrictionPayload = null;
        Bundle appConfiguration = new Bundle();
        JSONObject result = new JSONObject();

        try {
            JSONObject appRestrictionData = new JSONObject(operation.getPayLoad().toString());
            if (!appRestrictionData.isNull(Constants.AppRestriction.APP_IDENTIFIER)) {
                appIdentifier = (String) appRestrictionData.
                        get(Constants.AppRestriction.APP_IDENTIFIER);
            }
            if (!appRestrictionData.isNull(Constants.AppRestriction.RESTRICTION_PAYLOAD)) {
                appRestrictionPayload = (String) appRestrictionData.
                        get(Constants.AppRestriction.RESTRICTION_PAYLOAD);
            }
            if (appIdentifier != null && !appIdentifier.isEmpty() && appRestrictionPayload != null
                    && !appRestrictionPayload.isEmpty()) {
                JSONObject appRestrictions = new JSONObject(appRestrictionPayload);
                for (int i = 0; i < appRestrictions.length(); i++) {
                    String key = appRestrictions.keys().next();
                    Log.d(TAG, "Key: " + key + ", value: " + appRestrictions.getString(key));
                    appConfiguration.putString(key, appRestrictions.getString(key));
                }
                getDevicePolicyManager().setApplicationRestrictions(getCdmDeviceAdmin(),
                        appIdentifier, appConfiguration);
                result.put("response", "Configuration sent");
                operation.setPayLoad(result);
                operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
            } else {
                operation.setOperationResponse("Error occurred while applying restrictions.");
                operation.setPayLoad(result);
                operation.setStatus(Constants.OPERATION_VALUE_ERROR);
            }

        } catch (JSONException e) {
            operation.setStatus(Constants.OPERATION_VALUE_ERROR);
            operation.setOperationResponse("Error in parsing restriction payload.");
            getResultBuilder().build(operation);
            throw new AndroidAgentException("Invalid JSON format.", e);
        }

        if (Constants.DEBUG_MODE_ENABLED) {
            Log.d(TAG, "Application restriction is configured for the '" + appIdentifier + "'");
        }
        getResultBuilder().build(operation);
    }

	/**
	 * Build {@link ProxyInfo} based on the given payload.
	 *
	 * @param proxyInfoPayload proxy config information
	 * @param proxyType proxy type either manual or auto.
	 * @return {@link ProxyInfo} object
	 * @throws AndroidAgentException If unable to build the {@link ProxyInfo} object
	 * @throws JSONException If unable to parse {@param proxyInfoPayload}
	 */
	@RequiresApi(api = Build.VERSION_CODES.LOLLIPOP)
    private ProxyInfo buildProxyInfo(JSONObject proxyInfoPayload, String proxyType)
			throws AndroidAgentException, JSONException {
		if (Constants.PROXY_CONFIG_TYPE_AUTO.equals(proxyType)) {
			String pacFileUrl = proxyInfoPayload.getString(Constants.PROXY_PAC_FILE_URL);
			if (!TextUtils.isEmpty(pacFileUrl)) {
				Uri pacUri = Uri.parse(pacFileUrl);
				return ProxyInfo.buildPacProxy(pacUri);
			}
			throw new AndroidAgentException("Proxy type is 'auto' and the proxy pac file is " +
					"empty.");
		} else if (Constants.PROXY_CONFIG_TYPE_MANUAL.equals(proxyType)) {
			StringBuilder proxyHost = new StringBuilder(
					proxyInfoPayload.getString(Constants.PROXY_HOST));
			int proxyPort = proxyInfoPayload.getInt(Constants.PROXY_PORT);

			if (TextUtils.isEmpty(proxyHost.toString().trim())) {
				throw new AndroidAgentException("Proxy host is empty and cannot proceed with the " +
						"operation");
			}

			if (!proxyInfoPayload.isNull(Constants.PROXY_EXCL_LIST)) {
				String proxyExclusionList = proxyInfoPayload.getString(Constants.PROXY_EXCL_LIST);
				if (!TextUtils.isEmpty(proxyExclusionList)) {
					List<String> exclList = Arrays.asList(proxyExclusionList.trim()
							.split("\\s*,\\s*"));
					return ProxyInfo.buildDirectProxy(proxyHost.toString(), proxyPort, exclList);
				}
			}
			return ProxyInfo.buildDirectProxy(proxyHost.toString(), proxyPort);
		} else {
			throw new AndroidAgentException("Proxy type is incorrect");
		}
	}

    @Override
    public void configureVPN(org.wso2.iot.agent.beans.Operation operation) throws AndroidAgentException {
        super.configureVPN(operation);
        super.setAlwaysOnVpnPackage(operation);
    }

    @Override public void disAllowConfigureLocation(Operation operation) throws AndroidAgentException {
        boolean enabled;
        try {
            JSONObject payload = new JSONObject(operation.getPayLoad().toString());
            enabled = payload.getBoolean("enabled");
        } catch (JSONException e) {
            throw new AndroidAgentException("Invalid JSON format.", e);
        }
        if (enabled) {
            Preference.putBoolean(getContext(), Constants.PreferenceFlag.DISALLOW_TURN_OFF_LOCATION, true);
            LocationUpdateReceiver locationUpdateReceiver = new LocationUpdateReceiver();
            IntentFilter intentFilter = new IntentFilter();
            intentFilter.addAction(Constants.PUBLIC_GPS_CHANGE_ACTION);
            getContext().getApplicationContext().registerReceiver(locationUpdateReceiver, intentFilter);
        }
        operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
        getResultBuilder().build(operation);
    }

    @Override public void disallowAirplaneMode(Operation operation) throws AndroidAgentException {
        boolean enabled;
        try {
            JSONObject payload = new JSONObject(operation.getPayLoad().toString());
            enabled = payload.getBoolean("enabled");
        } catch (JSONException e) {
            throw new AndroidAgentException("Invalid JSON format.", e);
        }
        if (enabled) {
            Preference.putBoolean(getContext(), Constants.PreferenceFlag.DISALLOW_TURN_ON_AIRPLANE_MODE, true);
            AirplaneModeChangeReceiver airplaneModeChangeReceiver = new AirplaneModeChangeReceiver();
            IntentFilter intentFilter = new IntentFilter();
            intentFilter.addAction(Constants.PUBLIC_AIR_PLANE_MODE_CHANGE_ACTION);
            getContext().getApplicationContext().registerReceiver(airplaneModeChangeReceiver, intentFilter);
        }
        operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
        getResultBuilder().build(operation);
    }

    @Override public void disallowMobileDataOff(Operation operation) throws AndroidAgentException {
        boolean enabled;
        try {
            JSONObject payload = new JSONObject(operation.getPayLoad().toString());
            enabled = payload.getBoolean("enabled");
        } catch (JSONException e) {
            throw new AndroidAgentException("Invalid JSON format.", e);
        }
        if (enabled) {
            Log.e(TAG,"enabled");
            Preference.putBoolean(getContext(), Constants.PreferenceFlag.DISALLOW_TURN_OFF_MOBILE_DATA, true);
            Intent serviceIntent = new Intent(getContext(), AgentForegroundService.class);
            serviceIntent.setAction(Constants.Operation.MOBILE_NETWORK_REGISTER_ACTION);
            getContext().startService(serviceIntent);
        }
        operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
        getResultBuilder().build(operation);

    }

    @Override public void disallowDefaultSIMChange(Operation operation) throws AndroidAgentException {
        boolean enabled;
        try {
            JSONObject payload = new JSONObject(operation.getPayLoad().toString());
            enabled = payload.getBoolean("enabled");
        } catch (JSONException e) {
            throw new AndroidAgentException("Invalid JSON format.", e);
        }
        if (enabled) {
            Preference.putBoolean(getContext(), Constants.PreferenceFlag.DISALLOW_CHANGE_DEFAULT_SIM_CARD, true);
        }
        operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
        getResultBuilder().build(operation);
    }
    @Override public void updateDefaultSIM(Operation operation) throws AndroidAgentException {
        String imsiNumber = null;
        TelephonyManager telephonyManager = (TelephonyManager) context.getSystemService(Context.TELEPHONY_SERVICE);
        if (telephonyManager != null &&
                CommonUtils.hasPermission(context, Manifest.permission.READ_PHONE_STATE)) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q || CommonUtils.isDeviceOrProfileOwner(context)) {
                imsiNumber = telephonyManager.getSubscriberId();
                Preference.putString(context, Constants.Device.IMSI, imsiNumber);
                if (Preference.getBoolean(context, Constants.POLICY_PASSWORD_IS_DEVICE_LOCKED)){
                    Intent intent = new Intent(Constants.PreferenceCOSUProfile.LOCK_TASK_MODE_CHANGE);
                    context.sendBroadcast(intent);
                }
                operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
                getResultBuilder().build(operation);
            } else {
                Log.e(TAG, "Could not fetch IMSI due to enrollment type or OS version");
                operation.setStatus(Constants.OPERATION_VALUE_ERROR);
                getResultBuilder().build(operation);
            }
        }
    }

    @Override
    public void addGoogleAccount(Operation operation) {
        if (Preference.getBoolean(getContext(),
                Constants.PreferenceFlag.IS_GOOGLE_ACCOUNT_CREATED)) {
            if (googleAccRemove(context)) {
                try {
                    addGoogleAcc(operation);
                } catch (AndroidAgentException e) {
                    Log.e(TAG, "Account creation failed" + e);
                }
            } else {
                operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
                operation.setOperationResponse("Device is already provisioned");
                getResultBuilder().build(operation);
            }
        } else {
            try {
                addGoogleAcc(operation);
            } catch (AndroidAgentException e) {
                Log.e(TAG, "Account creation failed" + e);
            }
        }
    }

    public static boolean googleAccRemove(Context context) {
        AccountManager accountManager = (AccountManager) context.getSystemService(ACCOUNT_SERVICE);
        Account[] accounts = AccountManager.get(context).getAccounts();
        Boolean isRemoved;
        if (accounts != null) {
            for (Account account : accounts) {
                if (account.type.equals("com.google.work")) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP_MR1) {
                        try {
                            Bundle bundle = accountManager.removeAccount(account, null, null, null).getResult();
                            isRemoved = bundle.getBoolean(AccountManager.KEY_BOOLEAN_RESULT);
                            Log.e(TAG, "Account removed :" + isRemoved);
                            Preference.putBoolean(context, Constants.PreferenceFlag.IS_GOOGLE_ACCOUNT_CREATED, false);
                            return isRemoved;
                        } catch (OperationCanceledException e) {
                            Log.e(TAG, "Account remove failed" + e);
                            return false;
                        } catch (IOException e) {
                            Log.e(TAG, "Account remove failed" + e);
                            return false;
                        } catch (AuthenticatorException e) {
                            Log.e(TAG, "Account remove failed" + e);
                            return false;
                        }
                    }
                }
            }
        }
        return true;
    }
    public void addGoogleAcc(Operation operation) throws AndroidAgentException {
        OperationDBService service = OperationDBService
                .getInstance(getContext().getApplicationContext());
        List<ServerOperation> operationById = service.getOperationById(operation.getId());
        if (operationById != null) {
            Log.i(TAG, "Already in-progress operation " + operation.getId());
            return;
        }

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.LOLLIPOP) {
            operation.setStatus(Constants.OPERATION_VALUE_ERROR);
            operation.setOperationResponse("Android SDK version must be higher that lollipop");
        } else if (Preference.contains(getContext(),
                Constants.PreferenceFlag.IS_GOOGLE_ACCOUNT_CREATED) && !Preference.getBoolean(getContext(),
                Constants.PreferenceFlag.IS_GOOGLE_ACCOUNT_CREATED)) {

            List<ServerOperation> googleOperation = service
                    .getOperationsByType(Constants.Operation.CREATE_GOOGLE_ACCOUNT, "NO");
            if (googleOperation == null) {
                DeviceInfo deviceInfo = new DeviceInfo(context);
                List<String> accounts = deviceInfo.getAccounts("com.google.work");
                if (accounts.size() > 0) {
                    operation.setStatus(Constants.OPERATION_VALUE_ERROR);
                    operation.setOperationResponse("There is already and account named "
                            + accounts.get(0));
                } else {
                    Preference.removePreference(getContext(),
                            Constants.PreferenceFlag.IS_GOOGLE_ACCOUNT_CREATED);
                    addGoogleAccount(operation);
                }
            } else {
                operation.setStatus(Constants.OPERATION_VALUE_ERROR);
                operation.setOperationResponse("There is already an add Google operation.");
            }
        } else {
            Operation operationDeepCopied = (Operation) SerializationUtils.clone(operation);
            operation.setStatus(Constants.OPERATION_VALUE_PROGRESS);
            operationDeepCopied.setStatus(Constants.OPERATION_VALUE_PROGRESS);
            operation.setOperationResponse("Started creating Google account");
            service.addUnsentOperation(operation, Constants.OPERATION_VALUE_PROGRESS, null);
            Preference.putBoolean(getContext(),
                    Constants.PreferenceFlag.IS_GOOGLE_ACCOUNT_CREATED, false);
            GoogleAccountCreator.createGoogleAccount(getContext(), new ServiceResultCallback() {
                @Override
                public void onServiceCompletion(String status) {
                    Preference.putBoolean(getContext(),
                            Constants.PreferenceFlag.IS_GOOGLE_ACCOUNT_CREATED, true);
                }
            }, operationDeepCopied);
        }
        getResultBuilder().build(operation);
    }

    public void setUsbDataSignalingEnabled(Operation operation) {
        boolean enabled = true;
        try {
            JSONObject payload = new JSONObject(operation.getPayLoad().toString());
            enabled = payload.getBoolean("enabled");
        } catch (JSONException e) {
            Log.e(TAG, "Invalid JSON format.", e);
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (getDevicePolicyManager().canUsbDataSignalingBeDisabled()) {
                getDevicePolicyManager().setUsbDataSignalingEnabled(enabled);
                Log.d(TAG, "USB data signaling set to: " + enabled);
            } else {
                Log.d(TAG, "This device does not support disabling USB data signaling.");
            }
        } else {
            Log.d(TAG, "setUsbDataSignalingEnabled is not available on this Android version.");
        }
        operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
        getResultBuilder().build(operation);
    }
}
