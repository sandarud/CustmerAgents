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
import android.app.AlertDialog;
import android.app.AppOpsManager;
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
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Process;
import android.provider.Settings;
import androidx.annotation.NonNull;
import androidx.annotation.RequiresApi;
import androidx.core.app.ActivityCompat;
import androidx.appcompat.app.AppCompatActivity;
import android.util.Log;
import android.view.KeyEvent;
import android.view.View;
import android.view.animation.Animation;
import android.view.animation.AnimationUtils;
import android.widget.ImageView;
import android.widget.RelativeLayout;
import android.widget.TextView;
import android.widget.Toast;

import org.wso2.iot.agent.AndroidAgentException;
import org.wso2.iot.agent.BuildConfig;
import org.wso2.iot.agent.R;
import org.wso2.iot.agent.beans.ServerConfig;
import org.wso2.iot.agent.events.EventRegistry;
import org.wso2.iot.agent.proxy.interfaces.APIResultCallBack;
import org.wso2.iot.agent.proxy.utils.Constants.HTTP_METHODS;
import org.wso2.iot.agent.services.AgentDeviceAdminReceiver;
import org.wso2.iot.agent.services.AgentForegroundService;
import org.wso2.iot.agent.utils.CommonDialogUtils;
import org.wso2.iot.agent.utils.CommonUtils;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Timer;
import java.util.TimerTask;

/**
 * Activity which handles user un-registration from the MDM server.
 */
public class AlreadyRegisteredActivity extends AppCompatActivity implements APIResultCallBack {

    private static final String TAG = AlreadyRegisteredActivity.class.getSimpleName();
    private static final int ACTIVATION_REQUEST = 47;
    private static final int PERMISSION_REQUEST = 48;
    private static final int DELAY_TIME = 0;
    private static final int PERIOD_TIME = 60 * 1000;
    private String regId;
    private ProgressDialog progressDialog;
    private boolean isFreshRegistration = false;
    private DevicePolicyManager devicePolicyManager;
    private ComponentName cdmDeviceAdmin;
    private long lastSyncMillis = -1;
    private TextView textViewLastSync;
    private ImageView imageViewRefresh;
    private Handler mHandler;
    private Timer mTimer;
    private Intent agentServiceIntent;
    private volatile AgentForegroundService agentForegroundService;
    private volatile boolean mServiceBound = false;

    private final ServiceConnection mServiceConnection = new ServiceConnection() {

        @Override
        public void onServiceDisconnected(ComponentName name) {
            mServiceBound = false;
        }

        @Override
        public void onServiceConnected(ComponentName name, IBinder service) {
            AgentForegroundService.LocalBinder localBinder = (AgentForegroundService.LocalBinder) service;
            agentForegroundService = localBinder.getService();
            mServiceBound = true;
        }
    };

