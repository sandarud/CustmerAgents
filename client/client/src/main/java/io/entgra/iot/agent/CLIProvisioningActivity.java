/*
 *  Copyright (c) 2019 Entgra (pvt) Ltd. (http://entgra.io) All Rights Reserved.
 *
 *  Entgra (pvt) Ltd. licenses this file to you under the Apache License,
 *  Version 2.0 (the "License"); you may not use this file except
 *  in compliance with the License.
 *  You may obtain a copy of the License at
 *
 *        http://www.apache.org/licenses/LICENSE-2.0
 *
 *  Unless required by applicable law or agreed to in writing,
 *  software distributed under the License is distributed on an
 *  "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 *  KIND, either express or implied. See the License for the
 *  specific language governing permissions and limitations
 *  under the License.
 */

package io.entgra.iot.agent;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.ProgressDialog;
import android.app.admin.DevicePolicyManager;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.ServiceConnection;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.os.IBinder;
import android.os.RemoteException;
import android.telephony.TelephonyManager;
import android.util.Log;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.RequiresApi;
import androidx.core.app.ActivityCompat;

import org.json.JSONException;
import org.json.JSONObject;
import org.wso2.iot.agent.R;
import org.wso2.iot.agent.WorkProfileManager;
import org.wso2.iot.agent.activities.SplashActivity;
import org.wso2.iot.agent.services.AgentDeviceAdminReceiver;
import org.wso2.iot.agent.utils.CommonDialogUtils;
import org.wso2.iot.agent.utils.CommonUtils;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;

import java.util.ArrayList;
import java.util.List;

import io.entgra.iot.agent.api.IEnrollmentService;
import io.entgra.iot.agent.api.IResultCallback;

public class CLIProvisioningActivity extends Activity {

    private static final String TAG = CLIProvisioningActivity.class.getSimpleName();
    private static final String ACTION_CLIPROVISION_GET_IMEI = "io.entgra.iot.agent.cliprovision.GET_IMEI";
    private static final String ACTION_CLIPROVISION_START_ENROLLMENT = "io.entgra.iot.agent.cliprovision.START_ENROLLMENT";
    private static final int PERMISSION_REQUEST = 48;
    private static final String DISALLOW_SAFE_BOOT = "no_safe_boot";


    private boolean mServiceBound = false;
    private boolean isInitializing = false;
    private ProgressDialog progressDialog;
    private IEnrollmentService enrollmentService;
    DevicePolicyManager devicePolicyManager;

