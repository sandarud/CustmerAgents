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
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.os.UserHandle;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.text.util.Linkify;
import android.util.Log;
import android.view.KeyEvent;
import android.view.View;
import android.view.View.OnClickListener;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RelativeLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.RequiresApi;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.wso2.iot.agent.AgentLogSender;
import org.wso2.iot.agent.AndroidAgentException;
import org.wso2.iot.agent.R;
import org.wso2.iot.agent.api.ResultCallBack;
import org.wso2.iot.agent.api.TenantResolverCallback;
import org.wso2.iot.agent.api.TenantResolverHandler;
import org.wso2.iot.agent.beans.ApiRegistrationProfile;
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
import org.wso2.iot.agent.services.GestureDispatchService;
import org.wso2.iot.agent.services.OptimizedLocationService;
import org.wso2.iot.agent.services.location.LocationService;
import org.wso2.iot.agent.utils.CommonDialogUtils;
import org.wso2.iot.agent.utils.CommonUtils;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import static org.wso2.iot.agent.utils.CommonUtils.checkAccessibilityServiceEnabled;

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
    private static final String[] SUBSCRIBED_API = new String[]{"android", "device_management"};
    private Tenant currentTenant;
    private DevicePolicyManager devicePolicyManager;

    @SuppressLint("SetTextI18n")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        devicePolicyManager = (DevicePolicyManager) getSystemService(Context.DEVICE_POLICY_SERVICE);

        setContentView(R.layout.activity_authentication);
        RelativeLayout relativeLayout = this.findViewById(R.id.relavtiveLayoutAuthentication);
        AgentLogSender.log(this, "on create");

        if (Constants.OWNERSHIP_COSU.equals(Preference.getString(this,
                Constants.PreferenceFlag.SHARED_PREF_REG_TYPE))) {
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
        btnSignIn.setBackgroundResource(R.drawable.btn_disabled);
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
            String[] nameAndDomain = new String[0];
            String tenantedUserName = Preference.getString(this, Constants.USERNAME);
            if (tenantedUserName != null) {
                nameAndDomain = tenantedUserName.split(Constants.AT_SYMBOL);
            }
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
            Linkify.TransformFilter transformFilter = (match, url) -> Constants.SIGN_UP_URL;
            Pattern pattern = Pattern.compile(getResources().getString(R.string.txt_sign_up_linkify));
            Linkify.addLinks(textViewSignUp, pattern, null, null, transformFilter);
        } else {
            textViewSignUp.setVisibility(View.GONE);
        }

        if (Constants.HIDE_LOGIN_UI) {
            loginLayout.setVisibility(View.GONE);
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP && Constants.OWNERSHIP_COSU
                .equals(Preference.getString(this, Constants.PreferenceFlag.SHARED_PREF_REG_TYPE))) {
            startLockTask();
        }

        if (Constants.OWNERSHIP_COSU
                .equals(Preference.getString(this, Constants.PreferenceFlag.SHARED_PREF_REG_TYPE))
                && Constants.DISPLAY_WIPE_DEVICE_BUTTON) {
            TextView textViewWipeData = findViewById(R.id.textViewWipeData);
            textViewWipeData.setVisibility(View.VISIBLE);
            textViewWipeData.setOnClickListener(view -> new AlertDialog.Builder(AuthenticationActivity.this)
                    .setTitle(getString(R.string.app_name))
                    .setMessage(R.string.wipe_confirmation)
                    .setPositiveButton(android.R.string.yes, (dialog, whichButton) -> {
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
                    })
                    .setNegativeButton(android.R.string.no, null)
                    .show());
        }

        ImageView logo = findViewById(R.id.imageViewLogo);
        if (Constants.COSU_SECRET_EXIT) {
            logo.setOnClickListener(v -> {
                kioskExit++;
                if (kioskExit == 6) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                        stopLockTask();
                    }
                    finish();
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

        if (Constants.OWNERSHIP_COSU
                .equals(Preference.getString(this, Constants.PreferenceFlag.SHARED_PREF_REG_TYPE))) {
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

    private final DialogInterface.OnClickListener doNotDisturbClickListener = (dialog, which) -> {
        // This is to handle permission obtaining for Android N devices where operations such
        // as mute that can cause a device to go into "do not disturb" will need additional
        // permission.
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
            Intent intent = new Intent(
                    Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS);
            startActivityForResult(intent, Constants.DO_NOT_DISTURB_REQUEST_CODE);
        }
    };

    private final DialogInterface.OnClickListener readNetworkUsageClickListener = (dialog, which) -> {
        // This is to handle permission obtaining for Android Lollipop devices in order to grant network
        // usage monitoring.
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.LOLLIPOP) {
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
                                (dialog, which) -> {
                                    currentTenant = tenants.get(which);
                                    etDomain.setText(currentTenant.getTenantDomain());
                                    proceedToAuthentication();
                                    dialog.dismiss();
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
        String serverURL = CommonUtils.getServerURL(this) + Constants.OAUTH_ENDPOINT;
        Editable tenantDomain = etDomain.getText();

        boolean tenantDomainExists = tenantDomain != null && !tenantDomain.toString().trim().isEmpty();
        if (tenantDomainExists) {
            username = etUsername.getText().toString().trim() + Constants.AT_SYMBOL + tenantDomain.toString().trim();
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
        String deviceScope = "device_" + CommonUtils.getDeviceId(this);
        info.setScopes(deviceScope);

        if (tenantDomainExists) {
            info.setTenantDomain(tenantDomain.toString().trim());
        }

        IdentityProxy.getInstance().init(info, AuthenticationActivity.this, this.getApplicationContext());
    }


    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        Log.e(TAG, "Request code : " + requestCode);
        super.onActivityResult(requestCode, resultCode, data);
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

        if (requestCode == Constants.WRITE_SETTINGS_REQUEST_CODE) {
            // Once we returned form write settings, we need to request permissions for do not disturb permission
            requestDoNotDisturbPermission();
        }

        if (requestCode == Constants.DO_NOT_DISTURB_REQUEST_CODE) {
            requestFullFillAccess();
        }

        if (requestCode == Constants.ALL_FILE_ACCESS_REQUEST_CODE) {
            enableAccessibilityService();
        }

        if (requestCode == Constants.ACCESSIBILITY_REQUEST_CODE) {
            // Once we enabled the accessibility for agent, we are proceeding with pulling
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
                        runOnUiThread(() -> Toast.makeText(AuthenticationActivity.this, R.string.authentication_successful, Toast.LENGTH_LONG).show());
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
        String deviceType = Preference.getString(this, Constants.PreferenceFlag.SHARED_PREF_REG_TYPE);

        if (deviceType != null && Constants.OWNERSHIP_BYOD.equals(deviceType.trim())) {
            if (Constants.SKIP_LICENSE) {
                Preference.putBoolean(this, Constants.PreferenceFlag.IS_AGREED, true);
            }
            boolean isAgreed = Preference.getBoolean(this, Constants.PreferenceFlag.IS_AGREED);
            if (!isAgreed) {
                final OnCancelListener cancelListener = arg0 -> CommonDialogUtils.getAlertDialogWithOneButtonAndTitle(AuthenticationActivity.this,
                        getResources().getString(R.string.error_enrollment_failed_detail),
                        getResources().getString(R.string.error_enrollment_failed),
                        getResources().getString(R.string.button_ok), null);

                AuthenticationActivity.this.runOnUiThread(() -> {
                    if (progressDialog != null) {
                        CommonDialogUtils.stopProgressDialog(progressDialog);
                    }
                    progressDialog = CommonDialogUtils.showProgressDialog(AuthenticationActivity.this,
                            getResources().getString(
                                    R.string.dialog_license_agreement),
                            getResources().getString(
                                    R.string.dialog_please_wait),
                            cancelListener);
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
            return;
        }

        if (deviceType == null) {
            final AlertDialog.Builder builder =
                    CommonDialogUtils.getAlertDialogWithOneButton(this,
                            getResources().getString(R.string.error_no_device_type),
                            getResources().getString(R.string.button_ok),
                            null
                    );
            new Handler(Looper.getMainLooper()).post(builder::show);
            return;
        }
        checkManifestPermissions();
    }

    /**
     * Retriever license agreement details from the server.
     */
    private void getLicenseFromServer() {
        CommonUtils.callSecuredAPI(AuthenticationActivity.this,
                CommonUtils.getServerURL(this) + Constants.LICENSE_ENDPOINT,
                HTTP_METHODS.GET, null, AuthenticationActivity.this,
                Constants.LICENSE_REQUEST_CODE);
    }

    /**
     * Retriever configurations from the server.
     */
    private void checkManifestPermissions() {
        List<String> permissionsNotGranted = new ArrayList<>();
        for (String permission : Constants.ANDROID_GENERAL_PERMISSIONS) {
            if (ActivityCompat.checkSelfPermission(AuthenticationActivity.this, permission)
                    != PackageManager.PERMISSION_GRANTED) {
                permissionsNotGranted.add(permission);
            }
        }

        // Only relevant to BYOD. Google mandates to add a description to explain location usage
        if (!permissionsNotGranted.isEmpty()) {
            if (permissionsNotGranted.contains(Manifest.permission.ACCESS_FINE_LOCATION)) {
                DialogInterface.OnClickListener locationAccessClickListener = (dialog, which) -> {
                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.LOLLIPOP) {
                        popPermissions();
                    }
                };
                CommonDialogUtils.getAlertDialogWithOneButtonAndTitle(this,
                        getResources().getString(R.string.dialog_location_usage_title),
                        getResources().getString(R.string.dialog_location_usage_message),
                        getResources().getString(R.string.button_ok), locationAccessClickListener);
            } else {
                popPermissions();
            }
        } else {
            popPermissions();
        }
    }

    private void popPermissions() {
        List<String> permissionsNotGranted = new ArrayList<>();
        for (String permission : Constants.ANDROID_GENERAL_PERMISSIONS) {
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
        if (!Constants.ASK_TO_PERMIT_NETWORK_USAGE_ACCESS) {
            requestWriteSettingsPermission();
            return;
        }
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

    private void requestFullFillAccess() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && !Environment.isExternalStorageManager()) {
            CommonDialogUtils.getAlertDialogWithOneButtonAndTitle(this,
                    getResources().getString(R.string.dialog_all_fill_title),
                    getResources().getString(R.string.dialog_all_fill_message),
                    getResources().getString(R.string.button_ok),
                    (dialog, which) -> {
                        Intent intent = new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION);
                        startActivityForResult(intent, Constants.ALL_FILE_ACCESS_REQUEST_CODE);
                    });
        } else {
            Log.i(TAG, "Already has file access or bellow Android 11");
            onActivityResult(Constants.ALL_FILE_ACCESS_REQUEST_CODE, -1, null);
        }
    }

    private void enableAccessibilityService() {
        if (!Constants.ASK_TO_ENABLE_ACCESSIBILITY_SERVICE) {
            onActivityResult(Constants.ACCESSIBILITY_REQUEST_CODE, -1, null);
            return;
        }
        if(!checkAccessibilityServiceEnabled(this, GestureDispatchService.class)){
            DialogInterface.OnClickListener enableAccessibilityServiceClickListener = (dialog, which) -> {
                // This is to enable accessibility service for remote touch inputs
                Intent intent = new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS);
                startActivityForResult(intent, Constants.ACCESSIBILITY_REQUEST_CODE);
            };
            DialogInterface.OnClickListener skipAccessibilityServiceClickListener = (dialog, which) -> {
                onActivityResult(Constants.ACCESSIBILITY_REQUEST_CODE, -1, null);
            };
            AlertDialog.Builder alertDialogWithTwoButtonAndTitle = CommonDialogUtils.getAlertDialogWithTwoButtonAndTitle(this,
                    getResources().getString(R.string.accessibility_service_label),
                    getResources().getString(R.string.accessibility_service_description),
                    getResources().getString(R.string.button_agree),
                    getResources().getString(R.string.button_cancel),
                    enableAccessibilityServiceClickListener,
                    skipAccessibilityServiceClickListener);
            new Handler(Looper.getMainLooper()).post(alertDialogWithTwoButtonAndTitle::show);
            Preference.putBoolean(this, Constants.ACCESSIBILITY_SERVICE_CHECKED_AT_ENROLLMENT, true);
            return;
        } else{
            if (Constants.DEBUG_MODE_ENABLED) {
                Log.d(TAG, "Accessibility service is already enabled");
            }
            onActivityResult(Constants.ACCESSIBILITY_REQUEST_CODE, -1, null);
        }
    }

    private void requestWriteSettingsPermission() {
        if (Constants.OWNERSHIP_COSU
                .equals(Preference.getString(this, Constants.PreferenceFlag.SHARED_PREF_REG_TYPE))) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.System.canWrite(this)) {
                CommonDialogUtils.getAlertDialogWithOneButtonAndTitle(this,
                        getResources().getString(R.string.dialog_write_settings_title),
                        getResources().getString(R.string.dialog_write_settings_message),
                        getResources().getString(R.string.button_ok),
                        (dialog, which) -> {
                            Intent intent = new Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS);
                            startActivityForResult(intent, Constants.WRITE_SETTINGS_REQUEST_CODE);
                        });
            }
        } else {
            requestDoNotDisturbPermission();
        }
    }

    private void requestDoNotDisturbPermission() {
        if (!Constants.ASK_TO_PERMIT_DO_NOT_DISTURB_ACCESS) {
            onActivityResult(Constants.DO_NOT_DISTURB_REQUEST_CODE, -1, null);
            return;
        }
        NotificationManager notificationManager = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT > Build.VERSION_CODES.M
                && !devicePolicyManager.isProfileOwnerApp(Constants.AGENT_PACKAGE)
                && notificationManager != null
                && !notificationManager.isNotificationPolicyAccessGranted()) {
            Intent intent = new Intent(
                    android.provider.Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS);
            if (intent.resolveActivity(getPackageManager()) == null) {
                Log.i(TAG, "Do not disturb permission does not support for this device.");
                onActivityResult(Constants.DO_NOT_DISTURB_REQUEST_CODE, -1, null);
                return;
            }
            CommonDialogUtils.getAlertDialogWithOneButtonAndTitle(this,
                    getResources().getString(R.string.dialog_do_not_distrub_title),
                    getResources().getString(R.string.dialog_do_not_distrub_message),
                    getResources().getString(R.string.button_ok), doNotDisturbClickListener);
        } else {
            onActivityResult(Constants.DO_NOT_DISTURB_REQUEST_CODE, -1, null);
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
                    btnSignIn.setBackgroundResource(R.drawable.btn_prominent);
                    btnSignIn.setTextColor(ContextCompat.getColor(AuthenticationActivity.this, R.color.white));
                    btnSignIn.setEnabled(true);
                }
            };
    private final DialogInterface.OnClickListener dialogClickListener = (dialog, which) -> {
        switch (which) {
            case DialogInterface.BUTTON_POSITIVE:
                getClientCredentials();
            case DialogInterface.BUTTON_NEGATIVE:
            case DialogInterface.BUTTON_NEUTRAL:
                dialog.dismiss();
                break;
            default:
                break;
        }
    };

    /**
     * Retriever configurations from the server.
     */
    private void getConfigurationsFromServer() {
        final OnCancelListener cancelListener = arg0 ->
                CommonDialogUtils.getAlertDialogWithOneButtonAndTitle(AuthenticationActivity.this,
                        getResources().getString(R.string.error_enrollment_failed_detail),
                        getResources().getString(R.string.error_enrollment_failed),
                        getResources().getString(R.string.button_ok), null);
        AuthenticationActivity.this.runOnUiThread(() -> progressDialog =
                CommonDialogUtils.showProgressDialog(AuthenticationActivity.this,
                        getResources().getString(
                                R.string.dialog_sender_id),
                        getResources().getString(
                                R.string.dialog_please_wait),
                        cancelListener));

        CommonUtils.callSecuredAPI(this, CommonUtils.getServerURL(this) + Constants.CONFIGURATION_ENDPOINT,
                HTTP_METHODS.GET, null, AuthenticationActivity.this,
                Constants.CONFIGURATION_REQUEST_CODE);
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
                                String prefConfigKey = param.getString(Constants.PreferenceFlag
                                        .SHARED_PREF_CONFIG_KEY).trim();
                                String value = null;
                                if (param.has(Constants.PreferenceFlag.SHARED_PREF_CONFIG_VALUE)) {
                                    value = param.getString(Constants.PreferenceFlag
                                            .SHARED_PREF_CONFIG_VALUE).trim();
                                }
                                if (Constants.PreferenceFlag.NOTIFIER_TYPE.equals(prefConfigKey)) {
                                    if (value.equals(String.valueOf(Constants.NOTIFIER_TYPE_FCM))) {
                                        Preference.putString(this, Constants.PreferenceFlag
                                                .NOTIFIER_TYPE,Constants.NOTIFIER_FCM);
                                    } else {
                                        Preference.putString(this, Constants.PreferenceFlag
                                                .NOTIFIER_TYPE, Constants.NOTIFIER_LOCAL);
                                    }
                                } else if (Constants.PreferenceFlag.SHARED_PREF_FREQUENCY.equals(prefConfigKey)
                                        && !param.getString(Constants.PreferenceFlag
                                        .SHARED_PREF_CONFIG_VALUE).trim().isEmpty()) {
                                    Preference.putInt(this, Constants.PreferenceFlag
                                            .SHARED_PREF_FREQUENCY,Integer.parseInt(value));
                                } else if (Constants.PreferenceFlag.SHARED_PREF_GCM.equals(prefConfigKey)) {
                                    Preference.putString(this, Constants.PreferenceFlag
                                            .SHARED_PREF_SENDER_ID,value);
                                } else if (Constants.PreferenceFlag.SHARED_PREF_DEVICE_NAME_REQUIRED
                                        .equals(prefConfigKey)) {
                                    Preference.putBoolean(this, Constants.PreferenceFlag
                                            .SHARED_PREF_DEVICE_NAME_REQUIRED, Boolean.valueOf(value));
                                } else if (Constants.SERVER_VERSION.equals(prefConfigKey)) {
                                    if (!TextUtils.isEmpty(value)) {
                                        Preference.putInt(this, Constants.SERVER_VERSION,
                                                CommonUtils.getServerVersionCode(value));
                                    }
                                } else if (Constants.LOCATION_PUBLISH_FREQUENCY.equals(prefConfigKey)){
                                    Preference.putInt(this,Constants.LOCATION_PUBLISH_FREQUENCY,
                                            Integer.parseInt(value));
                                } else if (Constants.IS_CONTINUOUS_LOCATION_ENABLED.equals(prefConfigKey)){
                                    Preference.putBoolean(this,Constants.IS_CONTINUOUS_LOCATION_ENABLED,
                                            Boolean.valueOf(value));
                                } else if (Constants.IS_FIREWALL_ENABLED_CONFIG.equals(prefConfigKey)){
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
            if (CommonUtils.isServiceNotRunning(this, OptimizedLocationService.class) && Preference
                    .hasPreferenceKey(this, Constants.IS_CONTINUOUS_LOCATION_ENABLED) && Preference
                    .getBoolean(this, Constants.IS_CONTINUOUS_LOCATION_ENABLED)) {
                Intent locationServiceIntent = new Intent(this, OptimizedLocationService.class);
                startService(locationServiceIntent);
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
        builder.setPositiveButton(getResources().getString(R.string.button_ok), (dialog, id) -> {
                    cancelEntry();
                    dialog.dismiss();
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
        AuthenticationActivity.this.runOnUiThread(() -> {
            final Dialog dialog = new Dialog(AuthenticationActivity.this, R.style.Dialog);
            dialog.setContentView(R.layout.dialog_license);
            dialog.setCancelable(false);

            TextView textView = dialog.findViewById(R.id.webViewLicense);
            CommonDialogUtils.setTextAsHtml(textView, licenseText);

            TextView textViewTitle = dialog.findViewById(R.id.textViewDeviceNameTitle);
            textViewTitle.setText(title);

            Button btnAgree = dialog.findViewById(R.id.dialogButtonOK);
            Button btnCancel = dialog.findViewById(R.id.dialogButtonCancel);

            btnAgree.setOnClickListener(v -> {
                Preference.putBoolean(AuthenticationActivity.this, Constants.PreferenceFlag.IS_AGREED, true);
                dialog.dismiss();
                //load the next intent based on ownership type
                startDeviceAdminPrompt();
            });

            btnCancel.setOnClickListener(v -> {
                dialog.dismiss();
                CommonUtils.clearClientCredentials(AuthenticationActivity.this);
                cancelEntry();
            });

            dialog.setOnKeyListener((dialog1, keyCode, event) -> {
                if (keyCode == KeyEvent.KEYCODE_SEARCH &&
                        event.getRepeatCount() == Constants.DEFAULT_REPEAT_COUNT) {
                    return true;
                } else return keyCode == KeyEvent.KEYCODE_BACK &&
                        event.getRepeatCount() == Constants.DEFAULT_REPEAT_COUNT;
            });

            dialog.show();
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
        Preference.clearPreferences(this);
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
            btnSignIn.setBackgroundResource(R.drawable.btn_prominent);
            btnSignIn.setTextColor(ContextCompat.getColor(this, R.color.white));
            btnSignIn.setEnabled(true);
        } else {
            btnSignIn.setBackgroundResource(R.drawable.btn_disabled);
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
        this.runOnUiThread(() ->
                CommonDialogUtils.getAlertDialogWithOneButtonAndTitle(AuthenticationActivity.this,
                        getResources().getString(
                                R.string.error_enrollment_failed),
                        messageDescription,
                        getResources().getString(
                                R.string.button_ok),
                        senderIdFailedClickListener));
    }

    /**
     * Shows internal server error message for authentication.
     */
    private void showInternalServerErrorMessage() {
        CommonDialogUtils.stopProgressDialog(progressDialog);
        this.runOnUiThread(() ->
                CommonDialogUtils.getAlertDialogWithOneButtonAndTitle(AuthenticationActivity.this,
                        getResources().getString(
                                R.string.title_head_connection_error),
                        getResources().getString(
                                R.string.error_internal_server),
                        getResources().getString(
                                R.string.button_ok),
                        null));
    }

    /**
     * Shows credentials error message for authentication.
     */
    private void showAuthenticationError() {
        CommonDialogUtils.stopProgressDialog(progressDialog);
        this.runOnUiThread(() ->
                CommonDialogUtils.getAlertDialogWithOneButtonAndTitle(AuthenticationActivity.this,
                        getResources().getString(R.string.title_head_authentication_error),
                        getResources().getString(R.string.error_authentication_failed),
                        getResources().getString(R.string.button_ok),
                        null));
    }

    /**
     * Shows common error message for authentication.
     */
    private void showAuthCommonErrorMessage() {
        CommonDialogUtils.stopProgressDialog(progressDialog);
        this.runOnUiThread(() ->
                CommonDialogUtils.getAlertDialogWithOneButtonAndTitle(AuthenticationActivity.this,
                        getResources().getString(
                                R.string.title_head_authentication_error),
                        getResources().getString(
                                R.string.error_for_all_unknown_authentication_failures),
                        getResources().getString(
                                R.string.button_ok),
                        null));

    }

    /**
     * This method is used to retrieve consumer-key and consumer-secret.
     */
    private void getClientCredentials() {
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
        String applicationName = Constants.API_APPLICATION_NAME_PREFIX +
                CommonUtils.getDeviceId(this);
        ApiRegistrationProfile apiRegistrationProfile = new ApiRegistrationProfile();
        apiRegistrationProfile.setApplicationName(applicationName);
        apiRegistrationProfile.setIsAllowedToAllDomains(false);
        apiRegistrationProfile.setIsMappingAnExistingOAuthApp(false);
        apiRegistrationProfile.setTags(SUBSCRIBED_API);
        DynamicClientManager dynamicClientManager = new DynamicClientManager(this, this);
        try {
            if (adminAccessToken != null) {
                dynamicClientManager.getClientCredentials(adminAccessToken, apiRegistrationProfile);
            } else {
                dynamicClientManager.getClientCredentials(usernameVal, passwordVal, apiRegistrationProfile);
            }
            Preference.putString(this, Constants.CLIENT_NAME, applicationName);
        } catch (AndroidAgentException e) {
            String message = "Client credentials generation failed";
            Log.e(TAG, message, e);
            showEnrollmentFailedErrorMessage(message);
        }
    }

    /**
     * This method is used to bypass the intents based on the
     * ownership type.
     */
    private void loadNextActivity() {
        if (Constants.OWNERSHIP_BYOD.equalsIgnoreCase(Preference.getString(this,
                Constants.PreferenceFlag.SHARED_PREF_REG_TYPE))) {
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
