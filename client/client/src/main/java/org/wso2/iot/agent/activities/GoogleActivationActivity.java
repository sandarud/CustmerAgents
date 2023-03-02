/*
 * Copyright (C) 2021. Entgra (Pvt) Ltd, https://entgra.io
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

import android.app.Activity;
import android.app.NotificationManager;
import android.app.ProgressDialog;
import android.app.admin.DevicePolicyManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.PersistableBundle;
import android.provider.Settings;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.RelativeLayout;
import android.widget.Toast;

import androidx.annotation.RequiresApi;

import org.wso2.iot.agent.AgentLogSender;
import org.wso2.iot.agent.R;
import org.wso2.iot.agent.services.AgentForegroundService;
import org.wso2.iot.agent.services.GestureDispatchService;
import org.wso2.iot.agent.utils.CommonDialogUtils;
import org.wso2.iot.agent.utils.CommonUtils;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;

import static android.app.admin.DevicePolicyManager.ACTION_PROVISION_MANAGED_DEVICE;
import static android.app.admin.DevicePolicyManager.EXTRA_PROVISIONING_DEVICE_ADMIN_COMPONENT_NAME;
import static android.app.admin.DevicePolicyManager.EXTRA_PROVISIONING_DEVICE_ADMIN_PACKAGE_NAME;
import static org.wso2.iot.agent.utils.CommonUtils.checkAccessibilityServiceEnabled;

/**
 * Activity which allows complete Google enterprise activation
 */
public class GoogleActivationActivity extends Activity {

