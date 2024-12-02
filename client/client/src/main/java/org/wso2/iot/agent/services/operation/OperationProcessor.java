/*
 * Copyright (c) 2014, WSO2 Inc. (http://www.wso2.org) All Rights Reserved.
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
 * Copyright (c) 2018, Entgra (Pvt) Ltd. (http://www.entgra.io) All Rights Reserved.
 *
 * Entgra (Pvt) Ltd. licenses this file to you under the Apache License,
 * Version 2.0 (the "License"); you may not use this file except
 * in compliance with the License.
 * You may obtain a copy of the License at
 *
 *    http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied. See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */
package org.wso2.iot.agent.services.operation;

import android.content.Context;
import android.os.Build;
import android.util.Log;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.wso2.iot.agent.AndroidAgentException;
import org.wso2.iot.agent.beans.Operation;
import org.wso2.iot.agent.beans.ServerOperation;
import org.wso2.iot.agent.services.NotificationService;
import org.wso2.iot.agent.services.OperationDBService;
import org.wso2.iot.agent.services.PolicyOperationsMapper;
import org.wso2.iot.agent.utils.CommonUtils;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * This class handles all the functionalities related to device management operations.
 */
public class OperationProcessor {

    private final OperationManager operationManager;
    private final Context context;

    private static final String TAG = OperationProcessor.class.getSimpleName();

    public OperationProcessor(Context context) {
        this.context = context;

        /* Get matching OperationManager from the Factory */
        OperationManagerFactory operationManagerFactory = new OperationManagerFactory(context);
        operationManager = operationManagerFactory.getOperationManager();
    }

    /**
     * Get device operation manager
     *
     * @return instance of OperationManager
     */
    public OperationManager getOperationManager() {
        return operationManager;
    }

