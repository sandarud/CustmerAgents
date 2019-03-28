/*
 *  Copyright (c) 2019, Entgra (Pvt) Ltd. (http://www.entgra.io) All Rights Reserved.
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
package org.wso2.iot.agent.activities;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.text.TextUtils;
import android.util.Log;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;

import com.google.gson.Gson;

import org.json.JSONException;
import org.json.JSONObject;
import org.wso2.iot.agent.R;
import org.wso2.iot.agent.api.ResultCallBack;
import org.wso2.iot.agent.beans.Credential;
import org.wso2.iot.agent.beans.KioskProfile;
import org.wso2.iot.agent.beans.KioskProfile.UserAppConfigurations;
import org.wso2.iot.agent.beans.ServerConfig;
import org.wso2.iot.agent.beans.Tenant;
import org.wso2.iot.agent.proxy.AccessTokenHandler;
import org.wso2.iot.agent.proxy.UserCredentialHandler;
import org.wso2.iot.agent.proxy.beans.EndPointInfo;
import org.wso2.iot.agent.proxy.interfaces.AuthenticationCallback;
import org.wso2.iot.agent.proxy.interfaces.ValidatorCallback;
import org.wso2.iot.agent.services.AuthenticationService;
import org.wso2.iot.agent.utils.CommonDialogUtils;
import org.wso2.iot.agent.utils.CommonUtils;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Activity that captures credentials of kiosk multi user login and handles authentication.
 */
