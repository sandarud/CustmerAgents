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

import android.Manifest;
import android.app.NotificationManager;
import android.app.Service;
import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.os.Build;
import android.os.IBinder;
import android.os.PowerManager;
import android.os.RemoteException;
import android.util.Log;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.google.gson.Gson;

import org.apache.commons.lang3.StringUtils;
import org.json.JSONException;
import org.json.JSONObject;
import org.wso2.iot.agent.AndroidAgentException;
import org.wso2.iot.agent.IAgentServiceInterface;
import org.wso2.iot.agent.R;
import org.wso2.iot.agent.activities.AuthenticationActivity;
import org.wso2.iot.agent.activities.ServerConfigsActivity;
import org.wso2.iot.agent.api.ApplicationManager;
import org.wso2.iot.agent.api.ShellExecutor;
import org.wso2.iot.agent.beans.AlternateAppInstall;
import org.wso2.iot.agent.beans.AppInstallRequest;
import org.wso2.iot.agent.beans.AppUninstallRequest;
import org.wso2.iot.agent.beans.Operation;
import org.wso2.iot.agent.beans.ServerOperation;
import org.wso2.iot.agent.proxy.interfaces.APIResultCallBack;
import org.wso2.iot.agent.proxy.utils.Constants.HTTP_METHODS;
import org.wso2.iot.agent.services.operation.OperationManagerCOSU;
import org.wso2.iot.agent.services.operation.OperationManagerDeviceOwner;
import org.wso2.iot.agent.services.operation.OperationProcessor;
import org.wso2.iot.agent.services.operation.util.AlternateAppInstaller;
import org.wso2.iot.agent.utils.AppManagementRequestUtil;
import org.wso2.iot.agent.utils.CommonUtils;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.List;
import java.util.Map;

/**
 * This class handles all the functionality related to coordinating the retrieval
 * and processing of messages from the server.
 */
public class MessageSyncService extends Service implements APIResultCallBack {

    private static final String TAG = MessageSyncService.class.getSimpleName();

    private static volatile boolean isInCriticalPath = false;
    private static volatile long lastSyncAt = 0L;
    private OperationProcessor operationProcessor;
    private ObjectMapper mapper;
    private boolean isWipeTriggered = false;
    private boolean isRebootTriggered = false;
    private boolean isUpgradeTriggered = false;
    private boolean isEnterpriseWipeTriggered = false;
    private volatile List<Operation> replyPayload;
    private volatile IAgentServiceInterface agentForegroundService;
    private volatile boolean mServiceBound = false;

