/*
 * Copyright (c) 2015, WSO2 Inc. (http://www.wso2.org) All Rights Reserved.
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

import android.accounts.Account;
import android.app.Activity;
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
import android.database.ContentObserver;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;

import android.os.Handler;
import android.os.IBinder;
import android.os.RemoteException;
import android.util.Log;
import android.view.KeyEvent;
import android.view.View;
import android.webkit.WebView;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.RequiresApi;

import com.google.android.apps.work.dpcsupport.AndroidForWorkAccountSupport;
import com.google.android.apps.work.dpcsupport.ManagedConfigurationsSupport;
import com.google.android.apps.work.dpcsupport.WorkAccountAddedCallback;
import com.google.android.apps.work.dpcsupport.WorkingEnvironmentCallback;

import io.entgra.iot.agent.api.IEnrollmentService;
import io.entgra.iot.agent.api.ILicenseCallback;
import io.entgra.iot.agent.api.IResultCallback;

import org.wso2.iot.agent.R;
import org.wso2.iot.agent.proxy.interfaces.APIResultCallBack;
import org.wso2.iot.agent.services.AgentDeviceAdminReceiver;
import org.wso2.iot.agent.utils.CommonDialogUtils;
import org.wso2.iot.agent.utils.CommonUtils;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;

import java.util.Map;

/**
 * This activity is started after the provisioning is complete in {@link AgentDeviceAdminReceiver}.
 */
public class EnableProfileActivity extends Activity {

    private static final String TAG = EnableProfileActivity.class.getSimpleName();
    private boolean mServiceBound = false;
    private IEnrollmentService enrollmentService;
    private boolean isEnrolled = false;
    private String token = null;
    private String defaultHost = null;
    private boolean isFromQR = false;
    private ProgressDialog progressDialog;
    private boolean isInitializing = false;
    private Context context;
    ComponentName cdmAdmin;
    AndroidForWorkAccountSupport androidForWorkAccountSupport;
    DevicePolicyManager manager;