public class KioskMultipleUserAuthenticationActivity extends Activity implements
        AuthenticationCallback, ResultCallBack, ValidatorCallback {

    private final String TAG = KioskMultipleUserAuthenticationActivity.class.getSimpleName();
    private Context context;
    private ServerConfig serverConfigUtils;
    private EditText etKioskUsername;
    private EditText etKioskPassword;
    private AuthenticationCallback authenticationCallback;
    private ResultCallBack resultCallBack;
    private ValidatorCallback validatorCallback;
    private String secondaryUserName;
    private String secondaryUserPassword;
    private String tenantDomainName;
    private boolean isLoginRequired;
    private Map<String, String> userAccessTokenMap;
    private KioskProfile kioskProfile;
    private List<UserAppConfigurations> userAppConfigurationsList;
    private ArrayList<String> visibleAppList;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_kiosk_multiple_user_authentication);
        context = this;
        authenticationCallback = this;
        resultCallBack = this;
        validatorCallback = this;
        setServerIP();
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        Preference.putString(context, Constants.PreferenceCOSUProfile.
                KIOSK_PRIMARY_USER_ACCESS_TOKEN, Preference.getString(context,
                Constants.ACCESS_TOKEN));
        Preference.putString(context, Constants.PreferenceCOSUProfile.
                KIOSK_PRIMARY_USER_REFRESH_TOKEN, Preference.getString(context,
                Constants.REFRESH_TOKEN));
        Preference.putLong(context, Constants.PreferenceCOSUProfile.
                KIOSK_PRIMARY_USER_EXPIRE_TIME, Preference.getLong(context,
                Constants.EXPIRE_TIME));
        Intent intent = getIntent();
        kioskProfile = (KioskProfile) intent.
                getSerializableExtra(Constants.COSUProfilePolicy.KIOSK_PROFILE);
        startLockTask();
        etKioskUsername = findViewById(R.id.etKioskUsername);
        etKioskPassword = findViewById(R.id.etKioskPassword);
        if (kioskProfile != null) {
            userAppConfigurationsList = kioskProfile.getUserAppConfigurations();
            if (kioskProfile.getDeviceGlobalConfigurations() != null) {
                isLoginRequired = kioskProfile.getDeviceGlobalConfigurations().getIsLoginRequired();
                if (isLoginRequired) {
                    etKioskPassword.setInputType(InputType.TYPE_CLASS_TEXT |
                            InputType.TYPE_TEXT_VARIATION_PASSWORD);
                    etKioskPassword.setVisibility(View.VISIBLE);
                }
            }
        }
        Button btnKioskSignIn = findViewById(R.id.btnKioskSignIn);
        btnKioskSignIn.setOnClickListener(onClickAuthenticate);
        tenantDomainName = Preference.getString(context,
                Constants.PreferenceFlag.SHARED_PREF_TENANT_DOMAIN);
    }

    private View.OnClickListener onClickAuthenticate = new View.OnClickListener() {
        @Override
        public void onClick(View view) {
            if (!TextUtils.isEmpty(etKioskUsername.getText())) {
                boolean isUserAvailable = false;
                if (userAppConfigurationsList != null) {
                    secondaryUserName = etKioskUsername.getText().toString();
                    for (UserAppConfigurations userAppConfiguration : userAppConfigurationsList) {
                        if (secondaryUserName.equals(userAppConfiguration.getUsername())) {
                            isUserAvailable = true;
                            visibleAppList = userAppConfiguration.getVisibleAppList();
                            if (isLoginRequired) {
                                if (!TextUtils.isEmpty(etKioskPassword.getText())) {
                                    secondaryUserPassword = etKioskPassword.getText().toString();
                                    validateUser();
                                } else {
                                    Toast.makeText(context, getResources().getString(R.string.
                                            toast_error_password), Toast.LENGTH_LONG).show();
                                }
                            } else {
                                startKioskProfileActivity();
                            }
                            break;
                        }
                    }
                }
                if (!isUserAvailable) {
                    showKioskMultiUserLoginErrorMessage(getResources().
                            getString(R.string.toast_error_kiosk_username));
                }
            } else {
                Toast.makeText(context, getResources().getString(R.string.toast_error_username),
                        Toast.LENGTH_LONG).show();
            }
        }
    };

    private void setServerIP() {
        String serverIP = Constants.DEFAULT_HOST;
        String prefIP = Preference.getString(context.getApplicationContext(),
                Constants.PreferenceFlag.IP);
        if (!TextUtils.isEmpty(prefIP)) {
            serverIP = prefIP;
        }
        if (!TextUtils.isEmpty(serverIP)) {
            serverConfigUtils = new ServerConfig();
            serverConfigUtils.setServerIP(serverIP);
        }
    }

    private void validateUser() {
        if (serverConfigUtils != null) {
            String endpoint = serverConfigUtils.getAPIServerURL(context) +
                    Constants.USER_VALIDATION_ENDPOINT;
            EndPointInfo endPointInfo = new EndPointInfo();
            endPointInfo.setEndPoint(endpoint);
            Credential credential = new Credential();
            credential.setUsername(secondaryUserName);
            credential.setPassword(secondaryUserPassword);
            if (!TextUtils.isEmpty(tenantDomainName)) {
                credential.setTenantDomain(tenantDomainName);
            }
            endPointInfo.setRequestParams(new Gson().toJson(credential));
            UserCredentialHandler userCredentialHandler =
                    new UserCredentialHandler(validatorCallback);
            userCredentialHandler.validateUser(endPointInfo);
        }
    }

    private void validateAccessToken(String userAccessToken) {
        if (serverConfigUtils != null) {
            String endpoint = serverConfigUtils.getAPIServerURL(context) +
                    Constants.ACCESS_TOKEN_VALIDATION_ENDPOINT;
            EndPointInfo endPointInfo = new EndPointInfo();
            endPointInfo.setEndPoint(endpoint);
            Map<String, String> requestParams = new HashMap<>();
            requestParams.put(Constants.COSUProfilePolicy.TOKEN, userAccessToken);
            endPointInfo.setRequestParamsMap(requestParams);
            AccessTokenHandler accessTokenHandler = new AccessTokenHandler(validatorCallback);
            accessTokenHandler.validateAccessToken(endPointInfo);
        }
    }

    private void showKioskMultiUserLoginErrorMessage(String message) {
        final String messageDescription;
        String descriptionText = getResources().getString(
                R.string.error_kiosk_multi_user_authentication_failed);
        if (message != null) {
            messageDescription = descriptionText + " " + message;
        } else {
            messageDescription = descriptionText;
        }
        this.runOnUiThread(new Runnable() {
            @Override
            public void run() {
                CommonDialogUtils.getAlertDialogWithOneButtonAndTitle(context,
                        getResources().getString(R.string.error_kiosk_multi_user_login_failed),
                        messageDescription,
                        getResources().getString(R.string.button_ok),
                        null);
            }
        });
    }

    private void startKioskProfileActivity() {
        Intent intent = new Intent(context, KioskMultipleUserProfileActivity.class);
        intent.putStringArrayListExtra(Constants.COSUProfilePolicy.KIOSK_VISIBLE_APP_LIST,
                visibleAppList);
        intent.putExtra(Constants.COSUProfilePolicy.KIOSK_PROFILE, kioskProfile);
        startActivity(intent);
    }

    private void authenticateUser() {
        AuthenticationService authenticationService;
        if (TextUtils.isEmpty(tenantDomainName)) {
            authenticationService = new AuthenticationService(null, secondaryUserName,
                    secondaryUserPassword, context, resultCallBack);
        } else {
            Tenant tenant = new Tenant();
            tenant.setTenantDomain(tenantDomainName);
            authenticationService = new AuthenticationService(tenant, secondaryUserName,
                    secondaryUserPassword, context, resultCallBack);
        }
        if (CommonUtils.isNetworkAvailable(context)) {
            authenticationService.doAuthenticate(authenticationCallback);
        }
    }

    @Override
    public void onAuthenticated(boolean isAuthenticated, int requestCode) {
        if (Constants.DEBUG_MODE_ENABLED) {
            Log.d(TAG, "Kiosk multi user, authentication result received.");
        }
        if (requestCode == Constants.AUTHENTICATION_REQUEST_CODE) {
            if (isAuthenticated) {
                if (Constants.DEBUG_MODE_ENABLED) {
                    Log.d(TAG, "Kiosk multi user, authentication successful.");
                }
                if (TextUtils.isEmpty(tenantDomainName)) {
                    userAccessTokenMap.put(secondaryUserName, Preference.
                            getString(context, Constants.ACCESS_TOKEN));
                } else {
                    userAccessTokenMap.put(tenantDomainName+secondaryUserName,
                            Preference.getString(context, Constants.ACCESS_TOKEN));
                }
                Preference.putStringMap(context, Constants.PreferenceCOSUProfile.
                        KIOSK_MULTI_USER_ACCESS_TOKENS, userAccessTokenMap);
                startKioskProfileActivity();
            } else {
                Log.e(TAG, "Kiosk multi user authentication failed, " +
                        "please check your certificates/credentials and try again.");
                Toast.makeText(context, getResources().getString(R.string.authentication_failed),
                        Toast.LENGTH_LONG).show();
            }
        }
    }

    @Override
    public void onReceiveValidationResult(String result, int requestCode) {
        try {
            JSONObject jsonResult = new JSONObject(result);
            if (Constants.VALIDATE_ACCESS_TOKEN_CODE == requestCode) {
                boolean isTokenActive = jsonResult.getBoolean(Constants.COSUProfilePolicy.ACTIVE);
                if (isTokenActive) {
                    if (TextUtils.isEmpty(tenantDomainName)) {
                        Preference.putString(context, Constants.ACCESS_TOKEN,
                                userAccessTokenMap.get(secondaryUserName));
                    } else {
                        Preference.putString(context, Constants.ACCESS_TOKEN, userAccessTokenMap
                                .get(tenantDomainName + secondaryUserName));
                    }
                    startKioskProfileActivity();
                } else {
                    authenticateUser();
                }
            } else if (Constants.VALIDATE_USER_CODE == requestCode) {
                boolean isUserValid = jsonResult.getBoolean(Constants.COSUProfilePolicy.VALID);
                if (isUserValid) {
                    userAccessTokenMap = Preference.getStringMap(context, Constants.
                            PreferenceCOSUProfile.KIOSK_MULTI_USER_ACCESS_TOKENS);
                    if (userAccessTokenMap == null || userAccessTokenMap.isEmpty()) {
                        authenticateUser();
                    } else {
                        String userAccessToken;
                        if (TextUtils.isEmpty(tenantDomainName)) {
                            userAccessToken = userAccessTokenMap.get(secondaryUserName);
                        } else {
                            userAccessToken = userAccessTokenMap
                                    .get(tenantDomainName + secondaryUserName);
                        }
                        if (TextUtils.isEmpty(userAccessToken) ) {
                            authenticateUser();
                        } else {
                            validateAccessToken(userAccessToken);
                        }
                    }
                } else {
                    showKioskMultiUserLoginErrorMessage(
                            getResources().getString(R.string.error_authentication_failed));
                }
            }
        } catch (JSONException e) {
            Log.e(TAG, "Could not parse token validation response", e);
        }
    }

    @Override
    public void onReceiveValidationError(String msg, int requestCode) {
        Log.e(TAG, "Error during kiosk multi user login. " + msg);
        showKioskMultiUserLoginErrorMessage(msg);
    }

    @Override
    public void onSuccess(int requestCode, String msg) {
        if (Constants.DEBUG_MODE_ENABLED) {
            Log.d(TAG, "Kiosk multi user client credential retrieved. " + msg);
        }
    }

    @Override
    public void onFail(int requestCode, String msg) {
        Log.e(TAG, "Error during kiosk multi user login. " + msg);
        showKioskMultiUserLoginErrorMessage(msg);
    }

    @Override
    public void onBackPressed() {
        super.onBackPressed();
    }
}