    private final BroadcastReceiver syncUpdateReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            lastSyncMillis = CommonUtils.currentDate().getTime();
            updateSyncText();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_already_registered);
        textViewLastSync = findViewById(R.id.textViewLastSync);
        imageViewRefresh = findViewById(R.id.imageViewRefresh);
        devicePolicyManager = (DevicePolicyManager) getSystemService(DEVICE_POLICY_SERVICE);
        cdmDeviceAdmin = new ComponentName(this, AgentDeviceAdminReceiver.class);
        Bundle extras = getIntent().getExtras();

        agentServiceIntent = new Intent(this, AgentForegroundService.class);
        if (Preference.getBoolean(this, Constants.PreferenceFlag.REGISTERED)) {
            bindService(agentServiceIntent, mServiceConnection, BIND_AUTO_CREATE);
        }

        if (extras != null) {
            if (extras.containsKey(getResources().getString(R.string.intent_extra_fresh_reg_flag))) {
                isFreshRegistration = extras.getBoolean(getResources().getString(R.string.intent_extra_fresh_reg_flag));
            }
        }
        String registrationId = Preference.getString(this, Constants.PreferenceFlag.REG_ID);

        if (registrationId != null && !registrationId.isEmpty()) {
            regId = registrationId;
        } else {
            regId = CommonUtils.getAndroidId(this);
        }

        if (isFreshRegistration) {
            Preference.putBoolean(this, Constants.PreferenceFlag.REGISTERED, true);
            startEvents();
            isFreshRegistration = false;
        }

        RelativeLayout relativeLayoutSync = findViewById(R.id.layoutSync);
        relativeLayoutSync.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (Preference.getBoolean(AlreadyRegisteredActivity.this,
                        Constants.PreferenceFlag.REGISTERED)) {
                    syncWithServer();
                }
            }
        });

        RelativeLayout relativeLayoutDeviceInfo = findViewById(R.id.layoutDeviceInfo);
        relativeLayoutDeviceInfo.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                loadDeviceInfoActivity();
            }
        });

        RelativeLayout relativeLayoutChangePIN = findViewById(R.id.layoutChangePIN);
        if (Constants.OWNERSHIP_BYOD.equals(Preference.getString(this, Constants.PreferenceFlag.SHARED_PREF_REG_TYPE))) {
            relativeLayoutChangePIN.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    loadPinCodeActivity();
                }
            });
        } else {
            relativeLayoutChangePIN.setVisibility(View.GONE);
        }

        RelativeLayout relativeLayoutRegistration = findViewById(R.id.layoutRegistration);
        if (Constants.HIDE_UNREGISTER_BUTTON) {
            relativeLayoutRegistration.setVisibility(View.GONE);
        } else {
            relativeLayoutRegistration.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    showUnregisterDialog();
                }
            });
        }

        TextView textViewAgentVersion = findViewById(R.id.textViewVersion);
        String versionText = BuildConfig.BUILD_TYPE + " v" + BuildConfig.VERSION_NAME + " (" + BuildConfig.VERSION_CODE + ") ";
        textViewAgentVersion.setText(versionText);

        String[] requiredPermissions = new String[]{Manifest.permission.READ_PHONE_STATE,
                Manifest.permission.ACCESS_COARSE_LOCATION,
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.WRITE_EXTERNAL_STORAGE,
                Manifest.permission.RECORD_AUDIO,
                Manifest.permission.PROCESS_OUTGOING_CALLS,
                Manifest.permission.READ_CONTACTS};

        List<String> permissionsNotGranted = new ArrayList<>();
        for (String permission : requiredPermissions) {
            if (ActivityCompat.checkSelfPermission(this, permission)
                    != PackageManager.PERMISSION_GRANTED) {
                permissionsNotGranted.add(permission);
            }
        }

        if (permissionsNotGranted.isEmpty()) {
            NotificationManager mNotificationManager = (NotificationManager) this.getSystemService(NOTIFICATION_SERVICE);
            if (mNotificationManager != null) {
                mNotificationManager.cancel(Constants.PERMISSION_MISSING, Constants.PERMISSION_MISSING_NOTIFICATION_ID);
            } else {
                Log.e(TAG, "Notification manager unavailable");
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                requestDataUsagePermission();
            }
        } else {
            ActivityCompat.requestPermissions(AlreadyRegisteredActivity.this,
                    permissionsNotGranted.toArray(new String[0]), PERMISSION_REQUEST);
        }

        boolean isRegistered = Preference.getBoolean(this, Constants.PreferenceFlag.REGISTERED);
        if (isRegistered) {
            if (CommonUtils.isNetworkAvailable(this)) {
                String serverIP = Constants.DEFAULT_HOST;
                String prefIP = Preference.getString(this, Constants.PreferenceFlag.IP);
                if (prefIP != null) {
                    serverIP = prefIP;
                }
                regId = Preference.getString(this, Constants.PreferenceFlag.REG_ID);

                if (regId != null) {
                    if (serverIP != null && !serverIP.isEmpty()) {
                        ServerConfig utils = new ServerConfig();
                        utils.setServerIP(serverIP);
                        if (utils.getHostFromPreferences(this) != null && !utils.getHostFromPreferences(this).isEmpty()) {
                            CommonUtils.callSecuredAPI(AlreadyRegisteredActivity.this,
                                    utils.getAPIServerURL(this) + Constants.DEVICES_ENDPOINT + regId + Constants.IS_REGISTERED_ENDPOINT,
                                    HTTP_METHODS.GET,
                                    null, AlreadyRegisteredActivity.this,
                                    Constants.IS_REGISTERED_REQUEST_CODE);
                        } else {
                            try {
                                CommonUtils.clearAppData(this);
                            } catch (AndroidAgentException e) {
                                String msg = "Device already dis-enrolled.";
                                Log.e(TAG, msg, e);
                            }
                            loadInitialActivity();
                        }
                    } else {
                        Log.e(TAG, "There is no valid IP to contact server");
                    }
                }
            } else {
                if (!Constants.HIDE_ERROR_DIALOG) {
                    CommonDialogUtils.showNetworkUnavailableMessage(AlreadyRegisteredActivity.this);
                }
            }
        } else {
            loadInitialActivity();
        }
    }

    @RequiresApi(api = Build.VERSION_CODES.LOLLIPOP)
    private void requestDataUsagePermission() {
        AppOpsManager appOps = (AppOpsManager) getSystemService(APP_OPS_SERVICE);
        if (appOps != null) {
            int mode = appOps.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS,
                    Process.myUid(), Constants.AGENT_PACKAGE);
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
        requestDoNotDisturbPermission();
    }

    private void requestDoNotDisturbPermission() {
        NotificationManager notificationManager = (NotificationManager) this
                .getSystemService(NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT > Build.VERSION_CODES.M
                && !devicePolicyManager.isProfileOwnerApp(Constants.AGENT_PACKAGE)
                && notificationManager != null
                && !notificationManager.isNotificationPolicyAccessGranted()) {
            Intent intent = new Intent(
                    Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS);
            if (intent.resolveActivity(getPackageManager()) == null) {
                Log.i(TAG, "Do not disturb permission does not support for this device.");
                return;
            }
            CommonDialogUtils.getAlertDialogWithOneButtonAndTitle(this,
                    getResources().getString(R.string.dialog_do_not_distrub_title),
                    getResources().getString(R.string.dialog_do_not_distrub_message),
                    getResources().getString(R.string.button_ok), doNotDisturbClickListener);
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT) {
            requestLocationAccess();
        }
    }

    @RequiresApi(api = Build.VERSION_CODES.KITKAT)
    private void requestLocationAccess() {
        try {
            int locationSetting = Settings.Secure.getInt(this.getContentResolver(), Settings.Secure.LOCATION_MODE);
            if (locationSetting == 0) {
                CommonDialogUtils.getAlertDialogWithOneButtonAndTitle(this,
                        getResources().getString(R.string.title_need_location),
                        getResources().getString(R.string.msg_need_location),
                        getResources().getString(R.string.button_ok), locationAccessClickListener);
            }
        } catch (Settings.SettingNotFoundException e) {
            Log.w(TAG, "Location setting is not available on this device");
        }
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

    private final DialogInterface.OnClickListener locationAccessClickListener = new DialogInterface.OnClickListener() {
        @Override
        public void onClick(DialogInterface dialog, int which) {
            // This is to enable location services for better location reporting.
            Intent enableLocationIntent = new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS);
            startActivity(enableLocationIntent);
        }
    };

    @Override
    protected void onDestroy() {
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);
        super.onDestroy();
        if (progressDialog != null && progressDialog.isShowing()) {
            progressDialog.dismiss();
            progressDialog = null;
        }
        if (mServiceBound) {
            unbindService(mServiceConnection);
            mServiceBound = false;
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        if (requestCode == PERMISSION_REQUEST) {
            List<String> missingPermissions = new ArrayList<>();
            for (int i = 0; i < permissions.length; i++) {
                if (grantResults[i] == PackageManager.PERMISSION_DENIED) {
                    missingPermissions.add(permissions[i]);
                }
            }
            if (!missingPermissions.isEmpty()) {
                Log.w(TAG, "Permissions not granted: " + missingPermissions.toString());
            }
            NotificationManager mNotificationManager = (NotificationManager) this.getSystemService(NOTIFICATION_SERVICE);
            if (mNotificationManager != null) {
                mNotificationManager.cancel(Constants.PERMISSION_MISSING, Constants.PERMISSION_MISSING_NOTIFICATION_ID);
            } else {
                Log.e(TAG, "Notification manager unavailable");
            }
        }
    }

    private void startEvents() {
        if (!EventRegistry.eventListeningStarted) {
            EventRegistry registerEvent = new EventRegistry(this);
            registerEvent.register();
        }
    }

    private final DialogInterface.OnClickListener dialogClickListener = new DialogInterface.OnClickListener() {
        @Override
        public void onClick(DialogInterface dialog, int which) {
            switch (which) {
                case DialogInterface.BUTTON_POSITIVE:
                    startUnRegistration();
                    break;

                case DialogInterface.BUTTON_NEGATIVE:
                    dialog.dismiss();
                    break;
                default:
                    break;
            }
        }
    };

    /**
     * Send unregistration request.
     */
    private void startUnRegistration() {
        progressDialog = ProgressDialog.show(this,
                getResources().getString(R.string.dialog_message_unregistering),
                getResources().getString(R.string.dialog_message_please_wait),
                true);

        if (regId != null && !regId.isEmpty()) {
            if (CommonUtils.isNetworkAvailable(this)) {
                String serverIP = Constants.DEFAULT_HOST;
                String prefIP = Preference.getString(this, Constants.PreferenceFlag.IP);
                if (prefIP != null) {
                    serverIP = prefIP;
                }
                if (serverIP != null && !serverIP.isEmpty()) {
                    stopPolling();
                    ServerConfig utils = new ServerConfig();
                    utils.setServerIP(serverIP);

                    CommonUtils.callSecuredAPI(this,
                            utils.getAPIServerURL(this) + Constants.UNREGISTER_ENDPOINT + regId,
                            HTTP_METHODS.DELETE,
                            null, AlreadyRegisteredActivity.this,
                            Constants.UNREGISTER_REQUEST_CODE);

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP &&
                            devicePolicyManager.isProfileOwnerApp(cdmDeviceAdmin.getPackageName())) {
                        devicePolicyManager.wipeData(0);
                    }
                } else {
                    Log.e(TAG, "There is no valid IP to contact the server");
                    CommonDialogUtils.stopProgressDialog(progressDialog);
                    CommonDialogUtils.showNetworkUnavailableMessage(this);
                }
            } else {
                Log.e(TAG, "Registration ID is not available");
                CommonDialogUtils.stopProgressDialog(progressDialog);
                CommonDialogUtils.showNetworkUnavailableMessage(this);
            }
        }
    }

    @Override
    public void onBackPressed() {
        loadHomeScreen();
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_BACK) {
            loadHomeScreen();
            return true;
        } else if (keyCode == KeyEvent.KEYCODE_HOME) {
            loadHomeScreen();
            return true;
        } else {
            return super.onKeyDown(keyCode, event);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (Constants.DEBUG_MODE_ENABLED) {
            Log.d(TAG, "Calling onResume");
        }

        try {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.KITKAT) {
                int locationSetting = Settings.Secure.getInt(this.getContentResolver(), Settings.Secure.LOCATION_MODE);
                if (locationSetting != 0) {
                    NotificationManager mNotificationManager = (NotificationManager) this.getSystemService(NOTIFICATION_SERVICE);
                    if (mNotificationManager != null) {
                        mNotificationManager.cancel(Constants.LOCATION_DISABLED, Constants.LOCATION_DISABLED_NOTIFICATION_ID);
                    } else {
                        Log.e(TAG, "Notification manager unavailable");
                    }
                }
            }
        } catch (Settings.SettingNotFoundException e) {
            Log.w(TAG, "Location setting is not available on this device");
        }
        if (Preference.hasPreferenceKey(this, Constants.PreferenceFlag.LAST_SERVER_CALL)) {
            lastSyncMillis = Preference.getLong(this, Constants.PreferenceFlag.LAST_SERVER_CALL);
        }
        updateSyncText();
        IntentFilter filter = new IntentFilter(Constants.SYNC_BROADCAST_ACTION);
        registerReceiver(syncUpdateReceiver, filter);

        mHandler = new Handler();
        mTimer = new Timer();
        mTimer.schedule(new TimerTask() {
            @Override
            public void run() {
                mHandler.post(new Runnable() {
                    @Override
                    public void run() {
                        updateSyncText();
                    }
                });
            }
        }, DELAY_TIME, PERIOD_TIME);
    }

    @Override
    protected void onPause() {
        super.onPause();
        unregisterReceiver(syncUpdateReceiver);
        mTimer.cancel();
    }

    private void updateSyncText() {
        String syncText = CommonUtils.getTimeAgo(lastSyncMillis, this);
        if (syncText == null) {
            syncText = getResources().getString(R.string.txt_never);
        }
        imageViewRefresh.clearAnimation();
        textViewLastSync.setText(syncText);
        textViewLastSync.invalidate();
    }

    /**
     * Displays an internal server error message to the user.
     */
    private void displayInternalServerError() {
        AlertDialog.Builder alertDialog = CommonDialogUtils.getAlertDialogWithOneButtonAndTitle(this,
                getResources().getString(R.string.title_head_connection_error),
                getResources().getString(R.string.error_internal_server),
                getResources().getString(R.string.button_ok),
                null);
        alertDialog.show();
    }

    @Override
    public void onReceiveAPIResult(Map<String, String> result, int requestCode) {

        if (Constants.DEBUG_MODE_ENABLED) {
            Log.d(TAG, "onReceiveAPIResult> request code: " + requestCode);
        }

        CommonDialogUtils.stopProgressDialog(progressDialog);

        String responseStatus;
        if (requestCode == Constants.UNREGISTER_REQUEST_CODE) {
            if (result != null) {
                responseStatus = result.get(Constants.STATUS);
                if (Constants.Status.SUCCESSFUL.equals(responseStatus)) {
                    stopPolling();
                    initiateUnregistration();
                } else if (Constants.Status.INTERNAL_SERVER_ERROR.equals(responseStatus)) {
                    startPolling();
                    displayInternalServerError();
                } else {
                    startPolling();
                    loadAuthenticationErrorActivity();
                }
            } else {
                startPolling();
                loadAuthenticationErrorActivity();
            }
        } else if (requestCode == Constants.IS_REGISTERED_REQUEST_CODE) {
            if (result != null) {
                responseStatus = result.get(Constants.STATUS);
                if (Constants.Status.INTERNAL_SERVER_ERROR.equals(responseStatus)) {
                    displayInternalServerError();
                } else if (Constants.Status.SUCCESSFUL.equals(responseStatus) || Constants.Status.ACCEPT.equals(responseStatus)) {
                    if (Constants.DEBUG_MODE_ENABLED) {
                        Log.d(TAG, "Device has already enrolled");
                    }
                    startPolling();
                } else {
                    stopPolling();
                    initiateUnregistration();
                    loadInitialActivity();
                }
            }
        }
    }

    /**
     * Load device home screen.
     */
    private void loadHomeScreen() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            if (!devicePolicyManager.isProfileOwnerApp(Constants.AGENT_PACKAGE)) {
                finish();
                Intent i = new Intent();
                i.setAction(Intent.ACTION_MAIN);
                i.addCategory(Intent.CATEGORY_HOME);
                this.startActivity(i);
                super.onBackPressed();
            } else {
                Toast.makeText(this, "Press Home Button to exit.", Toast.LENGTH_SHORT).show();
            }
        }
    }

    /**
     * Initiate unregistration.
     */
    private void initiateUnregistration() {
        CommonUtils.disableAdmin(this);
        Preference.putBoolean(this, Constants.PreferenceFlag.REGISTERED, false);
        loadInitialActivity();
    }

    /**
     * Display unregistration confirmation dialog.
     */
    private void showUnregisterDialog() {
        if (getResources().getConfiguration().orientation == Configuration.ORIENTATION_PORTRAIT) {
            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
        } else {
            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE);
        }
        AlertDialog.Builder alertDialog =
                CommonDialogUtils.getAlertDialogWithTwoButtonAndTitle(this,
                        null,
                        getResources().getString(R.string.dialog_unregister),
                        getResources().getString(R.string.yes),
                        getResources().getString(R.string.no),
                        dialogClickListener, dialogClickListener);
        alertDialog.show();
    }

    /**
     * Load device info activity.
     */
    private void loadDeviceInfoActivity() {
        Intent intent =
                new Intent(AlreadyRegisteredActivity.this,
                        DisplayDeviceInfoActivity.class);
        intent.putExtra(getResources().getString(R.string.intent_extra_from_activity),
                AlreadyRegisteredActivity.class.getSimpleName());
        startActivity(intent);
    }

    /**
     * Load initial activity.
     */
    private void loadInitialActivity() {
        Preference.clearPreferences(this);
        Intent intent = new Intent(AlreadyRegisteredActivity.this, SplashActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK
                | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    /**
     * Load PIN code activity.
     */
    private void loadPinCodeActivity() {
        Intent intent =
                new Intent(AlreadyRegisteredActivity.this, PinCodeActivity.class);
        intent.putExtra(getResources().getString(R.string.intent_extra_from_activity),
                AlreadyRegisteredActivity.class.getSimpleName());
        startActivity(intent);
    }

    /**
     * Loads authentication error activity.
     */
    private void loadAuthenticationErrorActivity() {
        Intent intent =
                new Intent(AlreadyRegisteredActivity.this,
                        AuthenticationErrorActivity.class);
        intent.putExtra(getResources().getString(R.string.intent_extra_regid), regId);
        intent.putExtra(getResources().getString(R.string.intent_extra_from_activity),
                AlreadyRegisteredActivity.class.getSimpleName());
        startActivity(intent);
    }

    /**
     * Stops server polling task.
     */
    private void stopPolling() {
        if (mServiceBound) {
            agentForegroundService.stopAgentService();
            unbindService(mServiceConnection);
            mServiceBound = false;
        }
    }

    /**
     * Starts server polling task.
     */
    private void startPolling() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(agentServiceIntent);
        } else {
            startService(agentServiceIntent);
        }
        bindService(agentServiceIntent, mServiceConnection, BIND_AUTO_CREATE);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        if (requestCode == ACTIVATION_REQUEST) {
            if (resultCode == AppCompatActivity.RESULT_OK) {
                startEvents();
                syncWithServer();
                CommonUtils.callSystemApp(this, null, null, null);
                Log.i("onActivityResult", "Administration enabled!");
            } else {
                Log.i("onActivityResult", "Administration enable FAILED!");
            }
        }

        if (requestCode == Constants.READ_NETWORK_USAGE_REQUEST_CODE) {
            // Once we returned form read network usage settings, we need to request permissions for do not disturb.
            requestDoNotDisturbPermission();
        }

        if (requestCode == Constants.DO_NOT_DISTURB_REQUEST_CODE) {
            // Once we enabled the do not disturb for agent, we are proceeding with pulling
            // configuration from the server.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT) {
                requestLocationAccess();
            }
        }
    }

    private void syncWithServer() {
        Animation rotate = AnimationUtils.loadAnimation(this, R.anim.clockwise_refresh);
        imageViewRefresh.startAnimation(rotate);
        textViewLastSync.setText(R.string.txt_sync);
        textViewLastSync.invalidate();
        if (mServiceBound) {
            agentForegroundService.requestImmediateSync();
        }
    }

}
