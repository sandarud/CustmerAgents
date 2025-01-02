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

import android.annotation.SuppressLint;
import android.app.AlertDialog;
import android.app.Dialog;
import android.app.NotificationManager;
import android.app.ProgressDialog;
import android.app.admin.DevicePolicyManager;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.ServiceConnection;
import android.content.pm.ActivityInfo;
import android.os.Build;
import android.os.Bundle;
import android.os.IBinder;
import android.os.RemoteException;
import android.os.UserHandle;
import android.text.Editable;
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

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import org.apache.commons.lang3.StringUtils;
import org.wso2.iot.agent.AgentLogSender;
import org.wso2.iot.agent.R;
import org.wso2.iot.agent.beans.Tenant;
import org.wso2.iot.agent.proxy.interfaces.APIAccessCallBack;
import org.wso2.iot.agent.services.AgentDeviceAdminReceiver;
import org.wso2.iot.agent.services.AgentForegroundService;
import org.wso2.iot.agent.utils.CommonDialogUtils;
import org.wso2.iot.agent.utils.CommonUtils;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;

import java.util.regex.Pattern;

import io.entgra.iot.agent.api.IEnrollmentService;
import io.entgra.iot.agent.api.ILicenseCallback;
import io.entgra.iot.agent.api.IResultCallback;

/**
 * Activity that captures username, password and device ownership details
 * and handles authentication.
 */
public class AuthenticationActivity extends AppCompatActivity implements APIAccessCallBack {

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
    private LinearLayout loginLayout;
    private boolean isReLogin = false;
    private int kioskExit;

    private static final int ACTIVATION_REQUEST = 47;
    private static final int PERMISSION_REQUEST = 48;
    private static final String[] SUBSCRIBED_API = new String[]{"android", "device_management"};
    private Tenant currentTenant;
    private DevicePolicyManager devicePolicyManager;
    private ComponentName cdmDeviceAdmin;

