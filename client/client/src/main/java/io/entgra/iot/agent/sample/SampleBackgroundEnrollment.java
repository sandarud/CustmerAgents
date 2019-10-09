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

package io.entgra.iot.agent.sample;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.ProgressDialog;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.ServiceConnection;
import android.os.Bundle;
import android.os.IBinder;
import android.os.RemoteException;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import org.wso2.iot.agent.R;
import org.wso2.iot.agent.activities.AlreadyRegisteredActivity;
import org.wso2.iot.agent.activities.PinCodeActivity;
import org.wso2.iot.agent.utils.CommonDialogUtils;
import org.wso2.iot.agent.utils.Constants;

import io.entgra.iot.agent.api.IEnrollmentService;
import io.entgra.iot.agent.api.ILicenseCallback;
import io.entgra.iot.agent.api.IResultCallback;
import org.wso2.iot.agent.utils.Preference;

/**
 * This activity explains how to consume IEnrollmentService from 3rd part application in order to
 * Enroll agent with the Entgra IoT Server.
 * <p>
 * IEnrollmentService provides interface to enroll agent application with Entgra IoT Server. This
 * service can only execute from application which use same signing signature as the Entgra IoT
 * agent. In order to access this AIDL interface, 3rd party applications must declare use of below
 * permission in their manifests.
 *     io.entgra.iot.agent.permission.ACCESS
 * External applications can start and bind with service using below action
 *     io.entgra.iot.agent.enrollment.START_SERVICE
 * For more details please refer IEnrollmentService.aidl
 * <p>
 */
public class SampleBackgroundEnrollment extends Activity {

    private static final String TAG = SampleBackgroundEnrollment.class.getSimpleName();

