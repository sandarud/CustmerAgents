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

import android.app.AlertDialog;
import android.app.Dialog;
import android.app.ProgressDialog;
import android.app.admin.DevicePolicyManager;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.ServiceConnection;
import android.os.Build;
import android.os.Bundle;
import android.os.IBinder;
import android.os.PersistableBundle;
import android.os.RemoteException;
import android.text.TextUtils;
import android.util.Log;
import android.util.Patterns;
import android.view.KeyEvent;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import org.wso2.iot.agent.AgentLogSender;
import org.wso2.iot.agent.utils.CommonUtils;;

import androidx.annotation.Nullable;
import androidx.annotation.RequiresApi;
import androidx.appcompat.app.AppCompatActivity;

import com.google.zxing.integration.android.IntentIntegrator;
import com.google.zxing.integration.android.IntentResult;

import org.apache.commons.lang3.StringUtils;
import org.json.JSONException;
import org.json.JSONObject;
import org.wso2.iot.agent.R;
import org.wso2.iot.agent.WorkProfileManager;
import org.wso2.iot.agent.services.AgentDeviceAdminReceiver;
import org.wso2.iot.agent.utils.CommonDialogUtils;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;

import io.entgra.iot.agent.api.IEnrollmentService;
import io.entgra.iot.agent.api.ILicenseCallback;
import io.entgra.iot.agent.api.IResultCallback;

/**
 * Activity that reads the qr code and enroll the android agent
 */
public class QRScanActivity extends AppCompatActivity {

    private static final String TAG = QRScanActivity.class.getSimpleName();
    private static final String DISALLOW_SAFE_BOOT = "no_safe_boot";