    private final BroadcastReceiver syncUpdateReceiver = new BroadcastReceiver() {
        @Override public void onReceive(final Context context, Intent intent) {
            if (isInitializing) {
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        CommonDialogUtils.stopProgressDialog(progressDialog);
                        Toast.makeText(EnableProfileActivity.this, "Device synced", Toast.LENGTH_LONG).show();
                        isEnrolled = true;
                        Intent intent = new Intent(getApplicationContext(), PinCodeActivity.class);
                        intent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
                        intent.putExtra(Constants.FROM_ACTIVITY_NAME,
                                EnableProfileActivity.class.getSimpleName());
                        startActivity(intent);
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
                        runOnUiThread(new Runnable() {
                            @Override public void run() {
                                AlertDialog.Builder alertDialog = CommonDialogUtils
                                        .getAlertDialogWithOneButtonAndTitle(EnableProfileActivity.this,
                                                getResources().getString(R.string.error_registration_failed), msg,
                                                getResources().getString(R.string.button_ok), null);
                                alertDialog.show();
                            }
                        });
                    }
                });
            } catch (Exception e) {
                Log.e(TAG, "Exception when registering IResultCallback", e);
                AlertDialog.Builder alertDialog = CommonDialogUtils
                        .getAlertDialogWithOneButtonAndTitle(EnableProfileActivity.this,
                                getResources().getString(R.string.error_registration_failed), e.getMessage(),
                                getResources().getString(R.string.button_ok), null);
                alertDialog.show();
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Bundle extras = getIntent().getExtras();
        context = this;
        manager = (DevicePolicyManager) getSystemService(Context.DEVICE_POLICY_SERVICE);
        cdmAdmin = new ComponentName(context, AgentDeviceAdminReceiver.class);

        progressDialog = CommonDialogUtils.showProgressDialog(EnableProfileActivity.this,
                getResources().getString(R.string.dialog_enrolling),
                getResources().getString(R.string.dialog_please_wait),
                null);
        if (extras != null) {
            isFromQR = extras.getBoolean(Constants.WorkProfile.IS_WORKPROFILE_ENABLED_QR, false);
            token = extras.getString(Constants.PROVISIONING_TOKEN);
            defaultHost = extras.getString(Constants.PROVISIONING_SERVER_IP);
            if (isFromQR) {
                if (Constants.GOOGLE_ENTERPRISE_ENABLED
                        && Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP
                        && manager.isProfileOwnerApp(Constants.AGENT_PACKAGE)) {
                    androidForWorkAccountSupport = new AndroidForWorkAccountSupport(context, cdmAdmin);
                    createGoogleAccount();
                } else {
                    startRegistration();
                }
            }
        }
        if (savedInstanceState == null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                enableProfile();
            }
        }
    }

    private void startRegistration() {
        Intent intent = new Intent(Constants.PUBLIC_ENROLLMENT_ACTION);
        intent.setPackage(Constants.AGENT_PACKAGE);
        startService(intent);
        bindService(intent, mServiceConnection, BIND_AUTO_CREATE);

        // Register for org.wso2.iot.agent.SERVER_SYNC broadcast.
        IntentFilter syncFilter = new IntentFilter(Constants.SYNC_BROADCAST_ACTION);
        registerReceiver(syncUpdateReceiver, syncFilter);
    }

    @RequiresApi(api = Build.VERSION_CODES.LOLLIPOP)
    private void enableProfile() {
        if (manager != null) {
            // This is the name for the newly created managed profile.
            manager.setProfileName(cdmAdmin, Constants.TAG);
            // Enable the profile.
            manager.setProfileEnabled(cdmAdmin);

            if (Preference.getString(this, Constants.PreferenceFlag.SHARED_DEFAULT_OWNERSHIP) == null) {
                Preference.putString(this, Constants.PreferenceFlag.SHARED_DEFAULT_OWNERSHIP, Constants.OWNERSHIP_BYOD);
            }
            if (isFromQR) {
                final Handler handler = new Handler();
                handler.postDelayed(new Runnable() {
                    @Override public void run() {
                        if (mServiceBound) {
                            enrollAgent(defaultHost, Constants.OWNERSHIP_BYOD, token);
                        } else {
                            handler.postDelayed(this, 1000);
                        }
                    }
                }, 1000);
            } else {
                Intent intent = new Intent(this, ServerConfigsActivity.class);
                startActivity(intent);
            }
        }
    }

    private void enrollAgent(String host, String type, String token) {
        if (!mServiceBound) {
            Log.e(TAG, "Enrollment service not running");
            return;
        }
        progressDialog = ProgressDialog
                .show(EnableProfileActivity.this, getResources().getString(R.string.dialog_authenticate),
                        getResources().getString(R.string.dialog_message_please_wait), true);
        try {
            enrollmentService.enrollWithToken(host, type, token, new ILicenseCallback.Stub() {
                @Override public void onLicensePrompt(final String licenseText) {
                    Log.i(TAG, "Prompting accept licence");
                    runOnUiThread(new Runnable() {
                        @Override public void run() {
                            if (progressDialog != null && progressDialog.isShowing()) {
                                progressDialog.dismiss();

                            }
                            showAgreement(licenseText, getString(R.string.txt_policy_agreement));
                        }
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

    /**
     * Show the license text retrieved from the server.
     *
     * @param licenseText Message text to be shown as the license.
     * @param title       Title of the license.
     */
    private void showAgreement(final String licenseText, @SuppressWarnings("SameParameterValue") final String title) {

        EnableProfileActivity.this.runOnUiThread(new Runnable() {
            @Override public void run() {
                final Dialog dialog = new Dialog(EnableProfileActivity.this, R.style.Dialog);
                dialog.setContentView(R.layout.dialog_license);
                dialog.setCancelable(false);

                WebView webView = dialog.findViewById(R.id.webViewLicense);
                webView.loadDataWithBaseURL(null, licenseText, Constants.MIME_TYPE, Constants.ENCODING_METHOD, null);

                TextView textViewTitle = dialog.findViewById(R.id.textViewDeviceNameTitle);
                textViewTitle.setText(title);

                Button btnAgree = dialog.findViewById(R.id.dialogButtonOK);
                Button btnCancel = dialog.findViewById(R.id.dialogButtonCancel);

                btnAgree.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        Preference.putBoolean(EnableProfileActivity.this, Constants.PreferenceFlag.IS_AGREED, true);
                        dialog.dismiss();
                        //load the next intent based on ownership type
                        try {
                            enrollmentService.acceptLicense(true);
                        } catch (RemoteException e) {
                            Log.e(TAG, "Licence acceptance error" + e);
                        }
                    }
                });

                btnCancel.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        dialog.dismiss();
                        CommonUtils.clearClientCredentials(EnableProfileActivity.this);
                        Intent intentSplash = new Intent(EnableProfileActivity.this, SplashActivity.class);
                        intentSplash.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
                        startActivity(intentSplash);
                        finish();
                        try {
                            enrollmentService.acceptLicense(false);
                        } catch (RemoteException e) {
                            Log.e(TAG, "Licence acceptance error" + e);
                        }
                    }
                });

                dialog.setOnKeyListener(new DialogInterface.OnKeyListener() {
                    @Override public boolean onKey(DialogInterface dialog, int keyCode, KeyEvent event) {
                        if (keyCode == KeyEvent.KEYCODE_SEARCH
                                && event.getRepeatCount() == Constants.DEFAULT_REPEAT_COUNT) {
                            return true;
                        } else {
                            return keyCode == KeyEvent.KEYCODE_BACK
                                    && event.getRepeatCount() == Constants.DEFAULT_REPEAT_COUNT;
                        }
                    }
                });

                dialog.show();
            }
        });
    }

    private void createGoogleAccount() {
        Log.i(TAG, "Attempt to create a Google account");
        WorkingEnvironmentCallback callback = new WorkingEnvironmentCallback() {
            @Override
            public void onSuccess() {
                Log.i(TAG, "Device supports work profiles");
                if (CommonUtils.isNetworkAvailable(context)) {

                    AndroidIdObserver androidIdObserver = new AndroidIdObserver(new Handler());
                    context.getContentResolver().registerContentObserver
                            (Uri.parse("content://com.google.android.gsf.gservices"),
                                    false, androidIdObserver);
                    String androidPlayId = androidIdObserver
                            .getGsfAndroidId(EnableProfileActivity.this);
                    while (androidPlayId == null) {
                        try {
                            Log.i(TAG, "Trying to fetch Android play EMM Id");
                            Thread.sleep(1000);
                            androidPlayId =  androidIdObserver
                                    .getGsfAndroidId(EnableProfileActivity.this);
                        } catch (InterruptedException e) {
                            Log.i(TAG, "Error while getting Android play EMM Id");
                        }

                    }

                    Preference.putString(EnableProfileActivity.this,
                            Constants.PreferenceFlag.GOOGLE_AFW_EMM_ANDROID_ID, androidPlayId);
                    Preference.putString(EnableProfileActivity.this,
                            Constants.PreferenceFlag.GOOGLE_AFW_DEVICE_ID,
                            CommonUtils.getAndroidId(context));
                    startRegistration();
                } else {
                    Log.e(TAG, "Lost network during Google account creation.");
                    CommonDialogUtils.stopProgressDialog(progressDialog);
                    CommonDialogUtils.showNetworkUnavailableMessage(EnableProfileActivity.this);
                }
            }

            @Override
            public void onFailure(Error error) {
                // Notify user, handle error (check network connection)
                Log.i(TAG, "Device does not supports google work profiles: " + error.toString());
            }
        };

        androidForWorkAccountSupport.ensureWorkingEnvironment(callback);
    }


    class AndroidIdObserver extends ContentObserver {
        public AndroidIdObserver(Handler handler) {
            super(handler);
        }

        @Override
        public void onChange(boolean selfChange, Uri uri) {
            // note : it may happen that this code is called,
            // but that the android id has not been set yet.
            // So we should check if the android id is not null at this point.
            // display the android id
            String id = getGsfAndroidId(EnableProfileActivity.this);
            Log.d(TAG, "android id: " + id);
        }

        // get the android id
        private String getGsfAndroidId(Context context) {
            Uri URI = Uri.parse("content://com.google.android.gsf.gservices");
            String ID_KEY = "android_id";
            String params[] = {ID_KEY};
            Cursor c = context.getContentResolver().query(URI, null, null,
                    params, null);
            if (!c.moveToFirst() || c.getColumnCount() < 2)
                return null;
            try {
                return Long.toHexString(Long.parseLong(c.getString(1)));
            } catch (NumberFormatException e) {
                return null;
            }
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        CommonDialogUtils.stopProgressDialog(progressDialog);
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