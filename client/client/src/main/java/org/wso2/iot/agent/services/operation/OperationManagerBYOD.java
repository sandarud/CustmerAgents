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

import android.app.AlarmManager;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.admin.DevicePolicyManager;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.util.Log;

import androidx.annotation.RequiresApi;
import androidx.core.app.NotificationCompat;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.gson.Gson;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.wso2.iot.agent.AndroidAgentException;
import org.wso2.iot.agent.R;
import org.wso2.iot.agent.activities.BackgroundActivity;
import org.wso2.iot.agent.beans.AppRestriction;
import org.wso2.iot.agent.beans.CertList;
import org.wso2.iot.agent.beans.ComplianceFeature;
import org.wso2.iot.agent.beans.DeviceAppInfo;
import org.wso2.iot.agent.beans.GeofenceData;
import org.wso2.iot.agent.beans.GeofenceList;
import org.wso2.iot.agent.beans.Notification;
import org.wso2.iot.agent.beans.Operation;
import org.wso2.iot.agent.beans.SSLCertificate;
import org.wso2.iot.agent.services.AppLockService;
import org.wso2.iot.agent.services.NotificationService;
import org.wso2.iot.agent.utils.CommonUtils;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.FileUploadCancelReceiver;
import org.wso2.iot.agent.utils.FileUploadReceiver;
import org.wso2.iot.agent.utils.Preference;

import java.io.File;
import java.io.IOException;
import java.security.KeyStore;
import java.security.KeyStoreException;
import java.security.NoSuchAlgorithmException;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Enumeration;
import java.util.List;

public class OperationManagerBYOD extends OperationManager {

    private static final String TAG = OperationManagerBYOD.class.getSimpleName();
    private final NotificationService notificationService;
    private static final String STATUS = "status";

    OperationManagerBYOD(Context context) {
        super(context);
        notificationService = super.getNotificationService();
    }

    @Override
    public void uploadFile(Operation operation) {
        operation.setStatus(Constants.OPERATION_VALUE_PROGRESS);
        try {
            JSONObject inputData =
                    new JSONObject(operation.getPayLoad().toString());
            final String fileURL = inputData.getString(Constants.FileTransfer.FILE_LOCATION);
            File selectedFile = new File(fileURL);
            if (selectedFile.exists()) {
                Context context = getContext();
                Intent uploadIntent = new Intent(context, FileUploadReceiver.class);
                uploadIntent.putExtra(Constants.FileTransfer.intent_extra_operation_object, operation);

                if (Constants.REQUIRE_CONSENT_FOR_FILE_UPLOAD) {
                    NotificationManager manager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
                    if (manager != null) {
                        PendingIntent requestPermission = PendingIntent.getBroadcast(context, 0, uploadIntent,
                                PendingIntent.FLAG_CANCEL_CURRENT);

                        Intent cancelIntent = new Intent(context, FileUploadCancelReceiver.class);
                        cancelIntent.putExtra(Constants.FileTransfer.intent_extra_operation_object, operation);

                        PendingIntent cancel = PendingIntent.getBroadcast(context, 0, cancelIntent,
                                PendingIntent.FLAG_CANCEL_CURRENT);
                        NotificationCompat.Builder mBuilder = new NotificationCompat.Builder(context,
                                Constants.NOTIFICATION_CHANNEL_ID);
                        mBuilder.setSmallIcon(android.R.drawable.ic_menu_upload)
                                .setContentTitle(selectedFile.getName() + getContextResources().getString(R.
                                        string.NOTIFICATION_TITLE))
                                .setTicker(getContextResources().getString(R.
                                        string.NOTIFICATION_TICKER))
                                .setAutoCancel(true)
                                .addAction(android.R.drawable.ic_menu_upload, getContextResources().getString(R.
                                        string.NOTIFICATION_ALLOW), requestPermission)
                                .addAction(android.R.drawable.ic_menu_close_clear_cancel, getContextResources().
                                        getString(R.string.NOTIFICATION_CANCEL), cancel);
                        manager.notify(operation.getId(), mBuilder.build());
                    } else {
                        String response = "Notification manager unavailable";
                        Log.e(TAG, response);
                        operation.setStatus(Constants.OPERATION_VALUE_ERROR);
                        operation.setOperationResponse(response);
                        setResponse(operation);
                    }
                } else {
                    context.sendBroadcast(uploadIntent);
                }
            } else {
                operation.setStatus(Constants.OPERATION_VALUE_ERROR);
                operation.setOperationResponse("Requested file does not exists in device.");
                setResponse(operation);
            }
        } catch (JSONException e) {
            operation.setStatus(Constants.OPERATION_VALUE_ERROR);
            operation.setOperationResponse("Error in operation payload");
            setResponse(operation);
        }
    }

