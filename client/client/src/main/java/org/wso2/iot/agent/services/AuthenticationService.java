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

import android.content.Context;
import android.text.TextUtils;
import android.util.Log;

import org.json.JSONException;
import org.json.JSONObject;
import org.wso2.iot.agent.AndroidAgentException;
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
import org.wso2.iot.agent.utils.CommonDialogUtils;
import org.wso2.iot.agent.utils.CommonUtils;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;

import static org.wso2.iot.agent.proxy.utils.Constants.Authenticator.MUTUAL_SSL_AUTHENTICATOR;

/**
 * This class represents the operations with related to user/device authentication.
 */
public class AuthenticationService implements ResultCallBack, APIAccessCallBack {

    private String username;
    private final String password;
    private final Tenant currentTenant;
    private final Context context;
    private String adminAccessToken;
    private AuthenticationCallback authenticationCallback;
    private ResultCallBack resultCallBack;

    private static final String TAG = AuthenticationService.class.getSimpleName();
    private static final String[] SUBSCRIBED_API = new String[]{"android"};

    public AuthenticationService(Tenant tenant, String username, String password, Context context) {
        this.username = username;
        this.password = password;
        this.currentTenant = tenant;
        this.context = context;
    }

    public AuthenticationService(Tenant tenant, String username, String password, Context context,
                                 ResultCallBack callBack) {
        this.username = username;
        this.password = password;
        this.currentTenant = tenant;
        this.context = context;
        this.resultCallBack = callBack;
    }

    public void doAuthenticate(AuthenticationCallback callback) {
        this.authenticationCallback = callback;

        /* commenting temporally

            AuthenticatorFactory authenticatorFactory = new AuthenticatorFactory();
            ClientAuthenticator authenticator = authenticatorFactory.getClient(
                    org.wso2.iot.agent.proxy.utils.Constants.Authenticator.AUTHENTICATOR_IN_USE,
                    EnrollmentService.this, Constants.AUTHENTICATION_REQUEST_CODE);
            authenticator.doAuthenticate();
        */

        //noinspection ConstantConditions
        if (org.wso2.iot.agent.proxy.utils.Constants.Authenticator.AUTHENTICATOR_IN_USE.equals(MUTUAL_SSL_AUTHENTICATOR)) {
            Log.i(TAG, "EMM auto enrollment using Mutual SSL");
            ClientAuthenticator authenticator = new MutualSSLAuthenticator(authenticationCallback,
                    Constants.AUTHENTICATION_REQUEST_CODE);
            authenticator.doAuthenticate();
        } else {
            // use Oauth provisioning
            Log.i(TAG, "EMM auto enrollment using Oauth");
            if (username != null && !username.isEmpty()) {
                // this method will retrieve client credentials and init authentication
                getClientCredentials();
            } else {
                Log.w(TAG, "EMM auto enrollment failed due to missing user credentials");
            }

        }
    }
    /**
     * This method is used to retrieve consumer-key and consumer-secret.
     */
    private void getClientCredentials() {
        String ipSaved = Constants.DEFAULT_HOST;
        String prefIP = Preference.getString(context.getApplicationContext(),
                Constants.PreferenceFlag.IP);
        if (!TextUtils.isEmpty(prefIP)) {
            ipSaved = prefIP;
        }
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
                    dynamicClientManager.getClientCredentials(adminAccessToken, utils,
                            apiRegistrationProfile);
                } else {
                    String usernameVal = username;
                    if (isValidTenant()) {
                        usernameVal = usernameVal + Constants.AT_SYMBOL +
                                currentTenant.getTenantDomain().trim();
                    }
                    dynamicClientManager.getClientCredentials(usernameVal, password, utils,
                                apiRegistrationProfile);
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
            String clientId = Preference.getString(context, Constants.CLIENT_ID);
            String clientSecret = Preference.getString(context, Constants.CLIENT_SECRET);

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
                            initializeIDPLib(clientId, clientSecret);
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
                initializeIDPLib(clientId, clientSecret);
            }

        } else {
            CommonDialogUtils.showNetworkUnavailableMessage(context);
        }

    }

    /**
     * Initialize the Android IDP SDK by passing credentials,client ID and
     * client secret.
     *
     * @param clientKey    client id value to access APIs..
     * @param clientSecret client secret value to access APIs.
     */
    private void initializeIDPLib(String clientKey, String clientSecret) {
        String serverIP = Constants.DEFAULT_HOST;
        String prefIP = Preference.getString(context.getApplicationContext(),
                Constants.PreferenceFlag.IP);
        if (!TextUtils.isEmpty(prefIP)) {
            serverIP = prefIP;
        }
        if (serverIP != null && !serverIP.isEmpty()) {
            ServerConfig utils = new ServerConfig();
            utils.setServerIP(serverIP);
            String serverURL = utils.getServerURL(context) + Constants.OAUTH_ENDPOINT;

            if (isValidTenant()) {
                username = username.trim() + Constants.AT_SYMBOL +
                        currentTenant.getTenantDomain().trim();
            }

            Preference.putString(context, Constants.CLIENT_ID, clientKey);
            Preference.putString(context, Constants.CLIENT_SECRET, clientSecret);

            CredentialInfo info = new CredentialInfo();
            info.setClientID(clientKey);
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
        if (resultCallBack != null) {
            resultCallBack.onSuccess(requestCode, msg);
        }
        startAuthentication();
    }

    @Override
    public void onFail(int requestCode, String msg) {
        Log.e(TAG, msg);
        if (resultCallBack != null) {
            resultCallBack.onFail(requestCode, msg);
        }
    }

    @Override
    public void onAPIAccessReceive(String status) {
        if (status != null) {
            if (status.trim().equals(Constants.Status.SUCCESSFUL)) {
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