    private static String licenceText;
    private boolean mServiceBound = false;
    private IEnrollmentService enrollmentService;
    private boolean isEnrolled = false;
    private boolean isInitializing = false;
    private final BroadcastReceiver syncUpdateReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(final Context context, Intent intent) {
            if (isInitializing) {
                runOnUiThread(() -> {
                    if (progressDialog != null && progressDialog.isShowing()) {
                        progressDialog.dismiss();
                    }
                    Toast.makeText(AuthenticationActivity.this, "Device synced", Toast.LENGTH_LONG).show();
                    isEnrolled = true;

                    if (Constants.OWNERSHIP_COSU
                            .equals(Preference.getString(context, Constants.PreferenceFlag.SHARED_PREF_REG_TYPE))) {
                        Intent intent1 = new Intent(getApplicationContext(), KioskActivity.class);
                        startActivity(intent1);
                        finish();
                    } else if (Preference.getBoolean(getApplicationContext(), Constants.PreferenceFlag.IS_MANUAL_KIOSK)) {
                        Preference.putString(getApplicationContext(), Constants.PreferenceFlag.SHARED_PREF_REG_TYPE,
                                Constants.OWNERSHIP_COSU);
                        devicePolicyManager.setLockTaskPackages(cdmDeviceAdmin, new String[] { Constants.AGENT_PACKAGE });
                        Intent intent1 = new Intent(getApplicationContext(), KioskActivity.class);
                        startActivity(intent1);
                        finish();
                    } else if (CommonUtils.isDeviceOwner(AuthenticationActivity.this) &&
                            !Preference.getBoolean(getApplicationContext(), Constants.PreferenceFlag.IS_MANUAL_KIOSK)) {
                        Intent intent1 = new Intent(getApplicationContext(), AlreadyRegisteredActivity.class);
                        intent1.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                        startActivity(intent1);
                        finish();
                    } else {
                        Intent intent1 = new Intent(getApplicationContext(), PinCodeActivity.class);
                        intent1.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
                        startActivity(intent1);
                        finish();
                    }
                });
                isInitializing = false;
            }
        }
    };

    private final ServiceConnection mServiceConnection = new ServiceConnection() {

        @Override
        public void onServiceDisconnected(ComponentName name) {
            mServiceBound = false;
            Log.i(TAG, "Service disconnected");
        }

        @Override
        public void onServiceConnected(ComponentName name, IBinder service) {
            Log.i(TAG, "Service connected");
            mServiceBound = true;
            enrollmentService = IEnrollmentService.Stub.asInterface(service);

            try {
                enrollmentService.enrollmentStatus(new IResultCallback.Stub() {
                    @Override
                    public void onSuccess(String msg) {
                        isEnrolled = !msg.contains("REMOVED");
                    }

                    @Override
                    public void onFail(final String msg) {
                        Log.e(TAG, msg);
                        runOnUiThread(() -> {
                            AlertDialog.Builder alertDialog = CommonDialogUtils
                                    .getAlertDialogWithOneButtonAndTitle(AuthenticationActivity.this,
                                            getResources().getString(R.string.error_registration_failed), msg,
                                            getResources().getString(R.string.button_ok), null);
                            alertDialog.show();
                        });
                    }
                });
            } catch (Exception e) {
                Log.e(TAG, "Exception when registering IResultCallback", e);
                AlertDialog.Builder alertDialog = CommonDialogUtils
                        .getAlertDialogWithOneButtonAndTitle(AuthenticationActivity.this,
                                getResources().getString(R.string.error_registration_failed), e.getMessage(),
                                getResources().getString(R.string.button_ok), null);
                alertDialog.show();
            }
        }
    };

    @SuppressLint("SetTextI18n")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        devicePolicyManager = (DevicePolicyManager) getSystemService(Context.DEVICE_POLICY_SERVICE);
        cdmDeviceAdmin = AgentDeviceAdminReceiver.getComponentName(this);

        setContentView(R.layout.activity_authentication);
        RelativeLayout relativeLayout = this.findViewById(R.id.relavtiveLayoutAuthentication);
        AgentLogSender.log(this, "on create");

        if (Constants.OWNERSHIP_COSU.equals(Preference.getString(this,
                Constants.PreferenceFlag.SHARED_PREF_REG_TYPE)) && !Preference.getBoolean(getApplicationContext(), Constants.PreferenceFlag.IS_MANUAL_KIOSK)) {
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
        loginLayout = findViewById(R.id.loginLayout);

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
        }

        if (Preference.getBoolean(this, Constants.PreferenceFlag.REGISTERED) && !isReLogin) {
            Intent intent = new Intent(AuthenticationActivity.this, AlreadyRegisteredActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
            startActivity(intent);
            finish();
            return;
        }
        startService();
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
                .equals(Preference.getString(this, Constants.PreferenceFlag.SHARED_PREF_REG_TYPE)) &&
                !Preference.getBoolean(getApplicationContext(), Constants.PreferenceFlag.IS_MANUAL_KIOSK)) {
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
        unregisterReceiver(syncUpdateReceiver);
        if (mServiceBound) {
            unbindService(mServiceConnection);
        }
        CommonDialogUtils.stopProgressDialog(progressDialog);
        progressDialog = null;
    }

    private void proceedToAuthentication() {
        if (etDomain.getText() != null && !etDomain.getText().toString().trim().isEmpty()) {
            usernameVal += Constants.AT_SYMBOL + etDomain.getText().toString().trim();
        }

        String type = Constants.OWNERSHIP_BYOD;
        if (CommonUtils.isDeviceOwner(this)) {
            type = Constants.OWNERSHIP_COPE;
        }
        if (adminAccessToken != null) {
            enrollAgent(CommonUtils.getServerURL(this), type, adminAccessToken);
        } else {
            enrollAgentCredentials(CommonUtils.getServerURL(this), type, etDomain.getText().toString(),
                    etUsername.getText().toString(), passwordVal);
        }
    }


    private void enrollAgent(String host, String type, String token) {
        if (!mServiceBound) {
            Log.e(TAG, "Enrollment service not running");
            return;
        }
        progressDialog = ProgressDialog
                .show(AuthenticationActivity.this, getResources().getString(R.string.dialog_authenticate),
                        getResources().getString(R.string.dialog_message_please_wait), true);
        try {
            enrollmentService.enrollWithToken(host, type, token, new ILicenseCallback.Stub() {
                @Override
                public void onLicensePrompt(final String licenseText) {
                    Log.i(TAG, "Prompting accept licence");
                    runOnUiThread(() -> {
                        try {
                            if (progressDialog != null && progressDialog.isShowing()) {
                                progressDialog.dismiss();
                            }
                        } catch (Exception e) {
                            Log.i(TAG, "Dialog dismisses failed");
                        }
                        AuthenticationActivity.licenceText = licenseText;
                        promptForDeviceName();
                    });

                }
            }, new IResultCallback.Stub() {
                @Override
                public void onSuccess(String msg) {
                    Log.i(TAG, "Enrollment success: " + msg);
                    isInitializing = true;
                }

                @Override
                public void onFail(String msg) {
                    Log.i(TAG, "Enrollment failed: " + msg);
                    showEnrollmentFailedErrorMessage(msg);
                }
            });
        } catch (Exception e) {
            Log.i(TAG, "IResultCallback registering failed " + e);
        }
    }

    private void enrollAgentCredentials(String host, String type, String tenantDomain,
                                        String username, String password) {
        if (!mServiceBound) {
            Log.e(TAG, "Enrollment service not running");
            return;
        }
        progressDialog = ProgressDialog
                .show(AuthenticationActivity.this, getResources().getString(R.string.dialog_authenticate),
                        getResources().getString(R.string.dialog_message_please_wait), true);
        try {
            enrollmentService.enrollWithCredentials(host, type, tenantDomain, username,
                    password, new ILicenseCallback.Stub() {
                        @Override
                        public void onLicensePrompt(final String licenseText) {
                            Log.i(TAG, "Prompting accept licence");
                            runOnUiThread(() -> {
                                if (progressDialog != null && progressDialog.isShowing()) {
                                    progressDialog.dismiss();

                                }
                                AuthenticationActivity.licenceText = licenseText;
                                promptForDeviceName();
                            });

                        }
                    }, new IResultCallback.Stub() {
                        @Override
                        public void onSuccess(String msg) {
                            Log.i(TAG, "Enrollment success: " + msg);
                            isInitializing = true;
                        }

                        @Override
                        public void onFail(String msg) {
                            Log.i(TAG, "Enrollment failed: " + msg);
                            showEnrollmentFailedErrorMessage(msg);
                        }
                    });
        } catch (Exception e) {
            Log.i(TAG, "IResultCallback registering failed " + e);
        }
    }

    private void promptForDeviceName() {
        boolean alterDeviceNameRequired = Preference.getBoolean(this, Constants.PreferenceFlag
                .SHARED_PREF_DEVICE_NAME_REQUIRED);
        String alterDeviceName = Preference.getString(this, Constants.PreferenceFlag
                .SHARED_PREF_DEVICE_NAME);
        if (alterDeviceNameRequired && alterDeviceName == null) {
            EditText etDeviceName = new EditText(this);
            AlertDialog dialog =
                    CommonDialogUtils.getAlertDialogWithOneButtonAndEditView(this,
                            getString(R.string.dialog_device_name_title),
                            getString(R.string.button_ok), null, etDeviceName).create();
            etDeviceName.setHint(getString(R.string.dialog_device_name_hint));
            dialog.setOnShowListener(new DialogInterface.OnShowListener() {

                @Override
                public void onShow(DialogInterface dialogInterface) {

                    Button button = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
                    button.setOnClickListener(new View.OnClickListener() {

                        @Override
                        public void onClick(View view) {
                            String name = etDeviceName.getText().toString();
                            if (StringUtils.isEmpty(name)) {
                                etDeviceName.setError(getString(R.string.validation_device_name_empty));
                            } else {
                                if (name.trim().length() < 2) {
                                    etDeviceName.setError(getString(R.string.validation_device_name_length));
                                } else {
                                    Preference.putString(getApplicationContext(),
                                            Constants.PreferenceFlag.SHARED_PREF_DEVICE_NAME, name);
                                    Preference.putString(getApplicationContext(),
                                            Constants.PreferenceFlag.SHARED_PREF_CHANGED_DEVICE_NAME,
                                            name);
                                    dialog.dismiss();
                                    showAgreement(AuthenticationActivity.licenceText, getString(R.string.txt_policy_agreement));
                                    ;
                                }
                            }
                        }
                    });
                }
            });
            dialog.show();
        } else {
            showAgreement(AuthenticationActivity.licenceText, getString(R.string.txt_policy_agreement));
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
                try {
                    enrollmentService.acceptLicense(true);
                } catch (RemoteException e) {
                    Log.e(TAG, "Licence acceptance error" + e);
                }
            });

            btnCancel.setOnClickListener(v -> {
                dialog.dismiss();
                CommonUtils.clearClientCredentials(AuthenticationActivity.this);
                Intent intentSplash = new Intent(AuthenticationActivity.this, SplashActivity.class);
                intentSplash.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
                startActivity(intentSplash);
                finish();
                try {
                    enrollmentService.acceptLicense(false);
                } catch (RemoteException e) {
                    Log.e(TAG, "Licence acceptance error" + e);
                }
            });

            dialog.setOnKeyListener((dialog1, keyCode, event) -> {
                if (keyCode == KeyEvent.KEYCODE_SEARCH
                        && event.getRepeatCount() == Constants.DEFAULT_REPEAT_COUNT) {
                    return true;
                } else {
                    return keyCode == KeyEvent.KEYCODE_BACK
                            && event.getRepeatCount() == Constants.DEFAULT_REPEAT_COUNT;
                }
            });
            dialog.show();
        });
    }

    private void startService() {
        //Starting the IEnrollmentService with action io.entgra.iot.agent.enrollment.START_SERVICE
        //and bind with it.
        Intent intent = new Intent(Constants.PUBLIC_ENROLLMENT_ACTION);
        intent.setPackage(Constants.AGENT_PACKAGE);
        startService(intent);
        bindService(intent, mServiceConnection, BIND_AUTO_CREATE);

        // Register for org.wso2.iot.agent.SERVER_SYNC broadcast.
        IntentFilter syncFilter = new IntentFilter(Constants.SYNC_BROADCAST_ACTION);
        registerReceiver(syncUpdateReceiver, syncFilter);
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
                if (Preference.getBoolean(getApplicationContext(), Constants.PreferenceFlag.IS_MANUAL_KIOSK)) {
                    loginLayout.setVisibility(View.GONE);
                }

                proceedToAuthentication();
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

    @Override
    public synchronized ComponentName startForegroundServiceAsUser(Intent intent, UserHandle userHandle) {
        return super.startForegroundServiceAsUser(intent, userHandle);
    }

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

    private final DialogInterface.OnClickListener senderIdFailedClickListener =
            new DialogInterface.OnClickListener() {
                @Override
                public void onClick(DialogInterface dialog, int which) {
                    btnSignIn.setBackgroundResource(R.drawable.btn_prominent);
                    btnSignIn.setTextColor(ContextCompat.getColor(AuthenticationActivity.this, R.color.white));
                    btnSignIn.setEnabled(true);
                }
            };
}
