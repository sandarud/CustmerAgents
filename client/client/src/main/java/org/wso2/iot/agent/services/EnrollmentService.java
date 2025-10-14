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
import android.accounts.Account;
import android.annotation.NonNull;
import android.app.Service;
import android.app.admin.DevicePolicyManager;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import com.android.volley.RequestQueue;

import android.content.IntentFilter;
import android.net.Uri;
import android.os.Binder;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.PowerManager;
import android.os.RemoteException;
import android.text.TextUtils;
import android.util.Log;
import android.widget.Toast;

import com.android.volley.DefaultRetryPolicy;
import com.android.volley.Request;
import com.android.volley.toolbox.StringRequest;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.google.android.apps.work.dpcsupport.AndroidForWorkAccountSupport;
import com.google.android.apps.work.dpcsupport.ManagedConfigurationsSupport;
import com.google.android.apps.work.dpcsupport.WorkAccountAddedCallback;
import com.google.android.apps.work.dpcsupport.WorkingEnvironmentCallback;
import com.google.android.gms.tasks.OnCompleteListener;
import com.google.android.gms.tasks.Task;
import com.google.firebase.iid.FirebaseInstanceIdReceiver;
import com.google.firebase.messaging.FirebaseMessaging;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.wso2.iot.agent.AndroidAgentException;
import org.wso2.iot.agent.BuildConfig;
import org.wso2.iot.agent.R;
import org.wso2.iot.agent.AgentLogSender;
import org.wso2.iot.agent.activities.EnableDeviceAdminActivity;
import org.wso2.iot.agent.api.DeviceState;
import org.wso2.iot.agent.beans.Operation;
import org.wso2.iot.agent.beans.Tenant;
import org.wso2.iot.agent.events.EventRegistry;
import org.wso2.iot.agent.proxy.IDPTokenManagerException;
import org.wso2.iot.agent.proxy.IdentityProxy;
import org.wso2.iot.agent.proxy.beans.CredentialTypeWrapper;
import org.wso2.iot.agent.proxy.interfaces.APIResultCallBack;
import org.wso2.iot.agent.proxy.interfaces.AuthenticationCallback;
import org.wso2.iot.agent.proxy.utils.ServerUtilities;
import org.wso2.iot.agent.services.authentication.AuthenticationService;
import org.wso2.iot.agent.services.authentication.AuthenticationServiceFactory;
import org.wso2.iot.agent.services.location.LocationService;
import org.wso2.iot.agent.utils.CommonUtils;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;
import org.wso2.iot.agent.utils.Response;

import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import io.entgra.iot.agent.api.IEnrollmentService;
import io.entgra.iot.agent.api.ILicenseCallback;
import io.entgra.iot.agent.api.IResultCallback;

/**
 * This service handles the auto-enrollment of the device when using Mutual SSL authentication in COPE mode.
 * For this service to function properly, all the Mutual SSL related configurations should be properly performed.
 * Please refer product documentation for more information on Auto Enrollment process.
 */
public class EnrollmentService extends Service implements APIResultCallBack, AuthenticationCallback {

    private static final String TAG = EnrollmentService.class.getSimpleName();

    private IResultCallback mResultCallback = null;
    private ILicenseCallback mLicenseCallback = null;
    private boolean waitForLicenseAcceptance = false;
    private static boolean fcmTokenReceived = false;

    private final IBinder mLocalBinder = new EnrollmentService.LocalBinder();

    private final IEnrollmentService.Stub iEnrollmentServiceBinder = new IEnrollmentService.Stub() {
        @Override
        public void enrollWithCert(String gatewayHost, String enrollmentType, ILicenseCallback licenseCallback,
                                   IResultCallback resultCallback) throws RemoteException {
            Preference.putString(EnrollmentService.this, Constants.PreferenceFlag.SHARED_PREF_REG_TYPE, enrollmentType);
            registerLicenseCallBack(licenseCallback);
            registerResultCallBack(resultCallback);
            startEnrollment(gatewayHost);
        }

        @Override
        public void enrollWithCredentials(String gatewayHost, String enrollmentType, String tenantDomain,
                                          String username, String password, ILicenseCallback licenseCallback,
                                          IResultCallback resultCallback) throws RemoteException {
            org.wso2.iot.agent.proxy.utils.Constants.CERTIFICATE_SUBJECT = "CN="
                    + CommonUtils.getDeviceId(EnrollmentService.this);
            Preference.putString(EnrollmentService.this, Constants.PreferenceFlag.SHARED_PREF_REG_TYPE, enrollmentType);
            registerLicenseCallBack(licenseCallback);
            registerResultCallBack(resultCallback);
            startEnrollment(gatewayHost, username, password, tenantDomain);
        }

        @Override
        public void enrollWithToken(String gatewayHost, String enrollmentType, String adminToken,
                                    ILicenseCallback licenseCallback, IResultCallback resultCallback)
                throws RemoteException {
            org.wso2.iot.agent.proxy.utils.Constants.CERTIFICATE_SUBJECT = "CN="
                    + CommonUtils.getDeviceId(EnrollmentService.this);
            Preference.putString(EnrollmentService.this, Constants.PreferenceFlag.SHARED_PREF_REG_TYPE, enrollmentType);
            registerLicenseCallBack(licenseCallback);
            registerResultCallBack(resultCallback);
            startEnrollment(gatewayHost, adminToken);
        }

        @Override
        public void reauthenticate(String username, String password, IResultCallback resultCallback)
                throws RemoteException {
            //registerResultCallBack(resultCallback);
            throw new RemoteException("Method not implemented");
        }

        @Override
        public void unenroll(IResultCallback resultCallback) throws RemoteException {
            registerResultCallBack(resultCallback);
            startUnenrollment();
        }

        @Override
        public void enrollmentStatus(IResultCallback resultCallback) throws RemoteException {
            registerResultCallBack(resultCallback);
            EnrollmentService.this.enrollmentStatus();
        }

        @Override
        public void setPinCode(int pinCode) {
            Preference.putString(EnrollmentService.this, Constants.PreferenceFlag.SHARED_PREF_PIN,
                    String.valueOf(pinCode));
        }

        @Override
        public void acceptLicense(boolean isAccepted) throws RemoteException {
            if (waitForLicenseAcceptance) {
                waitForLicenseAcceptance = false;
                licenseAcceptance(isAccepted);
            } else {
                throw new RemoteException("Un intentional license acceptance");
            }
        }
    };

