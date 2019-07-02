/*
 * Copyright (c) 2018, WSO2 Inc. (http://www.wso2.org) All Rights Reserved.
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

package org.wso2.iot.agent.services;

import android.app.AlertDialog;
import android.app.Service;
import android.content.DialogInterface;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import androidx.annotation.NonNull;
import android.text.TextUtils;
import android.util.Log;
import android.widget.Toast;

import com.google.android.gms.tasks.OnFailureListener;
import com.google.android.gms.tasks.OnSuccessListener;
import com.google.firebase.iid.FirebaseInstanceId;
import com.google.firebase.iid.InstanceIdResult;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.wso2.iot.agent.AndroidAgentException;
import org.wso2.iot.agent.EnableDeviceAdminActivity;
import org.wso2.iot.agent.R;
import org.wso2.iot.agent.api.DeviceState;
import org.wso2.iot.agent.beans.ServerConfig;
import org.wso2.iot.agent.beans.Tenant;
import org.wso2.iot.agent.events.EventRegistry;
import org.wso2.iot.agent.proxy.interfaces.APIResultCallBack;
import org.wso2.iot.agent.proxy.interfaces.AuthenticationCallback;
import org.wso2.iot.agent.services.authentication.AuthenticationService;
import org.wso2.iot.agent.services.authentication.AuthenticationServiceFactory;
import org.wso2.iot.agent.services.location.LocationService;
import org.wso2.iot.agent.utils.CommonUtils;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;
import org.wso2.iot.agent.utils.Response;

import java.util.Map;

/**
 * This service handles the auto-enrollment of the device when using Mutual SSL authentication in COPE mode.
 * For this service to function properly, all the Mutual SSL related configurations should be properly performed.
 * Please refer product documentation for more information on Auto Enrollment process.
 */
public class EnrollmentService extends Service implements APIResultCallBack, AuthenticationCallback {
    private static final String TAG = EnrollmentService.class.getSimpleName();
    private DeviceInfoPayload deviceInfoBuilder;

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        Toast.makeText(this, "Background enrollment started", Toast.LENGTH_LONG).show();
        DeviceState state = new DeviceState(this);
        Response deviceCompatibility = state.evaluateCompatibility();
        if (!deviceCompatibility.getCode()) {
            handleError(getResources().getString(deviceCompatibility.getDescriptionResourceID()));
        }