    private final ServiceConnection mServiceConnection = new ServiceConnection() {

        @Override
        public void onServiceDisconnected(ComponentName name) {
            mServiceBound = false;
        }

        @Override
        public void onServiceConnected(ComponentName name, IBinder service) {
            agentForegroundService = IAgentServiceInterface.Stub.asInterface((IBinder) service);
            mServiceBound = true;
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();
        Log.i(TAG, "Sync service created");
        Intent agentServiceIntent = new Intent(this, AgentForegroundService.class);
        bindService(agentServiceIntent, mServiceConnection, Context.BIND_AUTO_CREATE);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        super.onStartCommand(intent, flags, startId);
        Log.i(TAG, "Sync service onStartCommand");

        long currentTime = System.currentTimeMillis();
        if (isInCriticalPath) {
            // We need to make sure sync won't stale under any circumstances.
            // So we are allowing time up to default http timeout for a single sync.
            if (lastSyncAt < currentTime
                    && lastSyncAt + org.wso2.iot.agent.proxy.utils.Constants.HttpClient.DEFAULT_TIME_OUT > currentTime) {
                Log.w(TAG, "Ignoring polling attempt since another polling is ongoing.");
                return START_NOT_STICKY;
            }
        }

        operationProcessor = new OperationProcessor(this);
        mapper = new ObjectMapper();
        mapper.configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
        mapper.configure(SerializationFeature.FAIL_ON_EMPTY_BEANS, false);

        isInCriticalPath = true;
        new Thread(this::getMessages).start();
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        if (mServiceBound) {
            Log.i(TAG, "Unbinding message sync service");
            unbindService(mServiceConnection);
            mServiceBound = false;
        }
        Log.i(TAG, "Sync service terminated");
        replyPayload = null;
    }

    private void finishSync(boolean requireImmediateSyncing) {
        isInCriticalPath = false;
        Log.i(TAG, "Finish syncing in message sync service.");
        if (requireImmediateSyncing) {
            Log.d(TAG, "Restarting to send quick update of received pending operations.");
            if (mServiceBound) {
                try {
                    agentForegroundService.requestImmediateSync();
                } catch (RemoteException e) {
                    Log.e(TAG, "Remote exception thrown for agentForegroundService.requestImmediateSync", e);
                }
            }
        } else {
            updateOperationStatus();
            Log.i(TAG, "Stopping sync");
            if (mServiceBound) {
                try {
                    agentForegroundService.endSync();
                } catch (RemoteException e) {
                    Log.e(TAG, "Remote exception thrown for agentForegroundService.endSync", e);
                }
            }
        }
    }

    public void updateOperationStatus() {
        // Get all operation marked unsent and update as sent
        OperationDBService service = OperationDBService.getInstance(this);
        List<ServerOperation> serverOperation = service.getOperationsBySentStatus(
                Constants.Operation.SERVER_SYNCED_STATUS_NO);
        if (serverOperation != null) {
            service.markAsSent(serverOperation);
        }
        service.deleteOperationByStatus(Constants.Operation.SERVER_SYNCED_STATUS_YES);
    }

    /**
     * This method executes the set of pending operations which is received from the
     * backend server.
     *
     * @param response Response received from the server that needs to be processed
     *                 and applied to the device.
     */
    private boolean performOperation(String response) {
        Log.i(TAG, "Perform operation started");
        List<Operation> operations = new ArrayList<>();
        try {
            if (response != null) {
                operations = mapper.readValue(response, mapper.getTypeFactory()
                        .constructCollectionType(List.class, Operation.class));
            }
            // check whether if there are any dismissed notifications to be sent
            operationProcessor.checkPreviousNotifications();
        } catch (JsonProcessingException e) {
            Log.e(TAG, "Issue in json parsing", e);
        } catch (AndroidAgentException e) {
            Log.e(TAG, "Error occurred while checking previous notification", e);
        }

        // Get the operations which has NOT been sent to server
        operationProcessor.addDbOperationResponses();

        for (Operation op : operations) {
            try {
                operationProcessor.doTask(op);
            } catch (AndroidAgentException e) {
                Log.e(TAG, "Failed to perform operation", e);
            }
            Log.i(TAG, op.getType() + " operation finished with code: " + op.getCode());
        }
        replyPayload = operationProcessor.getResultPayload();
        Log.i(TAG, "done execution of operations");
        if (!(operations.isEmpty() || (operations.size() == 1
                && Constants.Operation.POLICY_MONITOR.equals(operations.get(0).getCode())))) {
            Log.i(TAG, "Not a monitoring operation");
            return true;
        }
        return false;
    }

    /**
     * Call the message retrieval end point of the server to get messages pending.
     */
    private void getMessages() {
        Log.i(TAG, "Sync service getMessages");
        long currentTime = System.currentTimeMillis();
        lastSyncAt = currentTime;
        String url = CommonUtils.getServerURL(this) + Constants.DEVICES_ENDPOINT
                + CommonUtils.getDeviceId(this) + Constants.NOTIFICATION_ENDPOINT;

        Log.i(TAG, "Get pending operations from: " + url);

        String requestParams;
        ObjectMapper mapper = new ObjectMapper();
        int appInstallOperationId;
        int appUninstallOperationId;
        try {
            String rebootOperationStatus = Preference.getString(this, Constants.PreferenceFlag.SHARED_PREF_REBOOT_STATUS);
            if (Constants.OPERATION_VALUE_COMPLETED.equals(rebootOperationStatus) ||
                    Constants.OPERATION_VALUE_ERROR.equals(rebootOperationStatus)) {
                if (replyPayload == null) {
                    replyPayload = new ArrayList<>();
                }
                int lastRebootOperationId = Preference.getInt(this, Constants.PreferenceFlag.SHARED_PREF_REBOOT_OP_ID);
                //Eliminating chance of having different operation response for the same reboot operation.
                for (Operation operation : replyPayload) {
                    if (lastRebootOperationId == operation.getId()) {
                        replyPayload.remove(operation);
                        break;
                    }
                }

                Operation rebootOperation = new Operation();
                rebootOperation.setId(lastRebootOperationId);
                rebootOperation.setCode(Constants.Operation.REBOOT);
                rebootOperation.setStatus(rebootOperationStatus);
                rebootOperation.setOperationResponse(Preference.getString(this,
                        Constants.PreferenceFlag.SHARED_PREF_REBOOT_RESULT));
                replyPayload.add(rebootOperation);

                Preference.removePreference(this, Constants.PreferenceFlag.SHARED_PREF_REBOOT_STATUS);
                Preference.removePreference(this, Constants.PreferenceFlag.SHARED_PREF_REBOOT_RESULT);
                Preference.removePreference(this, Constants.PreferenceFlag.SHARED_PREF_REBOOT_OP_ID);
            }

            int firmwareOperationId = Preference.getInt(this, "firmwareOperationId");
            long previousUpgradeInitiatedAt = Preference.getLong(this,
                    Constants.PreferenceFlag.FIRMWARE_UPGRADE_INITIATED_AT);
            if (firmwareOperationId > 0 && (previousUpgradeInitiatedAt > currentTime || previousUpgradeInitiatedAt
                    + Constants.FIRMWARE_DOWNLOAD_OPERATION_TIMEOUT < currentTime)) {
                // Set previously staled firmware upgrade status to ERROR.
                Operation firmwareOperation = new Operation();
                firmwareOperation.setCode(Constants.Operation.UPGRADE_FIRMWARE);
                firmwareOperation.setStatus(Constants.OPERATION_VALUE_ERROR);
                firmwareOperation.setId(firmwareOperationId);
                firmwareOperation.setOperationResponse("Operation timed out.");
                if (replyPayload == null) {
                    replyPayload = new ArrayList<>();
                }
                replyPayload.add(firmwareOperation);
                Log.e(TAG, "Firmware upgrade operation '" + firmwareOperation.getId()
                        + "' failed. " + firmwareOperation.getOperationResponse());
                Preference.putInt(this, "firmwareOperationId", 0);
                Preference.putLong(this,
                        Constants.PreferenceFlag.FIRMWARE_UPGRADE_INITIATED_AT, 0);
                firmwareOperationId = 0;
            }

            if (Preference.hasPreferenceKey(this, Constants.PreferenceFlag.VIDEO_PLAY_OPERATION)) {
                Gson gson = new Gson();
                Operation videoPlayOperation = gson.fromJson(Preference.getString(this,
                        Constants.PreferenceFlag.VIDEO_PLAY_OPERATION), Operation.class);
                if (!Constants.OPERATION_VALUE_PROGRESS.equals(videoPlayOperation.getStatus())) {
                    if (replyPayload == null) {
                        replyPayload = new ArrayList<>();
                    }
                    replyPayload.add(videoPlayOperation);
                    Preference.removePreference(this, Constants.PreferenceFlag.VIDEO_PLAY_OPERATION);
                }
            }

            if (replyPayload != null) {
                isUpgradeTriggered = false;
                isEnterpriseWipeTriggered = false;
                isWipeTriggered = false;
                isRebootTriggered = false;
                Log.i(TAG, "Replying payload available");
                for (Operation operation : replyPayload) {
                    if (operation == null) {
                        continue;
                    }
                    if (Constants.Operation.ENTERPRISE_WIPE.equals(operation.getCode())
                            && !Constants.OPERATION_VALUE_ERROR.equals(operation.getStatus())) {
                        isEnterpriseWipeTriggered = true;
                    } else if (Constants.Operation.WIPE_DATA.equals(operation.getCode())
                            && !Constants.OPERATION_VALUE_ERROR.equals(operation.getStatus())) {
                        isWipeTriggered = true;
                    } else if (Constants.Operation.REBOOT.equals(operation.getCode()) &&
                            Constants.OPERATION_VALUE_PENDING.equals(Preference.getString(this,
                                    Constants.PreferenceFlag.SHARED_PREF_REBOOT_STATUS))) {
                        isRebootTriggered = true;
                    } else if (Constants.Operation.UPGRADE_FIRMWARE.equals(operation.getCode())
                            && Constants.OPERATION_VALUE_PROGRESS.equals(operation.getStatus())) {
                        //All the IN_PROGRESS state firmware operations should will come into this block
                        if (Constants.DEBUG_MODE_ENABLED) {
                            Log.d(TAG, "Ongoing Operation Id : " + firmwareOperationId);
                            Log.d(TAG, "Received Operation status: " + operation.getStatus());
                            Log.d(TAG, "Received Operation Id : " + operation.getId());
                        }
                        //Initially when the operation status is In Progress, 'isUpgradeTriggered'
                        // is set to 'true' to call the system app. After initial call, to prevent
                        // calling system app again and again for the same operation Id following
                        // checks are added.
                        boolean hasUpgrade = false;
                        if (firmwareOperationId == operation.getId()) {
                            Log.w(TAG, "Ignoring duplicate firmware upgrade operation: " + firmwareOperationId);
                        } else if (firmwareOperationId == 0) {
                            hasUpgrade = true;
                        } else if (operation.getId() != 0 && operation.getId() != firmwareOperationId) {
                            previousUpgradeInitiatedAt = Preference.getLong(this,
                                    Constants.PreferenceFlag.FIRMWARE_UPGRADE_INITIATED_AT);
                            currentTime = System.currentTimeMillis();
                            if (previousUpgradeInitiatedAt < currentTime && previousUpgradeInitiatedAt
                                    + Constants.FIRMWARE_DOWNLOAD_OPERATION_TIMEOUT > currentTime) {
                                // Set currently received firmware upgrade status to ERROR.
                                operation.setStatus(Constants.OPERATION_VALUE_ERROR);
                                operation.setOperationResponse("There is an already ongoing firmware " +
                                        "upgrade operation with id " + firmwareOperationId);
                                Log.e(TAG, "Firmware upgrade operation '" + operation.getId()
                                        + "' failed. " + operation.getOperationResponse());
                            } else {
                                hasUpgrade = true;
                                if (Constants.DEBUG_MODE_ENABLED) {
                                    Log.d(TAG, "Starting firmware upgrade as previous firmware upgrade time out.");
                                }
                            }
                        }
                        if (hasUpgrade) {
                            isUpgradeTriggered = true;
                            firmwareOperationId = operation.getId();
                            Preference.putInt(this, "firmwareOperationId", firmwareOperationId);
                            Preference.putLong(this,
                                    Constants.PreferenceFlag.FIRMWARE_UPGRADE_INITIATED_AT, currentTime);
                        }
                        if (Constants.DEBUG_MODE_ENABLED) {
                            Log.d(TAG, "isUpgradeTriggered is set to: " + isUpgradeTriggered);
                        }
                    } else if (Constants.Operation.EXECUTE_SHELL_COMMAND.equals(operation.getCode()) &&
                            !Constants.OPERATION_VALUE_ERROR.equals(operation.getStatus())) {
                        try {
                            JSONObject payload = new JSONObject(operation.getPayLoad().toString());
                            String cmdString = (String) payload.get(Constants.PreferenceFlag.SHARED_PREF_COMMAND);
                            List<String> shellCommand = new ArrayList<>();
                            shellCommand.add("timeout");
                            shellCommand.add("5s");
                            shellCommand.add("bash");
                            shellCommand.add("-c");
                            shellCommand.addAll(Arrays.asList(cmdString.split(" ")));
                            String shellResult = new ShellExecutor().executeCommand(shellCommand.toArray(new String[0]));
                            operation.setOperationResponse(shellResult);
                            operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
                        } catch (JSONException e) {
                            operation.setStatus(Constants.OPERATION_VALUE_ERROR);
                            operation.setOperationResponse(e.getMessage());
                        }
                    }
                }
            }

            int firmwareOperationResponseId = Preference.getInt(this,
                    Constants.PreferenceFlag.FIRMWARE_UPGRADE_RESPONSE_ID);
            if (firmwareOperationResponseId != 0) {
                Operation firmwareOperation = new Operation();
                firmwareOperation.setId(firmwareOperationResponseId);
                firmwareOperation.setCode(Constants.Operation.UPGRADE_FIRMWARE);
                firmwareOperation.setStatus(Preference.getString(this,
                        Constants.PreferenceFlag.FIRMWARE_UPGRADE_RESPONSE_STATUS));
                boolean isRetryPending = Preference.getBoolean(this,
                        Constants.PreferenceFlag.FIRMWARE_UPGRADE_RETRY_PENDING);
                if (isRetryPending) {
                    isUpgradeTriggered = true;
                    int retryCount = Preference.getInt(this, Constants.PreferenceFlag.FIRMWARE_UPGRADE_RETRIES);
                    firmwareOperation.setOperationResponse("Attempt " + retryCount +
                            " has failed due to: " + Preference.getString(this,
                            Constants.PreferenceFlag.FIRMWARE_UPGRADE_RESPONSE_MESSAGE));
                } else {
                    firmwareOperation.setOperationResponse(Preference.getString(this,
                            Constants.PreferenceFlag.FIRMWARE_UPGRADE_RESPONSE_MESSAGE));
                }
                if (replyPayload == null) {
                    replyPayload = new ArrayList<>();
                }
                replyPayload.add(firmwareOperation);
                int opId = Preference.getInt(this, "firmwareOperationId");
                if (firmwareOperationResponseId == opId && !Constants.OPERATION_VALUE_PROGRESS.equals(firmwareOperation.getStatus())) {
                    // Only clear firmwareOperationId if operation comes to finite state.
                    Preference.putInt(this, "firmwareOperationId", 0);
                    Preference.putLong(this,
                            Constants.PreferenceFlag.FIRMWARE_UPGRADE_INITIATED_AT, 0);
                }
                Preference.putInt(this, Constants.PreferenceFlag.FIRMWARE_UPGRADE_RESPONSE_ID, 0);
                Preference.putString(this, Constants.PreferenceFlag.FIRMWARE_UPGRADE_RESPONSE_STATUS, null);
                Preference.putString(this, Constants.PreferenceFlag.FIRMWARE_UPGRADE_RESPONSE_MESSAGE, null);
            }

            appUninstallOperationId = Preference.getInt(this, Constants.PreferenceFlag.APP_UNINSTALL_OPERATION_ID);
            String applicationUninstallOperationCode = Preference.getString(this,
                    Constants.PreferenceFlag.APP_UNINSTALL_CODE);
            String applicationUninstallOperationStatus = Preference.getString(this,
                    Constants.PreferenceFlag.APP_UNINSTALL_STATUS);
            String applicationUninstallOperationMessage = Preference.getString(this,
                    Constants.PreferenceFlag.APP_UNINSTALL_FAILED_MESSAGE);
            long uninstallInitiatedAt = Preference.getLong(this,
                    Constants.PreferenceFlag.UNINSTALLATION_INITIATED_AT);

            // If uninstallation is started, we might need to ensure that uninstallation
            // is completing within the time defined in APP_UNINSTALL_TIMEOUT constants.
            if (uninstallInitiatedAt != 0 && Calendar.getInstance().getTimeInMillis() -
                    uninstallInitiatedAt > Constants.APP_UNINSTALL_TIMEOUT) {
                applicationUninstallOperationStatus = Constants.OPERATION_VALUE_ERROR;
                applicationUninstallOperationMessage = "App uninstallation unresponsive. Hence aborted.";
                Preference.putLong(this, Constants.PreferenceFlag.UNINSTALLATION_INITIATED_AT, 0);
                Log.e(TAG, "Clearing app uninstall request " + appUninstallOperationId +
                        " as it is not responsive.");
            }

            if (applicationUninstallOperationStatus != null && appUninstallOperationId != 0
                    && applicationUninstallOperationCode != null) {
                ApplicationManager appMgt = new ApplicationManager(this);
                Operation applicationOperation = new Operation();
                applicationOperation.setId(appUninstallOperationId);
                applicationOperation.setCode(applicationUninstallOperationCode);
                applicationOperation = appMgt.getApplicationStatus(applicationOperation,
                        applicationUninstallOperationStatus, applicationUninstallOperationMessage);

                if (replyPayload == null) {
                    replyPayload = new ArrayList<>();
                }
                replyPayload.add(applicationOperation);

                Preference.putString(this, Constants.PreferenceFlag.APP_UNINSTALL_STATUS, null);
                Preference.putString(this, Constants.PreferenceFlag.APP_UNINSTALL_FAILED_MESSAGE, null);

                if (Constants.OPERATION_VALUE_ERROR.equals(applicationOperation.getStatus()) ||
                        Constants.OPERATION_VALUE_COMPLETED.equals(applicationOperation.getStatus())) {
                    appUninstallOperationId = 0;
                    Preference.putInt(this, Constants.PreferenceFlag.APP_UNINSTALL_OPERATION_ID, 0);
                    Preference.putString(this, Constants.PreferenceFlag.APP_UNINSTALL_CODE, null);
                    Preference.putLong(this,
                            Constants.PreferenceFlag.UNINSTALLATION_INITIATED_AT, 0);
                }
            }

            appInstallOperationId = Preference.getInt(this, Constants.PreferenceFlag.APP_INSTALL_OPERATION_ID);
            String applicationOperationCode = Preference.getString(this, Constants.PreferenceFlag.APP_INSTALL_CODE);
            String applicationOperationStatus = Preference.getString(this, Constants.PreferenceFlag.APP_INSTALL_STATUS);
            String applicationOperationMessage = Preference.getString(this,
                    Constants.PreferenceFlag.APP_INSTALL_FAILED_MESSAGE);
            String appInstallLastStatus = Preference.getString(this,
                    Constants.PreferenceFlag.APP_INSTALLATION_LAST_STATUS);

            if (Constants.AppState.DOWNLOAD_STARTED.equals(appInstallLastStatus)
                    || Constants.AppState.DOWNLOAD_RETRY.equals(appInstallLastStatus)) {
                // If download is started, we might need to ensure that download is completing
                // within the time defined in DOWNLOAD_INITIATED_AT constants.
                long downloadInitiatedAt = Preference.getLong(this,
                        Constants.PreferenceFlag.DOWNLOAD_INITIATED_AT);
                if (downloadInitiatedAt != 0 && Calendar.getInstance().getTimeInMillis() -
                        downloadInitiatedAt > Constants.APP_DOWNLOAD_TIMEOUT) {
                    new ApplicationManager(this).cancelOngoingDownload(); // Cancelling existing downloads if any.
                    applicationOperationStatus = Constants.AppState.INSTALL_FAILED;
                    applicationOperationMessage = "App download unresponsive. Hence aborted.";
                    Preference.putLong(this, Constants.PreferenceFlag.DOWNLOAD_INITIATED_AT, 0);
                    Preference.putString(this,
                            Constants.PreferenceFlag.APP_INSTALLATION_LAST_STATUS, null);
                    Log.e(TAG, "Clearing app download request " + appInstallOperationId +
                            " as it is not responsive.");
                } else if (downloadInitiatedAt == 0) {
                    // Setting download initiated timestamp as it is not set already.
                    Preference.putLong(this, Constants.PreferenceFlag.DOWNLOAD_INITIATED_AT,
                            Calendar.getInstance().getTimeInMillis());
                }
            } else if (Constants.AppState.DOWNLOAD_COMPLETED.equals(appInstallLastStatus)) {
                // If download is completed and installation is started, we might need to
                // ensure that download is completing within the time defined in
                // DOWNLOAD_INITIATED_AT constants.
                long installInitiatedAt = Preference.getLong(this,
                        Constants.PreferenceFlag.INSTALLATION_INITIATED_AT);
                if (installInitiatedAt != 0 && Calendar.getInstance().getTimeInMillis() -
                        installInitiatedAt > Constants.APP_INSTALL_TIMEOUT) {
                    new ApplicationManager(this).cancelOngoingDownload(); // Cancelling existing downloads if any.
                    applicationOperationStatus = Constants.AppState.INSTALL_FAILED;
                    applicationOperationMessage = "App installation unresponsive. Hence aborted.";
                    Preference.putLong(this, Constants.PreferenceFlag.INSTALLATION_INITIATED_AT, 0);
                    Preference.putString(this,
                            Constants.PreferenceFlag.APP_INSTALLATION_LAST_STATUS, null);
                    Log.e(TAG, "Clearing previous app installation request " + appInstallOperationId +
                            " as it is not responsive.");
                } else if (installInitiatedAt == 0) {
                    // Setting installation initiated timestamp as it is not set already.
                    Preference.putLong(this, Constants.PreferenceFlag.INSTALLATION_INITIATED_AT,
                            Calendar.getInstance().getTimeInMillis());
                }
            }

            if (applicationOperationStatus != null && appInstallOperationId != 0 && applicationOperationCode != null) {
                Operation applicationOperation = new Operation();
                ApplicationManager appMgt = new ApplicationManager(this);
                applicationOperation.setId(appInstallOperationId);
                applicationOperation.setCode(applicationOperationCode);
                applicationOperation = appMgt.getApplicationStatus(
                        applicationOperation, applicationOperationStatus, applicationOperationMessage);

                Preference.putString(this, Constants.PreferenceFlag.APP_INSTALL_FAILED_MESSAGE, null);
                if (Constants.OPERATION_VALUE_ERROR.equals(applicationOperation.getStatus()) ||
                        Constants.OPERATION_VALUE_COMPLETED.equals(applicationOperation.getStatus())) {
                    appInstallOperationId = 0;
                    Preference.putInt(this, Constants.PreferenceFlag.APP_INSTALL_OPERATION_ID, 0);
                    Preference.putString(this, Constants.PreferenceFlag.APP_INSTALL_CODE, null);
                    Preference.putString(this,
                            Constants.PreferenceFlag.APP_INSTALLATION_LAST_STATUS, null);
                } else {
                    // Keep last installation status since app installation is not at finite state.
                    Preference.putString(this,
                            Constants.PreferenceFlag.APP_INSTALLATION_LAST_STATUS, applicationOperationStatus);
                }
                if (replyPayload == null) {
                    replyPayload = new ArrayList<>();
                }
                replyPayload.add(applicationOperation);
            }


            if (Preference.hasPreferenceKey(this, Constants.Operation.LOGCAT)) {
                if (Preference.hasPreferenceKey(this, Constants.Operation.LOGCAT)) {
                    Gson operationGson = new Gson();
                    Operation logcatOperation = operationGson.fromJson(Preference
                            .getString(this, Constants.Operation.LOGCAT), Operation.class);
                    if (replyPayload == null) {
                        replyPayload = new ArrayList<>();
                    }
                    replyPayload.add(logcatOperation);
                    Preference.removePreference(this, Constants.Operation.LOGCAT);
                }
            }

            int uploadId = Preference.getInt(this, Constants.FileTransfer.FILE_UPLOAD_ID);
            if (uploadId > 0) {
                Operation fileUpload = new Operation();
                fileUpload.setCode(Constants.Operation.FILE_UPLOAD);
                fileUpload.setId(uploadId);
                fileUpload.setStatus(Preference.getString(this, Constants.FileTransfer.FILE_UPLOAD_STATUS));
                fileUpload.setOperationResponse(Preference.getString(this, Constants.FileTransfer.FILE_UPLOAD_RESPONSE));
                fileUpload.setEnabled(true);
                if (replyPayload == null) {
                    replyPayload = new ArrayList<>();
                }
                replyPayload.add(fileUpload);
                Preference.removePreference(this, Constants.FileTransfer.FILE_UPLOAD_ID);
            }

            int downloadId = Preference.getInt(this, Constants.FileTransfer.FILE_DOWNLOAD_ID);
            if (downloadId > 0) {
                Operation fileDownload = new Operation();
                fileDownload.setCode(Constants.Operation.FILE_DOWNLOAD);
                fileDownload.setId(downloadId);
                fileDownload.setStatus(Preference.getString(this, Constants.FileTransfer.FILE_DOWNLOAD_STATUS));
                fileDownload.setOperationResponse(Preference.getString(this, Constants.FileTransfer.FILE_DOWNLOAD_RESPONSE));
                fileDownload.setEnabled(true);
                if (replyPayload == null) {
                    replyPayload = new ArrayList<>();
                }
                replyPayload.add(fileDownload);
                Preference.removePreference(this, Constants.FileTransfer.FILE_DOWNLOAD_ID);
            }

            int operationId = Preference.getInt(this, Constants.PreferenceFlag.APP_ALTERNATE_INSTALL_OPERATION);
            List<AlternateAppInstall> allAppsInQueue = AlternateAppInstaller.getAllApps(getApplicationContext());
            if (allAppsInQueue != null && allAppsInQueue.size() > 0) {
                for (AlternateAppInstall appInstall : allAppsInQueue) {
                    boolean isOperationCompleted = false;
                    String progressToSend = appInstall.getProgress();
                    Operation alternateInstallOp = new Operation();
                    alternateInstallOp.setCode(Constants.Operation.APP_ALTERNATE_INSTALL);
                    alternateInstallOp.setId(appInstall.getId());

                    if (Constants.AppState.INSTALLED.equals(appInstall.getOperationState())) {
                        alternateInstallOp.setStatus(Constants.OPERATION_VALUE_COMPLETED);
                        isOperationCompleted = true;
                        AlternateAppInstaller.removeByID(getApplicationContext(), String.valueOf(operationId));
                    } else if (Constants.AppState.DOWNLOAD_FAILED.equals(appInstall.getOperationState())
                            || Constants.AppState.INSTALL_FAILED.equals(appInstall.getOperationState())
                            || Constants.AppState.CANCELLED.equals(appInstall.getOperationState())) {
                        alternateInstallOp.setStatus(Constants.OPERATION_VALUE_ERROR);
                        isOperationCompleted = true;
                        AlternateAppInstaller.removeByID(getApplicationContext(), String.valueOf(operationId));
                    } else {
                        alternateInstallOp.setStatus(Constants.OPERATION_VALUE_PROGRESS);
                        appInstall.setProgress(""); // To avoid sending already sent progress.
                        AlternateAppInstaller.updateProgress(getApplicationContext(), appInstall);
                    }

                    if (appInstall.getId() == operationId && isOperationCompleted) {
                        Preference.removePreference(this, Constants
                                .PreferenceFlag.APP_ALTERNATE_INSTALL_OPERATION);
                        AlternateAppInstaller.restartQueue(getApplicationContext());
                    }

                    alternateInstallOp.setEnabled(true);
                    if (replyPayload == null) {
                        replyPayload = new ArrayList<>();
                    }

                    if (StringUtils.isNotBlank(progressToSend)) {
                        if (progressToSend.contains(Constants.APP_LIST_SEPARATOR)) {
                            String[] responses = progressToSend.split(Constants.APP_LIST_SEPARATOR);
                            for (String response : responses) {
                                Operation operation = (Operation) alternateInstallOp.clone();
                                operation.setOperationResponse(response);
                                replyPayload.add(operation);
                            }
                        } else {
                            alternateInstallOp.setOperationResponse(progressToSend);
                            replyPayload.add(alternateInstallOp);
                        }
                    }
                }
            }

            if (Preference.getBoolean(getApplicationContext(), Constants.PreferenceFlag
                    .CHANGE_OF_INSTALLED_APPS)) {
                Operation reactiveAppList = new Operation();
                reactiveAppList.setCode(Constants.Operation.REACTIVE_APPLICATION_LIST);
                reactiveAppList.setId(-1);
                operationProcessor.doTask(reactiveAppList);
                if (Constants.OPERATION_VALUE_COMPLETED.equals(reactiveAppList.getStatus())) {
                    if (replyPayload == null) {
                        replyPayload = new ArrayList<>();
                    }
                    replyPayload.add(reactiveAppList);
                    Preference.putBoolean(getApplicationContext(), Constants.PreferenceFlag
                            .CHANGE_OF_INSTALLED_APPS, false);
                }
            }
            requestParams = mapper.writeValueAsString(replyPayload);
        } catch (Exception e) {
            Log.e(TAG, "Issue in getting messages", e);
            finishSync(false);
            return;
        }
        if (Constants.DEBUG_MODE_ENABLED) {
            Log.d(TAG, "Reply Payload: " + requestParams);
        }

        if (requestParams != null && requestParams.trim().equals(Constants.OPERATION_VALUE_NULL)) {
            requestParams = null;
        }

        CommonUtils.callSecuredAPI(this, url, HTTP_METHODS.PUT, requestParams, MessageSyncService.this,
                Constants.NOTIFICATION_REQUEST_CODE);

        // Try to install apps from queue if there is no any ongoing installation operation
        if (appInstallOperationId == 0) {
            startPendingInstallation();
        }

        // Try to uninstall apps from queue if there is no any ongoing uninstallation operation
        if (appUninstallOperationId == 0) {
            startPendingUninstallation();
        }
    }

    private void startPendingInstallation() {
        AppInstallRequest appInstallRequest = AppManagementRequestUtil.getPendingInstall(this);
        // Start app installation from queue if app installation request available in the queue
        if (appInstallRequest != null) {
            ApplicationManager applicationManager = new ApplicationManager(this);
            Operation applicationOperation = new Operation();
            applicationOperation.setId(appInstallRequest.getApplicationOperationId());
            applicationOperation.setCode(appInstallRequest.getApplicationOperationCode());
            Log.d(TAG, "Try to start app installation from queue. Operation Id " +
                    appInstallRequest.getApplicationOperationId());
            try {
                applicationManager.installApp(appInstallRequest.getAppUrl(), null,
                        applicationOperation, appInstallRequest.getPackageName());
            } catch (AndroidAgentException e) {
                Log.e(TAG, "This is very unlikely to happen since schedule is null");
            }
        }
    }

    private void startPendingUninstallation() {
        AppUninstallRequest appUninstallRequest = AppManagementRequestUtil.getPendingUninstall(this);
        // Start app uninstall from queue if app uninstall request available in the queue
        if (appUninstallRequest != null) {
            ApplicationManager applicationManager = new ApplicationManager(this);
            Operation applicationOperation = new Operation();
            applicationOperation.setId(appUninstallRequest.getApplicationOperationId());
            applicationOperation.setCode(appUninstallRequest.getApplicationOperationCode());
            Log.d(TAG, "Try to start app uninstallation from queue. Operation Id " +
                    appUninstallRequest.getApplicationOperationId());
            try {
                applicationManager.uninstallApplication(appUninstallRequest.getPackageName(),
                        applicationOperation, null);
            } catch (AndroidAgentException e) {
                Preference.putInt(this, Constants.PreferenceFlag.APP_UNINSTALL_OPERATION_ID,
                        applicationOperation.getId());
                Preference.putString(this, Constants.PreferenceFlag.APP_UNINSTALL_CODE,
                        applicationOperation.getCode());
                Preference.putString(this, Constants.PreferenceFlag.APP_UNINSTALL_STATUS,
                        Constants.AppState.UNINSTALL_FAILED);
                Preference.putString(this, Constants.PreferenceFlag.APP_UNINSTALL_FAILED_MESSAGE,
                        e.getMessage());
            }
        }
    }

    @SuppressWarnings("unused")
    @Override
    public void onReceiveAPIResult(Map<String, String> result, int requestCode) {
        String responseStatus;
        String response;
        Log.i(TAG, "Response code received: " + requestCode);
        if (requestCode == Constants.NOTIFICATION_REQUEST_CODE) {
            if (isWipeTriggered) {
                if (Constants.SYSTEM_APP_ENABLED) {
                    CommonUtils.callSystemApp(this, Constants.Operation.WIPE_DATA, null, null);
                } else {
                    DevicePolicyManager devicePolicyManager = operationProcessor
                            .getOperationManager().getDevicePolicyManager();
                    if (devicePolicyManager != null) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.JELLY_BEAN_MR2 &&
                                devicePolicyManager.isDeviceOwnerApp(Constants.AGENT_PACKAGE)) {
                            try {
                                CommonUtils.revokePolicy(this);
                            } catch (AndroidAgentException e) {
                                Log.e(TAG, "Error while revoking device policy");
                            }
                        }
                        devicePolicyManager.wipeData(0);
                    } else {
                        Log.e(TAG, "Unable to perform operation as device policy manager is null");
                    }
                }
            }

            if (isEnterpriseWipeTriggered) {
                CommonUtils.disableAdmin(this);

                Intent intentEnterpriseWipe = new Intent(this, ServerConfigsActivity.class);
                intentEnterpriseWipe.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
                intentEnterpriseWipe.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                this.startActivity(intentEnterpriseWipe);
                if (Constants.DEBUG_MODE_ENABLED) {
                    Log.d(TAG, "Started enterprise wipe");
                }
            }

            if (isRebootTriggered) {
                Preference.putString(this, Constants.PreferenceFlag.SHARED_PREF_REBOOT_STATUS,
                        Constants.OPERATION_VALUE_PROGRESS);
                try {
                    Thread.sleep(1000); //Allow to persist pref values.
                } catch (InterruptedException e) {
                    Log.e(TAG, "Wait interrupted.");
                }
                if (Constants.SYSTEM_APP_ENABLED) {
                    CommonUtils.callSystemApp(MessageSyncService.this, Constants.Operation.REBOOT, null, null);
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N
                        && (operationProcessor.getOperationManager() instanceof OperationManagerDeviceOwner
                        || operationProcessor.getOperationManager() instanceof OperationManagerCOSU)) {
                    DevicePolicyManager devicePolicyManager = (DevicePolicyManager)
                            getSystemService(DEVICE_POLICY_SERVICE);
                    if (devicePolicyManager != null) {
                        devicePolicyManager.reboot(AgentDeviceAdminReceiver.getComponentName(MessageSyncService.this));
                    }
                } else if (CommonUtils.hasPermission(MessageSyncService.this, Manifest.permission.REBOOT)) {
                    PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
                    pm.reboot(null);
                } else {
                    try {
                        Process proc = Runtime.getRuntime().exec(new String[]{"su", "-c", "reboot"});
                        proc.waitFor();
                    } catch (Exception ex) {
                        String msg = "Could not reboot.";
                        Log.e(TAG, msg, ex);
                        Preference.putString(MessageSyncService.this, Constants.PreferenceFlag.SHARED_PREF_REBOOT_STATUS,
                                Constants.OPERATION_VALUE_ERROR);
                        Preference.putString(MessageSyncService.this, Constants.PreferenceFlag.SHARED_PREF_REBOOT_RESULT,
                                msg + " " + ex.getMessage());
                    }
                }
            }

            if (isUpgradeTriggered) {
                String schedule = Preference.getString(this, Constants.PreferenceFlag.PREF_KEY_SCHEDULE);
                if (Constants.DEBUG_MODE_ENABLED) {
                    Log.d(TAG, "Firmware upgrade operation passed to system app");
                }
                CommonUtils.callSystemApp(this, Constants.Operation.UPGRADE_FIRMWARE, schedule, null);
            }

            boolean requireImmediateSyncing = false;
            if (result != null) {
                responseStatus = result.get(Constants.STATUS_KEY);
                response = result.get(Constants.RESPONSE);
                if (Constants.Status.SUCCESSFUL.equals(responseStatus) ||
                        Constants.Status.CREATED.equals(responseStatus)) {
                    Preference.putLong(this, Constants.PreferenceFlag.LAST_SERVER_CALL, CommonUtils.currentDate().getTime());
                    Intent intent = new Intent();
                    intent.setAction(Constants.SYNC_BROADCAST_ACTION);
                    sendBroadcastAsUser(intent, android.os.Process.myUserHandle());
                    if (response != null && !response.isEmpty()) {
                        if (Constants.DEBUG_MODE_ENABLED) {
                            Log.d(TAG, "Pending Operations List: " + response);
                        }
                        requireImmediateSyncing = performOperation(response);
                        Log.i(TAG, "performOperation requireImmediateSyncing " + requireImmediateSyncing);
                    }
                    if (Preference.getBoolean(this, Constants.TOKEN_EXPIRED)) {
                        NotificationManager mNotificationManager = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
                        if (mNotificationManager != null) {
                            mNotificationManager.cancel(Constants.TOKEN_EXPIRED, Constants.SIGN_IN_NOTIFICATION_ID);
                        }
                        Preference.removePreference(this, Constants.TOKEN_EXPIRED);
                        if (mServiceBound) {
                            try {
                                agentForegroundService.requestImmediateSync();
                            } catch (RemoteException e) {
                                Log.e(TAG, "Remote exception thrown for agentForegroundService.requestImmediateSync", e);
                            }
                        }
                    }
                } else if (Constants.Status.AUTHENTICATION_FAILED.equals(responseStatus) &&
                        org.wso2.iot.agent.proxy.utils.Constants.REFRESH_TOKEN_EXPIRED.equals(response)) {
                    int tokenFailureAttempts = Preference.getInt(this, Constants.TOKEN_FAILURE_ATTEMPTS);
                    if (tokenFailureAttempts > Constants.MAX_TOKEN_FAILURE_ATTEMPTS) {
                        Log.i(TAG, "Requesting credentials to obtain new token pair.");

                        if (mServiceBound) {
                            try {
                                agentForegroundService.stopAgentService();
                            } catch (RemoteException e) {
                                Log.e(TAG, "Remote exception thrown for agentForegroundService.stopAgentService", e);
                            }
                            unbindService(mServiceConnection);
                            mServiceBound = false;
                        }

                        Preference.putBoolean(this, Constants.TOKEN_EXPIRED, true);
                        Intent resultIntent = new Intent(this, AuthenticationActivity.class);
                        CommonUtils.displayNotification(this,
                                R.drawable.ic_error_outline_white_24dp,
                                this.getResources().getString(R.string.title_need_to_sign_in),
                                this.getResources().getString(R.string.msg_need_to_sign_in),
                                resultIntent,
                                Constants.TOKEN_EXPIRED,
                                Constants.SIGN_IN_NOTIFICATION_ID);
                        Preference.removePreference(this, Constants.TOKEN_FAILURE_ATTEMPTS);
                    } else {
                        Preference.putInt(this, Constants.TOKEN_FAILURE_ATTEMPTS, ++tokenFailureAttempts);
                    }
                }
            }

            finishSync(requireImmediateSyncing);
        }
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}