    //Service connection to bind with the IEnrollmentService.
    private final ServiceConnection mServiceConnection = new ServiceConnection() {

        @Override
        public void onServiceDisconnected(ComponentName name) {
            Log.w(TAG, "Service disconnected");
            mServiceBound = false;
        }

        @Override
        public void onServiceConnected(ComponentName name, IBinder service) {
            Log.i(TAG, "Service connected");
            mServiceBound = true;
            enrollmentService = IEnrollmentService.Stub.asInterface(service);
            // After binding with the IEnrollmentService, we are checking current enrollment status
            // inorder to identify the current enrollment status.
            try {
                enrollmentService.enrollmentStatus(new IResultCallback.Stub() {
                    @Override
                    public void onSuccess(final String msg) {
                        // This will call if enrollment check is success.
                        Log.i(TAG, msg);
                        runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                // If msg contains REMOVED, we know that agent is not enrolled with
                                // the service. Otherwise agent is enrolled.
                                if (msg.contains("REMOVED")) {
                                    IntentFilter provisionCommandFilter = new IntentFilter();
                                    provisionCommandFilter.addAction(ACTION_CLIPROVISION_GET_IMEI);
                                    provisionCommandFilter.addAction(ACTION_CLIPROVISION_START_ENROLLMENT);
                                    registerReceiver(provisionCommandReceiver, provisionCommandFilter);
                                }
                            }
                        });
                    }

                    @Override
                    public void onFail(final String msg) {
                        // This will call if we are unable to check the enrolment status due to
                        // server issue, network unavailablity, etc.
                        Log.e(TAG, msg);
                        runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                AlertDialog.Builder alertDialog = CommonDialogUtils.getAlertDialogWithOneButtonAndTitle(
                                        CLIProvisioningActivity.this,
                                        getResources().getString(R.string.error_registration_failed),
                                        msg,
                                        getResources().getString(R.string.button_ok),
                                        null);
                                alertDialog.show();
                            }
                        });
                    }
                });
            } catch (RemoteException e) {
                Log.e(TAG, "Exception when registering IResultCallback", e);
                AlertDialog.Builder alertDialog = CommonDialogUtils.getAlertDialogWithOneButtonAndTitle(
                        CLIProvisioningActivity.this,
                        getResources().getString(R.string.error_registration_failed),
                        e.getMessage(),
                        getResources().getString(R.string.button_ok),
                        null);
                alertDialog.show();
            }
        }
    };

    private final BroadcastReceiver provisionCommandReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (intent == null) {
                Log.i(TAG, "Intent can not be null");
                return;
            }
            JSONObject result = new JSONObject();
            try {
                switch (intent.getAction()) {
                    case ACTION_CLIPROVISION_GET_IMEI:
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                            if (checkSelfPermission(Manifest.permission.READ_PHONE_STATE) != PackageManager.PERMISSION_GRANTED) {
                                result.put("error", "Manifest permissions not granted");
                                return;
                            }
                        }
                        TelephonyManager telephonyManager = (TelephonyManager) getSystemService(Context.TELEPHONY_SERVICE);
                        String imei;
                        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                            imei = telephonyManager.getImei();
                        } else {
                            imei = telephonyManager.getDeviceId();
                        }
                        result.put("success", imei);
                        break;
                    case ACTION_CLIPROVISION_START_ENROLLMENT:
                        String serverUrl = intent.getStringExtra("serverUrl");
                        String adminToken = intent.getStringExtra("adminToken");
                        String ownership = intent.getStringExtra("ownership");
                        if (Constants.WORK_PROFILE.equals(ownership)
                                || Constants.GOOGLE_ENTERPRISE.equals(ownership)) {
                            if (CommonUtils.hasWorkProfileCapability(CLIProvisioningActivity.this)) {
                                startWorkProfileProvisioning(serverUrl, adminToken, ownership);
                                result.put("success", "started");
                            } else {
                                result.put("fail", "device not supported for " + ownership);
                            }
                        } else {
                            enrollAgent(serverUrl, adminToken, ownership);
                            result.put("success", "started");
                        }
                        break;
                }
                setResultData(result.toString());
            } catch (JSONException e) {
                Log.e(TAG, "Error occurred when creating result object.", e);
                setResultData("{\"error\":\"" + e.getMessage() + "\"}");
            }
        }
    };

    private void startWorkProfileProvisioning(String serverUrl, String adminToken, String ownership) {
        Intent workProfileIntent = new Intent(CLIProvisioningActivity.this, WorkProfileManager.class);
        workProfileIntent.putExtra(Constants.PROVISIONING_TOKEN, adminToken);
        workProfileIntent.putExtra(Constants.PROVISIONING_SERVER_IP, serverUrl);
        workProfileIntent.putExtra(Constants.PROVISIONING_DEFAULT_OWNERSHIP, ownership);
        workProfileIntent.putExtra(Constants.WorkProfile.IS_WORKPROFILE_ENABLED_QR, true);
        workProfileIntent.putExtra(Constants.WorkProfile.GOOGLE_ENTERPRISE_ENABLED, Constants.GOOGLE_ENTERPRISE.equals(ownership));
        workProfileIntent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
        startActivity(workProfileIntent);
        finish();
    }

    // SyncUpdateReceiver can be used to receive sync events. Once agent had a successful sync with
    // server, It will send org.wso2.iot.agent.SERVER_SYNC broadcast.
    private final BroadcastReceiver syncUpdateReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(final Context context, Intent intent) {
            if (isInitializing) {
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (progressDialog != null && progressDialog.isShowing()) {
                            progressDialog.dismiss();
                        }
                        if (Constants.OWNERSHIP_COSU
                                .equals(Preference.getString(context, Constants.PreferenceFlag.SHARED_PREF_REG_TYPE))) {
                            ComponentName cdmDeviceAdmin = AgentDeviceAdminReceiver.getComponentName(context);
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                                // Setting Agent App to Lock Task mode
                                devicePolicyManager
                                        .setLockTaskPackages(cdmDeviceAdmin, new String[] { Constants.AGENT_PACKAGE });

                                // Disallowing Safe Boot
                                setUserRestriction(devicePolicyManager, cdmDeviceAdmin, DISALLOW_SAFE_BOOT, true);
                            }
                        }

                        Toast.makeText(CLIProvisioningActivity.this, "Device synced", Toast.LENGTH_LONG).show();
                        Intent splashActivityIntent = new Intent(CLIProvisioningActivity.this, SplashActivity.class);
                        startActivity(splashActivityIntent);
                    }
                });
                isInitializing = false;
            }
        }
    };
    @RequiresApi(api = Build.VERSION_CODES.LOLLIPOP)
    private void setUserRestriction(
            DevicePolicyManager devicePolicyManager, ComponentName adminComponentName, String restriction,
            boolean disallow) {
        if (disallow) {
            devicePolicyManager.addUserRestriction(adminComponentName, restriction);
        } else {
            devicePolicyManager.clearUserRestriction(adminComponentName, restriction);
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_cli_enrollment);
        devicePolicyManager = (DevicePolicyManager) this.getSystemService(Context.DEVICE_POLICY_SERVICE);

        // Starting the IEnrollmentService with action io.entgra.iot.agent.enrollment.START_SERVICE
        // and bind with it.
        Intent intent = new Intent("io.entgra.iot.agent.enrollment.START_SERVICE");
        // This should be the applicationId defined in the build.gradle of the Entgra agent.
        intent.setPackage(Constants.AGENT_PACKAGE);
        startService(intent);
        bindService(intent, mServiceConnection, BIND_AUTO_CREATE);

        // Register for org.wso2.iot.agent.SERVER_SYNC broadcast.
        IntentFilter syncFilter = new IntentFilter(Constants.SYNC_BROADCAST_ACTION);
        registerReceiver(syncUpdateReceiver, syncFilter);

        List<String> permissionsNotGranted = new ArrayList<>();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            if (checkSelfPermission(Manifest.permission.READ_PHONE_STATE) != PackageManager.PERMISSION_GRANTED) {
                permissionsNotGranted.add(Manifest.permission.READ_PHONE_STATE);
            }
        }

        if (!permissionsNotGranted.isEmpty()) {
            ActivityCompat.requestPermissions(CLIProvisioningActivity.this,
                    permissionsNotGranted.toArray(new String[0]), PERMISSION_REQUEST);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        if (requestCode == PERMISSION_REQUEST) {
            for (int i = 0; i < permissions.length; i++) {
                if (grantResults[i] == PackageManager.PERMISSION_DENIED) {
                    Log.w(TAG, permissions[i] + " is not granted");
                }
            }
        }
    }


    /**
     * Enroll the agent using credentials
     *
     * @param serverUrl  - Server url
     * @param adminToken - Admin token to enroll
     * @param ownership  - Device enrollment ownership
     */
    private void enrollAgent(String serverUrl, String adminToken, String ownership) {
        if (!mServiceBound) {
            Log.e(TAG, "Enrollment service is not running");
            Toast.makeText(CLIProvisioningActivity.this, "Enrollment service not running. Try again.",
                    Toast.LENGTH_LONG).show();
            return;
        }
        progressDialog = ProgressDialog.show(CLIProvisioningActivity.this,
                getResources().getString(R.string.dialog_authenticate),
                getResources().getString(R.string.dialog_message_please_wait), true);

        try {
            // Start enrollment with credentials. We are using ILicenseCallback to prompt license text
            // to user. If ILicenseCallback param set to null, IEnrollmentService will bypass the
            // license prompt and continue the enrollment flow.
            enrollmentService.enrollWithToken(serverUrl, ownership, adminToken, null,
                    new IResultCallback.Stub() {
                        @Override
                        public void onSuccess(final String msg) {
                            Log.i(TAG, "Enrollment success: " + msg);
                            runOnUiThread(new Runnable() {
                                @Override
                                public void run() {
                                    Toast.makeText(CLIProvisioningActivity.this, msg, Toast.LENGTH_LONG).show();
                                }
                            });
                            isInitializing = true;
                            try {
                                enrollmentService.setPinCode(1234); //Setting up the pin code on successful enrollment
                            } catch (RemoteException e) {
                                Log.e(TAG, "Error in setting pin code", e);
                            }
                        }

                        @Override
                        public void onFail(final String msg) {
                            Log.e(TAG, "Enrollment error: " + msg);
                            runOnUiThread(new Runnable() {
                                @Override
                                public void run() {
                                    Toast.makeText(CLIProvisioningActivity.this, msg, Toast.LENGTH_LONG).show();
                                    if (progressDialog != null && progressDialog.isShowing()) {
                                        progressDialog.dismiss();
                                    }
                                    AlertDialog.Builder alertDialog = CommonDialogUtils.getAlertDialogWithOneButtonAndTitle(
                                            CLIProvisioningActivity.this,
                                            getResources().getString(R.string.error_enrollment_failed),
                                            msg,
                                            getResources().getString(R.string.button_ok),
                                            null);
                                    alertDialog.show();
                                }
                            });
                        }
                    });
        } catch (RemoteException e) {
            Log.e(TAG, "Exception when registering IResultCallback", e);
            if (progressDialog != null && progressDialog.isShowing()) {
                progressDialog.dismiss();
            }
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        unregisterReceiver(syncUpdateReceiver);
        unregisterReceiver(provisionCommandReceiver);
        if (mServiceBound) {
            unbindService(mServiceConnection);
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

}