    private static final String TAG = GoogleActivationActivity.class.getSimpleName();
    private static final int REQUEST_PROVISION_DEVICE_OWNER = 49;
    private ProgressDialog progressDialog;
    RelativeLayout rlCompletion;
    private static boolean isNonAFWIdentifierBased;
    private static String accessToken;
    private String ownership;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_google_activate);
        AgentLogSender.log(this, "on create");
        progressDialog = ProgressDialog.show(this,
                getResources().getString(R.string.dialog_enrolling),
                getResources().getString(R.string.dialog_message_please_wait),
                true);
        rlCompletion = findViewById(R.id.rlCompletion);
        rlCompletion.setVisibility(View.GONE);

        Bundle extras = getIntent().getExtras();
        if (extras != null
                && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.LOLLIPOP_MR1) {
            PersistableBundle bundle = new PersistableBundle();
            accessToken = extras.getString(Constants.PROVISIONING_TOKEN);
            ownership = extras.getString(Constants.PROVISIONING_DEFAULT_OWNERSHIP);
            Log.i(TAG, ownership + " device preparing for Google provisioning");
            // This mean AFW identifier based enrollment
            if (extras.getBoolean(Constants.PROVISIONING_DEFAULT_AGENT_QR)) { // Agent QR code scaner used
                bundle.putString(Constants.PROVISIONING_TOKEN, accessToken);
                bundle.putString(Constants.PROVISIONING_DEFAULT_OWNERSHIP, ownership);
                bundle.putString(Constants.PROVISIONING_SERVER_IP,
                        extras.getString(Constants.PROVISIONING_SERVER_IP));
                bundle.putBoolean(Constants.PROVISIONING_DEFAULT_AGENT_QR, true);
                Log.i(TAG, ownership + " device with AFW identifier");
                launchProvisioning(ACTION_PROVISION_MANAGED_DEVICE,
                        REQUEST_PROVISION_DEVICE_OWNER, bundle);
            } else {
                // This is a setup wizard based QR scan from Android OS(not from agent)
                Log.i(TAG, ownership + " device with QR code.");
                isNonAFWIdentifierBased = true;
                CommonUtils.grantCOPEPermissions(this);
                requestDataUsagePermission();
            }
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
    }

    private void launchProvisioning(String intentAction, int requestCode, PersistableBundle bundle) {
        Log.i(TAG, "Launching provisioning");
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.LOLLIPOP) {
            Intent intent = new Intent(intentAction);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                intent.putExtra(EXTRA_PROVISIONING_DEVICE_ADMIN_COMPONENT_NAME,
                        CommonUtils.getComponentName(this));
            } else {
                intent.putExtra(EXTRA_PROVISIONING_DEVICE_ADMIN_PACKAGE_NAME,
                        this.getPackageName());
            }

            intent.putExtra(DevicePolicyManager.EXTRA_PROVISIONING_ADMIN_EXTRAS_BUNDLE, bundle);
            if (intent.resolveActivity(this.getPackageManager()) != null) {
                Log.i(TAG, "Provisioning is supported");
                startActivityForResult(intent, requestCode);
            } else {
                Toast.makeText(this, "provisioning not supported", Toast.LENGTH_SHORT)
                        .show();
            }
        }

    }

    @RequiresApi(api = Build.VERSION_CODES.M)
    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        Log.i(TAG, "Code: " + requestCode);
        if (requestCode == REQUEST_PROVISION_DEVICE_OWNER) {
            CommonUtils.grantCOPEPermissions(this);
            requestDataUsagePermission();
        } else if (requestCode == Constants.READ_NETWORK_USAGE_REQUEST_CODE) {
            // Once we returned form read network usage settings,
            // we need to request permissions for do not disturb.
            requestDoNotDisturbPermission();
        } else if (requestCode == Constants.DO_NOT_DISTURB_REQUEST_CODE) {
            requestRemoteControl();
        } else if (requestCode == Constants.ACCESSIBILITY_REQUEST_CODE) {
            requestFullFillAccess();
        } else if (requestCode == Constants.ALL_FILE_ACCESS_REQUEST_CODE) {
            completeEnrollment();
        }
    }

    @RequiresApi(api = Build.VERSION_CODES.M)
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

    private void continueCOPEEnrollment(String token) {
        Log.i(TAG, "Starting EMM enrollment as COPE");
        Intent agentServiceIntent = new Intent(this, AgentForegroundService.class);
        agentServiceIntent.putExtra(Constants.PROVISIONING_TOKEN, token);
        agentServiceIntent.putExtra(Constants.PROVISIONING_DEFAULT_OWNERSHIP, Constants.OWNERSHIP_COPE);
        agentServiceIntent.setAction(Constants.AGENT_FOREGROUND_START_ENROLLMENT_ACTION);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Log.i(TAG, "Starting as a foreground service");
            this.startForegroundService(agentServiceIntent);
        } else {
            this.startService(agentServiceIntent);
        }
    }

    private void requestDataUsagePermission() {
        CommonDialogUtils.getAlertDialogWithOneButtonAndTitle(this,
                getResources().getString(R.string.dialog_read_network_usage_title),
                getResources().getString(R.string.dialog_read_network_usage_message),
                getResources().getString(R.string.button_ok), (dialog, which) -> {
                    // This is to handle permission obtaining for Android Lollipop devices in
                    // order to grant network usage monitoring.
                    Intent intent = new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS);
                    startActivityForResult(intent, Constants.READ_NETWORK_USAGE_REQUEST_CODE);
                });
    }

    @RequiresApi(api = Build.VERSION_CODES.M)
    private void requestDoNotDisturbPermission() {
        Log.i(TAG, "Checking do not disturb permissions");
        NotificationManager notificationManager = (NotificationManager) this
                .getSystemService(NOTIFICATION_SERVICE);
        if (notificationManager != null && !notificationManager.isNotificationPolicyAccessGranted()) {
            Intent intent = new Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS);
            if (intent.resolveActivity(getPackageManager()) != null) {
                Log.i(TAG, "Asking do not disturb permissions");
                CommonDialogUtils.getAlertDialogWithOneButtonAndTitle(this,
                        getResources().getString(R.string.dialog_do_not_distrub_title),
                        getResources().getString(R.string.dialog_do_not_distrub_message),
                        getResources().getString(R.string.button_ok), (dialog, which) -> {
                            // This is to handle permission obtaining for Android N devices where operations such
                            // as mute that can cause a device to go into "do not disturb" will need additional
                            // permission.
                            Intent doNotDisturbIntent = new Intent(
                                    Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS);
                            startActivityForResult(doNotDisturbIntent, Constants.DO_NOT_DISTURB_REQUEST_CODE);
                        });
            } else {
                requestRemoteControl();
                Log.i(TAG, "Do not disturb permission does not support for this device.");
            }
        } else {
            requestRemoteControl();
        }
    }

    private void requestRemoteControl() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N
                && !Preference.getBoolean(this, Constants.ACCESSIBILITY_SERVICE_CHECKED_AT_ENROLLMENT)) {
            if (!checkAccessibilityServiceEnabled(this, GestureDispatchService.class)) {
                CommonDialogUtils.getAlertDialogWithOneButtonAndTitle(this,
                        getResources().getString(R.string.accessibility_service_label),
                        getResources().getString(R.string.accessibility_service_description),
                        getResources().getString(R.string.button_ok), (dialog, which) -> {
                            // This is to enable accessibility service for remote touch inputs
                            Intent intent = new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS);
                            startActivityForResult(intent, Constants.ACCESSIBILITY_REQUEST_CODE);
                        });
                Preference.putBoolean(this, Constants.ACCESSIBILITY_SERVICE_CHECKED_AT_ENROLLMENT, true);
            } else {
                requestFullFillAccess();
            }
        }
    }

    private void completeEnrollment() {
        if (isNonAFWIdentifierBased) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                continueCOPEEnrollment(accessToken);
                finish();
            } else {
                BroadcastReceiver enrollmentCompleteListener = new BroadcastReceiver() {
                    @Override
                    public void onReceive(Context context, Intent intent1) {
                        if (Constants.OWNERSHIP_DEDICATED.equals(ownership)) {
                            Intent kioskIntent = new Intent(context, KioskActivity.class);
                            kioskIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                            context.startActivity(kioskIntent);
                        } else {
                            Intent intent = new Intent(getApplicationContext(), AlreadyRegisteredActivity.class);
                            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                            startActivity(intent);
                            finish();
                        }
                    }
                };
                IntentFilter filter = new IntentFilter(Constants.AGENT_ENROLLMENT_SUCCESS_ACTION);
                registerReceiver(enrollmentCompleteListener, filter);
                continueCOPEEnrollment(accessToken);
            }
        } else {
            if (progressDialog != null && progressDialog.isShowing()) {
                progressDialog.dismiss();
            }
            Button finishButton = findViewById(R.id.btnFinish);
            finishButton.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    finishAffinity();
                }
            });
            rlCompletion.setVisibility(View.VISIBLE);
        }
    }

}
