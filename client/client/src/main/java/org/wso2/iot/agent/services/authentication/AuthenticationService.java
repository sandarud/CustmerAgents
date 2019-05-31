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
 *  Copyright (c) 2018, Entgra (Pvt) Ltd. (http://www.wso2.org) All Rights Reserved.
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

package org.wso2.iot.agent.services.authentication;

import android.content.Context;
import android.text.TextUtils;
import android.util.Log;

import org.json.JSONException;
import org.json.JSONObject;
import org.wso2.iot.agent.AndroidAgentException;
import org.wso2.iot.agent.R;
import org.wso2.iot.agent.api.ResultCallBack;
import org.wso2.iot.agent.beans.ApiRegistrationProfile;
import org.wso2.iot.agent.beans.ServerConfig;
import org.wso2.iot.agent.beans.Tenant;
import org.wso2.iot.agent.proxy.IdentityProxy;
import org.wso2.iot.agent.proxy.authenticators.ClientAuthenticator;
import org.wso2.iot.agent.proxy.authenticators.MutualSSLAuthenticator;
import org.wso2.iot.agent.proxy.beans.CredentialInfo;
import org.wso2.iot.agent.proxy.interfaces.APIAccessCallBack;
import org.wso2.iot.agent.proxy.interfaces.AuthenticationCallback;
import org.wso2.iot.agent.services.DynamicClientManager;
import org.wso2.iot.agent.utils.CommonDialogUtils;
import org.wso2.iot.agent.utils.CommonUtils;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;

import static org.wso2.iot.agent.proxy.utils.Constants.Authenticator.MUTUAL_SSL_AUTHENTICATOR;

/**
 * This class represents the operations with related to user/device authentication.
 */
public abstract class AuthenticationService implements ResultCallBack, APIAccessCallBack {

    private Context context;
    private String clientId;
    private String clientSecret;
    private String adminAccessToken;
    private String username;
    private String password;
    private Tenant currentTenant;
    protected AuthenticationCallback authenticationCallback;

    private static final String TAG = AuthenticationService.class.getSimpleName();
    private static final String[] SUBSCRIBED_API = new String[]{"android"};

    public AuthenticationService() {}

    public AuthenticationService(Context context, String username, String password, Tenant tenant) {
        this.context = context;
        this.username = username;
        this.password = password;
        this.currentTenant = tenant;
    }

    public AuthenticationService(Context context, String adminAccessToken) {
        this.context = context;
        this.adminAccessToken = adminAccessToken;
    }

    public abstract void doAuthenticate(AuthenticationCallback callback);

    /**
     * This method is used to retrieve consumer-key and consumer-secret.
     */
    protected void obtainClientCredentials() {
        String ipSaved = Constants.DEFAULT_HOST;

        if (ipSaved != null && !ipSaved.isEmpty()) {
            ServerConfig utils = new ServerConfig();
            utils.setServerIP(ipSaved);
            String applicationName = Constants.API_APPLICATION_NAME_PREFIX +
                    CommonUtils.getAndroidId(context);
            ApiRegistrationProfile apiRegistrationProfile = new ApiRegistrationProfile();
            apiRegistrationProfile.setApplicationName(applicationName);
            apiRegistrationProfile.setIsAllowedToAllDomains(false);
            apiRegistrationProfile.setIsMappingAnExistingOAuthApp(false);
            apiRegistrationProfile.setTags(SUBSCRIBED_API);
            DynamicClientManager dynamicClientManager = new DynamicClientManager(context, this);
            try {
                if (adminAccessToken != null) {
                    if (!TextUtils.isEmpty(adminAccessToken)) {
                        Log.i(TAG, "EMM auto enrollment using admin token");
                        dynamicClientManager.getClientCredentials(adminAccessToken, utils,
                                apiRegistrationProfile);
                    } else {
                        Log.e(TAG, "EMM auto enrollment failed due to missing admin token");
                    }
                } else {
                    if (!TextUtils.isEmpty(username) && !TextUtils.isEmpty(password)) {
                        dynamicClientManager.getClientCredentials(username, password, utils,
                                apiRegistrationProfile);
                    } else {
                        Log.e(TAG, "EMM auto enrollment failed due to missing user credentials");
                    }
                }
                Preference.putString(context, Constants.CLIENT_NAME, applicationName);
            } catch (AndroidAgentException e) {
                String message = "Client credentials generation failed";
                Log.e(TAG, message, e);
            }
        } else {
            String message = "There is no valid IP to contact the server";
            Log.e(TAG, message);
        }
    }

    /**
     * Start authentication process.
     */
    private void startAuthentication() {
        Preference.putString(context, Constants.DEVICE_TYPE, Constants.DEFAULT_OWNERSHIP);

        // Check network connection availability before calling the API.
        if (CommonUtils.isNetworkAvailable(context)) {
            clientId = Preference.getString(context, Constants.CLIENT_ID);
            clientSecret = Preference.getString(context, Constants.CLIENT_SECRET);

            if (clientId == null || clientSecret == null) {
                String clientCredentials = Preference.getString(context,
                        Constants.PreferenceFlag.SHARED_PREF_CLIENT_CREDENTIALS);
                if (clientCredentials != null) {
                    try {
                        JSONObject payload = new JSONObject(clientCredentials);
                        clientId = payload.getString(Constants.CLIENT_ID);
                        clientSecret = payload.getString(Constants.CLIENT_SECRET);

                        if (clientId != null && !clientId.isEmpty() &&
                                clientSecret != null && !clientSecret.isEmpty()) {
                            initializeIDPLib();
                        }
                    } catch (JSONException e) {
                        String msg = "error occurred while parsing client credential payload";
                        Log.e(TAG, msg, e);
                        //showInternalServerErrorMessage();
                    }
                } else {
                    String msg = "error occurred while retrieving client credentials";
                    Log.e(TAG, msg);
                    //showInternalServerErrorMessage();
                }
            } else {
                initializeIDPLib();
            }

        } else {
            CommonDialogUtils.showNetworkUnavailableMessage(context);
        }

    }

    /**
     * Initialize the Android IDP SDK by passing credentials,client ID and
     * client secret.
     */
    private void initializeIDPLib() {
        String serverIP = Constants.DEFAULT_HOST;

        if (serverIP != null && !serverIP.isEmpty()) {
            ServerConfig utils = new ServerConfig();
            utils.setServerIP(serverIP);
            String serverURL = utils.getServerURL(context) + Constants.OAUTH_ENDPOINT;

            if (isValidTenant()) {
                username = username.trim() + "@" +
                        currentTenant.getTenantDomain().trim();
            }

            Preference.putString(context, Constants.CLIENT_ID, clientId);
            Preference.putString(context, Constants.CLIENT_SECRET, clientSecret);

            CredentialInfo info = new CredentialInfo();
            info.setClientID(clientId);
            info.setClientSecret(clientSecret);
            info.setUsername(username);

            info.setPassword(password);
            info.setTokenEndPoint(serverURL);

            if (adminAccessToken != null) {
                info.setAdminAccessToken(adminAccessToken);
            }

            //adding device-specific scope
            String deviceScope = "device_" + CommonUtils.getAndroidId(context);
            info.setScopes(deviceScope);

            if (isValidTenant()) {
                info.setTenantDomain(currentTenant.getTenantDomain().trim());
            }

            IdentityProxy.getInstance().init(info, this, context);
        }
    }

    private boolean isValidTenant() {
        return (currentTenant != null && currentTenant.getTenantDomain() != null &&
                !currentTenant.getTenantDomain().isEmpty());
    }

    @Override
    public void onSuccess(int requestCode, String msg) {
        if (Constants.DEBUG_MODE_ENABLED) {
            Log.d(TAG, msg);
        }
        startAuthentication();
    }

    @Override
    public void onFail(int requestCode, String msg) {
        Log.e(TAG, msg);
    }

    @Override
    public void onAPIAccessReceive(String status) {
        if (status != null) {
            if (status.trim().equals(Constants.Status.SUCCESSFUL)) {
                Log.i(TAG, "Authentication is successful");
                authenticationCallback.onAuthenticated(true,
                        Constants.AUTHENTICATION_REQUEST_CODE);
            } else {
                authenticationCallback.onAuthenticated(false,
                        Constants.AUTHENTICATION_REQUEST_CODE);
            }
        } else {
            authenticationCallback.onAuthenticated(false,
                    Constants.AUTHENTICATION_REQUEST_CODE);
        }
    }
}