    @Override
    public IBinder onBind(Intent intent) {
        Log.i(TAG, "Service bound with action: " + intent.getAction());
        if (Constants.INTERNAL_ENROLLMENT_ACTION.equals(intent.getAction())) {
            return mLocalBinder;
        }
        return iEnrollmentServiceBinder;
    }

    @Override
    public boolean onUnbind(Intent intent) {
        Log.i(TAG, "Service unbound");
        mResultCallback = null;
        return false; // We are not interested about rebinding
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        Log.i(TAG, "Background enrollment service started");
        if (intent != null && intent.getAction() != null) {
            Log.i(TAG, "Start Action: " + intent.getAction());
            AgentLogSender.log(this, "Start Action: " + intent.getAction());
            switch (intent.getAction()) {
                case Constants.AGENT_ACTIVATE_ACTION:
                    String token = Preference.getString(this, Constants.PreferenceFlag.SHARED_PREF_ACTIVATION_TOKEN);
                    if (token == null) {
                        if (Constants.ACTIVATION_TOKEN == null) {
                            // TODO: Start activity to ask token from the user
                            return START_NOT_STICKY;
                        } else {
                            token = Constants.ACTIVATION_TOKEN;
                            Preference.putString(this, Constants.PreferenceFlag.SHARED_PREF_ACTIVATION_TOKEN, token);
                        }
                    }
                    try {
                        initiateActivation(token);
                    } catch (AndroidAgentException | UnsupportedEncodingException e) {
                        Log.e(TAG, "Activation failed", e);
                    }
                    break;
            }
        }
        return START_STICKY;
    }

    private void initiateActivation(String token) throws AndroidAgentException, UnsupportedEncodingException {
        StringBuilder properties = new StringBuilder();
        for (String propName : Constants.ACTIVATION_PROPERTIES) {
            properties.append(propName)
                    .append("=")
                    .append(CommonUtils.getDeviceIdProperty(this, propName))
                    .append("&");
        }
        properties.deleteCharAt(properties.length() - 1);

        String gatewayUrl = CommonUtils.getServerURL(EnrollmentService.this);
        if (gatewayUrl != null && !gatewayUrl.endsWith("/")) {
            gatewayUrl += "/";
        }

        final String configEndpoint = gatewayUrl + Constants.DYNAMIC_CONFIG_ENDPOINT +
                "?properties=" + URLEncoder.encode(properties.toString(), "UTF-8");

        RequestQueue queue;
        try {
            if (IdentityProxy.getInstance().getContext() == null) {
                IdentityProxy.getInstance().setContext(getApplicationContext());
            }
            queue = ServerUtilities.getCertifiedHttpClient(configEndpoint);
        } catch (IDPTokenManagerException e) {
            Log.e(TAG, "Failed to retrieve HTTP client", e);
            return;
        }

        if (gatewayUrl != null && gatewayUrl.endsWith("/")) {
            gatewayUrl = gatewayUrl.substring(0, gatewayUrl.length() - 1);
        }

        final String finalGatewayUrl = gatewayUrl;
        StringRequest request = new StringRequest(Request.Method.GET, configEndpoint,
                response -> {
                    try {
                        if (Constants.DEBUG_MODE_ENABLED) {
                            Log.d(TAG, response);
                        }
                        JSONObject respObj = new JSONObject(response);
                        Preference.putString(EnrollmentService.this, Constants.PreferenceFlag.SHARED_PREF_REG_TYPE,
                                Constants.DEFAULT_OWNERSHIP);
                        startEnrollment(finalGatewayUrl, respObj.getString("accessToken"));
                    } catch (JSONException | RemoteException e) {
                        Log.e(TAG, "Error occurred when initiating enrolment", e);
                    }
                },
                error -> Log.e(TAG, error.toString())) {
            @Override
            public Map<String, String> getHeaders() {
                Map<String, String> headers = new HashMap<>();
                headers.put("token", token);
                return headers;
            }
        };
        request.setRetryPolicy(new DefaultRetryPolicy(
                org.wso2.iot.agent.proxy.utils.Constants.HttpClient.DEFAULT_TIME_OUT,
                org.wso2.iot.agent.proxy.utils.Constants.HttpClient.DEFAULT_RETRY_COUNT,
                DefaultRetryPolicy.DEFAULT_BACKOFF_MULT));
        queue.add(request);
    }

    public void licenseAcceptance(boolean isAccepted) {
        Preference.putBoolean(EnrollmentService.this, Constants.PreferenceFlag.IS_AGREED, isAccepted);
        if (isAccepted) {
            registerDevice();
        } else {
            String msg = getString(R.string.txt_license_not_accepted);
            Log.w(TAG, msg);
            try {
                CommonUtils.clearAppData(this);
            } catch (AndroidAgentException e) {
                Log.e(TAG, "Error occurred when clearing app data", e);
            }
            handleError(Constants.AGENT_UNENROLLMENT_FAILURE_ACTION, msg);
        }
    }

