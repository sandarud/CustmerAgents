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
package org.wso2.iot.agent.activities;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.AppOpsManager;
import android.app.Dialog;
import android.app.NotificationManager;
import android.app.ProgressDialog;
import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.DialogInterface;
import android.content.DialogInterface.OnCancelListener;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.os.Build;
import android.os.Bundle;
import android.os.UserHandle;
import android.provider.Settings;
import androidx.annotation.NonNull;
import androidx.annotation.RequiresApi;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.appcompat.app.AppCompatActivity;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.text.util.Linkify;
import android.util.Log;
import android.view.KeyEvent;
import android.view.View;
import android.view.View.OnClickListener;
import android.webkit.WebView;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RelativeLayout;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.wso2.iot.agent.AndroidAgentException;
import org.wso2.iot.agent.R;
import org.wso2.iot.agent.api.ResultCallBack;
import org.wso2.iot.agent.api.TenantResolverCallback;
import org.wso2.iot.agent.api.TenantResolverHandler;
import org.wso2.iot.agent.beans.ApiRegistrationProfile;
import org.wso2.iot.agent.beans.ServerConfig;
import org.wso2.iot.agent.beans.Tenant;
import org.wso2.iot.agent.proxy.IdentityProxy;
import org.wso2.iot.agent.proxy.authenticators.AuthenticatorFactory;
import org.wso2.iot.agent.proxy.authenticators.ClientAuthenticator;
import org.wso2.iot.agent.proxy.beans.CredentialInfo;
import org.wso2.iot.agent.proxy.interfaces.APIAccessCallBack;
import org.wso2.iot.agent.proxy.interfaces.APIResultCallBack;
import org.wso2.iot.agent.proxy.interfaces.AuthenticationCallback;
import org.wso2.iot.agent.proxy.utils.Constants.HTTP_METHODS;
import org.wso2.iot.agent.services.AgentDeviceAdminReceiver;
import org.wso2.iot.agent.services.AgentForegroundService;
import org.wso2.iot.agent.services.DynamicClientManager;
import org.wso2.iot.agent.services.location.LocationService;
import org.wso2.iot.agent.utils.CommonDialogUtils;
import org.wso2.iot.agent.utils.CommonUtils;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Activity that captures username, password and device ownership details
 * and handles authentication.
 */