        //noinspection ConstantConditions
        if (Constants.DEFAULT_HOST != null) {
            //noinspection ConstantConditions
            if (org.wso2.iot.agent.proxy.utils.Constants.Authenticator.MUTUAL_SSL_AUTHENTICATOR.equals(
                    org.wso2.iot.agent.proxy.utils.Constants.Authenticator.AUTHENTICATOR_IN_USE)) {
                startEnrollment();
            } else {
                Bundle bundle = intent.getExtras();
                String username = null;
                String password = null;
                String tenantDomain = null;
                String accessToken = null;
                if (bundle != null) {
                    username = bundle.getString("ENTGRA_USERNAME");
                    password = bundle.getString("ENTGRA_PASSWORD");
                    tenantDomain = bundle.getString("ENTGRA_TENANT_DOMAIN");
                    accessToken = bundle.getString(Constants.PROVISIONING_TOKEN);
                }
                if (accessToken != null && !accessToken.isEmpty()) {
                    startEnrollment(accessToken);
                } else if (tenantDomain == null) {
                    startEnrollment(username, password, null);
                } else {
                    Tenant t = new Tenant();
                    t.setTenantDomain(tenantDomain);
                    startEnrollment(username, password, t);
                }
            }
        } else {
            String msg = "Auto enrollment failed, default host is not set.";
            Log.e(TAG, msg);
            handleError(msg);
        }
        return START_STICKY;
    }

    private void startEnrollment() {
        Log.i(TAG, "EMM auto enrollment initiated using certificate.");
        AuthenticationService authenticationService =
                AuthenticationServiceFactory.getAuthenticationService();
        doAuthenticate(authenticationService);
    }

    private void startEnrollment(String username, String password, Tenant tenant) {
        Log.i(TAG, "EMM auto enrollment initiated using username/password.");
        AuthenticationService authenticationService =
                AuthenticationServiceFactory.getAuthenticationService(this, username, password, tenant);
        doAuthenticate(authenticationService);

    }

    private void startEnrollment(String accessToken) {
        Log.i(TAG, "EMM auto enrollment initiated using access token.");
        AuthenticationService authenticationService =
                AuthenticationServiceFactory.getAuthenticationService(this, accessToken);
        doAuthenticate(authenticationService);
    }

    private void doAuthenticate(AuthenticationService authenticationService) {
        if (CommonUtils.isNetworkAvailable(this)) {
            CommonUtils.saveHostDetails(this, Constants.DEFAULT_HOST);

            //Setting default ownership to COPE
            Preference.putString(this, Constants.DEVICE_TYPE, Constants.OWNERSHIP_COPE);
            authenticationService.doAuthenticate(this);
        } else {
            String msg = "Auto enrollment failed due to network issues.";
            Log.e(TAG, msg);
            handleError(msg);
        }
    }

    @Override
    public void onReceiveAPIResult(Map<String, String> result, int requestCode) {
        if (requestCode == Constants.CONFIGURATION_REQUEST_CODE) {
            Log.i(TAG, "EMM auto enrollment, configuration response received.");
            manipulateConfigurationResponse(result);
        } else if (Constants.REGISTER_REQUEST_CODE == requestCode) {
            Log.i(TAG, "EMM auto enrollment, registration response received.");
            String responseStatus;
            if (result != null) {
                responseStatus = result.get(Constants.STATUS);
                Preference.putString(this, Constants.PreferenceFlag.REG_ID, CommonUtils.getAndroidId(this));
                if (Constants.Status.SUCCESSFUL.equals(responseStatus) || Constants.Status.CREATED.equals(responseStatus)) {
                    Log.i(TAG, "EMM auto enrollment, registration successful.");
                    if (Constants.NOTIFIER_FCM.equals(Preference.getString(this, Constants.PreferenceFlag.NOTIFIER_TYPE))) {
                        registerFCM();
                    } else {
                        finishEnrollment();
                    }
                } else {
                    String msg = "Auto enrollment failed, server is not available.";
                    Log.e(TAG, msg);
                    handleError(msg);
                }
            } else {
                String msg = "Auto enrollment failed, server failed to respond to the enrollment request.";
                Log.e(TAG, msg);
                handleError(msg);
            }
        } else if (requestCode == Constants.FCM_REGISTRATION_ID_SEND_CODE && result != null) {
            String status = result.get(Constants.STATUS_KEY);
            Log.i(TAG, "EMM auto enrollment, enrollment update response received.");
            if (!(Constants.Status.SUCCESSFUL.equals(status) || Constants.Status.ACCEPT.equals(status))) {
                String msg = "Auto enrollment failed, server failed to respond to the enrollment request.";
                Log.e(TAG, msg);
                handleError(msg);
            } else {
                finishEnrollment();
            }
        }
    }

    private void finishEnrollment() {
        Log.i(TAG, "EMM auto enrollment, finishing enrollment process.");
        String registrationId = Preference.getString(this, Constants.PreferenceFlag.REG_ID);
        if (registrationId == null || !registrationId.isEmpty()) {
            registrationId = CommonUtils.getAndroidId(this);
            Preference.putString(this, Constants.PreferenceFlag.REG_ID, registrationId);
        }
        Preference.putBoolean(this, Constants.PreferenceFlag.REGISTERED, true);
        if (!CommonUtils.isDeviceAdminActive(this)) {
            startDeviceAdminPrompt();
        }
        if (CommonUtils.isServiceNotRunning(this, LocationService.class)){
            Intent serviceIntent = new Intent(this, LocationService.class);
            this.startService(serviceIntent);
        }
        startEvents();
        startPolling();
        notifyListeners(Constants.AGENT_ENROLLMENT_SUCCESS_ACTION);
        stopSelf();
    }

    /**
     * Start device admin activation request.
     */
    private void startDeviceAdminPrompt() {
        if (Constants.SKIP_DEVICE_ADMIN) {
            Log.w(TAG, "Device admin functionalities are disabled.");
            return;
        }
        Intent intent = new Intent(EnrollmentService.this, EnableDeviceAdminActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(intent);
    }

    private void startEvents() {
        if(!EventRegistry.eventListeningStarted) {
            Log.i(TAG, "EMM auto enrollment, initiating events.");
            EventRegistry registerEvent = new EventRegistry(this);
            registerEvent.register();
        }
    }

    /**
     * Starts server polling task.
     */
    private void startPolling() {
        Log.i(TAG, "Entgra IoT Agent auto enrollment, initiating task.");
        Intent intent = new Intent(this, AgentForegroundService.class);
        intent.setAction(Constants.AGENT_FOREGROUND_START_ACTION);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(intent);
        } else {
            startService(intent);
        }
    }

    @Override
    public void onAuthenticated(boolean authenticated, int requestCode) {
        Log.i(TAG, "EMM auto enrollment, authentication result received.");
        if (requestCode == Constants.AUTHENTICATION_REQUEST_CODE) {
            if (authenticated) {
                Log.i(TAG, "EMM auto enrollment, authentication successful.");
                getConfigurationsFromServer();
            } else {
                String msg = "EMM auto enrollment authentication failed, " +
                        "please check your certificates/credentials and try again.";
                Log.e(TAG, msg);
                handleError(msg);
            }
        }
    }

    private void getConfigurationsFromServer() {
        String ipSaved = Constants.DEFAULT_HOST;
        String prefIP = Preference.getString(this.getApplicationContext(), Constants.PreferenceFlag.IP);
        if (prefIP != null) {
            ipSaved = prefIP;
        }

        if (!ipSaved.isEmpty()) {
            Log.i(TAG, "EMM auto enrollment, retrieving configurations from server.");
            ServerConfig utils = new ServerConfig();
            utils.setServerIP(ipSaved);
            CommonUtils.callSecuredAPI(EnrollmentService.this,
                                       utils.getAPIServerURL(this) + Constants.CONFIGURATION_ENDPOINT,
                                       org.wso2.iot.agent.proxy.utils.Constants.HTTP_METHODS.GET, null, EnrollmentService.this,
                                       Constants.CONFIGURATION_REQUEST_CODE
            );
        } else {
            Log.e(TAG, "There is no valid IP to contact the server");
        }
    }

    /**
     * Manipulates the Configuration response received from server.
     *
     * @param result the result of the configuration request
     */
    private void manipulateConfigurationResponse(Map<String, String> result) {
        String responseStatus;
        if (result != null) {
            responseStatus = result.get(Constants.STATUS);
            if (Constants.Status.SUCCESSFUL.equals(responseStatus)) {
                String configurationResponse = result.get(Constants.RESPONSE);

                if (configurationResponse != null) {
                    try {
                        JSONObject config = new JSONObject(configurationResponse);
                        if (!config.isNull(Constants.PreferenceFlag.SHARED_PREF_CONFIGURATION)) {
                            JSONArray configList = new JSONArray(config.getString(Constants.PreferenceFlag.SHARED_PREF_CONFIGURATION));
                            for (int i = 0; i < configList.length(); i++) {
                                JSONObject param = new JSONObject(configList.get(i).toString());
                                if(param.getString(Constants.PreferenceFlag.SHARED_PREF_CONFIG_KEY).trim().equals(
                                        Constants.PreferenceFlag.NOTIFIER_TYPE)){
                                    String type = param.getString(Constants.PreferenceFlag.SHARED_PREF_CONFIG_VALUE).trim();
                                    if (type.equals(String.valueOf(Constants.NOTIFIER_TYPE_FCM))) {
                                        Preference.putString(this, Constants.PreferenceFlag.NOTIFIER_TYPE,
                                                             Constants.NOTIFIER_FCM);
                                    }else{
                                        Preference.putString(this, Constants.PreferenceFlag.NOTIFIER_TYPE,
                                                             Constants.NOTIFIER_LOCAL);
                                    }
                                } else if(param.getString(Constants.PreferenceFlag.SHARED_PREF_CONFIG_KEY).trim().
                                        equals(Constants.PreferenceFlag.SHARED_PREF_FREQUENCY) && !param.getString(
                                        Constants.PreferenceFlag.SHARED_PREF_CONFIG_VALUE).trim().isEmpty()){
                                    Preference.putInt(this, Constants.PreferenceFlag.SHARED_PREF_FREQUENCY,
                                                      Integer.valueOf(param.getString(Constants.PreferenceFlag.SHARED_PREF_CONFIG_VALUE)
                                                              .trim()));
                                } else if(param.getString(Constants.PreferenceFlag.SHARED_PREF_CONFIG_KEY).trim().
                                        equals(Constants.PreferenceFlag.SHARED_PREF_GCM)){
                                    Preference.putString(this, Constants.PreferenceFlag.SHARED_PREF_SENDER_ID,
                                                         param.getString(Constants.PreferenceFlag.SHARED_PREF_CONFIG_VALUE).trim());
                                } else if (param.getString(Constants.PreferenceFlag
                                        .SHARED_PREF_CONFIG_KEY).equals(Constants.SERVER_VERSION)) {
                                    String version = param.getString(Constants.PreferenceFlag
                                            .SHARED_PREF_CONFIG_VALUE);
                                    if (!TextUtils.isEmpty(version)) {
                                        Preference.putInt(this, Constants.SERVER_VERSION,
                                                CommonUtils.getServerVersionCode(version));
                                    }
                                }
                            }
                            String notifierType = Preference.getString(this, Constants.PreferenceFlag.NOTIFIER_TYPE);
                            if (notifierType == null || notifierType.isEmpty()) {
                                setDefaultNotifier();
                            }
                        }

                    } catch (JSONException e) {
                        Log.e(TAG, "Error parsing configuration response JSON", e);
                        setDefaultNotifier();
                    }
                } else {
                    Log.e(TAG, "Empty configuration response");
                    setDefaultNotifier();
                }
            } else if (Constants.Status.UNAUTHORIZED.equals(responseStatus)) {
                String response = result.get(Constants.RESPONSE);
                Log.e(TAG, "Unauthorized :" + response);
            } else if (Constants.Status.INTERNAL_SERVER_ERROR.equals(responseStatus)) {
                Log.e(TAG, "Empty configuration response.");
                setDefaultNotifier();
            } else {
                Log.e(TAG, "Empty configuration response.");
                setDefaultNotifier();
            }

        } else {
            Log.e(TAG, "Empty configuration response.");
            setDefaultNotifier();
        }
        deviceInfoBuilder = new DeviceInfoPayload(this);
        String deviceIdentifier = CommonUtils.getAndroidId(this);
        Preference.putString(this, Constants.PreferenceFlag.REG_ID, deviceIdentifier);
        registerDevice();
    }

    private void setDefaultNotifier(){
        Preference.putString(this, Constants.PreferenceFlag.NOTIFIER_TYPE, Constants.NOTIFIER_LOCAL);
        Preference.putInt(this,Constants.PreferenceFlag.SHARED_PREF_FREQUENCY,
                          Constants.DEFAULT_INTERVAL);
    }

    private void registerDevice() {
        Log.i(TAG, "EMM auto enrollment, registration started.");
        String type = Preference.getString(this,
                Constants.PreferenceFlag.SHARED_PREF_REG_TYPE);
        String username = Preference.getString(this,
                Constants.PreferenceFlag.SHARED_PREF_USERNAME);
        try {
            deviceInfoBuilder.build(type, username);
        } catch (AndroidAgentException e) {
            Log.e(TAG, "Error occurred while building the device info payload.", e);
        }

        // Check network connection availability before calling the API.
        if (CommonUtils.isNetworkAvailable(this)) {
            // Call device registration API.
            String ipSaved = Constants.DEFAULT_HOST;
            String prefIP = Preference.getString(this.getApplicationContext(), Constants.PreferenceFlag.IP);
            if (prefIP != null) {
                ipSaved = prefIP;
            }
            if (!ipSaved.isEmpty()) {
                ServerConfig utils = new ServerConfig();
                utils.setServerIP(ipSaved);

                CommonUtils.callSecuredAPI(EnrollmentService.this,
                                           utils.getAPIServerURL(this) + Constants.REGISTER_ENDPOINT,
                                           org.wso2.iot.agent.proxy.utils.Constants.HTTP_METHODS.POST,
                                           deviceInfoBuilder.getDeviceInfoPayload(),
                                           EnrollmentService.this,
                                           Constants.REGISTER_REQUEST_CODE);
            } else {
                Log.e(TAG, "There is no valid IP to contact the server");
            }
        } else {
            String msg = "Can not process enrollment, network not available.";
            Log.e(TAG, msg);
            handleError(msg);
        }

    }

    /**
     * This will start the FCM flow by registering the device with Google and sending the
     * registration ID to IoTS. This is done in a Async task as a network call may be done, and
     * it should be done out side the UI thread. After retrieving the registration Id, it is send
     * to the MDM server so that it can send notifications to the device.
     */
    private void registerFCM() {
        Log.i(TAG, "Agent auto enrollment, FCM registration initiated.");
        String token = Preference.getString(this, Constants.FCM_REG_ID);
        if (token != null) {
            if (Constants.DEBUG_MODE_ENABLED) {
                Log.d(TAG, "FCM Token: " + token);
            }
            try {
                sendRegistrationId();
            } catch (AndroidAgentException e) {
                Log.e(TAG, "Error while sending registration Id");
            }
        } else {
            FirebaseInstanceId.getInstance()
                    .getInstanceId().addOnSuccessListener(new OnSuccessListener<InstanceIdResult>() {
                @Override
                public void onSuccess(InstanceIdResult instanceIdResult) {
                    String token = instanceIdResult.getToken();
                    Preference.putString(EnrollmentService.this, Constants.FCM_REG_ID, token);
                    try {
                        sendRegistrationId();
                    } catch (AndroidAgentException e) {
                        Log.e(TAG, "Error while sending registration Id");
                    }
                }
            }).addOnFailureListener(new OnFailureListener() {
                @Override
                public void onFailure(@NonNull Exception e) {
                    Log.w(TAG, "Registration Id is not available during auto enrollment.", e);
                    finishEnrollment();
                }
            });
        }
    }

    /**
     * This is used to send the registration Id to MDM server so that the server
     * can use it as a reference to identify the device when sending messages to
     * Google server.
     *
     * @throws AndroidAgentException on error
     */
    private void sendRegistrationId() throws AndroidAgentException {
        Log.i(TAG, "IoT Agent auto enrollment, FCM ID retrieval successful, updating enrollment");
        DeviceInfoPayload deviceInfoPayload = new DeviceInfoPayload(this);
        deviceInfoPayload.build();

        String replyPayload = deviceInfoPayload.getDeviceInfoPayload();
        String ipSaved = Constants.DEFAULT_HOST;
        String prefIP = Preference.getString(this, Constants.PreferenceFlag.IP);
        if (prefIP != null) {
            ipSaved = prefIP;
        }
        if (!ipSaved.isEmpty()) {
            ServerConfig utils = new ServerConfig();
            utils.setServerIP(ipSaved);

            String url = utils.getAPIServerURL(this) + Constants.DEVICE_ENDPOINT + CommonUtils.getAndroidId(this);

            CommonUtils.callSecuredAPI(this, url, org.wso2.iot.agent.proxy.utils.Constants.HTTP_METHODS.PUT,
                                       replyPayload, EnrollmentService.this, Constants.FCM_REGISTRATION_ID_SEND_CODE);
        } else {
            Log.e(TAG, "There is no valid IP to contact the server");
        }
    }

    /**
     * Show error dialog box and notify broadcast service
     *
     * @param message error message
     */
    private void handleError(String message) {
        AlertDialog alertDialog = new AlertDialog.Builder(this).create(); //Use context
        alertDialog.setTitle(getResources().getString(R.string.device_not_compatible_error_title));
        alertDialog.setMessage(message);
        alertDialog.setButton(AlertDialog.BUTTON_NEUTRAL, getResources().getString(R.string.button_exit),
                new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface dialog, int which) {
                        dialog.dismiss();
                        CommonUtils.disableAdmin(EnrollmentService.this);
                        Preference.putBoolean(EnrollmentService.this, Constants.PreferenceFlag.REGISTERED, false);
                        stopSelf();
                    }
                });
        alertDialog.show();
        notifyListeners(Constants.AGENT_ENROLLMENT_FAILURE_ACTION);
    }

    /**
     * Send broadcasts when enrollment action is updated
     *
     * @param action enrollment action
     */
    private void notifyListeners(String action) {
        new Handler().post(new Runnable() {
            @Override
            public void run() {
                Toast.makeText(EnrollmentService.this, "Background enrollment finished", Toast.LENGTH_LONG).show();
            }
        });
        Intent broadcastIntent = new Intent(this, EnrollmentBroadcastReceiver.class);
        broadcastIntent.setAction(action);
        sendBroadcast(broadcastIntent);
    }

}