    public void enrollmentStatus() {
        String regId = Preference.getString(this, Constants.PreferenceFlag.REG_ID);
        if (regId != null && !regId.isEmpty()) {
            if (CommonUtils.isNetworkAvailable(this)) {
                CommonUtils.callSecuredAPI(this,
                        CommonUtils.getServerURL(this) + Constants.DEVICES_ENDPOINT + regId +
                                Constants.IS_REGISTERED_ENDPOINT,
                        org.wso2.iot.agent.proxy.utils.Constants.HTTP_METHODS.GET,
                        null, this, Constants.IS_REGISTERED_REQUEST_CODE);
            } else {
                String msg = getString(R.string.error_network_unavailable);
                Log.e(TAG, msg);
                handleError(Constants.AGENT_ENROLLMENT_STATUS_FAILURE_ACTION, msg);
            }
        } else {
            String msg = getString(R.string.txt_regid_unavailable) + "(REMOVED)";
            if (mResultCallback != null) {
                try {
                    mResultCallback.onSuccess(msg);
                    mResultCallback = null;
                } catch (RemoteException e) {
                    Log.e(TAG, "Error in calling onSuccess callback", e);
                }
            } else {
                Log.w(TAG, "Result callback not found");
            }
            notifyListeners(Constants.AGENT_ENROLLMENT_STATUS_SUCCESS_ACTION, msg);
        }
    }

    public void startUnenrollment() {
        Toast.makeText(this, "Background unenrollment started", Toast.LENGTH_LONG).show();
        Log.i(TAG, "Background unenrollment started!");
        String regId = Preference.getString(this, Constants.PreferenceFlag.REG_ID);
        if (regId != null && !regId.isEmpty()) {
            if (CommonUtils.isNetworkAvailable(this)) {
                stopPolling();
                CommonUtils.callSecuredAPI(this,
                        CommonUtils.getServerURL(this) + Constants.UNREGISTER_ENDPOINT + regId,
                        org.wso2.iot.agent.proxy.utils.Constants.HTTP_METHODS.DELETE,
                        null, EnrollmentService.this,
                        Constants.UNREGISTER_REQUEST_CODE);
            } else {
                String msg = getString(R.string.error_network_unavailable);
                Log.e(TAG, msg);
                handleError(Constants.AGENT_UNENROLLMENT_FAILURE_ACTION, msg);
            }
        } else {
            String msg = getString(R.string.txt_registration_id_not_available);
            Log.e(TAG, msg);
            handleError(Constants.AGENT_UNENROLLMENT_FAILURE_ACTION, msg);
        }
    }

    private void saveGatewayHost(String gatewayHost) throws RemoteException {
        if (gatewayHost != null) {
            CommonUtils.saveHostDetails(this, gatewayHost);
        } else {
            throw new RemoteException(getString(R.string.txt_gatewayhost_missing));
        }
    }

    public void startEnrollment(String gatewayHost) throws RemoteException {
        Log.i(TAG, "EMM auto enrollment initiated using certificate.");
        saveGatewayHost(gatewayHost);
        AuthenticationService authenticationService =
                AuthenticationServiceFactory.getAuthenticationService(this);
        doAuthenticate(authenticationService);
    }

    public void startEnrollment(String gatewayHost, String username, String password, String tenantDomain)
            throws RemoteException {
        Log.i(TAG, "EMM auto enrollment initiated using username/password.");
        saveGatewayHost(gatewayHost);
        Tenant tenant = new Tenant();
        tenant.setTenantDomain(tenantDomain);
        AuthenticationService authenticationService =
                AuthenticationServiceFactory.getAuthenticationService(this, username, password, tenant);
        if (org.wso2.iot.agent.proxy.utils.Constants.TRUSTSTORE_WITH_SCEP &&
                !EnrollmentService.this.getFileStreamPath(Constants.DEVICE_CERTIFCATE_NAME).exists()) {

            CredentialTypeWrapper credentialTypeWrapper = new CredentialTypeWrapper();
            credentialTypeWrapper.setTokenType(CredentialTypeWrapper.TokenType.BASIC);
            credentialTypeWrapper.setPassword(password);
            credentialTypeWrapper.setUsername(username);
            credentialTypeWrapper.setTenantDomain(tenantDomain);

            CommonUtils.generateDeviceCertificate(EnrollmentService.this, (inputStream, result) -> {
                if (inputStream != null) {
                    doAuthenticate(authenticationService);
                } else {
                    handleEnrollmentFailure(result);
                }
            }, credentialTypeWrapper);

        } else {
            doAuthenticate(authenticationService);
        }
    }

    public void startEnrollment(String gatewayHost, String accessToken) throws RemoteException {
        Log.i(TAG, "EMM auto enrollment initiated using access token.");
        saveGatewayHost(gatewayHost);
        AuthenticationService authenticationService =
                AuthenticationServiceFactory.getAuthenticationService(this, accessToken);
        if (org.wso2.iot.agent.proxy.utils.Constants.TRUSTSTORE_WITH_SCEP &&
                !EnrollmentService.this.getFileStreamPath(Constants.DEVICE_CERTIFCATE_NAME).exists()) {
            CredentialTypeWrapper credentialTypeWrapper = new CredentialTypeWrapper();
            credentialTypeWrapper.setAdminAccessToken(accessToken);
            credentialTypeWrapper.setTokenType(CredentialTypeWrapper.TokenType.OTP);
            CommonUtils.generateDeviceCertificate(EnrollmentService.this, (inputStream, result) -> {
                if (inputStream != null) {
                    doAuthenticate(authenticationService);
                } else {
                    handleEnrollmentFailure(result);
                }
            }, credentialTypeWrapper);

        } else {
            doAuthenticate(authenticationService);
        }
    }

    private void handleEnrollmentFailure(Map<String, String> result) {
        String msg = "Enrollment failed";
        if (result != null ) {
            if (Constants.Status.UNAUTHORIZED.equals(result.get(Constants.STATUS))) {
                msg += ": due to invalid or expired credentials. Code: " + result.get(Constants.STATUS);
            } else {
                msg += ": due to unexpected failure. Code: " + result.get(Constants.STATUS);
            }
        }
        Log.e(TAG, msg);
        handleError(Constants.AGENT_UNENROLLMENT_FAILURE_ACTION, msg);
    }

