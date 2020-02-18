/*
 * Copyright (c) 2016, WSO2 Inc. (http://www.wso2.org) All Rights Reserved.
 *
 * WSO2 Inc. licenses this file to you under the Apache License,
 * Version 2.0 (the "License"); you may not use this file except
 * in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied. See the License for the
 * specific language governing permissions and limitations
 * under the License.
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

package org.wso2.iot.agent.services.operation;

import android.annotation.TargetApi;
import android.app.admin.DevicePolicyManager;
import android.app.admin.SystemUpdatePolicy;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.ProxyInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.Base64;
import android.util.Log;

import androidx.annotation.RequiresApi;

import com.google.gson.Gson;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.wso2.iot.agent.AndroidAgentException;
import org.wso2.iot.agent.R;
import org.wso2.iot.agent.activities.RingActivity;
import org.wso2.iot.agent.activities.ServerConfigsActivity;
import org.wso2.iot.agent.beans.AppRestriction;
import org.wso2.iot.agent.beans.ComplianceFeature;
import org.wso2.iot.agent.beans.KioskProfile;
import org.wso2.iot.agent.beans.Notification;
import org.wso2.iot.agent.beans.Operation;
import org.wso2.iot.agent.services.AgentDeviceAdminReceiver;
import org.wso2.iot.agent.services.NotificationService;
import org.wso2.iot.agent.services.ResultPayload;
import org.wso2.iot.agent.services.kiosk.KioskAlarmReceiver;
import org.wso2.iot.agent.utils.CommonUtils;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static android.content.Intent.FLAG_ACTIVITY_NEW_TASK;

@RequiresApi(api = Build.VERSION_CODES.LOLLIPOP)
public class OperationManagerCOSU extends OperationManager {
    private static final String TAG = OperationManagerCOSU.class.getSimpleName();
    private final Context context = super.getContext();
    private final ResultPayload resultBuilder = super.getResultBuilder();
    private final NotificationService notificationService;
    private static final String STATUS = "status";
    private static final String INSTALL_CODE = "install";
    private static final String UNINSTALL_CODE = "uninstall";

    @SuppressWarnings("WeakerAccess") //This operation manager should be able to use outside from the package.
    public OperationManagerCOSU(Context context) {
        super(context);
        notificationService = super.getNotificationService();
    }

    @Override
    public void wipeDevice(Operation operation) throws AndroidAgentException {
        JSONObject result = new JSONObject();
        try {
            result.put(getContextResources().getString(R.string.operation_status), "true");
            operation.setPayLoad(result.toString());
            operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
            getResultBuilder().build(operation);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP_MR1) {
                getDevicePolicyManager().wipeData(DevicePolicyManager.WIPE_EXTERNAL_STORAGE | DevicePolicyManager.WIPE_RESET_PROTECTION_DATA);
            } else {
                getDevicePolicyManager().wipeData(0);
            }
            if (Constants.DEBUG_MODE_ENABLED) {
                Log.d(TAG, "Started to wipe data");
            }
        } catch (JSONException e) {
            operation.setStatus(Constants.OPERATION_VALUE_ERROR);
            operation.setOperationResponse("Error in parsing WIPE payload.");
            getResultBuilder().build(operation);
            throw new AndroidAgentException("Invalid JSON format.", e);
        }
    }

    @Override
    public void clearPassword(Operation operation) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            getDevicePolicyManager()
                    .setPasswordQuality(getCdmDeviceAdmin(),
                                        DevicePolicyManager.PASSWORD_QUALITY_UNSPECIFIED);
            getDevicePolicyManager()
                    .setPasswordQuality(getCdmDeviceAdmin(),
                                        DevicePolicyManager.PASSWORD_QUALITY_UNSPECIFIED);
            getDevicePolicyManager()
                    .setPasswordMinimumLength(getCdmDeviceAdmin(), getDefaultPasswordLength());
            String lockToken = null;
            try {
                JSONObject lockData = new JSONObject(operation.getPayLoad().toString());
                if (!lockData.isNull(Constants.LOCK_TOKEN)) {
                    lockToken = (String) lockData.get(Constants.LOCK_TOKEN);
                }
                getResultBuilder().build(operation);
                if (lockToken != null && !lockToken.isEmpty()) {
                    byte[] token = Base64.decode(lockToken, Base64.DEFAULT);
                    DevicePolicyManager devicePolicyManager = getDevicePolicyManager();
                    if (devicePolicyManager.isResetPasswordTokenActive(getCdmDeviceAdmin())) {
                        devicePolicyManager.resetPasswordWithToken(
                                getCdmDeviceAdmin(), null, token,
                                DevicePolicyManager.RESET_PASSWORD_REQUIRE_ENTRY);
                        operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
                    }
                }

                if (Constants.DEBUG_MODE_ENABLED) {
                    Log.d(TAG, "Password cleared");
                }
            } catch (JSONException e) {
                operation.setStatus(Constants.OPERATION_VALUE_ERROR);
                operation.setOperationResponse("Error in parsing CLEAR_PASSWORD payload.");
                getResultBuilder().build(operation);
            }
        } else {
            operation.setStatus(Constants.OPERATION_VALUE_ERROR);
            String msg = "Clear password operation cannot be executed on this android version : "
                         + Build.VERSION.SDK_INT;
            Log.e(TAG, msg);
            getResultBuilder().build(operation);
        }
    }

    @Override
    public void installAppBundle(Operation operation) throws AndroidAgentException {
        try {
            if (operation.getCode().equals(Constants.Operation.INSTALL_APPLICATION) ||
                    operation.getCode().equals(Constants.Operation.UPDATE_APPLICATION)) {
                JSONObject appData = new JSONObject(operation.getPayLoad().toString());
                installApplication(appData, operation);
            } else if (operation.getCode().equals(Constants.Operation.INSTALL_APPLICATION_BUNDLE)) {
                JSONArray jArray;
                jArray = new JSONArray(operation.getPayLoad().toString());
                for (int i = 0; i < jArray.length(); i++) {
                    JSONObject appObj = jArray.getJSONObject(i);
                    installApplication(appObj, operation);
                }
            }
            if (Constants.DEBUG_MODE_ENABLED) {
                Log.d(TAG, "Application bundle installation triggered.");
            }

        } catch (JSONException e) {
            operation.setStatus(Constants.OPERATION_VALUE_ERROR);
            operation.setOperationResponse("Error in parsing APPLICATION payload.");
            getResultBuilder().build(operation);
            throw new AndroidAgentException("Invalid JSON format.", e);
        }
    }

    /**
     * Install an Application.
     *
     * @param operation - Operation object.
     */
    private void installApplication(JSONObject data, org.wso2.iot.agent.beans.Operation operation) throws AndroidAgentException {
        String appUrl;
        String type;
        String name;
        String operationType;
        String schedule = null;

        try {
            if (!data.isNull(Constants.EXTRA_TYPE)) {
                type = data.getString(Constants.EXTRA_TYPE);

                if (type.equalsIgnoreCase(getContextResources().getString(R.string.intent_extra_enterprise))) {
                    appUrl = data.getString(Constants.EXTRA_URL);
                    if (data.has(Constants.EXTRA_SCHEDULE)) {
                        schedule = data.getString(Constants.EXTRA_SCHEDULE);
                    }
                    String packageName = null;
                    if (data.has(Constants.APP_IDENTIFIER)) {
                        packageName = data.getString(Constants.APP_IDENTIFIER);
                    } else if (data.has(Constants.AppRestriction.PACKAGE_NAME)) {
                        packageName = data.getString(Constants.AppRestriction.PACKAGE_NAME);
                    }

                    if (packageName != null) {
                        Set<String> updatedItems = new HashSet<>(Collections.singletonList(Constants.AGENT_PACKAGE));
                        Set<String> existingItems = Preference.getStringSet(context, Constants.KIOSK_ITEMS);

                        if (existingItems != null && !existingItems.isEmpty()) {
                            existingItems.add(packageName);
                            updatedItems.addAll(existingItems);
                        } else {
                            updatedItems.add(packageName);
                        }
                        getDevicePolicyManager().setLockTaskPackages(getCdmDeviceAdmin(),
                                updatedItems.toArray(new String[0]));
                        updatedItems.remove(Constants.AGENT_PACKAGE);
                        Preference.putStringSet(context, Constants.KIOSK_ITEMS, updatedItems);
                    }
                    operation.setStatus(Constants.OPERATION_VALUE_PROGRESS);
                    getResultBuilder().build(operation);
                    getApplicationManager().installApp(appUrl, schedule, operation, packageName);

                } else if (type.equalsIgnoreCase(getContextResources().getString(R.string.intent_extra_public))) {
                    appUrl = data.getString(Constants.APP_IDENTIFIER);
                    operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
                    if (data.has(Constants.APP_IDENTIFIER)) {
                        String packageName =
                                data.getString(Constants.APP_IDENTIFIER);
                        Set<String> updatedItems = new HashSet<>(Collections.singletonList(Constants.AGENT_PACKAGE));
                        Set<String> existingItems = Preference.getStringSet(context, Constants.KIOSK_ITEMS);

                        if (existingItems != null && !existingItems.isEmpty()) {
                            existingItems.add(packageName);
                            updatedItems.addAll(existingItems);
                        } else {
                            updatedItems.add(packageName);
                        }
                        getDevicePolicyManager().setLockTaskPackages(getCdmDeviceAdmin(),
                                updatedItems.toArray(new String[0]));
                        updatedItems.remove(Constants.AGENT_PACKAGE);
                        Preference.putStringSet(context, Constants.KIOSK_ITEMS, updatedItems);
                    }
                    getResultBuilder().build(operation);
                    Preference.putInt(getContext(), Constants.PreferenceFlag.APP_INSTALL_OPERATION_ID,
                            operation.getId());
                    Preference.putString(getContext(), Constants.PreferenceFlag.APP_INSTALL_CODE,
                            operation.getCode());
                    triggerGooglePlayApp(operation.getId(), appUrl);
                    PackageManager pm = context.getPackageManager();
                    try {
                        pm.getPackageInfo(appUrl, PackageManager.GET_ACTIVITIES);
                        Log.i(TAG,"public app already installed");
                    } catch (PackageManager.NameNotFoundException e) {
                        Intent intent = new Intent(Constants.PreferenceCOSUProfile.PUBLIC_APP_INSTALL_ON_KIOSK);
                        context.sendBroadcast(intent);
                    }

                } else if (type.equalsIgnoreCase(Constants.WEB_APP) ||
                        type.equalsIgnoreCase(Constants.WEB_CLIP)) {
                    name = data.getString(getContextResources().getString(R.string.intent_extra_name));
                    appUrl = data.getString(Constants.EXTRA_URL);
                    operationType = getContextResources().getString(R.string.operation_install);
                    JSONObject payload = new JSONObject();
                    payload.put(getContextResources().getString(R.string.intent_extra_identity), appUrl);
                    payload.put(getContextResources().getString(R.string.intent_extra_title), name);
                    payload.put(getContextResources().getString(R.string.operation_type), operationType);
                    operation.setPayLoad(payload.toString());
                    operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
                    resultBuilder.build(operation);
                    handleWebClip(payload.toString(),operationType);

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

    /**
     * Uninstall application.
     *
     * @param operation - Operation object.
     */
    void uninstallApplication(Operation operation) throws AndroidAgentException {
        String packageName;
        String type;
        String schedule = null;
        if (Constants.DEBUG_MODE_ENABLED) {
            Log.d(TAG, "uninstallApplication started. Payload - " +
                    operation.getPayLoad().toString());
        }
        try {
            JSONObject appData = new JSONObject(operation.getPayLoad().toString());
            type = appData.getString(Constants.EXTRA_TYPE);
            operation.setStatus(Constants.OPERATION_VALUE_PROGRESS);
            getResultBuilder().build(operation);
            if (Constants.WEB_APP.equalsIgnoreCase(type) ||
                    Constants.WEB_CLIP.equalsIgnoreCase(type)) {
                String appUrl = appData.getString(Constants.EXTRA_URL);
                String name = appData.getString(getContextResources().getString(R.string.intent_extra_name));
                String operationType = getContextResources().getString(R.string.operation_uninstall);
                JSONObject payload = new JSONObject();
                payload.put(getContextResources().getString(R.string.intent_extra_identity), appUrl);
                payload.put(getContextResources().getString(R.string.intent_extra_title), name);
                payload.put(getContextResources().getString(R.string.operation_type), operationType);
                operation.setPayLoad(payload.toString());
                operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
                resultBuilder.build(operation);
                handleWebClip(payload.toString(),operationType);
            } else {
                packageName = appData.getString(Constants.APP_IDENTIFIER);
                if (appData.has(Constants.EXTRA_SCHEDULE)) {
                    schedule = appData.getString(Constants.EXTRA_SCHEDULE);
                    operation.setOperationResponse("Scheduling to execute at " + schedule);
                }

                Set<String> updatedItems = new HashSet<>(Collections.singletonList(Constants.AGENT_PACKAGE));
                Set<String> existingItems = Preference.getStringSet(context, Constants.KIOSK_ITEMS);

                if (existingItems != null && !existingItems.isEmpty()) {
                    existingItems.remove(packageName);
                    updatedItems.addAll(existingItems);
                }
                getDevicePolicyManager().setLockTaskPackages(getCdmDeviceAdmin(), updatedItems.toArray(new String[0]));
                updatedItems.remove(Constants.AGENT_PACKAGE);
                Preference.putStringSet(context, Constants.KIOSK_ITEMS, updatedItems);

                operation.setStatus(Constants.OPERATION_VALUE_PROGRESS);
                getResultBuilder().build(operation);
                try {
                    getApplicationManager().uninstallApplication(packageName, operation, schedule);
                } catch (AndroidAgentException e) {
                    operation.setStatus(Constants.OPERATION_VALUE_ERROR);
                    operation.setOperationResponse(e.getMessage());
                    getResultBuilder().build(operation);
                }
            }

            if (Constants.DEBUG_MODE_ENABLED) {
                Log.d(TAG, "Application started to uninstall");
            }
        } catch (JSONException e) {
            operation.setStatus(Constants.OPERATION_VALUE_ERROR);
            operation.setOperationResponse("Error in parsing APPLICATION payload.");
            getResultBuilder().build(operation);
            throw new AndroidAgentException("Invalid JSON format.", e);
        }
    }


    private void handleWebClip(String payload, String operationType) {
        Set<String> updatedItems = new HashSet<>(Collections.singletonList(Constants.AGENT_PACKAGE));
        Set<String> existingItems = Preference.getStringSet(context, Constants.KIOSK_ITEMS);

        if (operationType.equals(INSTALL_CODE)) {
            if (existingItems != null && !existingItems.isEmpty()) {
                existingItems.add(payload);
                updatedItems = existingItems;
            }
        } else {
            String replacedPayload = payload.replace(UNINSTALL_CODE, INSTALL_CODE);
            existingItems.remove(replacedPayload);
            updatedItems = existingItems;
        }
        Preference.putStringSet(context, Constants.KIOSK_ITEMS, updatedItems);
        Intent intent = new Intent(Constants.PreferenceCOSUProfile.WEB_CLIP_UPDATED_INTENT);
        context.sendBroadcast(intent);

    }

    @TargetApi(Build.VERSION_CODES.M)
    public void setSystemUpdatePolicy(Operation operation) throws AndroidAgentException {
        int maintenanceStart;
        int maintenanceEnd;
        String systemUpdatePolicySelection;
        try {
            SystemUpdatePolicy newPolicy;
            JSONObject payload = new JSONObject(operation.getPayLoad().toString());
            systemUpdatePolicySelection = payload.getString(Constants.TYPE);
            switch (systemUpdatePolicySelection) {
                case Constants.SystemUpdatePolicyType.AUTOMATIC:
                    newPolicy = SystemUpdatePolicy.createAutomaticInstallPolicy();
                    break;
                case Constants.SystemUpdatePolicyType.WINDOWED:
                    maintenanceStart = payload.getInt(Constants.START_TIME);
                    maintenanceEnd = payload.getInt(Constants.END_TIME);
                    newPolicy = SystemUpdatePolicy.createWindowedInstallPolicy(maintenanceStart, maintenanceEnd);
                    break;
                case Constants.SystemUpdatePolicyType.POSTPONE:
                    newPolicy = SystemUpdatePolicy.createPostponeInstallPolicy();
                    break;
                default:
                    newPolicy = null;
            }
            getDevicePolicyManager().
                    setSystemUpdatePolicy(AgentDeviceAdminReceiver.getComponentName(getContext()), newPolicy);
            operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
            getResultBuilder().build(operation);

        } catch (JSONException e) {
            operation.setStatus(Constants.OPERATION_VALUE_ERROR);
            operation.setOperationResponse("Error in parsing system update policy payload.");
            getResultBuilder().build(operation);
            throw new AndroidAgentException("Invalid JSON format.", e);
        }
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
            intent.setFlags(FLAG_ACTIVITY_NEW_TASK);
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
                result.put(getContextResources().getString(R.string.operation_status), status);

            } else {
                status = Constants.PreferenceFlag.SHARED_PREF_FALSE_STATUS;
                result.put(getContextResources().getString(R.string.operation_status), status);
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

    @Override
    public void changeLockCode(Operation operation) throws AndroidAgentException {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            getDevicePolicyManager()
                    .setPasswordMinimumLength(getCdmDeviceAdmin(), getDefaultPasswordMinLength());
            String password = null;
            String lockToken = null;
            try {
                JSONObject lockData = new JSONObject(operation.getPayLoad().toString());
                if (!lockData.isNull(Constants.LOCK_CODE)) {
                    password = (String) lockData.get(Constants.LOCK_CODE);
                }
                if (!lockData.isNull(Constants.LOCK_TOKEN)) {
                    lockToken = (String) lockData.get(Constants.LOCK_TOKEN);
                }
                operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
                getResultBuilder().build(operation);
                if (password != null && !password.isEmpty()
                    && lockToken != null && !lockToken.isEmpty()) {
                    byte[] token = Base64.decode(lockToken, Base64.DEFAULT);
                    DevicePolicyManager devicePolicyManager = getDevicePolicyManager();

                    if (devicePolicyManager.isResetPasswordTokenActive(getCdmDeviceAdmin())) {
                        devicePolicyManager.resetPasswordWithToken
                                (getCdmDeviceAdmin(), password, token, DevicePolicyManager
                                        .RESET_PASSWORD_REQUIRE_ENTRY);
                        getDevicePolicyManager().lockNow();
                    }
                } else {
                    operation.setStatus(Constants.OPERATION_VALUE_ERROR);
                    String msg = "Lock token or Lock code is not found";
                    Log.e(TAG, msg);
                    getResultBuilder().build(operation);
                    throw new AndroidAgentException(msg);
                }

                if (Constants.DEBUG_MODE_ENABLED) {
                    Log.d(TAG, "Lock code changed");
                }
            } catch (JSONException e) {
                operation.setStatus(Constants.OPERATION_VALUE_ERROR);
                operation.setOperationResponse("Error in parsing CHANGE_LOCK_CODE payload.");
                getResultBuilder().build(operation);
                throw new AndroidAgentException("Invalid JSON format.", e);
            }
        } else {
            operation.setStatus(Constants.OPERATION_VALUE_ERROR);
            String msg = "Lock reset operation cannot be executed on this android version : "
                         + Build.VERSION.SDK_INT;
            Log.e(TAG, msg);
            getResultBuilder().build(operation);
            throw new AndroidAgentException(msg);
        }
    }

    @Override
    public void enterpriseWipe(Operation operation) {
        operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
        getResultBuilder().build(operation);

        CommonUtils.disableAdmin(getContext());

        Intent intent = new Intent(getContext(), ServerConfigsActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
        intent.addFlags(FLAG_ACTIVITY_NEW_TASK);
        getContext().startActivity(intent);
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

    @Override
    public void hideApp(Operation operation) throws AndroidAgentException {
        String packageName = null;
        try {
            JSONObject hideAppData = new JSONObject(operation.getPayLoad().toString());
            if (!hideAppData.isNull(getContextResources().getString(R.string.intent_extra_package))) {
                packageName = (String) hideAppData.get(getContextResources().getString(R.string.intent_extra_package));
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

    @Override
    public void unhideApp(Operation operation) throws AndroidAgentException {
        String packageName = null;
        try {
            JSONObject hideAppData = new JSONObject(operation.getPayLoad().toString());
            if (!hideAppData.isNull(getContextResources().getString(R.string.intent_extra_package))) {
                packageName = (String) hideAppData.get(getContextResources().getString(R.string.intent_extra_package));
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

    @Override
    public void blockUninstallByPackageName(Operation operation) throws AndroidAgentException {
        String packageName = null;
        try {
            JSONObject hideAppData = new JSONObject(operation.getPayLoad().toString());
            if (!hideAppData.isNull(getContextResources().getString(R.string.intent_extra_package))) {
                packageName = (String) hideAppData.get(getContextResources().getString(R.string.intent_extra_package));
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

    @Override
    public void setProfileName(Operation operation) throws AndroidAgentException {
        //sets the name of the user since the agent is the device owner.
        String profileName = null;
        try {
            JSONObject setProfileNameData = new JSONObject(operation.getPayLoad().toString());
            if (!setProfileNameData.isNull(getContextResources().getString(R.string.intent_extra_profile_name))) {
                profileName = (String) setProfileNameData.get(getContextResources().getString(
                        R.string.intent_extra_profile_name));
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

    @Override
    public void handleDeviceOwnerRestriction(Operation operation) {
        handleOwnersRestriction(operation);
    }

    @Override
    public void configureWorkProfile(Operation operation) {
        operation.setStatus(Constants.OPERATION_VALUE_ERROR);
        operation.setOperationResponse("Operation not supported.");
        getResultBuilder().build(operation);
        Log.w(TAG, "Operation " + operation.getCode() + " not supported.");
    }

    @Override
    public void passOperationToSystemApp(Operation operation) {
        if (getApplicationManager().isPackageInstalled(Constants.SYSTEM_SERVICE_PACKAGE)) {
            CommonUtils.callSystemApp(getContext(), operation.getCode(),
                    Boolean.toString(operation.isEnabled()), null);
        } else {
            if (operation.isEnabled()) {
                Log.e(TAG, "Invalid operation code received");
            }
        }
    }

    @Override
    public void restrictAccessToApplications(Operation operation) throws AndroidAgentException {
        AppRestriction appRestriction = CommonUtils.getAppRestrictionTypeAndList(operation, getResultBuilder(), getContextResources());

        if (Constants.AppRestriction.WHITE_LIST.equals(appRestriction.getRestrictionType())) {
            List<String> installedAppPackagesByUser = CommonUtils.getInstalledAppPackagesByUser(getContext());
            List<String> toBeHideApps = new ArrayList<>(installedAppPackagesByUser);
            toBeHideApps.removeAll(appRestriction.getRestrictedList());
            toBeHideApps.remove(Constants.SYSTEM_SERVICE_PACKAGE);
            toBeHideApps.remove(Constants.AGENT_PACKAGE);
            for (String packageName : toBeHideApps) {
                CommonUtils.callSystemApp(getContext(), operation.getCode(), "false", packageName);
            }
        } else if (Constants.AppRestriction.BLACK_LIST.equals(appRestriction.getRestrictionType())) {

            for (String packageName : appRestriction.getRestrictedList()) {
                CommonUtils.callSystemApp(getContext(), operation.getCode(), "false", packageName);
            }
        }
        operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
        getResultBuilder().build(operation);

    }

    @Override
    public void setPolicyBundle(Operation operation) {
        getResultBuilder().build(operation);
    }

    @RequiresApi(api = Build.VERSION_CODES.M)
    @Override
    public void setRuntimePermissionPolicy(Operation operation) throws AndroidAgentException {
        int permissionType;
        int defaultPermissionType;
        String permissionName;
        String packageName;
        JSONObject restrictionPolicyData;
        JSONObject restrictionAppData;
        JSONArray permittedApplicationsPayload;
        try {
            restrictionPolicyData = new JSONObject(operation.getPayLoad().toString());
            if (!restrictionPolicyData.isNull(Constants.RuntimePermissionPolicy.PERMITTED_APPS)) {
                permittedApplicationsPayload = restrictionPolicyData.getJSONArray(
                        Constants.RuntimePermissionPolicy.PERMITTED_APPS);

                /* Permitted App permission policy payload is persisted in preferences so that if
                any of those apps are added later, the app can be identified and do the needful at
                that time. */
                saveToPreferences(permittedApplicationsPayload);
                for (int i = 0; i < permittedApplicationsPayload.length(); i++) {
                    restrictionAppData = new JSONObject(permittedApplicationsPayload.getString(i));
                    permissionName = restrictionAppData.getString(Constants.
                            RuntimePermissionPolicy.PERMISSION_NAME);
                    permissionType = Integer.parseInt(restrictionAppData.
                            getString(Constants.RuntimePermissionPolicy.PERMISSION_TYPE));
                    packageName = restrictionAppData.getString(Constants.
                            RuntimePermissionPolicy.PACKAGE_NAME);

                    if (!permissionName.equals(Constants.RuntimePermissionPolicy.ALL_PERMISSIONS)) {
                        setAppRuntimePermission(packageName, permissionName, permissionType);
                    } else {
                        setAppAllRuntimePermission(packageName, permissionType);
                    }
                }
            }
            if (!restrictionPolicyData.isNull(
                    Constants.RuntimePermissionPolicy.DEFAULT_PERMISSION_TYPE)) {
                defaultPermissionType = Integer.parseInt(restrictionPolicyData.
                        getString(Constants.RuntimePermissionPolicy.DEFAULT_PERMISSION_TYPE));
                getDevicePolicyManager().
                        setPermissionPolicy(getCdmDeviceAdmin(), defaultPermissionType);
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
                setPermissionGrantState(getCdmDeviceAdmin(), packageName, permission, permissionType);
    }

    private void saveToPreferences(JSONArray array) {
        Preference.putString(getContext(),
                Constants.RuntimePermissionPolicy.PERMITTED_APP_DATA, array.toString());
    }

    @RequiresApi(api = Build.VERSION_CODES.M)
    private void setAppAllRuntimePermission(String packageName, int permissionType) {
        String[] permissionList = getContextResources().
                getStringArray(R.array.runtime_permission_list_array);
        for (String permission : permissionList) {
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
        } else {
            getDevicePolicyManager().setStatusBarDisabled(getCdmDeviceAdmin(), false);
        }
    }

    @Override
    public void setScreenCaptureDisabled(Operation operation) {
        boolean isEnable = operation.isEnabled();
        operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
        getResultBuilder().build(operation);
        if (isEnable) {
            getDevicePolicyManager().setScreenCaptureDisabled(getCdmDeviceAdmin(), true);
        } else {
            getDevicePolicyManager().setScreenCaptureDisabled(getCdmDeviceAdmin(), false);
        }
    }

    @Override
    public void setAutoTimeRequired(Operation operation) {
        boolean isEnable = operation.isEnabled();
        operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
        getResultBuilder().build(operation);
        if (isEnable) {
            getDevicePolicyManager().setAutoTimeRequired(getCdmDeviceAdmin(), true);
        } else {
            getDevicePolicyManager().setAutoTimeRequired(getCdmDeviceAdmin(), false);
        }
    }

    @Override
    public void configureCOSUProfile(Operation operation) {
        Gson operationPayload = new Gson();
        KioskProfile kioskProfile = operationPayload.fromJson(operation.getPayLoad().toString(),
                KioskProfile.class);
        int freezeTime = 0;
        int releaseTime = 0;
        if (!TextUtils.isEmpty(kioskProfile.getCosuProfileRestrictionStartTime())) {
            freezeTime = Integer.valueOf(kioskProfile.getCosuProfileRestrictionStartTime());
        }
        if (!TextUtils.isEmpty(kioskProfile.getCosuProfileRestrictionEndTime())) {
            releaseTime = Integer.valueOf(kioskProfile.getCosuProfileRestrictionEndTime());
        }

        // A broad cast is send so that Kiosk Activity or Secure browser will get an alert on
        // the updated profile.
        Intent intent=new Intent(Constants.PreferenceCOSUProfile.COSU_PROFILE_UPDATED_INTENT);
        intent.putExtra(Constants.PreferenceCOSUProfile.KIOSK_PROFILE_DATA, kioskProfile);
        context.sendBroadcast(intent);

        if (freezeTime != 0 && releaseTime != 0) {
            Preference.putInt(getContext(),
                    Constants.PreferenceCOSUProfile.FREEZE_TIME, freezeTime);
            Preference.putInt(getContext(),
                    Constants.PreferenceCOSUProfile.RELEASE_TIME, releaseTime);

            if (!Preference.getBoolean(getContext(),
                    Constants.PreferenceCOSUProfile.ENABLE_LOCKDOWN)) {
                Preference.putBoolean(getContext(),
                        Constants.PreferenceCOSUProfile.ENABLE_LOCKDOWN, true);
                KioskAlarmReceiver kioskAlarmReceiver = new KioskAlarmReceiver();
                kioskAlarmReceiver.startAlarm(getContext());
            }
        }
        operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
        getResultBuilder().build(operation);
    }

    @Override
    public void setRecommendedGlobalProxy(Operation operation) throws AndroidAgentException {
        try {
            JSONObject proxyInfoPayload = new JSONObject(operation.getPayLoad().toString());
            ProxyInfo proxyInfo = this.buildProxyInfo(proxyInfoPayload,
                    proxyInfoPayload.getString(Constants.PROXY_CONFIG_TYPE));
            this.getDevicePolicyManager().setRecommendedGlobalProxy(this.getCdmDeviceAdmin(),
                    proxyInfo);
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
    public ComplianceFeature checkRuntimePermissionPolicy(Operation operation, ComplianceFeature policy)
            throws AndroidAgentException {
        int currentPermissionType;
        int policyPermissionType;
        try {
            JSONObject runtimePermissionData = new JSONObject(operation.getPayLoad().toString());
            if (!runtimePermissionData.
                    isNull(Constants.RuntimePermissionPolicy.DEFAULT_PERMISSION_TYPE)) {
                policyPermissionType =
                        Integer.parseInt(runtimePermissionData.
                                get(Constants.RuntimePermissionPolicy.DEFAULT_PERMISSION_TYPE).
                                toString());
                currentPermissionType =
                        getDevicePolicyManager().getPermissionPolicy(getCdmDeviceAdmin());
                if (currentPermissionType != policyPermissionType) {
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

    @Override
    public void ringDevice(org.wso2.iot.agent.beans.Operation operation) {
        operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
        resultBuilder.build(operation);
        Intent ringInt = new Intent(context, RingActivity.class);
        ringInt.putExtra(Constants.INTENT_EXTRA_TYPE, Constants.INTENT_EXTRA_RING);
        ringInt.putExtra(Constants.INTENT_EXTRA_MESSAGE_TEXT, Constants.INTENT_EXTRA_STOP_RINGING);
        ringInt.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        context.startActivity(ringInt);
        if (Constants.DEBUG_MODE_ENABLED) {
            Log.d(TAG, "Ringing is activated on the device");
        }
    }

    @Override
    public void displayNotification(org.wso2.iot.agent.beans.Operation operation) throws AndroidAgentException {
        try {
            operation.setStatus(Constants.OPERATION_VALUE_PROGRESS);
            operation.setOperationResponse(notificationService.buildResponse(Notification.Status.RECEIVED));
            getResultBuilder().build(operation);
            JSONObject inputData = new JSONObject(operation.getPayLoad().toString());
            String messageTitle = inputData.getString(getContextResources().getString(R.string.intent_extra_message_title));
            String messageText = inputData.getString(getContextResources().getString(R.string.intent_extra_message_text));
            int messageId = operation.getId();
            if (messageTitle != null && !messageTitle.isEmpty() &&
                    messageText != null && !messageText.isEmpty()) {
                //adding notification to the db
                notificationService.addNotification(operation.getId(), messageTitle, messageText, Notification.Status.RECEIVED);
                Intent intent = new Intent(Constants.PreferenceCOSUProfile.NOTIFICATION);
                intent.putExtra(Constants.PreferenceCOSUProfile.ACTIVITY_TYPE, Constants.Operation.NOTIFICATION);
                intent.putExtra(Constants.PreferenceCOSUProfile.ACTIVITY_TITLE, messageTitle);
                intent.putExtra(Constants.PreferenceCOSUProfile.ACTIVITY_MSG, messageText);
                intent.putExtra(Constants.PreferenceCOSUProfile.NOTIFICATION_ID, messageId);
                context.sendBroadcast(intent);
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

}