public class AuthenticationActivity extends AppCompatActivity implements APIAccessCallBack,
        APIResultCallBack, AuthenticationCallback, ResultCallBack {

    private static final String TAG = AuthenticationActivity.class.getSimpleName();

    private Button btnSignIn;
    private EditText etUsername;
    private EditText etDomain;
    private EditText etPassword;
    private String deviceType;
    private String username;
    private String usernameVal;
    private String passwordVal;
    private String adminAccessToken;
    private ProgressDialog progressDialog;
    private boolean isReLogin = false;
    private boolean isCloudLogin = false;
    private int kioskExit;

    private static final int ACTIVATION_REQUEST = 47;
    private static final int PERMISSION_REQUEST = 48;
    private static final String[] SUBSCRIBED_API = new String[]{"android"};
    private Tenant currentTenant;
    private DevicePolicyManager devicePolicyManager;

    @SuppressLint("SetTextI18n")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        devicePolicyManager = (DevicePolicyManager) getSystemService(Context.DEVICE_POLICY_SERVICE);
        if (getResources().getConfiguration().orientation == Configuration.ORIENTATION_PORTRAIT) {
            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
        } else {
            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE);
        }

        setContentView(R.layout.activity_authentication);
        RelativeLayout relativeLayout = this.findViewById(R.id.relavtiveLayoutAuthentication);

        //noinspection ConstantConditions
        if (Constants.DEFAULT_OWNERSHIP.equals(Constants.OWNERSHIP_COSU)) {
            relativeLayout.setVisibility(RelativeLayout.GONE);
        }
        etDomain = findViewById(R.id.etDomain);
        etUsername = findViewById(R.id.etUsername);
        etPassword = findViewById(R.id.etPassword);
        etDomain.setFocusable(true);
        etDomain.requestFocus();
        btnSignIn = findViewById(R.id.btnSignIn);
        btnSignIn.setOnClickListener(onClickAuthenticate);
        btnSignIn.setEnabled(false);

        // change button color background till user enters a valid input
        btnSignIn.setBackgroundResource(R.drawable.btn_grey);
        btnSignIn.setTextColor(ContextCompat.getColor(this, R.color.black));
        TextView textViewSignIn = findViewById(R.id.textViewSignIn);
        LinearLayout loginLayout = findViewById(R.id.loginLayout);

        if (Preference.hasPreferenceKey(this, Constants.TOKEN_EXPIRED)) {
            etDomain.setEnabled(false);
            etDomain.setTextColor(ContextCompat.getColor(this, R.color.black));
            etUsername.setEnabled(false);
            etUsername.setTextColor(ContextCompat.getColor(this, R.color.black));
            btnSignIn.setText(R.string.btn_sign_in);
            etPassword.setFocusable(true);
            etPassword.requestFocus();
            String tenantedUserName = Preference.getString(this, Constants.USERNAME);
            String[] nameAndDomain = tenantedUserName.split(Constants.AT_SYMBOL);
            if (nameAndDomain.length == 3) {
                etUsername.setText(nameAndDomain[0] + Constants.AT_SYMBOL + nameAndDomain[1]);
                etDomain.setText(nameAndDomain[2]);
            } else if (nameAndDomain.length == 2) {
                etUsername.setText(nameAndDomain[0]);
                etDomain.setText(nameAndDomain[1]);
            } else {
                etUsername.setText(nameAndDomain[0]);
            }
            isReLogin = true;
            textViewSignIn.setText(R.string.msg_need_to_sign_in);
        } else if (Constants.CLOUD_MANAGER != null) {
            isCloudLogin = true;
            etDomain.setVisibility(View.GONE);
            textViewSignIn.setText(R.string.txt_sign_in_cloud);
        }

        if (Preference.getBoolean(this, Constants.PreferenceFlag.REGISTERED) && !isReLogin) {
            Intent intent = new Intent(AuthenticationActivity.this, AlreadyRegisteredActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
            startActivity(intent);
            finish();
            return;
        }

        TextView textViewSignUp = findViewById(R.id.textViewSignUp);
        if (!isReLogin && Constants.SIGN_UP_URL != null) {
            Linkify.TransformFilter transformFilter = new Linkify.TransformFilter() {
                @Override
                public String transformUrl(Matcher match, String url) {
                    return Constants.SIGN_UP_URL;
                }
            };
            Pattern pattern = Pattern.compile(getResources().getString(R.string.txt_sign_up_linkify));
            Linkify.addLinks(textViewSignUp, pattern, null, null, transformFilter);
        } else {
            textViewSignUp.setVisibility(View.GONE);
        }

        if (Constants.HIDE_LOGIN_UI) {
            loginLayout.setVisibility(View.GONE);
        }

        //noinspection ConstantConditions
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP &&
                Constants.OWNERSHIP_COSU.equals(Constants.DEFAULT_OWNERSHIP)) {
            startLockTask();
        }

        if (Constants.OWNERSHIP_COSU.equals(Constants.DEFAULT_OWNERSHIP) && Constants.DISPLAY_WIPE_DEVICE_BUTTON) {
            TextView textViewWipeData = findViewById(R.id.textViewWipeData);
            textViewWipeData.setVisibility(View.VISIBLE);
            textViewWipeData.setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View view) {
                    new AlertDialog.Builder(AuthenticationActivity.this)
                            .setTitle(getString(R.string.app_name))
                            .setMessage(R.string.wipe_confirmation)
                            .setPositiveButton(android.R.string.yes, new DialogInterface.OnClickListener() {
                                public void onClick(DialogInterface dialog, int whichButton) {
                                    DevicePolicyManager devicePolicyManager = (DevicePolicyManager)
                                            getApplicationContext().getSystemService(Context.DEVICE_POLICY_SERVICE);
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP_MR1) {
                                        devicePolicyManager.
                                                wipeData(DevicePolicyManager.WIPE_EXTERNAL_STORAGE |
                                                        DevicePolicyManager.WIPE_RESET_PROTECTION_DATA);
                                    } else {
                                        devicePolicyManager.
                                                wipeData(DevicePolicyManager.WIPE_EXTERNAL_STORAGE);
                                    }
                                }
                            })
                            .setNegativeButton(android.R.string.no, null)
                            .show();
                }
            });
        }

        ImageView logo = findViewById(R.id.imageViewLogo);
        if (Constants.COSU_SECRET_EXIT) {
            logo.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    kioskExit++;
                    if (kioskExit == 6) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                            stopLockTask();
                        }
                        finish();
                    }
                }
            });
        }

        etUsername.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                enableSubmitIfReady();
            }

            @Override
            public void afterTextChanged(Editable s) {
                enableSubmitIfReady();
            }
        });

        etPassword.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                enableSubmitIfReady();
            }

            @Override
            public void afterTextChanged(Editable s) {
                enableSubmitIfReady();
            }
        });

        //noinspection ConstantConditions
        if (org.wso2.iot.agent.proxy.utils.Constants.Authenticator.AUTHENTICATOR_IN_USE.
                equals(org.wso2.iot.agent.proxy.utils.Constants.Authenticator.MUTUAL_SSL_AUTHENTICATOR)) {

            AuthenticatorFactory authenticatorFactory = new AuthenticatorFactory();
            ClientAuthenticator authenticator = authenticatorFactory.getClient(
                    org.wso2.iot.agent.proxy.utils.Constants.Authenticator.AUTHENTICATOR_IN_USE,
                    AuthenticationActivity.this, Constants.AUTHENTICATION_REQUEST_CODE);
            authenticator.doAuthenticate();
        }

        //This is an override to ownership type.
        //noinspection ConstantConditions
        if (Constants.DEFAULT_OWNERSHIP != null) {
            deviceType = Constants.DEFAULT_OWNERSHIP;
            Preference.putString(this, Constants.DEVICE_TYPE, deviceType);
        } else {
            deviceType = Constants.OWNERSHIP_BYOD;
        }

        //noinspection ConstantConditions
        if (Constants.OWNERSHIP_COSU.equals(Constants.DEFAULT_OWNERSHIP)) {
            Intent intent = getIntent();
            if (intent.hasExtra("android.app.extra.token")) {
                adminAccessToken = intent.getStringExtra("android.app.extra.token");
                proceedToAuthentication();
            }
        }

        // This is added so that in case due to an agent customisation, if the authentication
        // activity is called the AUTO_ENROLLMENT_BACKGROUND_SERVICE_ENABLED is set, the activity
        // must be finished.
        if (Constants.AUTO_ENROLLMENT_BACKGROUND_SERVICE_ENABLED) {
            finish();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (progressDialog != null) {
            progressDialog.show();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (progressDialog != null && progressDialog.isShowing()) {
            progressDialog.dismiss();
        } else {
            progressDialog = null;
        }
    }

    @Override
    protected void onDestroy() {
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);
        super.onDestroy();
        CommonDialogUtils.stopProgressDialog(progressDialog);
        progressDialog = null;
    }

    private final DialogInterface.OnClickListener doNotDisturbClickListener = new DialogInterface.OnClickListener() {
        @RequiresApi(api = Build.VERSION_CODES.M)
        @Override
        public void onClick(DialogInterface dialog, int which) {
            // This is to handle permission obtaining for Android N devices where operations such
            // as mute that can cause a device to go into "do not disturb" will need additional
            // permission.
            Intent intent = new Intent(
                    android.provider.Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS);
            startActivityForResult(intent, Constants.DO_NOT_DISTURB_REQUEST_CODE);
        }
    };
    private final DialogInterface.OnClickListener readNetworkUsageClickListener = new DialogInterface.OnClickListener() {
        @RequiresApi(api = Build.VERSION_CODES.LOLLIPOP)
        @Override
        public void onClick(DialogInterface dialog, int which) {
            // This is to handle permission obtaining for Android Lollipop devices in order to grant network
            // usage monitoring.
            Intent intent = new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS);
            startActivityForResult(intent, Constants.READ_NETWORK_USAGE_REQUEST_CODE);
        }
    };

    private void proceedToAuthentication() {
        if (etDomain.getText() != null && !etDomain.getText().toString().trim().isEmpty()) {
            usernameVal += Constants.AT_SYMBOL + etDomain.getText().toString().trim();
        }
        if (Constants.SYSTEM_APP_ENABLED &&
                !CommonUtils.isSystemAppInstalled(this)) {
            showNoSystemAppDialog();
        } else {
            getClientCredentials();
        }
    }

    private void obtainTenantDomain(String username, String password) {
        // Check network connection availability before calling the API.
        currentTenant = null;
        if (CommonUtils.isNetworkAvailable(this)) {
            progressDialog = ProgressDialog.show(this,
                    getResources().getString(R.string.dialog_authenticate),
                    getResources().getString(R.string.dialog_message_please_wait), true);
            IdentityProxy.getInstance().setContext(this.getApplicationContext());
            TenantResolverHandler tenantResolverHandler = new TenantResolverHandler(new TenantResolverCallback() {
                @Override
                public void onTenantResolved(final List<Tenant> tenants) {
                    if (tenants.isEmpty()) {
                        showEnrollmentFailedErrorMessage(getResources().getString(R.string.dialog_tenants_not_available));
                    } else if (tenants.size() == 1) {
                        currentTenant = tenants.get(0);
                        CommonDialogUtils.stopProgressDialog(progressDialog);
                        etDomain.setText(currentTenant.getTenantDomain());
                        proceedToAuthentication();
                    } else {
                        CommonDialogUtils.stopProgressDialog(progressDialog);
                        List<String> tenantNames = new ArrayList<>();
                        for (Tenant t : tenants) {
                            tenantNames.add(t.getDisplayName());
                        }
                        CommonDialogUtils.getAlertDialogWithSingleChoices(AuthenticationActivity.this,
                                getResources().getString(R.string.dialog_select_tenant),
                                tenantNames.toArray(new String[0]),
                                new DialogInterface.OnClickListener() {
                                    @Override
                                    public void onClick(DialogInterface dialog, int which) {
                                        currentTenant = tenants.get(which);
                                        etDomain.setText(currentTenant.getTenantDomain());
                                        proceedToAuthentication();
                                        dialog.dismiss();
                                    }
                                }).show();
                    }
                }

                @Override
                public void onAuthenticationSuccess() {
                    CommonDialogUtils.stopProgressDialog(progressDialog);
                    progressDialog = ProgressDialog.show(AuthenticationActivity.this,
                            getResources().getString(R.string.dialog_tenant_resolving),
                            getResources().getString(R.string.dialog_message_please_wait), true);
                }

                @Override
                public void onAuthenticationFail() {
                    showAuthenticationError();
                }

                @Override
                public void onFailure(AndroidAgentException exception) {
                    showEnrollmentFailedErrorMessage(exception.getMessage());
                }
            });
            tenantResolverHandler.resolveTenantDomain(username, password);
        } else {
            CommonDialogUtils.showNetworkUnavailableMessage(this);
        }
    }

    /**
     * Start device admin activation request.
     */
    private void startDeviceAdminPrompt() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP &&
                devicePolicyManager.isProfileOwnerApp(Constants.AGENT_PACKAGE)) {
            checkManifestPermissions();
            CommonUtils.callSystemApp(this, null, null, null);
            Log.i(TAG, "Administration enabled!");
        } else if (Constants.SKIP_DEVICE_ADMIN) {
            String message = "Device admin functionalities are disabled.";
            Log.w(TAG, message);
            Toast.makeText(this, message, Toast.LENGTH_LONG).show();
            checkManifestPermissions();
        } else {
            DevicePolicyManager devicePolicyManager = (DevicePolicyManager)
                    getSystemService(Context.DEVICE_POLICY_SERVICE);
            if (devicePolicyManager == null) {
                Log.e(TAG, "Device policy manager does not available in this device.");
                return;
            }
            ComponentName cdmDeviceAdmin =
                    new ComponentName(AuthenticationActivity.this, AgentDeviceAdminReceiver.class);
            if (!devicePolicyManager.isAdminActive(cdmDeviceAdmin)) {
                Intent deviceAdminIntent = new Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN);
                deviceAdminIntent.putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, cdmDeviceAdmin);
                deviceAdminIntent.putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                        getResources().getString(R.string.device_admin_enable_alert));
                startActivityForResult(deviceAdminIntent, ACTIVATION_REQUEST);
            } else {
                Log.i(TAG, "Device Admin already enabled");
                checkManifestPermissions();
                CommonUtils.callSystemApp(this, null, null, null);
            }
        }
    }

    /**
     * Start authentication process.
     */
    private void startAuthentication() {
        Preference.putString(this, Constants.DEVICE_TYPE, deviceType);

        // Check network connection availability before calling the API.
        if (CommonUtils.isNetworkAvailable(this)) {
            String clientId = Preference.getString(this, Constants.CLIENT_ID);
            String clientSecret = Preference.getString(this, Constants.CLIENT_SECRET);

            if (clientId == null || clientSecret == null) {
                String clientCredentials = Preference.getString(this, Constants.PreferenceFlag.SHARED_PREF_CLIENT_CREDENTIALS);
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
                        CommonDialogUtils.stopProgressDialog(progressDialog);
                        showInternalServerErrorMessage();
                    }
                } else {
                    String msg = "error occurred while retrieving client credentials";
                    Log.e(TAG, msg);
                    CommonDialogUtils.stopProgressDialog(progressDialog);
                    showInternalServerErrorMessage();
                }
            } else {
                initializeIDPLib(clientId, clientSecret);
            }

        } else {
            CommonDialogUtils.stopProgressDialog(progressDialog);
            CommonDialogUtils.showNetworkUnavailableMessage(this);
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
        String prefIP = Preference.getString(AuthenticationActivity.this, Constants.PreferenceFlag.IP);

        if (prefIP != null) {
            serverIP = prefIP;
        }
        if (serverIP != null && !serverIP.isEmpty()) {
            ServerConfig utils = new ServerConfig();
            utils.setServerIP(serverIP);
            String serverURL = utils.getServerURL(this) + Constants.OAUTH_ENDPOINT;
            Editable tenantDomain = etDomain.getText();

            boolean tenantDomainExists = tenantDomain != null && !tenantDomain.toString().trim().isEmpty();
            if (tenantDomainExists) {
                username = etUsername.getText().toString().trim() +
                        Constants.AT_SYMBOL + tenantDomain.toString().trim();
            } else {
                username = etUsername.getText().toString().trim();
            }

            Preference.putString(this, Constants.CLIENT_ID, clientKey);
            Preference.putString(this, Constants.CLIENT_SECRET, clientSecret);

            CredentialInfo info = new CredentialInfo();
            info.setClientID(clientKey);
            info.setClientSecret(clientSecret);
            info.setUsername(username);

            info.setPassword(passwordVal);
            info.setTokenEndPoint(serverURL);

            if (adminAccessToken != null) {
                info.setAdminAccessToken(adminAccessToken);
            }

            //adding device-specific scope
            String deviceScope = "device_" + CommonUtils.getAndroidId(this);
            info.setScopes(deviceScope);

            if (tenantDomainExists) {
                info.setTenantDomain(tenantDomain.toString().trim());
            }

            IdentityProxy.getInstance().init(info, AuthenticationActivity.this, this.getApplicationContext());
        }
    }


    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        if (requestCode == ACTIVATION_REQUEST) {
            if (resultCode == Activity.RESULT_OK) {
                checkManifestPermissions();
                CommonUtils.callSystemApp(this, null, null, null);
                Log.i("onActivityResult", "Administration enabled!");
            } else {
                Log.i("onActivityResult", "Administration enable FAILED!");
                startDeviceAdminPrompt();
            }
        }

        if (requestCode == Constants.READ_NETWORK_USAGE_REQUEST_CODE) {
            // Once we returned form read network usage settings, we need to request permissions for write settings.
            requestWriteSettingsPermission();
        }

        if (requestCode == Constants.WRITE_SETTINGS_REQUEST_CODE){
            // Once we returned form write settings, we need to request permissions for do not disturb permission
            requestDoNotDisturbPermission();
        }

        if (requestCode == Constants.DO_NOT_DISTURB_REQUEST_CODE) {
            // Once we enabled the do not disturb for agent, we are proceeding with pulling
            // configuration from the server.
            getConfigurationsFromServer();
        }
    }

    @Override
    public void onAPIAccessReceive(String status) {
        if (status != null) {
            switch (status.trim()) {
                case Constants.Status.SUCCESSFUL:
                    CommonDialogUtils.stopProgressDialog(progressDialog);
                    if (isReLogin) {
                        runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                Toast.makeText(AuthenticationActivity.this, R.string.authentication_successful, Toast.LENGTH_LONG).show();
                            }
                        });
                        Intent intent = new Intent(this, AgentForegroundService.class);
                        intent.setAction(Constants.AGENT_FOREGROUND_START_ACTION);
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            startForegroundService(intent);
                        } else {
                            startService(intent);
                        }

                        Preference.removePreference(AuthenticationActivity.this, Constants.TOKEN_EXPIRED);
                        NotificationManager mNotificationManager = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
                        if (mNotificationManager != null) {
                            mNotificationManager.cancel(Constants.TOKEN_EXPIRED, Constants.SIGN_IN_NOTIFICATION_ID);
                        } else {
                            Log.e(TAG, "Notification manager unavailable");
                        }
                        finish();
                    } else {
                        Preference.putString(AuthenticationActivity.this, Constants.USERNAME, username);
                        // Check network connection availability before calling the API.
                        if (CommonUtils.isNetworkAvailable(AuthenticationActivity.this)) {
                            getLicense();
                        } else {
                            CommonDialogUtils.showNetworkUnavailableMessage(AuthenticationActivity.this);
                        }
                    }
                    break;
                case Constants.Status.AUTHENTICATION_FAILED:
                    showAuthenticationError();
                    // clearing client credentials from shared memory
                    CommonUtils.clearClientCredentials(AuthenticationActivity.this);
                    break;
                case Constants.Status.INTERNAL_SERVER_ERROR:
                    showInternalServerErrorMessage();
                    break;
                default:
                    showAuthCommonErrorMessage();
                    break;
            }
        } else {
            showAuthCommonErrorMessage();
        }

    }

    /**
     * Initialize get device license agreement. Check if the user has already
     * agreed to license agreement
     */
    private void getLicense() {
        deviceType = Preference.getString(this, Constants.DEVICE_TYPE);

        if (deviceType == null) {
            deviceType = Constants.DEFAULT_OWNERSHIP;
            Preference.putString(this, Constants.DEVICE_TYPE, deviceType);
        }

        if (deviceType != null && Constants.OWNERSHIP_BYOD.equals(deviceType.trim())) {
            if (Constants.SKIP_LICENSE) {
                Preference.putBoolean(this, Constants.PreferenceFlag.IS_AGREED, true);
            }
            boolean isAgreed = Preference.getBoolean(this, Constants.PreferenceFlag.IS_AGREED);
            if (!isAgreed) {
                final OnCancelListener cancelListener = new OnCancelListener() {
                    @Override
                    public void onCancel(DialogInterface arg0) {
                        CommonDialogUtils.getAlertDialogWithOneButtonAndTitle(AuthenticationActivity.this,
                                getResources().getString(R.string.error_enrollment_failed_detail),
                                getResources().getString(R.string.error_enrollment_failed),
                                getResources().getString(R.string.button_ok), null);
                    }
                };

                AuthenticationActivity.this.runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (progressDialog != null) {
                            CommonDialogUtils.stopProgressDialog(progressDialog);
                        }
                        progressDialog = CommonDialogUtils.showProgressDialog(AuthenticationActivity.this,
                                getResources().getString(
                                        R.string.dialog_license_agreement),
                                getResources().getString(
                                        R.string.dialog_please_wait),
                                cancelListener);
                    }
                });

                // Check network connection availability before calling the API.
                if (CommonUtils.isNetworkAvailable(this)) {
                    getLicenseFromServer();
                } else {
                    CommonDialogUtils.stopProgressDialog(progressDialog);
                    CommonDialogUtils.showNetworkUnavailableMessage(this);
                }

            } else {
                startDeviceAdminPrompt();
            }
        } else if (deviceType != null) {
            checkManifestPermissions();
        }

    }

    /**
     * Retriever license agreement details from the server.
     */
    private void getLicenseFromServer() {
        String ipSaved = Constants.DEFAULT_HOST;
        String prefIP = Preference.getString(getApplicationContext(), Constants.PreferenceFlag.IP);
        if (prefIP != null) {
            ipSaved = prefIP;
        }

        if (ipSaved != null && !ipSaved.isEmpty()) {
            ServerConfig utils = new ServerConfig();
            utils.setServerIP(ipSaved);
            CommonUtils.callSecuredAPI(AuthenticationActivity.this,
                    utils.getAPIServerURL(this) + Constants.LICENSE_ENDPOINT,
                    HTTP_METHODS.GET, null, AuthenticationActivity.this,
                    Constants.LICENSE_REQUEST_CODE
            );
        } else {
            Log.e(TAG, "There is no valid IP to contact the server");
        }
    }

    /**
     * Retriever configurations from the server.
     */
    private void checkManifestPermissions() {
        String[] requiredPermissions = new String[]{Manifest.permission.READ_PHONE_STATE,
                Manifest.permission.ACCESS_COARSE_LOCATION,
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.WRITE_EXTERNAL_STORAGE,
                Manifest.permission.RECORD_AUDIO,
                Manifest.permission.PROCESS_OUTGOING_CALLS,
                Manifest.permission.READ_CONTACTS};

        List<String> permissionsNotGranted = new ArrayList<>();
        for (String permission : requiredPermissions) {
            if (ActivityCompat.checkSelfPermission(AuthenticationActivity.this, permission)
                    != PackageManager.PERMISSION_GRANTED) {
                permissionsNotGranted.add(permission);
            }
        }

        if (permissionsNotGranted.isEmpty()) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                requestDataUsagePermission();
            } else {
                requestWriteSettingsPermission();
            }
        } else {
            ActivityCompat.requestPermissions(AuthenticationActivity.this,
                    permissionsNotGranted.toArray(new String[0]), PERMISSION_REQUEST);
        }
    }

    @RequiresApi(api = Build.VERSION_CODES.LOLLIPOP)
    private void requestDataUsagePermission() {
        AppOpsManager appOps = (AppOpsManager) getSystemService(Context.APP_OPS_SERVICE);
        if (appOps != null) {
            int mode = appOps.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS,
                    android.os.Process.myUid(), Constants.AGENT_PACKAGE);
            boolean granted = false;
            if (mode == AppOpsManager.MODE_DEFAULT) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    granted = (this.checkCallingOrSelfPermission(
                            Manifest.permission.PACKAGE_USAGE_STATS) == PackageManager.PERMISSION_GRANTED);
                }
            } else {
                granted = (mode == AppOpsManager.MODE_ALLOWED);
            }
            if (!granted) {
                // Seems device is compatible with usage reporting, but its not enabled for the agent.
                // Requesting to enable it.
                CommonDialogUtils.getAlertDialogWithOneButtonAndTitle(this,
                        getResources().getString(R.string.dialog_read_network_usage_title),
                        getResources().getString(R.string.dialog_read_network_usage_message),
                        getResources().getString(R.string.button_ok), readNetworkUsageClickListener);
                return;
            } else {
                if (Constants.DEBUG_MODE_ENABLED) {
                    Log.d(TAG, "Data usage monitoring permissions granted already");
                }
            }
        } else {
            Log.w(TAG, "AppOpsManager unavailable.");
        }
        requestWriteSettingsPermission();
    }

    private void requestWriteSettingsPermission() {
        //noinspection ConstantConditions
        if (Constants.OWNERSHIP_COSU.equals(Constants.DEFAULT_OWNERSHIP)) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.System.canWrite(this)) {
                CommonDialogUtils.getAlertDialogWithOneButtonAndTitle(this,
                        getResources().getString(R.string.dialog_write_settings_title),
                        getResources().getString(R.string.dialog_write_settings_message),
                        getResources().getString(R.string.button_ok),
                        new DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(DialogInterface dialog, int which) {
                                Intent intent = new Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS);
                                startActivityForResult(intent, Constants.WRITE_SETTINGS_REQUEST_CODE);
                            }
                        });
            }
        } else {
            requestDoNotDisturbPermission();
        }
    }

    private void requestDoNotDisturbPermission() {
        NotificationManager notificationManager = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT > Build.VERSION_CODES.M
                && !devicePolicyManager.isProfileOwnerApp(Constants.AGENT_PACKAGE)
                && notificationManager != null
                && !notificationManager.isNotificationPolicyAccessGranted()) {
            Intent intent = new Intent(
                    android.provider.Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS);
            if (intent.resolveActivity(getPackageManager()) == null) {
                Log.i(TAG, "Do not disturb permission does not support for this device.");
                getConfigurationsFromServer();
                return;
            }
            CommonDialogUtils.getAlertDialogWithOneButtonAndTitle(this,
                    getResources().getString(R.string.dialog_do_not_distrub_title),
                    getResources().getString(R.string.dialog_do_not_distrub_message),
                    getResources().getString(R.string.button_ok), doNotDisturbClickListener);
        } else {
            getConfigurationsFromServer();
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode,
                                           @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        if (requestCode == PERMISSION_REQUEST) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                requestDataUsagePermission();
            } else {
                requestWriteSettingsPermission();
            }
        }
    }

    private final DialogInterface.OnClickListener senderIdFailedClickListener =
            new DialogInterface.OnClickListener() {
                @Override
                public void onClick(DialogInterface dialog,
                                    int which) {
                    btnSignIn.setBackgroundResource(R.drawable.btn_orange);
                    btnSignIn.setTextColor(ContextCompat.getColor(AuthenticationActivity.this, R.color.white));
                    btnSignIn.setEnabled(true);
                }
            };
    private final DialogInterface.OnClickListener dialogClickListener = new DialogInterface.OnClickListener() {
        @Override
        public void onClick(DialogInterface dialog, int which) {
            switch (which) {
                case DialogInterface.BUTTON_POSITIVE:
                    getClientCredentials();
                    dialog.dismiss();
                    break;
                case DialogInterface.BUTTON_NEGATIVE:
                    dialog.dismiss();
                    break;
                case DialogInterface.BUTTON_NEUTRAL:
                    dialog.dismiss();
                    break;
                default:
                    break;
            }
        }
    };

    /**
     * Retriever configurations from the server.
     */
    private void getConfigurationsFromServer() {
        final OnCancelListener cancelListener = new OnCancelListener() {

            @Override
            public void onCancel(DialogInterface arg0) {
                CommonDialogUtils.getAlertDialogWithOneButtonAndTitle(AuthenticationActivity.this,
                        getResources().getString(R.string.error_enrollment_failed_detail),
                        getResources().getString(R.string.error_enrollment_failed),
                        getResources().getString(R.string.button_ok), null);
            }
        };
        AuthenticationActivity.this.runOnUiThread(new Runnable() {
            @Override
            public void run() {
                progressDialog =
                        CommonDialogUtils.showProgressDialog(AuthenticationActivity.this,
                                getResources().getString(
                                        R.string.dialog_sender_id),
                                getResources().getString(
                                        R.string.dialog_please_wait),
                                cancelListener);
            }
        });

        String ipSaved = Constants.DEFAULT_HOST;
        String prefIP = Preference.getString(getApplicationContext(), Constants.PreferenceFlag.IP);
        if (prefIP != null) {
            ipSaved = prefIP;
        }

        if (ipSaved != null && !ipSaved.isEmpty()) {
            ServerConfig utils = new ServerConfig();
            utils.setServerIP(ipSaved);
            CommonUtils.callSecuredAPI(this,
                    utils.getAPIServerURL(this) + Constants.CONFIGURATION_ENDPOINT,
                    HTTP_METHODS.GET, null, AuthenticationActivity.this,
                    Constants.CONFIGURATION_REQUEST_CODE
            );
        } else {
            Log.e(TAG, "There is no valid IP to contact the server");
        }
    }

    @Override
    public void onReceiveAPIResult(Map<String, String> result, int requestCode) {
        if (requestCode == Constants.LICENSE_REQUEST_CODE) {
            manipulateLicenseResponse(result);
        } else if (requestCode == Constants.CONFIGURATION_REQUEST_CODE) {
            manipulateConfigurationResponse(result);
        }
    }

    /**
     * Manipulates the Configuration response received from server.
     *
     * @param result the result of the configuration request
     */
    private void manipulateConfigurationResponse(Map<String, String> result) {
        boolean proceedNext = true;
        String responseStatus;
        CommonDialogUtils.stopProgressDialog(progressDialog);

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
                                if (param.getString(Constants.PreferenceFlag.SHARED_PREF_CONFIG_KEY).trim().equals(
                                        Constants.PreferenceFlag.NOTIFIER_TYPE)) {
                                    String type = param.getString(Constants.PreferenceFlag.SHARED_PREF_CONFIG_VALUE).trim();
                                    if (type.equals(String.valueOf(Constants.NOTIFIER_TYPE_FCM))) {
                                        Preference.putString(this, Constants.PreferenceFlag.NOTIFIER_TYPE,
                                                Constants.NOTIFIER_FCM);
                                    } else {
                                        Preference.putString(this, Constants.PreferenceFlag.NOTIFIER_TYPE,
                                                Constants.NOTIFIER_LOCAL);
                                    }
                                } else if (param.getString(Constants.PreferenceFlag.SHARED_PREF_CONFIG_KEY).trim().
                                        equals(Constants.PreferenceFlag.SHARED_PREF_FREQUENCY) && !param.getString(
                                        Constants.PreferenceFlag.SHARED_PREF_CONFIG_VALUE).trim().isEmpty()) {
                                    Preference.putInt(this, Constants.PreferenceFlag.SHARED_PREF_FREQUENCY,
                                            Integer.valueOf(param.getString(Constants.PreferenceFlag.SHARED_PREF_CONFIG_VALUE).trim()));
                                } else if (param.getString(Constants.PreferenceFlag.SHARED_PREF_CONFIG_KEY).trim().
                                        equals(Constants.PreferenceFlag.SHARED_PREF_GCM)) {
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
                showAuthenticationError();
                proceedNext = false;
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
        if (proceedNext) {
            if (CommonUtils.isServiceNotRunning(this, LocationService.class)) {
                Intent serviceIntent = new Intent(this, LocationService.class);
                startService(serviceIntent);
            }
            loadNextActivity();
        }
    }

    private void setDefaultNotifier() {
        Preference.putString(this, Constants.PreferenceFlag.NOTIFIER_TYPE, Constants.NOTIFIER_LOCAL);
        Preference.putInt(this, Constants.PreferenceFlag.SHARED_PREF_FREQUENCY,
                Constants.DEFAULT_INTERVAL);
    }


    /**
     * Manipulates the License agreement response received from server.
     *
     * @param result the result of the license agreement request
     */
    private void manipulateLicenseResponse(Map<String, String> result) {
        String responseStatus;
        CommonDialogUtils.stopProgressDialog(progressDialog);

        if (result != null) {
            responseStatus = result.get(Constants.STATUS);
            if (Constants.Status.SUCCESSFUL.equals(responseStatus)) {
                String licenseAgreement = result.get(Constants.RESPONSE);

                if (licenseAgreement != null) {
                    Preference.putString(this, Constants.PreferenceFlag.SHARED_PREF_EULA, licenseAgreement);
                    showAgreement(licenseAgreement, getString(R.string.txt_policy_agreement));
                } else {
                    CommonUtils.clearClientCredentials(this);
                    showErrorMessage(
                            getResources().getString(R.string.error_enrollment_failed_detail),
                            getResources().getString(R.string.error_enrollment_failed));
                }

            } else if (Constants.Status.INTERNAL_SERVER_ERROR.equals(responseStatus)) {
                CommonUtils.clearClientCredentials(this);
                showInternalServerErrorMessage();
            } else if (Constants.Status.UNAUTHORIZED.equals(responseStatus)) {
                String response = result.get(Constants.RESPONSE);
                Log.e(TAG, "Unauthorized :" + response);
                showAuthenticationError();
            } else {
                CommonUtils.clearClientCredentials(this);
                showEnrollmentFailedErrorMessage(responseStatus);
            }

        } else {
            CommonUtils.clearClientCredentials(this);
            showEnrollmentFailedErrorMessage(null);
        }
    }

    private void showNoSystemAppDialog() {
        AlertDialog.Builder alertDialog =
                CommonDialogUtils.getAlertDialogWithNeutralButtonAndTitle(this,
                        getResources().getString(R.string.dialog_title_system_app_required),
                        getResources().getString(R.string.dialog_system_app_required),
                        getResources().getString(R.string.button_ok),
                        dialogClickListener);
        alertDialog.show();
    }

    private void showErrorMessage(String message, String title) {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setMessage(message);
        builder.setTitle(title);
        builder.setCancelable(true);
        builder.setPositiveButton(getResources().getString(R.string.button_ok),
                new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface dialog, int id) {
                        cancelEntry();
                        dialog.dismiss();
                    }
                }
        );
        AlertDialog alert = builder.create();
        alert.show();
    }

    /**
     * Show the license text retrieved from the server.
     *
     * @param licenseText Message text to be shown as the license.
     * @param title       Title of the license.
     */
    private void showAgreement(final String licenseText, @SuppressWarnings("SameParameterValue") final String title) {
        AuthenticationActivity.this.runOnUiThread(new Runnable() {
            @Override
            public void run() {
                final Dialog dialog = new Dialog(AuthenticationActivity.this, R.style.Dialog);
                dialog.setContentView(R.layout.dialog_license);
                dialog.setCancelable(false);

                WebView webView = dialog.findViewById(R.id.webViewLicense);
                webView.loadDataWithBaseURL(null, licenseText, Constants.MIME_TYPE,
                        Constants.ENCODING_METHOD, null);

                TextView textViewTitle = dialog.findViewById(R.id.textViewDeviceNameTitle);
                textViewTitle.setText(title);

                Button btnAgree = dialog.findViewById(R.id.dialogButtonOK);
                Button btnCancel = dialog.findViewById(R.id.dialogButtonCancel);

                btnAgree.setOnClickListener(new OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        Preference.putBoolean(AuthenticationActivity.this, Constants.PreferenceFlag.IS_AGREED, true);
                        dialog.dismiss();
                        //load the next intent based on ownership type
                        startDeviceAdminPrompt();
                    }
                });

                btnCancel.setOnClickListener(new OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        dialog.dismiss();
                        CommonUtils.clearClientCredentials(AuthenticationActivity.this);
                        cancelEntry();
                    }
                });

                dialog.setOnKeyListener(new DialogInterface.OnKeyListener() {
                    @Override
                    public boolean onKey(DialogInterface dialog, int keyCode, KeyEvent event) {
                        if (keyCode == KeyEvent.KEYCODE_SEARCH &&
                                event.getRepeatCount() == Constants.DEFAULT_REPEAT_COUNT) {
                            return true;
                        } else return keyCode == KeyEvent.KEYCODE_BACK &&
                                event.getRepeatCount() == Constants.DEFAULT_REPEAT_COUNT;
                    }
                });

                dialog.show();
            }
        });
    }

    private void loadPinCodeActivity() {
        Intent intent = new Intent(AuthenticationActivity.this, PinCodeActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
        intent.putExtra(Constants.USERNAME, usernameVal);
        startActivity(intent);
        finish();
    }

    private void loadRegistrationActivity() {
        Intent intent = new Intent(AuthenticationActivity.this, RegistrationActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
        intent.putExtra(Constants.USERNAME, usernameVal);
        startActivity(intent);
        finish();
    }

    private void cancelEntry() {
        Preference.putBoolean(this, Constants.PreferenceFlag.IS_AGREED, false);
        Preference.putBoolean(this, Constants.PreferenceFlag.REGISTERED, false);
        Preference.putString(this, Constants.PreferenceFlag.IP, null);

        Intent intentIP = new Intent(AuthenticationActivity.this, SplashActivity.class);
        intentIP.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
        startActivity(intentIP);
        finish();
    }

    /**
     * Validation done to see if the username and password fields are properly
     * entered.
     */
    private void enableSubmitIfReady() {

        boolean isReady = false;

        if (etUsername.getText().toString().length() >= 1 &&
                etPassword.getText().toString().length() >= 1) {
            isReady = true;
        }

        if (isReady) {
            btnSignIn.setBackgroundResource(R.drawable.btn_orange);
            btnSignIn.setTextColor(ContextCompat.getColor(this, R.color.white));
            btnSignIn.setEnabled(true);
        } else {
            btnSignIn.setBackgroundResource(R.drawable.btn_grey);
            btnSignIn.setTextColor(ContextCompat.getColor(this, R.color.black));
            btnSignIn.setEnabled(false);
        }
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_BACK && !isReLogin) {
            finish();
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    private final OnClickListener onClickAuthenticate = new OnClickListener() {

        @Override
        public void onClick(View view) {
            if (etUsername.getText() != null && !etUsername.getText().toString().trim().isEmpty() &&
                    etPassword.getText() != null && !etPassword.getText().toString().trim().isEmpty()) {

                passwordVal = etPassword.getText().toString().trim();
                usernameVal = etUsername.getText().toString().trim();

                if (isCloudLogin) {
                    obtainTenantDomain(usernameVal, passwordVal);
                } else {
                    proceedToAuthentication();
                }
            } else {
                if (etUsername.getText() != null && !etUsername.getText().toString().trim().isEmpty()) {
                    Toast.makeText(AuthenticationActivity.this,
                            getResources().getString(R.string.toast_error_password),
                            Toast.LENGTH_LONG).show();
                } else {
                    Toast.makeText(AuthenticationActivity.this,
                            getResources().getString(R.string.toast_error_username),
                            Toast.LENGTH_LONG).show();
                }
            }
        }
    };

    /**
     * Shows enrollment failed error.
     */
    private void showEnrollmentFailedErrorMessage(String message) {
        CommonDialogUtils.stopProgressDialog(progressDialog);
        final String messageDescription;
        String descriptionText = getResources().getString(
                R.string.error_enrollment_failed_detail);
        if (message != null) {
            messageDescription = descriptionText + " " + message;
        } else {
            messageDescription = descriptionText;
        }
        this.runOnUiThread(new Runnable() {
            @Override
            public void run() {
                CommonDialogUtils.getAlertDialogWithOneButtonAndTitle(AuthenticationActivity.this,
                        getResources().getString(
                                R.string.error_enrollment_failed),
                        messageDescription,
                        getResources().getString(
                                R.string.button_ok),
                        senderIdFailedClickListener);
            }
        });

    }

    /**
     * Shows internal server error message for authentication.
     */
    private void showInternalServerErrorMessage() {
        CommonDialogUtils.stopProgressDialog(progressDialog);
        this.runOnUiThread(new Runnable() {
            @Override
            public void run() {
                CommonDialogUtils.getAlertDialogWithOneButtonAndTitle(AuthenticationActivity.this,
                        getResources().getString(
                                R.string.title_head_connection_error),
                        getResources().getString(
                                R.string.error_internal_server),
                        getResources().getString(
                                R.string.button_ok),
                        null);
            }
        });

    }

    /**
     * Shows credentials error message for authentication.
     */
    private void showAuthenticationError() {
        CommonDialogUtils.stopProgressDialog(progressDialog);
        this.runOnUiThread(new Runnable() {
            @Override
            public void run() {
                CommonDialogUtils.getAlertDialogWithOneButtonAndTitle(AuthenticationActivity.this,
                        getResources().getString(R.string.title_head_authentication_error),
                        getResources().getString(R.string.error_authentication_failed),
                        getResources().getString(R.string.button_ok),
                        null);
            }
        });
    }

    /**
     * Shows common error message for authentication.
     */
    private void showAuthCommonErrorMessage() {
        CommonDialogUtils.stopProgressDialog(progressDialog);
        this.runOnUiThread(new Runnable() {
            @Override
            public void run() {
                CommonDialogUtils.getAlertDialogWithOneButtonAndTitle(AuthenticationActivity.this,
                        getResources().getString(
                                R.string.title_head_authentication_error),
                        getResources().getString(
                                R.string.error_for_all_unknown_authentication_failures),
                        getResources().getString(
                                R.string.button_ok),
                        null);
            }
        });

    }

    /**
     * This method is used to retrieve consumer-key and consumer-secret.
     */
    private void getClientCredentials() {
        String ipSaved = Constants.DEFAULT_HOST;
        String prefIP = Preference.getString(getApplicationContext(), Constants.PreferenceFlag.IP);
        if (prefIP != null) {
            ipSaved = prefIP;
        }
        String authenticationTitle;
        if (currentTenant != null) {
            authenticationTitle = String.format(
                    getResources().getString(R.string.dialog_registering),
                    currentTenant.getDisplayName()
            );
        } else {
            authenticationTitle = getResources().getString(R.string.dialog_authenticate);
        }
        progressDialog = ProgressDialog.show(this, authenticationTitle, getResources().
                getString(R.string.dialog_message_please_wait), true);
        if (ipSaved != null && !ipSaved.isEmpty()) {
            ServerConfig utils = new ServerConfig();
            utils.setServerIP(ipSaved);
            String applicationName = Constants.API_APPLICATION_NAME_PREFIX +
                    CommonUtils.getAndroidId(this);
            ApiRegistrationProfile apiRegistrationProfile = new ApiRegistrationProfile();
            apiRegistrationProfile.setApplicationName(applicationName);
            apiRegistrationProfile.setIsAllowedToAllDomains(false);
            apiRegistrationProfile.setIsMappingAnExistingOAuthApp(false);
            apiRegistrationProfile.setTags(SUBSCRIBED_API);
            DynamicClientManager dynamicClientManager = new DynamicClientManager(this, this);
            try {
                if (adminAccessToken != null) {
                    dynamicClientManager.getClientCredentials(adminAccessToken, utils,
                            apiRegistrationProfile);
                } else {
                    dynamicClientManager.getClientCredentials(usernameVal, passwordVal, utils,
                            apiRegistrationProfile);
                }
                Preference.putString(this, Constants.CLIENT_NAME, applicationName);
            } catch (AndroidAgentException e) {
                String message = "Client credentials generation failed";
                Log.e(TAG, message, e);
                showEnrollmentFailedErrorMessage(message);
            }
        } else {
            String message = "There is no valid IP to contact the server";
            Log.e(TAG, message);
            showEnrollmentFailedErrorMessage(message);
        }
    }

    /**
     * This method is used to bypass the intents based on the
     * ownership type.
     */
    private void loadNextActivity() {
        if (Constants.OWNERSHIP_BYOD.equalsIgnoreCase(deviceType)) {
            loadPinCodeActivity();
        } else {
            loadRegistrationActivity();
        }
    }

    @SuppressWarnings("ConstantConditions")
    @Override
    public void onAuthenticated(boolean status, int requestCode) {
        if (requestCode == Constants.AUTHENTICATION_REQUEST_CODE) {
            if (status &&
                    org.wso2.iot.agent.proxy.utils.Constants.Authenticator.AUTHENTICATOR_IN_USE.
                            equals(org.wso2.iot.agent.proxy.utils.Constants.Authenticator.
                                    MUTUAL_SSL_AUTHENTICATOR)) {
                getLicense();
            }
        }
    }

    @Override
    public void onError(String error, int requestCode) {
        String msg = "Error occurred while processing the request. \n" + error;
        Log.e(TAG, msg);
        showEnrollmentFailedErrorMessage(msg);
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
        showEnrollmentFailedErrorMessage(msg);
    }

    @Override
    public synchronized ComponentName startForegroundServiceAsUser(Intent intent, UserHandle userHandle) {
        return super.startForegroundServiceAsUser(intent, userHandle);
    }
}