    private String token;
    private String serverIp;
    private String enrollmentType;
    private boolean mServiceBound = false;
    private IEnrollmentService enrollmentService;
    private boolean isEnrolled = false;
    private boolean isGoogleWorkProfile = false;
    private static String licenceText;
    private DevicePolicyManager devicePolicyManager;
    private ComponentName cdmDeviceAdmin;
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
                                    .getAlertDialogWithOneButtonAndTitle(QRScanActivity.this,
                                            getResources().getString(R.string.error_registration_failed), msg,
                                            getResources().getString(R.string.button_ok), null);
                            alertDialog.show();
                        });
                    }
                });
            } catch (Exception e) {
                Log.e(TAG, "Exception when registering IResultCallback", e);
                AlertDialog.Builder alertDialog = CommonDialogUtils
                        .getAlertDialogWithOneButtonAndTitle(QRScanActivity.this,
                                getResources().getString(R.string.error_registration_failed), e.getMessage(),
                                getResources().getString(R.string.button_ok), null);
                alertDialog.show();
            }

            if (!Preference.getBoolean(getApplicationContext(), Constants.PreferenceFlag.REGISTERED)
                    && Constants.DEFAULT_OWNERSHIP != null && !Constants.DEFAULT_OWNERSHIP.isEmpty()) {
                enrollAgentCredentials(Constants.DEFAULT_HOSTNAME, Constants.DEFAULT_OWNERSHIP,
                        Constants.DEFAULT_TENANT, Constants.DEFAULT_USERNAME,
                        Constants.DEFAULT_PASSWORD);
            }
        }
    };
    private ProgressDialog progressDialog;
    private boolean isInitializing = false;
    private final BroadcastReceiver syncUpdateReceiver = new BroadcastReceiver() {
        @Override public void onReceive(final Context context, Intent intent) {
            if (isInitializing) {
                runOnUiThread(() -> {
                    if (progressDialog != null && progressDialog.isShowing()) {
                        progressDialog.dismiss();
                    }
                    Toast.makeText(QRScanActivity.this, "Device synced", Toast.LENGTH_LONG).show();
                    isEnrolled = true;
                    if (Constants.OWNERSHIP_COSU.equals(enrollmentType)) {
                        enableKioskActivity();
                        finish();
                    }
                    else if (Constants.OWNERSHIP_COPE.equals(enrollmentType)) {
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

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_qr_scan);
        Log.i(TAG, "QR scan activity");
        AgentLogSender.log(this, "on create");
        devicePolicyManager = (DevicePolicyManager) this.getSystemService(Context.DEVICE_POLICY_SERVICE);
        cdmDeviceAdmin = AgentDeviceAdminReceiver.getComponentName(this);
        if (!Preference.getBoolean(getApplicationContext(), Constants.PreferenceFlag.REGISTERED)
                && Constants.DEFAULT_OWNERSHIP != null) {
            startService();
        } else {
            IntentIntegrator scanIntegrator = new IntentIntegrator(QRScanActivity.this);
            scanIntegrator.setPrompt("Scan");
            scanIntegrator.setBeepEnabled(true);
            scanIntegrator.setCameraId(0);
            scanIntegrator.setDesiredBarcodeFormats(IntentIntegrator.QR_CODE);
            scanIntegrator.setOrientationLocked(false);
            scanIntegrator.setBarcodeImageEnabled(true);
            scanIntegrator.initiateScan();
            startService();
        }
    }

    private void enrollAgent(String host, String type, String token) {
        if (!mServiceBound) {
            Log.e(TAG, "Enrollment service not running");
            return;
        }
        progressDialog = ProgressDialog
                .show(QRScanActivity.this, getResources().getString(R.string.dialog_authenticate),
                        getResources().getString(R.string.dialog_message_please_wait), true);
        try {
            enrollmentService.enrollWithToken(host, type, token, new ILicenseCallback.Stub() {
                @Override public void onLicensePrompt(final String licenseText) {
                    Log.i(TAG, "Prompting accept licence");
                    runOnUiThread(() -> {
                        try {
                            if (progressDialog != null && progressDialog.isShowing()) {
                                progressDialog.dismiss();
                            }
                        } catch (Exception e) {
                            Log.i(TAG, "Dialog dismisses failed");
                        }
                        QRScanActivity.licenceText = licenseText;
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
                .show(QRScanActivity.this, getResources().getString(R.string.dialog_authenticate),
                        getResources().getString(R.string.dialog_message_please_wait), true);
        try {
            enrollmentService.enrollWithCredentials(host, type, tenantDomain, username,
                    password, new ILicenseCallback.Stub() {
                @Override public void onLicensePrompt(final String licenseText) {
                    Log.i(TAG, "Prompting accept licence");
                    runOnUiThread(() -> {
                        if (progressDialog != null && progressDialog.isShowing()) {
                            progressDialog.dismiss();

                        }
                        QRScanActivity.licenceText = licenseText;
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
                                    showAgreement(QRScanActivity.licenceText, getString(R.string.txt_policy_agreement));
                                    ;
                                }
                            }
                        }
                    });
                }
            });
            dialog.show();
        } else {
            showAgreement(QRScanActivity.licenceText, getString(R.string.txt_policy_agreement));
            ;
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        IntentResult scanningResult = IntentIntegrator.parseActivityResult(requestCode, resultCode, data);
        if (requestCode == Constants.ADMIN_ENABLE_INFO_REQUEST_CODE) {
            if (data != null && data.getExtras().getBoolean(Constants.IS_DEVICE_OWNER_ENABLED)) {
                enrollAgent(serverIp, enrollmentType, token);
            }
        }
        if (scanningResult != null) {
            if (scanningResult.getContents() != null) {
                String content = scanningResult.getContents();
                try {
                    JSONObject qrCodeData = new JSONObject(content);
                    JSONObject provisioningData = qrCodeData.getJSONObject(Constants.PROVISIONING_ADMIN_EXTRAS_BUNDLE);
                    if (!provisioningData.getString(Constants.PROVISIONING_SERVER_IP).isEmpty()
                            && !provisioningData.getString(Constants.PROVISIONING_DEFAULT_OWNERSHIP).isEmpty()
                            && !provisioningData.getString(Constants.PROVISIONING_TOKEN).isEmpty()
                            && !TextUtils.isEmpty(provisioningData.getString(Constants.PROVISIONING_SERVER_IP))) {

                        token = provisioningData.getString(Constants.PROVISIONING_TOKEN);
                        serverIp = provisioningData.getString(Constants.PROVISIONING_SERVER_IP);
                        enrollmentType = provisioningData.getString(Constants.PROVISIONING_DEFAULT_OWNERSHIP);
                        AgentLogSender.log(this, "QR code scanned with type " + enrollmentType);
                        Preference.putString(this,Constants.PreferenceFlag.OWNERSHIP_TYPE,enrollmentType);
                        if (Patterns.WEB_URL.matcher(serverIp).matches()) {

                            if (enrollmentType.equals(Constants.WORK_PROFILE) || enrollmentType.equals(Constants.GOOGLE_ENTERPRISE)) {
                                Preference.putString(this, Constants.PreferenceFlag.SHARED_PREF_REG_TYPE,
                                        Constants.OWNERSHIP_BYOD);
                            } else {
                                Preference.putString(this, Constants.PreferenceFlag.SHARED_PREF_REG_TYPE,
                                        enrollmentType);
                            }
                            CommonUtils.saveHostDetails(this, serverIp);

                            if (enrollmentType.equals(Constants.WORK_PROFILE)
                                    || enrollmentType.equals(Constants.GOOGLE_ENTERPRISE) && CommonUtils
                                    .hasWorkProfileCapability(this)) {

                                if (enrollmentType.equals(Constants.GOOGLE_ENTERPRISE)) {
                                    isGoogleWorkProfile = true;
                                }

                                startWorkProfileManager();

                            } else {
                                if (enrollmentType.equals(Constants.OWNERSHIP_COSU)
                                        || enrollmentType.equals(Constants.OWNERSHIP_COPE)
                                        || enrollmentType.equals(Constants.OWNERSHIP_DEDICATED)
                                        || enrollmentType.equals(Constants.OWNERSHIP_FULLY_MANAGED)) {

                                    if (enrollmentType.equals(Constants.OWNERSHIP_FULLY_MANAGED)
                                            || enrollmentType.equals(Constants.OWNERSHIP_DEDICATED)) {
                                        Log.i(TAG, "Scanned a " + enrollmentType + " QR code");
                                        // This is a already provisioned managed-Google device. send the scanned result back
                                        // to AdminPolicyComplianceActivity
                                        if (Preference.getBoolean(this, Constants.PreferenceFlag.GOOGLE_MANAGED_ACCOUNT_FROM_SETUP)
                                                && Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                                            Intent intent = new Intent();
                                            PersistableBundle bundle = new PersistableBundle();
                                            bundle.putString(Constants.PROVISIONING_TOKEN, token);
                                            bundle.putString(Constants.PROVISIONING_DEFAULT_OWNERSHIP, enrollmentType);
                                            bundle.putString(Constants.PROVISIONING_SERVER_IP,serverIp);
                                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP_MR1) {
                                                bundle.putBoolean(Constants.PROVISIONING_DEFAULT_AGENT_QR, false);
                                            }
                                            intent.putExtra(DevicePolicyManager.EXTRA_PROVISIONING_ADMIN_EXTRAS_BUNDLE, bundle);
                                            setResult(RESULT_OK, intent);
                                            finish();
                                            return;
                                        }
                                        Intent intentCope = new Intent(this, GoogleActivationActivity.class);
                                        intentCope.putExtra(Constants.PROVISIONING_TOKEN, token);
                                        intentCope.putExtra(Constants.PROVISIONING_SERVER_IP, serverIp);
                                        intentCope.putExtra(Constants.PROVISIONING_DEFAULT_OWNERSHIP, enrollmentType);
                                        intentCope.putExtra(Constants.PROVISIONING_DEFAULT_AGENT_QR, true);
                                        startActivity(intentCope);
                                    } else {
                                        Log.i(TAG, "Using legacy COPE mode");
                                        if (!devicePolicyManager.isDeviceOwnerApp(cdmDeviceAdmin.getPackageName())) {
                                            Intent intentCope = new Intent(this, DeviceOwnerEnableInfoActivity.class);
                                            startActivityForResult(intentCope, Constants.ADMIN_ENABLE_INFO_REQUEST_CODE);
                                        } else {
                                            enrollAgent(serverIp, enrollmentType, token);}
                                    }
                                } else {
                                    if (isEnrolled) {
                                        Log.i(TAG, "The device is already enrolled ");
                                    } else {
                                        enrollAgent(serverIp, enrollmentType, token);
                                    }
                                }
                            }
                        } else {
                            Log.e(TAG, "Invalid server IP from QR code" + provisioningData);
                            Toast.makeText(this, R.string.toast_message_invalid_server_address_from_QR_code,
                                    Toast.LENGTH_LONG).show();
                            startEnrollmentSelectionActivity();
                        }
                    } else {
                        Log.e(TAG, "Invalid configurations from QR code" + provisioningData);
                        Toast.makeText(this, R.string.toast_message_invalid_configurations, Toast.LENGTH_LONG).show();
                        startEnrollmentSelectionActivity();
                    }

                } catch (JSONException e) {
                    e.printStackTrace();
                    Log.e(TAG, "Invalid QR code " + e);
                    Toast.makeText(this, R.string.toast_message_invalid_QR_code, Toast.LENGTH_LONG).show();
                    startEnrollmentSelectionActivity();
                }
            } else {
                startEnrollmentSelectionActivity();
            }
        }
    }

    private void startEnrollmentSelectionActivity(){
        Intent enrollInstructions = new Intent(this, EnrollmentSelectionActivity.class);
        enrollInstructions.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
        startActivity(enrollInstructions);
        finishAffinity();
    }

    private void startWorkProfileManager() {
        Intent workProfileIntent = new Intent(this, WorkProfileManager.class);
        workProfileIntent.putExtra(Constants.PROVISIONING_TOKEN, token);
        workProfileIntent.putExtra(Constants.PROVISIONING_SERVER_IP, serverIp);
        workProfileIntent.putExtra(Constants.PROVISIONING_DEFAULT_OWNERSHIP, enrollmentType);
        workProfileIntent.putExtra(Constants.WorkProfile.IS_WORKPROFILE_ENABLED_QR, true);
        workProfileIntent.putExtra(Constants.WorkProfile.GOOGLE_ENTERPRISE_ENABLED, isGoogleWorkProfile);
        workProfileIntent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
        startActivity(workProfileIntent);
        finish();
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
     * Show the license text retrieved from the server.
     *
     * @param licenseText Message text to be shown as the license.
     * @param title       Title of the license.
     */
    private void showAgreement(final String licenseText, @SuppressWarnings("SameParameterValue") final String title) {

        QRScanActivity.this.runOnUiThread(() -> {
            final Dialog dialog = new Dialog(QRScanActivity.this, R.style.Dialog);
            dialog.setContentView(R.layout.dialog_license);
            dialog.setCancelable(false);

            TextView textView = dialog.findViewById(R.id.webViewLicense);
            CommonDialogUtils.setTextAsHtml(textView, licenseText);

            TextView textViewTitle = dialog.findViewById(R.id.textViewDeviceNameTitle);
            textViewTitle.setText(title);

            Button btnAgree = dialog.findViewById(R.id.dialogButtonOK);
            Button btnCancel = dialog.findViewById(R.id.dialogButtonCancel);

            btnAgree.setOnClickListener(v -> {
                Preference.putBoolean(QRScanActivity.this, Constants.PreferenceFlag.IS_AGREED, true);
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
                CommonUtils.clearClientCredentials(QRScanActivity.this);
                Intent intentSplash = new Intent(QRScanActivity.this, SplashActivity.class);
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

    public void enableKioskActivity() {
        DevicePolicyManager devicePolicyManager = (DevicePolicyManager) this
                .getSystemService(Context.DEVICE_POLICY_SERVICE);
        ComponentName cdmDeviceAdmin = AgentDeviceAdminReceiver.getComponentName(this);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            // Setting Agent App to Lock Task mode
            devicePolicyManager.setLockTaskPackages(cdmDeviceAdmin, new String[] { Constants.AGENT_PACKAGE,"com.android.systemui" });

            // Disallowing Safe Boot
            setUserRestriction(devicePolicyManager, cdmDeviceAdmin, DISALLOW_SAFE_BOOT, true);
        }
        //Setting permissions
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            for (String permission : Constants.ANDROID_COSU_PERMISSIONS) {
                devicePolicyManager.setPermissionGrantState(cdmDeviceAdmin, Constants.AGENT_PACKAGE, permission,
                        DevicePolicyManager.PERMISSION_GRANT_STATE_GRANTED);
            }
        }
        Intent intent = new Intent(this, KioskActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(intent);
    }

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
    protected void onDestroy() {
        super.onDestroy();
        unregisterReceiver(syncUpdateReceiver);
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