    private void doAuthenticate(AuthenticationService authenticationService) {
        DeviceState state = new DeviceState(this);
        Response deviceCompatibility = state.evaluateCompatibility();
        AgentLogSender.log(EnrollmentService.this, "doAuthenticate");
        if (!deviceCompatibility.getCode()) {
            handleError(Constants.AGENT_ENROLLMENT_FAILURE_ACTION,
                    getResources().getString(deviceCompatibility.getDescriptionResourceID()));
            return;
        }
        if (CommonUtils.isNetworkAvailable(this)) {
            authenticationService.doAuthenticate(this);
        } else {
            String msg = getResources().getString(R.string.error_enrollment_failed_network_issues);
            Log.e(TAG, msg);
            handleError(Constants.AGENT_UNENROLLMENT_FAILURE_ACTION, msg);
        }
    }

    @Override
    public void onReceiveAPIResult(Map<String, String> result, int requestCode) {
        AgentLogSender.log(this, "request code: " + requestCode);
        if (requestCode == Constants.IS_REGISTERED_REQUEST_CODE) {
            if (result != null) {
                String responseStatus = result.get(Constants.STATUS);
                String responseText = result.get(Constants.RESPONSE);
                Log.i(TAG, "Status: " + responseStatus + ", Response: " + responseText);
                if (Constants.Status.SUCCESSFUL.equals(responseStatus) && responseText != null) {
                    if (mResultCallback != null) {
                        try {
                            mResultCallback.onSuccess(responseText);
                            mResultCallback = null;
                        } catch (RemoteException e) {
                            Log.e(TAG, "Error in calling onSuccess callback", e);
                        }
                    } else {
                        Log.w(TAG, "Result callback not found");
                    }
                    notifyListeners(Constants.AGENT_ENROLLMENT_STATUS_SUCCESS_ACTION, responseText);
                    if (responseText.contains("REMOVED")) {
                        Log.i(TAG, "Device is in removed state. So disabling the admin.");
                        stopPolling();
                        if (CommonUtils.isDeviceAdminActive(EnrollmentService.this)) {
                            CommonUtils.disableAdmin(EnrollmentService.this);
                        }
                        Preference.putBoolean(EnrollmentService.this,
                                Constants.PreferenceFlag.REGISTERED, false);
                    }
                } else {
                    String msg = getString(R.string.error_enrollment_check_failed);
                    Log.e(TAG, msg);
                    handleError(Constants.AGENT_ENROLLMENT_STATUS_FAILURE_ACTION, msg);
                }
            }
        } else if (requestCode == Constants.UNREGISTER_REQUEST_CODE) {
            if (result != null) {
                String responseStatus = result.get(Constants.STATUS);
                if (Constants.Status.SUCCESSFUL.equals(responseStatus)) {
                    Log.i(TAG, "Unregistration request success. Disabling the device admin");
                    stopPolling();
                    Preference.putBoolean(this, Constants.PreferenceFlag.REGISTERED, false);
                    if (mResultCallback != null) {
                        try {
                            mResultCallback.onSuccess(getResources().getString(R.string.unenrollment_success));
                            mResultCallback = null;
                        } catch (RemoteException e) {
                            Log.e(TAG, "Error in calling onSuccess callback", e);
                        }
                    } else {
                        Log.w(TAG, "Result callback not found");
                    }
                    notifyListeners(Constants.AGENT_UNENROLLMENT_SUCCESS_ACTION, null);
                    DevicePolicyManager devicePolicyManager = (DevicePolicyManager) getSystemService(DEVICE_POLICY_SERVICE);
                    ComponentName cdmDeviceAdmin = new ComponentName(this, AgentDeviceAdminReceiver.class);
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP &&
                            devicePolicyManager.isDeviceOwnerApp(cdmDeviceAdmin.getPackageName())
                            && BuildConfig.IS_ENTEPRISE_WIPE_REMOVE_OWNER) {
                        Intent serviceIntent = new Intent(this, AgentForegroundService.class);
                        serviceIntent.setAction(Constants.AGENT_FOREGROUND_START_UNENROLLMENT_ACTION);
                        this.startService(serviceIntent);
                        try {
                            if (CommonUtils.isDeviceAdminActive(EnrollmentService.this)) {
                                CommonUtils.disableAdmin(EnrollmentService.this);
                            }
                            CommonUtils.clearAppData(EnrollmentService.this);
                        } catch (AndroidAgentException e) {
                            Log.e(TAG, "Error in data cleanup", e);
                        }
                        CommonUtils.getDevicePolicyManager(this).clearDeviceOwnerApp(this.getPackageName());
                        Intent intent = new Intent(Intent.ACTION_DELETE);
                        intent.setData(Uri.parse("package:" + getPackageName()));
                        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                        startActivity(intent);
                    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP &&
                            devicePolicyManager.isProfileOwnerApp(cdmDeviceAdmin.getPackageName())) {
                        devicePolicyManager.wipeData(0);
                        Log.i(TAG, "Profile wiped");
                    }
                } else if (Constants.Status.INTERNAL_SERVER_ERROR.equals(responseStatus)) {
                    startPolling();
                    String msg = getString(R.string.error_unenrollment_failed);
                    Log.e(TAG, msg);
                    handleError(Constants.AGENT_UNENROLLMENT_FAILURE_ACTION, msg);
                }
            } else {
                startPolling();
                String msg = getString(R.string.error_unenrollment_no_response);
                Log.e(TAG, msg);
                handleError(Constants.AGENT_UNENROLLMENT_FAILURE_ACTION, msg);
            }
        } else if (requestCode == Constants.CONFIGURATION_REQUEST_CODE) {
            Log.i(TAG, "EMM auto enrollment, configuration response received.");
            manipulateConfigurationResponse(result);
        } else if (Constants.REGISTER_REQUEST_CODE == requestCode) {
            Log.i(TAG, "EMM auto enrollment, registration response received.");
            String responseStatus;
            if (result != null) {
                responseStatus = result.get(Constants.STATUS);
                AgentLogSender.log(this, "responseStatus: " + responseStatus);
                Preference.putString(this, Constants.PreferenceFlag.REG_ID,
                        CommonUtils.getDeviceId(this));
                if (Constants.Status.SUCCESSFUL.equals(responseStatus)
                        || Constants.Status.CREATED.equals(responseStatus)) {
                    Log.i(TAG, "EMM auto enrollment, registration successful.");
                    String responseText = result.get(Constants.RESPONSE);
                    if (responseText != null && responseText.contains("Google response token")) {
                        AgentLogSender.log(this, "responseText: " + responseText);
                        String token = responseText.split("Google response token")[1];

                        final ComponentName cdmAdmin = new ComponentName(this, AgentDeviceAdminReceiver.class);
                        AndroidForWorkAccountSupport androidForWorkAccountSupport = new AndroidForWorkAccountSupport(this, cdmAdmin);
                        androidForWorkAccountSupport.addAndroidForWorkAccount(token.replaceAll("\"", ""),
                                new WorkAccountAddedCallback() {
                                    @Override
                                    public void onAccountReady(Account account, String deviceHint) {
                                        // Device account was successfully added to the device
                                        // and is ready to be used.
                                        Log.e(TAG, "acc prov success: " + deviceHint);
                                        if (account != null) {
                                            Log.d(TAG, "acc prov success: " + account.name);
                                            Log.d(TAG, "acc prov success: " + account.type);
                                            Log.d(TAG, "acc prov success: " + account.toString());
                                        }

                                        ManagedConfigurationsSupport managedConfigurationsSupport
                                                = new ManagedConfigurationsSupport(EnrollmentService.this, cdmAdmin);
                                        managedConfigurationsSupport.enableManagedConfigurations();
                                        if (Constants.NOTIFIER_FCM.equals(Preference.getString(EnrollmentService.this,
                                                Constants.PreferenceFlag.NOTIFIER_TYPE))) {
                                            registerFCM();
                                        } else {
                                            completePreviousFirmwareUpgrades();
                                        }
                                    }

                                    @Override
                                    public void onFailure(Error error) {
                                        // The account was not successfully added. Check that the token
                                        // provided was valid (it expires after a certain period of time).
                                        Log.e(TAG, error.toString());
                                    }
                                });
                    } else {
                        if (Constants.NOTIFIER_FCM.equals(Preference.getString(this,
                                Constants.PreferenceFlag.NOTIFIER_TYPE))) {
                            registerFCM();
                        } else {
                            completePreviousFirmwareUpgrades();
                        }
                    }
                } else {
                    String msg = getResources().getString(R.string.error_enrollment_failed_detail);
                    Log.e(TAG, msg);
                    handleError(Constants.AGENT_ENROLLMENT_FAILURE_ACTION, msg);
                }
            } else {
                String msg = getResources().getString(R.string.error_enrollment_failed_server_unavailable);
                Log.e(TAG, msg);
                handleError(Constants.AGENT_ENROLLMENT_FAILURE_ACTION, msg);
            }
        } else if (requestCode == Constants.FCM_REGISTRATION_ID_SEND_CODE && result != null) {
            String status = result.get(Constants.STATUS_KEY);
            Log.i(TAG, "EMM auto enrollment, enrollment update response received.");
            if (!(Constants.Status.SUCCESSFUL.equals(status) || Constants.Status.ACCEPT.equals(status))) {
                String msg = getResources().getString(R.string.error_enrollment_failed_server_unavailable);
                Log.e(TAG, msg);
                handleError(Constants.AGENT_ENROLLMENT_FAILURE_ACTION, msg);
            } else {
                completePreviousFirmwareUpgrades();
            }
        } else if (requestCode == Constants.IN_PROGRESS_OPERATION_REQUEST_CODE) {
            if (result != null) {
                String status = result.get(Constants.STATUS_KEY);
                String response = result.get(Constants.RESPONSE);
                if (Constants.Status.SUCCESSFUL.equals(status)) {
                    if (response != null && !response.isEmpty()) {
                        if (Constants.DEBUG_MODE_ENABLED) {
                            Log.d(TAG, "In progress Operations List: " + response);
                        }
                        List<Operation> operations;
                        try {
                            ObjectMapper mapper = new ObjectMapper();
                            mapper.configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
                            mapper.configure(SerializationFeature.FAIL_ON_EMPTY_BEANS, false);
                            operations = mapper.readValue(
                                    response,
                                    mapper.getTypeFactory().constructCollectionType(List.class,
                                            Operation.class));
                            int maxId = -1;
                            for (Operation operation : operations) {
                                if (Constants.Operation.UPGRADE_FIRMWARE.equals(operation.getCode())
                                        && operation.getId() > maxId) {
                                    maxId = operation.getId();
                                }
                            }
                            if (maxId > 0) {
                                Preference.putInt(this,
                                        Constants.PreferenceFlag.FIRMWARE_UPGRADE_RESPONSE_ID, maxId);
                                Preference.putString(this,
                                        Constants.PreferenceFlag.FIRMWARE_UPGRADE_RESPONSE_STATUS,
                                        Constants.OPERATION_VALUE_COMPLETED);
                                Preference.putString(this,
                                        Constants.PreferenceFlag.FIRMWARE_UPGRADE_RESPONSE_MESSAGE,
                                        "Firmware upgrade assumed to be completed upon new agent instantiation");
                                Log.i(TAG, "Firmware upgrade " + maxId + " marked as completed");
                            }
                        } catch (JsonProcessingException e) {
                            Log.e(TAG, "Issue in json parsing", e);
                        }
                    }
                }
            }
            finishRegistration();
        }
    }

    private void completePreviousFirmwareUpgrades() {
        while (CommonUtils.getDeviceId(this) == null) {
            try {
                Log.d(TAG, "Waiting for device information to get IN_PROGRESS operations.");
                Thread.sleep(1000);
            } catch (InterruptedException ignored) {
            }
        }
        String url = CommonUtils.getServerURL(this) + Constants.DEVICES_ENDPOINT +
                CommonUtils.getDeviceId(this) + Constants.OPERATIONS_ENDPOINT + "?status=IN_PROGRESS";
        CommonUtils.callSecuredAPI(this, url,
                org.wso2.iot.agent.proxy.utils.Constants.HTTP_METHODS.GET, null, this,
                Constants.IN_PROGRESS_OPERATION_REQUEST_CODE
        );
    }

    private void finishRegistration() {
        AgentLogSender.log(this, "finish registration");
        String registrationId = Preference.getString(this, Constants.PreferenceFlag.REG_ID);
        if (registrationId == null || !registrationId.isEmpty()) {
            registrationId = CommonUtils.getDeviceId(this);
            Preference.putString(this, Constants.PreferenceFlag.REG_ID, registrationId);
        }
        Preference.putBoolean(this, Constants.PreferenceFlag.REGISTERED, true);
        Intent intent = new Intent(EnrollmentService.this, EnableDeviceAdminActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(intent);
    }

    public void finishEnrollment() {
        AgentLogSender.log(this, "finish enrollment");
        Log.i(TAG, "EMM auto enrollment, finishing enrollment process.");
        if (Preference.getBoolean(this, Constants.PreferenceFlag.REBOOT_REQUIRED)
                && CommonUtils.hasPermission(this, Manifest.permission.REBOOT)) {
            Toast.makeText(this, "Device will be reboot in 10 seconds to complete activation",
                    Toast.LENGTH_LONG).show();
            new Handler().postDelayed(() -> {
                PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
                pm.reboot(null);
            }, 10000);
            return;
        }
        if (CommonUtils.isServiceNotRunning(this, LocationService.class)) {
            Intent serviceIntent = new Intent(this, LocationService.class);
            this.startService(serviceIntent);
        }
        if (CommonUtils.isServiceNotRunning(this, OptimizedLocationService.class) && Preference
                .hasPreferenceKey(this, Constants.IS_CONTINUOUS_LOCATION_ENABLED) && Preference
                .getBoolean(this, Constants.IS_CONTINUOUS_LOCATION_ENABLED)) {
            Intent locationServiceIntent = new Intent(this, OptimizedLocationService.class);
            startService(locationServiceIntent);
        }
        startEvents();
        startPolling();
        if (mResultCallback != null) {
            try {
                mResultCallback.onSuccess(getResources().getString(R.string.enrollment_success));
                mResultCallback = null;
            } catch (RemoteException e) {
                Log.e(TAG, "Error in calling onSuccess callback", e);
            }
        } else {
            Log.w(TAG, "Result callback not found");
        }
        notifyListeners(Constants.AGENT_ENROLLMENT_SUCCESS_ACTION, null);
    }

    private void startEvents() {
        if (!EventRegistry.eventListeningStarted) {
            Log.i(TAG, "EMM auto enrollment, initiating events.");
            EventRegistry registerEvent = new EventRegistry(this);
            registerEvent.register();
        }
    }

    /**
     * Starts server polling task.
     */
    private void startPolling() {
        Log.i(TAG, "Entgra IoT Agent Starting Foreground Service.");
        Intent intent = new Intent(this, AgentForegroundService.class);
        intent.setAction(Constants.AGENT_FOREGROUND_START_ACTION);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(intent);
        } else {
            startService(intent);
        }
    }

    /**
     * Stops server polling task.
     */
    private void stopPolling() {
        Log.i(TAG, "Entgra IoT Agent Stopping Foreground Service.");
        Intent intent = new Intent(this, AgentForegroundService.class);
        intent.setAction(Constants.AGENT_FOREGROUND_STOP_ACTION);
        startService(intent);
    }

    @Override
    public void onAuthenticated(boolean authenticated, int requestCode) {
        Log.i(TAG, "EMM auto enrollment, authentication result received.");
        AgentLogSender.log(EnrollmentService.this, "onAuthenticated" + authenticated);
        if (requestCode == Constants.AUTHENTICATION_REQUEST_CODE) {
            if (authenticated) {
                Log.i(TAG, "EMM auto enrollment, authentication successful.");
                getConfigurationsFromServer();
            } else {
                String msg = getResources().getString(R.string.error_authentication_failed);
                Log.e(TAG, msg);
                handleError(Constants.AGENT_ENROLLMENT_FAILURE_ACTION, msg);
            }
        }
    }

    @Override
    public void onError(String error, int requestCode) {
        AgentLogSender.log(EnrollmentService.this, "onError" + requestCode);
        String msg = "Error occurred while processing the request. \n" + error;
        Log.e(TAG, msg);
        handleError(Constants.AGENT_ENROLLMENT_FAILURE_ACTION, msg);
    }

    private void getConfigurationsFromServer() {
        Log.i(TAG, "EMM auto enrollment, retrieving configurations from server.");
        CommonUtils.callSecuredAPI(EnrollmentService.this,
                CommonUtils.getServerURL(this) + Constants.CONFIGURATION_ENDPOINT,
                org.wso2.iot.agent.proxy.utils.Constants.HTTP_METHODS.GET, null, EnrollmentService.this,
                Constants.CONFIGURATION_REQUEST_CODE);
    }

    /**
     * Manipulates the Configuration response received from server.
     *
     * @param result the result of the configuration request
     */
    private void manipulateConfigurationResponse(Map<String, String> result) {
        String responseStatus;
        String licenseText = getString(R.string.txt_disclaimer);
        if (result != null) {
            responseStatus = result.get(Constants.STATUS);
            if (Constants.Status.SUCCESSFUL.equals(responseStatus)) {
                String configurationResponse = result.get(Constants.RESPONSE);

                if (configurationResponse != null) {
                    try {
                        JSONObject config = new JSONObject(configurationResponse);
                        if (!config.isNull(Constants.PreferenceFlag.SHARED_PREF_CONFIGURATION)) {
                            JSONArray configList = new JSONArray(config.getString(
                                    Constants.PreferenceFlag.SHARED_PREF_CONFIGURATION));
                            for (int i = 0; i < configList.length(); i++) {
                                JSONObject param = new JSONObject(configList.get(i).toString());
                                String configKey = param.getString(Constants.PreferenceFlag
                                        .SHARED_PREF_CONFIG_KEY).trim();
                                String value = null;
                                if (param.has(Constants.PreferenceFlag.SHARED_PREF_CONFIG_VALUE)) {
                                    value = param.getString(Constants.PreferenceFlag
                                            .SHARED_PREF_CONFIG_VALUE).trim();
                                }
                                if (Constants.PreferenceFlag.NOTIFIER_TYPE.equals(configKey)) {
                                    if (value.equals(String.valueOf(Constants.NOTIFIER_TYPE_FCM))) {
                                        Preference.putString(this, Constants.PreferenceFlag.NOTIFIER_TYPE,
                                                Constants.NOTIFIER_FCM);
                                    } else {
                                        Preference.putString(this, Constants.PreferenceFlag.NOTIFIER_TYPE,
                                                Constants.NOTIFIER_LOCAL);
                                    }
                                } else if (Constants.PreferenceFlag.SHARED_PREF_FREQUENCY
                                        .equals(configKey) && !param.getString(
                                        Constants.PreferenceFlag.SHARED_PREF_CONFIG_VALUE).trim().isEmpty()) {
                                    Preference.putInt(this, Constants.PreferenceFlag
                                                    .SHARED_PREF_FREQUENCY, Integer.parseInt(value));
                                } else if (Constants.PreferenceFlag.SHARED_PREF_GCM.equals(configKey)) {
                                    Preference.putString(this, Constants.PreferenceFlag
                                            .SHARED_PREF_SENDER_ID,  value);
                                } else if (Constants.SERVER_VERSION.equals(configKey)) {
                                    String version = param.getString(Constants.PreferenceFlag
                                            .SHARED_PREF_CONFIG_VALUE);
                                    if (!TextUtils.isEmpty(version)) {
                                        Preference.putInt(this, Constants.SERVER_VERSION,
                                                CommonUtils.getServerVersionCode(version));
                                    }
                                } else if (Constants.PreferenceFlag.SHARED_PREF_DEVICE_NAME_REQUIRED
                                        .equals(configKey)) {
                                    Preference.putBoolean(this, Constants.PreferenceFlag
                                            .SHARED_PREF_DEVICE_NAME_REQUIRED, Boolean.valueOf(value));
                                } else if (configKey.equals(Constants.LICENSE_TEXT)) {
                                    if (!TextUtils.isEmpty(value)) {
                                        licenseText = value;
                                    }
                                } else if (Constants.LOCATION_PUBLISH_FREQUENCY
                                        .equals(configKey)){
                                    Preference.putInt(this,Constants.LOCATION_PUBLISH_FREQUENCY,
                                            Integer.parseInt(value));
                                } else if (Constants.IS_CONTINUOUS_LOCATION_ENABLED.equals(configKey)){
                                    Preference.putBoolean(this,Constants.IS_CONTINUOUS_LOCATION_ENABLED,
                                            Boolean.valueOf(value));
                                } else if (Constants.IS_FIREWALL_ENABLED_CONFIG.equals(configKey)){
                                    Preference.putBoolean(this,Constants.PreferenceFlag
                                            .FIREWALL_SERVICE_ENABLED, Boolean.valueOf(value));
                                    Preference.putBoolean(this,Constants.PreferenceFlag
                                            .FIREWALL_INSTALLATION_REQUIRED, Boolean.valueOf(value));
                                    CommonUtils.checkFirewallRequirement(this);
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
                String msg = getResources().getString(R.string.error_authentication_failed);
                Log.e(TAG, msg + ": " + response);
                handleError(Constants.AGENT_ENROLLMENT_FAILURE_ACTION, msg);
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
        if (mLicenseCallback != null) {
            try {
                Preference.putString(this, Constants.PreferenceFlag.SHARED_PREF_EULA, licenseText);
                waitForLicenseAcceptance = true;
                mLicenseCallback.onLicensePrompt(licenseText);
                return;
            } catch (RemoteException e) {
                Log.e(TAG, "Exception in license prompt", e);
            }
        }
        registerDevice();
    }

    private void setDefaultNotifier() {
        Preference.putString(this, Constants.PreferenceFlag.NOTIFIER_TYPE, Constants.NOTIFIER_LOCAL);
        Preference.putInt(this, Constants.PreferenceFlag.SHARED_PREF_FREQUENCY,
                Constants.DEFAULT_INTERVAL);
    }

    private void registerDevice() {
        AgentLogSender.log(this, "registerDevice started");
        if ((Constants.OWNERSHIP_DEDICATED.equals(Preference.getString(this,
                Constants.PreferenceFlag.DEVICE_ENROLLMENT_TYPE)) ||
                Constants.OWNERSHIP_FULLY_MANAGED.equals(Preference.getString(this,
                Constants.PreferenceFlag.DEVICE_ENROLLMENT_TYPE))) && Preference.getString(EnrollmentService.this,
                Constants.PreferenceFlag.GOOGLE_AFW_EMM_ANDROID_ID) == null) {
            AgentLogSender.log(this, "registerDevice started for Google play");
            initializeGooglePlay();
        } else {
            AgentLogSender.log(this, "registerDevice progressing");
            Log.i(TAG, "EMM auto enrollment, registration started.");
            DeviceInfoPayload deviceInfoBuilder = new DeviceInfoPayload(this);
            String deviceIdentifier = CommonUtils.getDeviceId(this);
            Preference.putString(this, Constants.PreferenceFlag.REG_ID, deviceIdentifier);
            String type = Preference.getString(this,
                    Constants.PreferenceFlag.SHARED_PREF_REG_TYPE);
            String username = Preference.getString(this,
                    Constants.PreferenceFlag.SHARED_PREF_USERNAME);
            try {
                deviceInfoBuilder.build(type, username);
            } catch (AndroidAgentException e) {
                String msg = getResources().getString(R.string.error_enrollment_failed_incorrect_device_info);
                Log.e(TAG, msg, e);
                handleError(Constants.AGENT_ENROLLMENT_FAILURE_ACTION, msg);
                return;
            }

            // Check network connection availability before calling the API.
            if (CommonUtils.isNetworkAvailable(this)) {
                // Call device registration API.
                CommonUtils.callSecuredAPI(EnrollmentService.this,
                        CommonUtils.getServerURL(this) + Constants.REGISTER_ENDPOINT,
                        org.wso2.iot.agent.proxy.utils.Constants.HTTP_METHODS.POST,
                        deviceInfoBuilder.getDeviceInfoPayload(),
                        EnrollmentService.this,
                        Constants.REGISTER_REQUEST_CODE);
            } else {
                String msg = getResources().getString(R.string.error_enrollment_failed_network_issues);
                Log.e(TAG, msg);
                handleError(Constants.AGENT_ENROLLMENT_FAILURE_ACTION, msg);
            }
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
            try {
                FirebaseMessaging.getInstance().getToken().addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        String fcmToken = task.getResult();
                        Preference.putString(EnrollmentService.this, Constants.FCM_REG_ID, fcmToken);
                        proceedWithFCMToken();
                    }
                });
            } catch (Exception e) {
                Log.e(TAG, "Error fetching FCM token " + e.getMessage());
                // Google made a Boo boo
                // https://stackoverflow.com/questions/62562243/java-io-ioexception-authentication-failed-in-android-firebase-and-service-not
                completePreviousFirmwareUpgrades();
            }
            FirebaseMessaging.getInstance().getToken().addOnFailureListener(task -> {
                Log.w(TAG, "Registration Id is not available during auto enrollment.", task.fillInStackTrace());
                completePreviousFirmwareUpgrades();
            });

            final BroadcastReceiver provisioningComplete = new BroadcastReceiver() {
                @Override
                public void onReceive(Context context, Intent intent) {
                    proceedWithFCMToken();
                }
            };

            IntentFilter provisioningCompleteFilter = new IntentFilter(Constants.FCM_BROADCAST_ACTION);
            registerReceiver(provisioningComplete, provisioningCompleteFilter);

        }
    }

    private synchronized void proceedWithFCMToken() {
        if (!fcmTokenReceived) {
            fcmTokenReceived = true;
            try {
                sendRegistrationId();
            } catch (AndroidAgentException e) {
                Log.e(TAG, "Error while sending registration Id");
            }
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
        String url = CommonUtils.getServerURL(this) + Constants.DEVICE_ENDPOINT + CommonUtils.getDeviceId(this);
        CommonUtils.callSecuredAPI(this, url, org.wso2.iot.agent.proxy.utils.Constants.HTTP_METHODS.PUT,
                replyPayload, EnrollmentService.this, Constants.FCM_REGISTRATION_ID_SEND_CODE);
    }

    /**
     * Show error dialog box and notify broadcast service
     *
     * @param message error message
     */
    public void handleError(String action, String message) {
        if (mResultCallback != null) {
            try {
                mResultCallback.onFail(message);
                mResultCallback = null;
            } catch (RemoteException e) {
                Log.e(TAG, "Error in calling onFail callback", e);
            }
        } else {
            Log.w(TAG, "Result callback not found");
        }
        notifyListeners(action, message);
    }

    /**
     * Send broadcasts when enrollment action is updated
     *
     * @param action enrollment action
     */
    private void notifyListeners(String action, String message) {
        Intent broadcastIntent = new Intent();
        broadcastIntent.setAction(action);
        if (message != null) {
            broadcastIntent.putExtra(Constants.INTENT_EXTRA_MESSAGE_TEXT, message);
        }
        sendBroadcast(broadcastIntent);
    }

    public void registerResultCallBack(IResultCallback resultCallBack) throws RemoteException {
        if (mResultCallback != null) {

            throw new RemoteException("Service has pending results");
        }
        this.mResultCallback = resultCallBack;
    }

    public void registerLicenseCallBack(ILicenseCallback licenseCallback) {
        this.mLicenseCallback = licenseCallback;
    }

    public class LocalBinder extends Binder {
        public EnrollmentService getService() {
            return EnrollmentService.this;
        }
    }

    private void initializeGooglePlay() {
        ComponentName componentName = CommonUtils.getComponentName(this);
        AndroidForWorkAccountSupport androidForWorkAccountSupport
                = new AndroidForWorkAccountSupport(this, componentName);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            Log.i(TAG, "Initialize GooglePlay enrollment");
            WorkingEnvironmentCallback callback = new WorkingEnvironmentCallback() {
                @Override
                public void onSuccess() {
                    Log.i(TAG, "Device supports AFW");
                    AgentLogSender.log(EnrollmentService.this, "Device supports AFW");
                    new AndroidIdChangeObserver(new Handler(), EnrollmentService.this, new ServiceResultCallback() {
                        @Override
                        public void onServiceCompletion(String androidPlayId) {
                            AgentLogSender.log(EnrollmentService.this, "Token fetched");
                            Preference.putString(EnrollmentService.this,
                                    Constants.PreferenceFlag.GOOGLE_AFW_EMM_ANDROID_ID, androidPlayId);
                            Preference.putString(EnrollmentService.this,
                                    Constants.PreferenceFlag.GOOGLE_AFW_DEVICE_ID,
                                    CommonUtils.getDeviceId(EnrollmentService.this));
                            Preference.putBoolean(EnrollmentService.this,
                                    Constants.PreferenceFlag.IS_PROVISIONING_COMPLETE, true);

                            registerDevice();
                        }
                    });

                }

                @Override
                public void onFailure(Error error) {
                    // Notify user, handle error (check network connection)
                    AgentLogSender.log(EnrollmentService.this, "Device does not supports AFW");
                    Log.i(TAG, "Device does not supports google work profiles: " + error.toString());
                }
            };

            androidForWorkAccountSupport.ensureWorkingEnvironment(callback);
        }
    }

}