    /**
     * Executes device management operations on the device.
     *
     * @param operation - Operation object.
     */
    public void  doTask(Operation operation) throws AndroidAgentException {
        try {
            Log.i(TAG, "Operation code " + operation.getCode());
            switch (operation.getCode()) {
                case Constants.Operation.DEVICE_INFO:
                    operationManager.getDeviceInfo(operation);
                    break;
                case Constants.Operation.DEVICE_LOCATION:
                    operationManager.getLocationInfo(operation);
                    break;
                case Constants.Operation.APPLICATION_LIST:
                    operationManager.getApplicationList(operation, true);
                    break;
                case Constants.Operation.SUSPEND_PACKAGES:
                    operationManager.setPackagesSuspended(operation);
                    break;
                case Constants.Operation.REACTIVE_APPLICATION_LIST:
                    operationManager.getApplicationList(operation, false);
                    break;
                case Constants.Operation.APP_USAGE:
                    operationManager.setAppDataUsage(operation.getPayLoad().toString(), true);
                    break;
                case Constants.Operation.SERVER_VERSION:
                    operationManager.setServerVersion(operation);
                    break;
                case Constants.Operation.REMOTE_CONNECT:
                    operationManager.connectToRemoteSession(operation);
                    break;
                case Constants.Operation.DEVICE_LOCK:
                    operationManager.lockDevice(operation);
                    break;
                case Constants.Operation.DEVICE_UNLOCK:
                    operationManager.unlockDevice(operation);
                    break;
                case Constants.Operation.WIPE_DATA:
                    operationManager.wipeDevice(operation);
                    break;
                case Constants.Operation.CLEAR_PASSWORD:
                    operationManager.clearPassword(operation);
                    break;
                case Constants.Operation.NOTIFICATION:
                    operationManager.displayNotification(operation);
                    break;
                case Constants.Operation.DISPLAY_MESSAGE_CONFIGURATION:
                    operationManager.displayMessage(operation);
                    break;
                case Constants.Operation.WIFI:
                    operationManager.configureWifi(operation);
                    break;
                case Constants.Operation.WIFI_RESTRICTIONS:
                    operationManager.configureWifiRestrictions(operation);
                    break;
                case Constants.Operation.APN:
                    operationManager.configureAPN(operation);
                    break;
                case Constants.Operation.INPUT_METHODS:
                    operationManager.configureInputMethods(operation);
                    break;
                case Constants.Operation.GLOBAL_PROXY:
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                        operationManager.setRecommendedGlobalProxy(operation);
                    } else {
                        operation.setOperationResponse("Not supported in API " + Build.VERSION.SDK_INT);
                        operation.setStatus(Constants.OPERATION_VALUE_ERROR);
                        operationManager.getResultBuilder().build(operation);
                    }
                    break;
                case Constants.Operation.CAMERA:
                    operationManager.disableCamera(operation);
                    break;
                case Constants.Operation.BACKUP_SERVICE:
                    operationManager.enableBackupService(operation);
                    break;
                case Constants.Operation.INSTALL_APPLICATION:
                case Constants.Operation.INSTALL_APPLICATION_BUNDLE:
                case Constants.Operation.UPDATE_APPLICATION:
                    operationManager.installAppBundle(operation);
                    break;
                case Constants.Operation.APP_ALTERNATE_INSTALL:
                    operationManager.appAlternateInstall(operation, context);
                    break;
                case Constants.Operation.UNINSTALL_APPLICATION:
                case Constants.Operation.UNMANAGED_APP_UNINSTALL:
                    operationManager.uninstallApplication(operation);
                    break;
                case Constants.Operation.REMOVE_ACCOUNT:
                    operationManager.accountRemove(operation);
                    break;
                case Constants.Operation.CLEAR_APPLICATION_DATA:
                    operationManager.clearApplicationData(operation);
                    break;
                case Constants.Operation.ENCRYPT_STORAGE:
                    operationManager.encryptStorage(operation);
                    break;
                case Constants.Operation.DEVICE_RING:
                    operationManager.ringDevice(operation);
                    break;
                case Constants.Operation.FILE_DOWNLOAD:
                    operationManager.downloadFile(operation);
                    break;
                case Constants.Operation.FILE_UPLOAD:
                    operationManager.uploadFile(operation);
                    break;
                case Constants.Operation.DEVICE_MUTE:
                    operationManager.muteDevice(operation);
                    break;
                case Constants.Operation.CHANGE_LOCK_TASK_MODE:
                    operationManager.changeLockTaskMode(operation);
                    break;
                case Constants.Operation.WEBCLIP:
                    operationManager.manageWebClip(operation);
                    break;
                case Constants.Operation.PASSWORD_POLICY:
                    operationManager.setPasswordPolicy(operation);
                    break;
                case Constants.Operation.INSTALL_GOOGLE_APP:
                    operationManager.installGooglePlayApp(operation);
                    break;
                case Constants.Operation.CHANGE_LOCK_CODE:
                    operationManager.changeLockCode(operation);
                    break;
                case Constants.Operation.POLICY_BUNDLE:
                    this.setPolicyBundle(operation);
                    break;
                case Constants.Operation.MONITOR_POLICY_BUNDLE:
                    this.setMonitoringPolicyBundle(operation);
                    break;
                case Constants.Operation.WORK_PROFILE:
                    operationManager.configureWorkProfile(operation);
                    break;
                case Constants.Operation.POLICY_MONITOR:
                    operationManager.monitorPolicy(operation);
                    break;
                case Constants.Operation.POLICY_REVOKE:
                    operationManager.revokePolicy(operation);
                    break;
                case Constants.Operation.ENTERPRISE_WIPE:
                    operationManager.enterpriseWipe(operation);
                    break;
                case Constants.Operation.BLACKLIST_APPLICATIONS:
                    operationManager.blacklistApps(operation);
                    break;
                case Constants.Operation.DISENROLL:
                    operationManager.disenrollDevice(operation);
                    break;
                case Constants.Operation.UPGRADE_FIRMWARE:
                    operationManager.upgradeFirmware(operation);
                    break;
                case Constants.Operation.REBOOT:
                    operationManager.rebootDevice(operation);
                    break;
                case Constants.Operation.EXECUTE_SHELL_COMMAND:
                    operationManager.executeShellCommand(operation);
                    break;
                case Constants.Operation.SYSTEM_UPDATE_POLICY:
                    operationManager.setSystemUpdatePolicy(operation);
                    break;
                case Constants.Operation.RUNTIME_PERMISSION_POLICY:
                    operationManager.setRuntimePermissionPolicy(operation);
                    break;
                case Constants.Operation.DISALLOW_INSTALL_UNKNOWN_SOURCES:
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                        Preference.putBoolean(context,
                                Constants.PreferenceFlag.DISALLOW_UNKNOWN_SOURCES, true);
                        CommonUtils.allowUnknownSourcesForProfile(context, !operation.isEnabled());
                        operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
                        operationManager.getResultBuilder().build(operation);
                    } else {
                        operation.setOperationResponse("Not supported in API " + Build.VERSION.SDK_INT);
                        operation.setStatus(Constants.OPERATION_VALUE_ERROR);
                        operationManager.getResultBuilder().build(operation);
                    }
                    break;
                case Constants.Operation.VPN:
                    operationManager.configureVPN(operation);
                    break;
                case Constants.Operation.APP_RESTRICTION:
                    operationManager.restrictAccessToApplications(operation);
                    break;
                case Constants.Operation.ACCOUNT_RESTRICTION:
                    operationManager.restrictAccessToAccounts(operation);
                    break;
                case Constants.Operation.COSU_PROFILE_POLICY:
                    operationManager.configureCOSUProfile(operation);
                case Constants.Operation.LOGCAT:
                    operationManager.getLogcat(operation);
                    break;
                case Constants.Operation.NOTIFIER_FREQUENCY:
                    operationManager.setNotifierFrequency(operation);
                    break;
                case Constants.Operation.DISALLOW_CONFIG_VPN:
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
                case Constants.Operation.DISALLOW_UNMUTE_MICROPHONE:
                case Constants.Operation.DISALLOW_USB_FILE_TRANSFER:
                case Constants.Operation.DISALLOW_SET_WALLPAPER:
                case Constants.Operation.DISALLOW_SET_USER_ICON:
                case Constants.Operation.DISALLOW_REMOVE_MANAGEMENT_PROFILE:
                case Constants.Operation.DISALLOW_AUTOFILL:
                case Constants.Operation.DISALLOW_BLUETOOTH:
                case Constants.Operation.DISALLOW_BLUETOOTH_SHARING:
                case Constants.Operation.DISALLOW_DATA_ROAMING:
                    operationManager.handleDeviceOwnerRestriction(operation);
                    break;
                case Constants.Operation.ALLOW_PARENT_PROFILE_APP_LINKING:
                case Constants.Operation.DISALLOW_CONFIG_CREDENTIALS:
                case Constants.Operation.DISALLOW_APPS_CONTROL:
                case Constants.Operation.DISALLOW_CROSS_PROFILE_COPY_PASTE:
                case Constants.Operation.DISALLOW_DEBUGGING_FEATURES:
                case Constants.Operation.DISALLOW_MODIFY_ACCOUNTS:
                case Constants.Operation.DISALLOW_OUTGOING_BEAM:
                case Constants.Operation.DISALLOW_SHARE_LOCATION:
                case Constants.Operation.ENSURE_VERIFY_APPS:
                case Constants.Operation.DISALLOW_INSTALL_APPS:
                case Constants.Operation.DISALLOW_UNINSTALL_APPS:
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                        operationManager.handleOwnersRestriction(operation);
                    } else {
                        operation.setOperationResponse("Not supported in API " + Build.VERSION.SDK_INT);
                        operation.setStatus(Constants.OPERATION_VALUE_ERROR);
                        operationManager.getResultBuilder().build(operation);
                    }
                    break;
                case Constants.Operation.DISALLOW_AIRPLANE_MODE:
                case Constants.Operation.DISALLOW_CONFIG_LOCATION:
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        operationManager.handleOwnersRestriction(operation);
                    } else if (operation.getCode().equals(Constants.Operation.DISALLOW_CONFIG_LOCATION)) {
                        operationManager.disAllowConfigureLocation(operation);
                    } else if (operation.getCode().equals(Constants.Operation.DISALLOW_AIRPLANE_MODE)) {
                        operationManager.disallowAirplaneMode(operation);
                    } else {
                        operation.setOperationResponse("Not supported in API " + Build.VERSION.SDK_INT);
                        operation.setStatus(Constants.OPERATION_VALUE_ERROR);
                        operationManager.getResultBuilder().build(operation);
                    }
                    break;
                case Constants.Operation.DISALLOW_DISABLE_MOBILE_DATA:
                    operationManager.disallowMobileDataOff(operation);
                    break;
                case Constants.Operation.SET_USB_DATA_SIGNALING_ENABLED:
                    operationManager.setUsbDataSignalingEnabled(operation);
                    break;
                case Constants.Operation.DISALLOW_CHANGE_DEFAULT_SIM:
                    operationManager.disallowDefaultSIMChange(operation);
                    break;
                case Constants.Operation.ALLOW_WHITE_LISTED_APPS_ONLY:
                    operationManager.allowWhiteListedApps(operation);
                    break;
                case Constants.Operation.UPDATE_DEFAULT_SIM:
                    operationManager.updateDefaultSIM(operation);
                    break;
                case Constants.Operation.AUTO_TIME:
                    operationManager.setAutoTimeRequired(operation);
                case Constants.Operation.SET_SCREEN_CAPTURE_DISABLED:
                    operationManager.setScreenCaptureDisabled(operation);
                    break;
                case Constants.Operation.SET_STATUS_BAR_DISABLED:
                    operationManager.setStatusBarDisabled(operation);
                    break;
                case Constants.Operation.PLAY_VIDEO:
                    operationManager.playVideo(operation);
                    break;
                case Constants.Operation.REMOTE_APP_CONFIG:
                    operationManager.setApplicationRestriction(operation);
                    break;
                case Constants.Operation.INSTALL_CERT:
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                        operationManager.installCertificate(operation);
                    } else {
                        operation.setOperationResponse("Not supported in API " + Build.VERSION.SDK_INT);
                        operation.setStatus(Constants.OPERATION_VALUE_ERROR);
                        operationManager.getResultBuilder().build(operation);
                    }
                    break;
                case Constants.Operation.ENROLLMENT_APP_INSTALL:
                    operation.setOperationResponse("This is already added in plugin level");
                    //operation response is not built cause the operation is alredy
                    // added in device type level
                    operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
                    break;
                case Constants.Operation.CORRECTIVE_POLICY:
                    Preference.putString(context, Constants.Operation.CORRECTIVE_POLICY,
                            operation.getPayLoad().toString());
                    //operation response is not built cause the operation depends on policy bundle
                    // and gets applied when policy bundle gets non compliant during monitoring
                    operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
                    break;
                case Constants.Operation.POLICY_ACTIONS:
                    //Latest version of corrective policy handle
                    storeCorrectiveActions(getCorrectiveOperationList(operation));
                    //operation response is not built cause the operation depends on policy bundle
                    // and gets applied when policy bundle gets non compliant during monitoring
                    operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
                    break;
                case Constants.Operation.USER_PERIPHERALS:
                    operationManager.configurePeripherals(operation);
                    break;
                case Constants.Operation.SECURE_BROWSER:
                    operationManager.sendSecureBrowserPolicy(operation);
                    break;
                case Constants.Operation.ENTERPRISE_FACTORY_RESET_PROTECTION:
                    operationManager.setEnterpriseFactoryResetProtection(operation);
                    break;
                case Constants.Operation.EVENT_CONFIG:
                    this.setEventBundle(operation);
                    break;
                case Constants.Operation.EVENT_REVOKE:
                    operationManager.revokeEvents(operation);
                    break;
                case Constants.Operation.EVENT_UPDATE:
                    operationManager.updateEvents(operation);
                    break;
                case Constants.Operation.CREATE_GOOGLE_ACCOUNT:
                    operationManager.addGoogleAccount(operation);
                    break;
                case Constants.Operation.SPEED_LIMIT_CHECK:
                    operationManager.catchSpeedLimit(operation);
                    break;
                case Constants.Operation.DEVICE_THEME_WALLPAPER:
                    operationManager.setDeviceThemeWallpaper(operation);
                    break;
                case Constants.Operation.DEVICE_THEME_AUDIO:
                    operationManager.setDeviceThemeAudio(operation);
                    break;
                case Constants.Operation.SEND_USERNAME:
                    operationManager.displayUsername(operation);
                    break;
                case Constants.Operation.SECURE_FOLDER:
                    operationManager.secureFolder(operation);
                    break;
                case Constants.Operation.SECURE_FOLDER_CONFIG:
                    operationManager.secureFolderConfig(operation);
                    break;
                default:
                    if (Constants.SYSTEM_APP_ENABLED) {
                        operationManager.passOperationToSystemApp(operation);
                    } else {
                        operation.setOperationResponse("Not supported");
                        operation.setStatus(Constants.OPERATION_VALUE_ERROR);
                        operationManager.getResultBuilder().build(operation);
                    }
                    break;
            }
        } catch (Exception e) {
            operation.setStatus(Constants.OPERATION_VALUE_ERROR);
            // Adding a placeholder so that this can be split out in the UI for better UX
            operation.setOperationResponse("Unrecoverable error with payload" +
                    " {io.entgra.iot.agent.seperator}" + Log.getStackTraceString(e));
            operationManager.getResultBuilder().build(operation);
            if (e instanceof AndroidAgentException) {
                throw e;
            } else {
                throw new AndroidAgentException("Unrecoverable error with payload.", e);
            }
        }
    }

    private void storeCorrectiveActions(List<Operation> correctiveOperationList) {
        if (correctiveOperationList != null && !correctiveOperationList.isEmpty()) {
            for (Operation operation : correctiveOperationList) {
                if (Constants.Operation.CORRECTIVE_ACTION_POLICY.equals(operation.getCode())) {
                    int policyId = operation.getId();
                    String key = Constants.CORRECTIVE_POLICY_PREFIX
                            .concat(String.valueOf(policyId));
                    Preference.putString(context, key, operation.getPayLoad().toString());
                } else if (Constants.Operation.CORRECTIVE_ACTION_EMAIL.equals(operation.getCode())) {
                    Preference.putString(context, Constants.CORRECTIVE_EMAIL, Constants.CORRECTIVE_EMAIL_ENABLED);
                }
                //Add check for another corrective types in future implementations
            }
        }
    }

    private List<Operation> getCorrectiveOperationList(Operation operation)
            throws AndroidAgentException {
        List<Operation> operations = null;
        if (operation.getPayLoad() != null && !operation.getPayLoad().toString().isEmpty()) {
            ObjectMapper mapper = new ObjectMapper();
            mapper.configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
            mapper.configure(SerializationFeature.FAIL_ON_EMPTY_BEANS, false);
            try {
                operations = mapper.readValue((String) operation.getPayLoad(),
                                              mapper.getTypeFactory()
                                                      .constructCollectionType(List.class,
                                                                               Operation.class));
            } catch (JsonProcessingException e) {
                String msg = "Error occurred while parsing JSON payload of the corrective operation " +
                             "list";
                Log.e(TAG, msg + operation.getPayLoad());
                operation.setStatus(Constants.OPERATION_VALUE_ERROR);
                throw new AndroidAgentException(msg, e);
            }
        }
        return operations;
    }
    public List<org.wso2.iot.agent.beans.Operation> getResultPayload() {
        return operationManager.getResultPayload();
    }

    /**
     * Set policy bundle.
     *
     * @param operation - Operation object.
     */
    private void setPolicyBundle(org.wso2.iot.agent.beans.Operation operation) throws AndroidAgentException {
        if (CommonUtils.isDeviceAdminActive(context)) {
            if (Preference.getString(context, Constants.PreferenceFlag.APPLIED_POLICY) != null) {
                String appliedCorrectivePolicy = Preference.getString(context,
                        Constants.PreferenceFlag.APPLIED_CORRECTIVE_POLICY);
                Preference.removePreference(context,
                        Constants.PreferenceFlag.APPLIED_CORRECTIVE_POLICY);
                //Bellow shared is used to check the revoke which happens after monitor failing.
                //It can use to distinguish from a normal policy revoke.
                Preference.putBoolean(context, Constants.PreferenceFlag.CHECK_POLICY_VIOLATION_REVOKE, true);
                try {
                    operationManager.revokePolicy(operation);
                } catch (AndroidAgentException e) {
                    Log.e(TAG, "Error when revoking the payload.", e);
                }
                // Applied corrective policy is removed from the shared pref and then applied
                // back in the shared pref because inside revoke policy, corrective policy will
                // also be revoked. But corrective policy should only be revoked during device
                // dis-enrollment.
                if (appliedCorrectivePolicy != null) {
                    Preference.putString(context, Constants.PreferenceFlag.APPLIED_CORRECTIVE_POLICY,
                            appliedCorrectivePolicy);
                }
            }
            String payload = operation.getPayLoad().toString();
            if (Constants.DEBUG_MODE_ENABLED) {
                Log.d(TAG, "Policy payload: " + payload);
            }
            PolicyOperationsMapper operationsMapper = new PolicyOperationsMapper();
            ObjectMapper mapper = new ObjectMapper();
            mapper.configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
            mapper.configure(SerializationFeature.FAIL_ON_EMPTY_BEANS, false);

            try {
                Preference.putString(context, Constants.PreferenceFlag.APPLIED_POLICY, payload);

                List<Operation> operations = mapper.readValue(payload, mapper.getTypeFactory().
                                constructCollectionType(List.class, org.wso2.iot.agent.beans.Operation.class));

                for (org.wso2.iot.agent.beans.Operation op : operations) {
                    op = operationsMapper.getOperation(op);
                    this.doTask(op);
                }
                operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
                operationManager.setPolicyBundle(operation);

                if (Constants.DEBUG_MODE_ENABLED) {
                    Log.d(TAG, "Policy applied");
                }
            } catch (IOException e) {
                operation.setStatus(Constants.OPERATION_VALUE_ERROR);
                operation.setOperationResponse("Error occurred while parsing policy bundle stream.");
                operationManager.setPolicyBundle(operation);
                throw new AndroidAgentException("Error occurred while parsing stream", e);
            }
        } else {
            operation.setStatus(Constants.OPERATION_VALUE_ERROR);
            operation.setOperationResponse("Device administrator is not activated, hence cannot execute policies.");
            operationManager.setPolicyBundle(operation);
            throw new AndroidAgentException("Device administrator is not activated, hence cannot execute policies");
        }
    }

    /**
     * Set monitoring policy bundle
     * When a policy bundle is applied and if any specific policies failed, such policies will
     * be re-applied via this method.
     * @param operation Policy operation payload to be re-applied
     * @throws AndroidAgentException if there is error in re-applying the failed policies
     */
    private void setMonitoringPolicyBundle(org.wso2.iot.agent.beans.Operation operation)
            throws AndroidAgentException {
        if (CommonUtils.isDeviceAdminActive(context)) {
            String payload = operation.getPayLoad().toString();
            if (Constants.DEBUG_MODE_ENABLED) {
                Log.d(TAG, "Monitoring policy bundle payload: " + payload);
            }
            PolicyOperationsMapper operationsMapper = new PolicyOperationsMapper();
            ObjectMapper mapper = new ObjectMapper();
            mapper.configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
            mapper.configure(SerializationFeature.FAIL_ON_EMPTY_BEANS, false);

            try {
                List<Operation> operations = mapper.readValue(payload, mapper.getTypeFactory().
                        constructCollectionType(List.class, org.wso2.iot.agent.beans.Operation.class));

                for (org.wso2.iot.agent.beans.Operation op : operations) {
                    op = operationsMapper.getOperation(op);
                    this.doTask(op);
                }
                operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
                operationManager.setMonitoringPolicyBundle(operation);

                if (Constants.DEBUG_MODE_ENABLED) {
                    Log.d(TAG, "Monitoring Policy bundle applied");
                }
            } catch (IOException e) {
                String msg = "Error occurred while parsing monitoring policy bundle stream of '"
                        + Constants.Operation.MONITOR_POLICY_BUNDLE + "' operation.";
                operation.setStatus(Constants.OPERATION_VALUE_ERROR);
                operation.setOperationResponse(msg);
                operationManager.setMonitoringPolicyBundle(operation);
                throw new AndroidAgentException(msg, e);
            }
        } else {
            String msg = "Device administrator is not activated, hence cannot execute policies in '"
                    + Constants.Operation.MONITOR_POLICY_BUNDLE + "' operation.";
            operation.setStatus(Constants.OPERATION_VALUE_ERROR);
            operation.setOperationResponse(msg);
            operationManager.setMonitoringPolicyBundle(operation);
            throw new AndroidAgentException(msg);
        }
    }

    /**
     * Apply corrective policy bundle
     * @param correctivePolicy to apply
     * @throws AndroidAgentException when there is an error while applying corrective policy
     */
    public void setCorrectivePolicyBundle(String correctivePolicy) throws AndroidAgentException {
        try {
            applyCorrectivePolicyBundle(correctivePolicy);
            Preference.putString(context, "APPLIED_CORRECTIVE_POLICY", correctivePolicy);
        } catch (AndroidAgentException e) {
            String msg = "Error occurred while applying corrective policy bundle";
            Log.e(TAG, msg);
            throw new AndroidAgentException(msg, e);
        }
    }

    /**
     * Process the event operation payload
     * @param operation operation object which contains the EVENT_CONFIG operation
     */
    public void setEventBundle(Operation operation) throws AndroidAgentException {
        try {
            JSONArray payload = new JSONArray(operation.getPayLoad().toString());
            if (Constants.DEBUG_MODE_ENABLED) {
                Log.d(TAG, "Event payload: " + payload);
            }
            Map<String, List<String>> eventMap = new HashMap<>();
            if (payload != null && payload.length() > 0) {
                for (int i = 0; i < payload.length(); i++) {
                    JSONObject eventObj = payload.getJSONObject(i);
                    String eventSource = eventObj.getString(Constants.Event.SOURCE);
                    List<String> eventList = eventMap.get(eventSource.toUpperCase());
                    if (eventList == null) {
                        eventList = new ArrayList<>();
                    }
                    eventList.add(eventObj.toString());
                    eventMap.put(eventSource.toUpperCase(), eventList);
                }
            }

            for (String eventSource : eventMap.keySet()) {
                if (eventSource.equalsIgnoreCase(Constants.Event.GEOFENCE_EVENT)) {
                    CommonUtils.storeGeoFenceActions(operation, context, eventMap.get(eventSource));
                }
            }
            operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
            operationManager.getResultBuilder().build(operation);
        } catch (JSONException e) {
            operation.setStatus(Constants.OPERATION_VALUE_ERROR);
            String response = "Error occurred while parsing event bundle stream.";
            operation.setOperationResponse(response);
            operationManager.getResultBuilder().build(operation);
            throw new AndroidAgentException(response, e);
        }
    }

    /**
     * This method checks whether there are any previous notifications which were not sent
     * and send if found any.
     */
    public void checkPreviousNotifications() throws AndroidAgentException {
        List<Operation> operations = NotificationService.getInstance(context.getApplicationContext()).checkPreviousNotifications();
        for (Operation operation : operations) {
            operationManager.getResultBuilder().build(operation);
        }
    }

    public boolean addDbOperationResponses() {
        // Get the operations with Google account operation code which has
        // NOT been sent to server
        OperationDBService service = OperationDBService.getInstance(context);
        List<ServerOperation> serverOperation = service.getOperationsBySentStatus(
                Constants.Operation.SERVER_SYNCED_STATUS_NO);
        if (serverOperation != null) {
            for (ServerOperation operation : serverOperation) {
                operationManager.getResultBuilder().build(operation.convertToOperation());
            }
            return true;
        }
        return false;
    }

    private void applyCorrectivePolicyBundle(String correctivePolicy) throws AndroidAgentException {
        PolicyOperationsMapper operationsMapper = new PolicyOperationsMapper();
        ObjectMapper mapper = new ObjectMapper();
        mapper.configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
        mapper.configure(SerializationFeature.FAIL_ON_EMPTY_BEANS, false);
        try {
            List<Operation> correctivePolicyOperations = mapper
                    .readValue(correctivePolicy, mapper.getTypeFactory()
                            .constructCollectionType(List.class, Operation.class));
            for (Operation op : correctivePolicyOperations) {
                if (Constants.Operation.CORRECTIVE_POLICY.equals(op.getCode()) ||
                    Constants.Operation.POLICY_ACTIONS.equals(op.getCode())) {
                    op.setStatus(Constants.OPERATION_VALUE_COMPLETED);
                    continue;
                }
                op = operationsMapper.getOperation(op);
                this.doTask(op);
            }
        } catch (IOException e) {
            String msg = "Error occurred while parsing corrective policy bundle stream to " +
                         "apply corrective policy.";
            Log.e(TAG, msg);
            throw new AndroidAgentException(msg, e);
        }
    }

    /**
     * Set corrective policy bundle which is attached to the feature (new architecture)
     * @param correctivePolicy corrective policy bundle payload to be applied
     * @param correctiveActionId id of the corrective action
     * @throws AndroidAgentException when there is an error while applying corrective policy
     */
    public void setCorrectivePolicyBundle(String correctivePolicy, Integer correctiveActionId)
            throws AndroidAgentException {
        try {
            String key = Constants.APPLIED_CORRECTIVE_POLICY_PREFIX
                    .concat(String.valueOf(correctiveActionId));
            String alreadyAppliedCorrectivePolicy = Preference.getString(context, key);
            if (alreadyAppliedCorrectivePolicy != null) {
                String msg = "The corrective policy with ID " + correctiveActionId + " is already" +
                             " applied to the device as a corrective policy of another feature. " +
                             "Hence avoided applying the policy again";
                Log.i(TAG, msg);
                return;
            }
            applyCorrectivePolicyBundle(correctivePolicy);
            Preference.putString(context, key, correctivePolicy);
            Set<String> policyIds = Preference
                    .getStringSet(context, Constants.APPLIED_CORRECTIVE_POLICY_IDS);
            if (policyIds == null) {
                policyIds = new HashSet<>();
            }
            policyIds.add(key);
            Preference.putStringSet(context, Constants.APPLIED_CORRECTIVE_POLICY_IDS, policyIds);
        } catch (AndroidAgentException e) {
            String msg = "Error occurred while applying corrective policy bundle";
            Log.e(TAG, msg);
            throw new AndroidAgentException(msg, e);
        }
    }

    /**
     * Set the policy for the detected Geofence transition
     * @param policyPayload content of the policy
     * @param policyId Id of the policy
     * @param transitionType Transition type is fence in or fence out
     * @throws AndroidAgentException for the errors occurred while applying the policy corrective
     * bundle
     */
    public void setGeofencePolicyBundle(String policyPayload, String policyId, String transitionType)
            throws AndroidAgentException {
        String key = Constants.APPLIED_CORRECTIVE_POLICY_PREFIX.concat(policyId);
        String alreadyAppliedCorrectivePolicy = Preference.getString(context, key);
        if (alreadyAppliedCorrectivePolicy != null) {
            String msg = "The corrective policy with ID " + policyId + " is already" +
                         " applied to the device as a corrective policy of another feature. " +
                         "Hence avoided applying the policy as a Geofence policy";
            Log.i(TAG, msg);
            return;
        }
        String appliedGeoPolicy = Preference.getString(context, Constants.APPLIED_GEOFENCE_POLICY);
        if (appliedGeoPolicy != null) {
            String appliedGeoPolicyKey = Preference.getString(context, Constants.APPLIED_GEOFENCE_POLICY_ID);
            CommonUtils.revokeCorrectivePolicy(context, appliedGeoPolicy, appliedGeoPolicyKey);
            Preference.removePreference(context, Constants.APPLIED_GEOFENCE_POLICY);
            Preference.removePreference(context, Constants.APPLIED_GEOFENCE_POLICY_ID);
            if (Constants.DEBUG_MODE_ENABLED) {
                Log.d(TAG, "Revoked previously applied Geofence policy : "+appliedGeoPolicy);
            }
        }
        setCorrectivePolicyBundle(policyPayload, Integer.parseInt(policyId));
        if (Constants.DEBUG_MODE_ENABLED) {
            String msg = "Applied Geofence policy for "+transitionType;
            Log.d(TAG, msg);
        }
        Preference.putString(context, Constants.APPLIED_GEOFENCE_POLICY, policyPayload);
        Preference.putString(context, Constants.APPLIED_GEOFENCE_POLICY_ID, key);
    }
}