    @Override
    public void enableBackupService(Operation operation) {
        operation.setStatus(Constants.OPERATION_VALUE_ERROR);
        operation.setOperationResponse("Operation not supported.");
        getResultBuilder().build(operation);
        Log.w(TAG, "Operation " + operation.getCode() + " not supported.");
    }

    @Override public void disAllowConfigureLocation(Operation operation) throws AndroidAgentException {
        Log.w(TAG, "disAllowConfigureLocation restriction not supported for BYOD");
    }

    @Override public void disallowAirplaneMode(Operation operation) throws AndroidAgentException {
        Log.w(TAG, "disallowAirplaneMode restriction not supported for BYOD");
    }

    @Override public void disallowMobileDataOff(Operation operation) throws AndroidAgentException {
        Log.w(TAG, "disallowAirplaneMode restriction not supported for BYOD");
    }

    public void displayNotification(Operation operation) throws AndroidAgentException {
        try {
            operation.setStatus(Constants.OPERATION_VALUE_PROGRESS);
            operation.setOperationResponse(notificationService.buildResponse(Notification.Status.RECEIVED));
            getResultBuilder().build(operation);
            JSONObject inputData = new JSONObject(operation.getPayLoad().toString());
            String messageTitle = inputData.getString(Constants.INTENT_EXTRA_MESSAGE_TITLE);
            String messageText = inputData.getString(Constants.INTENT_EXTRA_MESSAGE_TEXT);

            if (messageTitle != null && !messageTitle.isEmpty() &&
                    messageText != null && !messageText.isEmpty()) {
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

    @Override
    public void clearPassword(Operation operation) {
        operation.setStatus(Constants.OPERATION_VALUE_ERROR);
        operation.setOperationResponse("Operation not supported.");
        getResultBuilder().build(operation);
        Log.w(TAG, "Operation " + operation.getCode() + " not supported.");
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
    private void installApplication(JSONObject data, org.wso2.iot.agent.beans.Operation operation)
            throws AndroidAgentException {
        String appUrl;
        String type;
        String name;
        String operationType;
        String schedule = null;

        try {
            if (!data.isNull(Constants.EXTRA_TYPE)) {
                type = data.getString(Constants.EXTRA_TYPE);

                if (type.equalsIgnoreCase(Constants.INTENT_EXTRA_ENTERPRISE)) {
                    appUrl = data.getString(Constants.EXTRA_URL);
                    if (data.has(Constants.EXTRA_SCHEDULE)) {
                        schedule = data.getString(Constants.EXTRA_SCHEDULE);
                    }
                    operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
                    getResultBuilder().build(operation);
                    String packageName = null;
                    if (data.has(Constants.APP_IDENTIFIER)) {
                        packageName = data.getString(Constants.APP_IDENTIFIER);
                    }
                    getApplicationManager().installApp(appUrl, schedule, operation, packageName);
                } else if (type.equalsIgnoreCase(Constants.INTENT_EXTRA_PUBLIC)) {
                    appUrl = data.getString(Constants.APP_IDENTIFIER);
                    operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
                    getResultBuilder().build(operation);
                    Preference.putInt(getContext(), Constants.PreferenceFlag.APP_INSTALL_OPERATION_ID,
                            operation.getId());
                    Preference.putString(getContext(), Constants.PreferenceFlag.APP_INSTALL_CODE,
                            operation.getCode());
                    triggerGooglePlayApp(operation.getId(), appUrl);
                } else if (type.equalsIgnoreCase(Constants.WEB_APP) || type.equalsIgnoreCase(Constants.WEB_CLIP) ){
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
    public void setSystemUpdatePolicy(Operation operation) {
        operation.setStatus(Constants.OPERATION_VALUE_ERROR);
        operation.setOperationResponse("Operation not supported.");
        getResultBuilder().build(operation);
        Log.w(TAG, "Operation " + operation.getCode() + " not supported.");
    }

    @Override
    public void encryptStorage(Operation operation) throws AndroidAgentException {
        boolean doEncrypt = operation.isEnabled();
        JSONObject result = new JSONObject();

        if (doEncrypt &&
                getDevicePolicyManager().getStorageEncryptionStatus() != DevicePolicyManager.ENCRYPTION_STATUS_UNSUPPORTED &&
                (getDevicePolicyManager().getStorageEncryptionStatus() == DevicePolicyManager.ENCRYPTION_STATUS_INACTIVE)) {

            getDevicePolicyManager().setStorageEncryption(getCdmDeviceAdmin(), true);
            Intent intent = new Intent(DevicePolicyManager.ACTION_START_ENCRYPTION);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            getContext().startActivity(intent);

        } else if (!doEncrypt &&
                getDevicePolicyManager().getStorageEncryptionStatus() != DevicePolicyManager.ENCRYPTION_STATUS_UNSUPPORTED &&
                (getDevicePolicyManager().getStorageEncryptionStatus() == DevicePolicyManager.ENCRYPTION_STATUS_ACTIVE ||
                        getDevicePolicyManager().getStorageEncryptionStatus() == DevicePolicyManager.ENCRYPTION_STATUS_ACTIVATING)) {

            getDevicePolicyManager().setStorageEncryption(getCdmDeviceAdmin(), false);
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

    @Override
    public void changeLockCode(Operation operation) {
        operation.setStatus(Constants.OPERATION_VALUE_ERROR);
        operation.setOperationResponse("Operation not supported.");
        getResultBuilder().build(operation);
        Log.w(TAG, "Operation " + operation.getCode() + " not supported.");
    }

    @Override
    public void enterpriseWipe(Operation operation) {
        operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
        getResultBuilder().build(operation);
    }

    @Override
    public void blacklistApps(Operation operation) throws AndroidAgentException {
        ArrayList<DeviceAppInfo> apps = new ArrayList<>(getApplicationManager().getInstalledApps().values());
        JSONArray appList = new JSONArray();
        JSONArray blacklistApps = new JSONArray();
        String identity;
        try {
            JSONObject resultApp = new JSONObject(operation.getPayLoad().toString());
            if (!resultApp.isNull(Constants.APP_IDENTIFIER)) {
                blacklistApps = resultApp.getJSONArray(Constants.APP_IDENTIFIER);
            }

        } catch (JSONException e) {
            operation.setStatus(Constants.OPERATION_VALUE_ERROR);
            operation.setOperationResponse("Error in parsing APP_BLACKLIST payload.");
            getResultBuilder().build(operation);
            throw new AndroidAgentException("Invalid JSON format.", e);
        }
        for (int i = 0; i < blacklistApps.length(); i++) {
            try {
                identity = blacklistApps.getString(i);
                for (DeviceAppInfo app : apps) {
                    JSONObject result = new JSONObject();

                    result.put(Constants.INTENT_EXTRA_NAME, app.getAppname());
                    result.put(Constants.INTENT_EXTRA_PACKAGE,
                            app.getPackagename());
                    if (identity.trim().equals(app.getPackagename())) {
                        result.put(Constants.INTENT_EXTRA_NOT_VIOLATED, false);
                        result.put(Constants.INTENT_EXTRA_PACKAGE,
                                app.getPackagename());
                    } else {
                        result.put(Constants.INTENT_EXTRA_NOT_VIOLATED, true);
                    }
                    appList.put(result);
                }
            } catch (JSONException e) {
                operation.setStatus(Constants.OPERATION_VALUE_ERROR);
                operation.setOperationResponse("Error in parsing APP_BLACKLIST payload.");
                getResultBuilder().build(operation);
                throw new AndroidAgentException("Invalid JSON format.", e);
            }
        }
        operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
        operation.setPayLoad(appList.toString());
        getResultBuilder().build(operation);

        if (Constants.DEBUG_MODE_ENABLED) {
            Log.d(TAG, "Marked blacklist app");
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
    public void hideApp(Operation operation) {
        operation.setStatus(Constants.OPERATION_VALUE_ERROR);
        operation.setOperationResponse("Operation not supported.");
        getResultBuilder().build(operation);
        Log.w(TAG, "Operation " + operation.getCode() + " not supported.");
    }

    @Override
    public void unhideApp(Operation operation) {
        operation.setStatus(Constants.OPERATION_VALUE_ERROR);
        operation.setOperationResponse("Operation not supported.");
        getResultBuilder().build(operation);
        Log.w(TAG, "Operation " + operation.getCode() + " not supported.");
    }

    @Override
    public void blockUninstallByPackageName(Operation operation) {
        operation.setStatus(Constants.OPERATION_VALUE_ERROR);
        operation.setOperationResponse("Operation not supported.");
        getResultBuilder().build(operation);
        Log.w(TAG, "Operation " + operation.getCode() + " not supported.");
    }

    @Override
    public void setProfileName(Operation operation) {
        operation.setStatus(Constants.OPERATION_VALUE_ERROR);
        operation.setOperationResponse("Operation not supported.");
        getResultBuilder().build(operation);
        Log.w(TAG, "Operation " + operation.getCode() + " not supported.");
    }

    @Override
    public void handleOwnersRestriction(Operation operation) {
        operation.setStatus(Constants.OPERATION_VALUE_ERROR);
        operation.setOperationResponse("Operation not supported.");
        getResultBuilder().build(operation);
        Log.w(TAG, "Operation " + operation.getCode() + " not supported.");
    }

    @Override
    public void handleDeviceOwnerRestriction(Operation operation) {
        operation.setStatus(Constants.OPERATION_VALUE_ERROR);
        operation.setOperationResponse("Operation not supported.");
        getResultBuilder().build(operation);
        Log.w(TAG, "Operation " + operation.getCode() + " not supported.");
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
            operation.setStatus(Constants.OPERATION_VALUE_ERROR);
            operation.setOperationResponse("System service not installed/activated.");
            getResultBuilder().build(operation);
        }
    }

    @Override
    public void restrictAccessToApplications(Operation operation) throws AndroidAgentException {
        AppRestriction appRestriction = CommonUtils.getAppRestrictionTypeAndList(operation, getResultBuilder(), getContextResources());
        String ownershipType = Preference.getString(getContext(), Constants.DEVICE_TYPE);

        if (Constants.AppRestriction.WHITE_LIST.equals(appRestriction.getRestrictionType())) {
            //Persisting white-listed app list.
            JSONArray whiteListApps = new JSONArray();
            List<String> appList = appRestriction.getRestrictedList();
            for (Object appObj : appList) {
                JSONObject app = new JSONObject();
                try {
                    app.put(Constants.AppRestriction.PACKAGE_NAME, appObj.toString());
                    app.put(Constants.AppRestriction.RESTRICTION_TYPE, Constants.AppRestriction.WHITE_LIST);
                    whiteListApps.put(app);
                } catch (JSONException e) {
                    operation.setStatus(Constants.OPERATION_VALUE_ERROR);
                    operation.setOperationResponse("Error in parsing app white-list payload.");
                    getResultBuilder().build(operation);
                    throw new AndroidAgentException("Invalid JSON format for app white-list bundle.", e);
                }
            }
            if (Constants.OWNERSHIP_COPE.equals(ownershipType)) {
                //Removing existing non-white-listed apps.
                List<String> installedAppPackages = CommonUtils.getInstalledAppPackages(getContext());
                List<String> toBeHideApps = new ArrayList<>(installedAppPackages);
                toBeHideApps.removeAll(appList);
                for (String packageName : toBeHideApps) {
                    CommonUtils.callSystemApp(getContext(), operation.getCode(), "false", packageName);
                }
            }
            Preference.putString(getContext(),
                    Constants.AppRestriction.WHITE_LIST_APPS, whiteListApps.toString());

        } else if (Constants.AppRestriction.BLACK_LIST.equals(appRestriction.getRestrictionType())) {
            if (Constants.OWNERSHIP_BYOD.equals(ownershipType)) {
                Intent restrictionIntent = new Intent(getContext(), AppLockService.class);
                restrictionIntent.setAction(Constants.APP_LOCK_SERVICE);
                restrictionIntent.putStringArrayListExtra(Constants.AppRestriction.APP_LIST,
                        (ArrayList<String>) appRestriction.getRestrictedList());
                PendingIntent pendingIntent = PendingIntent.getService(getContext(), 0,
                        restrictionIntent, PendingIntent.FLAG_UPDATE_CURRENT);
                AlarmManager alarmManager = (AlarmManager) getContext().getSystemService(Context.ALARM_SERVICE);
                Calendar calendar = Calendar.getInstance();
                calendar.setTimeInMillis(System.currentTimeMillis());
                calendar.add(Calendar.SECOND, 1); // First time
                if (alarmManager != null) {
                    alarmManager.setRepeating(AlarmManager.RTC_WAKEUP, calendar.getTimeInMillis(),
                            Constants.APP_MONITOR_FREQUENCY, pendingIntent);
                }
                getContext().startService(restrictionIntent);
            } else if (Constants.OWNERSHIP_COPE.equals(ownershipType)) {
                for (String packageName : appRestriction.getRestrictedList()) {
                    CommonUtils.callSystemApp(getContext(), operation.getCode(), "false", packageName);
                }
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
    public void setRuntimePermissionPolicy(Operation operation) {
        operation.setStatus(Constants.OPERATION_VALUE_ERROR);
        operation.setOperationResponse("Operation not supported.");
        getResultBuilder().build(operation);
        Log.w(TAG, "Operation " + operation.getCode() + " not supported.");
    }

    @Override
    public void setStatusBarDisabled(Operation operation) {
        operation.setStatus(Constants.OPERATION_VALUE_ERROR);
        operation.setOperationResponse("Operation not supported.");
        getResultBuilder().build(operation);
        Log.w(TAG, "Operation " + operation.getCode() + " not supported.");
    }

    @Override
    public void setScreenCaptureDisabled(Operation operation) {
        operation.setStatus(Constants.OPERATION_VALUE_ERROR);
        operation.setOperationResponse("Operation not supported.");
        getResultBuilder().build(operation);
        Log.w(TAG, "Operation " + operation.getCode() + " not supported.");
    }

    @Override
    public void setAutoTimeRequired(Operation operation) {
        operation.setStatus(Constants.OPERATION_VALUE_ERROR);
        operation.setOperationResponse("Operation not supported.");
        getResultBuilder().build(operation);
        Log.w(TAG, "Operation " + operation.getCode() + " not supported.");
    }

    @Override
    public void configureCOSUProfile(Operation operation) {
        operation.setStatus(Constants.OPERATION_VALUE_ERROR);
        operation.setOperationResponse("Operation not supported.");
        getResultBuilder().build(operation);
        Log.w(TAG, "Operation " + operation.getCode() + " not supported.");
    }

    @Override
    public void setRecommendedGlobalProxy(Operation operation) {
        operation.setStatus(Constants.OPERATION_VALUE_ERROR);
        operation.setOperationResponse("Operation not supported.");
        getResultBuilder().build(operation);
        Log.w(TAG, "Operation " + operation.getCode() + " not supported.");
    }

    @Override
    public void setApplicationRestriction(Operation operation) {
        Log.w(TAG, "App restrictions not supported for BYOD");
    }

    @Override
    public ComplianceFeature checkWorkProfilePolicy(Operation operation, ComplianceFeature policy) {
        policy.setCompliance(true);
        return policy;
    }

    @Override
    public ComplianceFeature checkRuntimePermissionPolicy(Operation operation, ComplianceFeature policy) {
        policy.setCompliance(true);
        return policy;
    }

    @Override
    public void configureVPN(org.wso2.iot.agent.beans.Operation operation) throws AndroidAgentException {
        super.configureVPN(operation);
        Log.w(TAG, "setAlwaysOnVpnPackage is not supported for BYOD");
    }

    /**
     * Install ssl certificates on BYOD enrollments
     *
     * @param operation - Operation object
     */
    @Override
    public void installCertificate(Operation operation) {
        if (operation.getPayLoad() != null) {
            Context context = getContext();
            String payload = (String) operation.getPayLoad();
            ObjectMapper mapper = new ObjectMapper();
            ArrayList<SSLCertificate> certificates;
            try {
                certificates = mapper.readValue(payload, new TypeReference<ArrayList<SSLCertificate>>() {
                });
            } catch (IOException e) {
                Log.e(TAG, "Cannot parse JSON payload to Java list", e);
                return;
            }
            if (certificates != null && !certificates.isEmpty()) {
                CertList sslCertificates = new CertList();
                sslCertificates.setCertList(certificates);
                Intent intent = new Intent(context, BackgroundActivity.class);
                intent.putExtra(Constants.OPERATION_ID, operation.getId());
                intent.putExtra(Constants.Operation.CERT_LIST, sslCertificates);
                CommonUtils.displayNotification(context,
                                                R.drawable.data_encryption_96,
                                                context.getResources().getString(R.string.title_cert_install_request),
                                                context.getResources().getString(R.string.msg_cert_install_request),
                                                intent,
                                                Constants.CERT_INSTALL_NOTIFICATION_TAG,
                                                operation.getId());
                operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
                operation.setOperationResponse("Install Cert Operation Successful");
                getResultBuilder().build(operation);
            } else {
                Log.w(TAG, "Certificate payload is null or empty");
                operation.setStatus(Constants.OPERATION_VALUE_ERROR);
                operation.setOperationResponse("Install Cert Operation Failed");
                getResultBuilder().build(operation);
            }
        }
    }

    /**
     * Check availability of the pre installed ssl cert in the device
     * Works of all enrollment types other than BYOD
     *
     * @param operation operation object of the monitoring operation
     * @param policy    policy object of the regarding operation
     * @return @{@link ComplianceFeature} object which fills the compliance state of the policy
     * @throws AndroidAgentException when failed to execute
     */
    @Override
    public ComplianceFeature checkCertPolicy(Operation operation, ComplianceFeature policy)
            throws AndroidAgentException {

        String payload = (String) operation.getPayLoad();
        ObjectMapper mapper = new ObjectMapper();
        List<SSLCertificate> certificates;
        try {
            certificates = mapper.readValue(payload, new TypeReference<List<SSLCertificate>>() {
            });
        } catch (IOException e) {
            Log.e(TAG, "Cannot parse JSON payload to Java list", e);
            policy.setCompliance(false);
            return policy;
        }
        boolean[] certStatus = new boolean[certificates.size()];
        try {
            KeyStore ks = KeyStore.getInstance("AndroidCAStore");
            if (ks != null) {
                ks.load(null, null);
                int index = -1;
                outer:
                for (SSLCertificate certificate : certificates) {
                    index++;
                    Enumeration aliases = ks.aliases();
                    while (aliases.hasMoreElements()) {
                        String alias = (String) aliases.nextElement();
                        X509Certificate cert = (X509Certificate) ks.getCertificate(alias);
                        if (cert.getIssuerDN().getName().trim().contains(certificate.getSubjectDn().trim())) {
                            certStatus[index] = true;
                            continue outer;
                        }
                    }
                }
            }

            for (boolean isInstalled : certStatus) {
                if (!isInstalled) {
                    policy.setCompliance(false);
                    return policy;
                }
            }
            policy.setCompliance(true);
            return policy;
        } catch (IOException e) {
            Log.e(TAG, "Unable to load android KeyStore", e);
            throw new AndroidAgentException("Loading keystore failed");
        } catch (KeyStoreException e) {
            Log.e(TAG, "Couldn't instantiate the android KeyStore", e);
            throw new AndroidAgentException("Instantiating keystore failed");
        } catch (NoSuchAlgorithmException e) {
            Log.e(TAG, "Algorithm used to check the integrity of the keystore cannot be found", e);
            throw new AndroidAgentException("Algorithm not found", e);
        } catch (java.security.cert.CertificateException e) {
            Log.e(TAG, "Any of the certificates in the keystore could not be loaded", e);
            throw new AndroidAgentException("Cert Load Failed", e);
        }
    }

    @Override
    @SuppressWarnings("unchecked")
    public void addGeoFences(Operation operation) {
        //TODO extraction geofence payload from operation


        JSONObject geoFence = null;
        //todo change extraction method with the changed payload
        try {
            List<GeofenceData> geoFenceDataList = new ArrayList<>();
            if (operation.getPayLoad() != null) {
                geoFence = new JSONObject(operation.getPayLoad().toString());
                if (Constants.DEBUG_MODE_ENABLED) {
                    Log.d(TAG, "Geo Fence Payload : " + geoFence.toString());
                }
                GeofenceData geofenceData = new GeofenceData();
                geofenceData.setFenceId(geoFence.getInt(Constants.GeoFence.FENCE_ID));
                geofenceData.setRadius((float) geoFence.getDouble(Constants.GeoFence.RADIUS));
                geofenceData.setLatitude(geoFence.getDouble(Constants.GeoFence.LATITUDE));
                geofenceData.setLongitude(geoFence.getDouble(Constants.GeoFence.LONGITUDE));
                geofenceData.setName(geoFence.getString(Constants.GeoFence.FENCE_NAME));
                geofenceData.setExpirationInMillis(-1); //TODO discuss
                geoFenceDataList.add(geofenceData);
                Preference.putString(getContext(), "FENCE_DATA", geoFence.toString());
				/*if (fenceList != null && fenceList.length() > 0) {
					for (int i = 0; i < fenceList.length(); i++) {
						JSONObject geoFence = fenceList.getJSONObject(i);

					}

					return operation;
				} else {
					String msg = "Geo fence data is empty or null";
					Log.d(TAG, msg);
					operation.setStatus(Constants.OPERATION_VALUE_ERROR);
					throw new AndroidAgentException(msg);
				}*/
                GeofenceList geoFenceList = new GeofenceList();
                geoFenceList.setFenceList(geoFenceDataList);
                Context context = getContext();
                Intent intent = new Intent(context, BackgroundActivity.class);
                intent.putExtra(Constants.OPERATION_ID, operation.getId());
                intent.putExtra(Constants.GeoFence.GEOFENCE_LIST, geoFenceList);
                CommonUtils.displayNotification(context,
                                                R.drawable.data_encryption_96,
                                                context.getResources().getString(R.string.title_geofence_request),
                                                context.getResources().getString(R.string.msg_geofence_request),
                                                intent,
                                                Constants.GeoFence.GEOFENCE_NOTIFICATION_TAG,
                                                100); //TODO change to operation code
            /*operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
            operation.setOperationResponse("Install Cert Operation Successful");
            getResultBuilder().build(operation);*/

            }
        } catch (JSONException e) {
            Log.e(TAG, "Geo Fence operation payload parse failed " + geoFence, e);
            operation.setStatus(Constants.OPERATION_VALUE_ERROR);

        }
    }
}