    private boolean mServiceBound = false;
    private boolean isInitializing = false;
    private ProgressDialog progressDialog;
    private IEnrollmentService enrollmentService;
    private TextView txtDetails;
    private LinearLayout loginFieldsLayout;
    private Button btnAction;
    private boolean isEnrolled = false;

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
                                    isEnrolled = false;
                                    loginFieldsLayout.setVisibility(View.VISIBLE);
                                    btnAction.setText(R.string.btn_sign_in);
                                    txtDetails.setText(R.string.txt_sign_in);
                                } else {
                                    isEnrolled = true;
                                    loginFieldsLayout.setVisibility(View.GONE);
                                    btnAction.setText(R.string.btn_sign_out);
                                    txtDetails.setText(R.string.txt_unregistration_message);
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
                                        SampleBackgroundEnrollment.this,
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
                        SampleBackgroundEnrollment.this,
                        getResources().getString(R.string.error_registration_failed),
                        e.getMessage(),
                        getResources().getString(R.string.button_ok),
                        null);
                alertDialog.show();
            }
        }
    };

    // SyncUpdateReceiver can be used to receive sync events. Once agent had a successful sync with
    // server, It will send org.wso2.iot.agent.SERVER_SYNC broadcast.
    private final BroadcastReceiver syncUpdateReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (isInitializing) {
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (progressDialog != null && progressDialog.isShowing()) {
                            progressDialog.dismiss();
                        }
                        Toast.makeText(SampleBackgroundEnrollment.this, "Device synced", Toast.LENGTH_LONG).show();
                        // Optionally launch the required activity upon registration
                        isEnrolled = true;
                        loginFieldsLayout.setVisibility(View.GONE);
                        btnAction.setText(R.string.btn_sign_out);
                        txtDetails.setText(R.string.txt_unregistration_message);
                    }
                });
                isInitializing = false;
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_background_enrollment_sample);
        txtDetails = findViewById(R.id.textViewSignIn);
        loginFieldsLayout = findViewById(R.id.loginFieldsLayout);
        final EditText etServerUrl = findViewById(R.id.editTextServerUrl);
        final EditText etDomain = findViewById(R.id.etDomain);
        final EditText etUsername = findViewById(R.id.etUsername);
        final EditText etPassword = findViewById(R.id.etPassword);
        btnAction = findViewById(R.id.btnSignIn);
        btnAction.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (isEnrolled) {
                    unenroll();
                } else {
                    enrollAgent(etServerUrl.getText().toString(), etDomain.getText().toString(),
                            etUsername.getText().toString(), etPassword.getText().toString());
                }
            }
        });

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
    }

    /**
     * Unenrollment process
     */
    private void unenroll() {
        if (!mServiceBound) {
            Log.e(TAG, "Enrollment service is not running");
            Toast.makeText(SampleBackgroundEnrollment.this, "Enrollment service not running. Try again.",
                    Toast.LENGTH_LONG).show();
            return;
        }
        progressDialog = ProgressDialog.show(this,
                getResources().getString(R.string.dialog_message_unregistering),
                getResources().getString(R.string.dialog_message_please_wait),
                true);
        try {
            enrollmentService.unenroll(new IResultCallback.Stub() {

                @Override
                public void onSuccess(final String msg) {
                    Log.i(TAG, "Unenrollment success: " + msg);
                    isEnrolled = false;
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            Toast.makeText(SampleBackgroundEnrollment.this, msg, Toast.LENGTH_LONG).show();
                            if (progressDialog != null && progressDialog.isShowing()) {
                                progressDialog.dismiss();
                            }
                            loginFieldsLayout.setVisibility(View.VISIBLE);
                            btnAction.setText(R.string.btn_sign_in);
                            txtDetails.setText(R.string.txt_sign_in);
                        }
                    });
                }

                @Override
                public void onFail(final String msg) {
                    Log.e(TAG, "Unenrollment error: " + msg);
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            Toast.makeText(SampleBackgroundEnrollment.this, msg, Toast.LENGTH_LONG).show();
                            if (progressDialog != null && progressDialog.isShowing()) {
                                progressDialog.dismiss();
                            }
                            AlertDialog.Builder alertDialog = CommonDialogUtils.getAlertDialogWithOneButtonAndTitle(
                                    SampleBackgroundEnrollment.this,
                                    getResources().getString(R.string.error_unregistration_failed),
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

    /**
     * Enroll the agent using credentials
     *
     * @param serverUrl     - Server url
     * @param tenantDomain  - Tenant domain of the user
     * @param username      - Username of the user
     * @param password      - Password of the user
     */
    private void enrollAgent(String serverUrl, String tenantDomain, String username, String password) {
        if (!mServiceBound) {
            Log.e(TAG, "Enrollment service is not running");
            Toast.makeText(SampleBackgroundEnrollment.this, "Enrollment service not running. Try again.",
                    Toast.LENGTH_LONG).show();
            return;
        }
        progressDialog = ProgressDialog.show(SampleBackgroundEnrollment.this,
                getResources().getString(R.string.dialog_authenticate),
                getResources().getString(R.string.dialog_message_please_wait), true);

        try {
            // Start enrollment with credentials. We are using ILicenseCallback to prompt license text
            // to user. If ILicenseCallback param set to null, IEnrollmentService will bypass the
            // license prompt and continue the enrollment flow.
            enrollmentService.enrollWithCredentials(serverUrl,
                    Preference.getString(this, Constants.PreferenceFlag.SHARED_DEFAULT_OWNERSHIP), tenantDomain,
                    username, password, new ILicenseCallback.Stub() {
                        @Override
                        public void onLicensePrompt(final String licenseText) {
                            Log.i(TAG, "Prompting license text to accept");
                            runOnUiThread(new Runnable() {
                                @Override
                                public void run() {
                                    if (progressDialog != null && progressDialog.isShowing()) {
                                        progressDialog.dismiss();
                                    }
                                    AlertDialog.Builder alertDialog = CommonDialogUtils.getAlertDialogWithTwoButtonAndTitle(
                                            SampleBackgroundEnrollment.this,
                                            getResources().getString(R.string.txt_policy_agreement),
                                            licenseText,
                                            getResources().getString(R.string.button_agree),
                                            getResources().getString(R.string.button_cancel),
                                            new DialogInterface.OnClickListener() {
                                                @Override
                                                public void onClick(DialogInterface dialog, int which) {
                                                    try {
                                                        dialog.dismiss();
                                                        progressDialog = ProgressDialog.show(SampleBackgroundEnrollment.this,
                                                                getResources().getString(R.string.dialog_enrolling),
                                                                getResources().getString(R.string.dialog_message_please_wait), true);
                                                        // We need to call IEnrollmentService.acceptLicense() to continue the enrollment
                                                        // since we explicitly set the ILicenseCallback.
                                                        enrollmentService.acceptLicense(true);
                                                    } catch (RemoteException e) {
                                                        Log.e(TAG, "Error in notifying license acceptance", e);
                                                    }
                                                }
                                            },
                                            new DialogInterface.OnClickListener() {
                                                @Override
                                                public void onClick(DialogInterface dialog, int which) {
                                                    try {
                                                        dialog.dismiss();
                                                        // We need to call IEnrollmentService.acceptLicense() to continue the enrollment
                                                        // since we explicitly set the ILicenseCallback.
                                                        enrollmentService.acceptLicense(false);
                                                    } catch (RemoteException e) {
                                                        Log.e(TAG, "Error in notifying license acceptance", e);
                                                    }
                                                }
                                            });
                                    alertDialog.show();
                                }
                            });
                        }
                    },
                    new IResultCallback.Stub() {
                        @Override
                        public void onSuccess(final String msg) {
                            Log.i(TAG, "Enrollment success: " + msg);
                            runOnUiThread(new Runnable() {
                                @Override
                                public void run() {
                                    Toast.makeText(SampleBackgroundEnrollment.this, msg, Toast.LENGTH_LONG).show();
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
                                    Toast.makeText(SampleBackgroundEnrollment.this, msg, Toast.LENGTH_LONG).show();
                                    if (progressDialog != null && progressDialog.isShowing()) {
                                        progressDialog.dismiss();
                                    }
                                    AlertDialog.Builder alertDialog = CommonDialogUtils.getAlertDialogWithOneButtonAndTitle(
                                            SampleBackgroundEnrollment.this,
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
