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
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.IBinder;
import android.os.Process;
import android.os.RemoteException;
import android.provider.Settings;
import android.text.InputType;
import android.util.Log;
import android.view.KeyEvent;
import android.view.View;
import android.view.animation.Animation;
import android.view.animation.AnimationUtils;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.RelativeLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.RequiresApi;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;

import com.google.firebase.messaging.FirebaseMessaging;
import com.google.gson.Gson;

import org.apache.commons.lang3.StringUtils;
import org.wso2.iot.agent.AgentLogSender;
import org.wso2.iot.agent.AndroidAgentException;
import org.wso2.iot.agent.BuildConfig;
import org.wso2.iot.agent.IAgentServiceInterface;
import org.wso2.iot.agent.R;
import org.wso2.iot.agent.api.ApplicationManager;
import org.wso2.iot.agent.events.EventRegistry;
import org.wso2.iot.agent.file.browser.FileBrowserRules;
import org.wso2.iot.agent.services.AgentForegroundService;
import org.wso2.iot.agent.services.EnrollmentService;
import org.wso2.iot.agent.services.GestureDispatchService;
import org.wso2.iot.agent.services.OptimizedLocationService;
import org.wso2.iot.agent.utils.CommonDialogUtils;
import org.wso2.iot.agent.utils.CommonUtils;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.DateUtils;
import org.wso2.iot.agent.utils.Preference;

import java.util.ArrayList;
import java.util.List;
import java.util.Timer;
import java.util.TimerTask;

import io.entgra.iot.agent.api.IEnrollmentService;
import io.entgra.iot.agent.api.IResultCallback;

import static org.wso2.iot.agent.utils.CommonUtils.checkAccessibilityServiceEnabled;

/**
 * Activity which handles user un-registration from the MDM server.
 */
public class AlreadyRegisteredActivity extends AppCompatActivity {

    private static final String TAG = AlreadyRegisteredActivity.class.getSimpleName();
    private static final int ACTIVATION_REQUEST = 47;
    private static final int PERMISSION_REQUEST = 48;
    private static final int DELAY_TIME = 0;
    private static final int PERIOD_TIME = 60 * 1000;
    private ProgressDialog progressDialog;
    private boolean isFreshRegistration = false;
    private DevicePolicyManager devicePolicyManager;
    private long lastSyncMillis = -1;
    private TextView textViewLastSync;
    private ImageView imageViewRefresh;
    private Handler mHandler;
    private Timer mTimer;
    private Intent agentServiceIntent;
    private IEnrollmentService enrollmentService;
    private boolean mEnrollmentServiceBound = false;
    private volatile IAgentServiceInterface agentForegroundService;
    private volatile boolean mAgentForegroundServiceBound = false;
    private int offlineUnregister;

    private final ServiceConnection mAgentForegroundServiceConnection = new ServiceConnection() {

        @Override
        public void onServiceDisconnected(ComponentName name) {
            mAgentForegroundServiceBound = false;
        }

        @Override
        public void onServiceConnected(ComponentName name, IBinder service) {
            agentForegroundService = IAgentServiceInterface.Stub.asInterface((IBinder) service);
            mAgentForegroundServiceBound = true;
        }
    };

    private final ServiceConnection mEnrollServiceConnection = new ServiceConnection() {

        @Override
        public void onServiceDisconnected(ComponentName name) {
            Log.i(TAG, "Unenrollement service unbound");
            mEnrollmentServiceBound = false;
        }

        @Override
        public void onServiceConnected(ComponentName name, IBinder service) {
            enrollmentService = IEnrollmentService.Stub.asInterface(service);
            mEnrollmentServiceBound = true;
            try {
                enrollmentService.enrollmentStatus(new IResultCallback() {
                    @Override
                    public void onSuccess(final String msg) {
                        runOnUiThread(() -> {
                            if (msg.contains("REMOVED")) {
                                loadInitialActivity();
                                stopPolling();
                            } else {
                                startPolling();
                            }
                        });
                    }

                    @Override
                    public void onFail(String msg) {
                        Log.e(TAG, msg);
                        displayInternalServerError();
                    }

                    @Override
                    public IBinder asBinder() {
                        return null;
                    }
                });
            } catch (RemoteException e) {
                Log.e(TAG, "Exception when registering IResultCallback", e);
            }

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
        Bundle extras = getIntent().getExtras();
        AgentLogSender.log(this, "on create");
        if (Preference.hasPreferenceKey(this, Constants.IS_CONTINUOUS_LOCATION_ENABLED) &&
                Preference.getBoolean(this, Constants.IS_CONTINUOUS_LOCATION_ENABLED) &&
                CommonUtils.isServiceNotRunning(this, OptimizedLocationService.class)){
            Log.e(TAG,"Optimized location service started");
            Intent serviceIntent = new Intent(this, OptimizedLocationService.class);
            this.startService(serviceIntent);
        }


        agentServiceIntent = new Intent(this, AgentForegroundService.class);
        if (Preference.getBoolean(this, Constants.PreferenceFlag.REGISTERED)) {
            bindService(agentServiceIntent, mAgentForegroundServiceConnection, BIND_AUTO_CREATE);
        }

        if (extras != null) {
            if (extras.containsKey(Constants.INTENT_EXTRA_REFRESH_REG_FLAG)) {
                isFreshRegistration = extras.getBoolean(Constants.INTENT_EXTRA_REFRESH_REG_FLAG);
            }
        }

        if (isFreshRegistration) {
            Preference.putBoolean(this, Constants.PreferenceFlag.REGISTERED, true);
            startEvents();
            isFreshRegistration = false;
        }

        RelativeLayout relativeLayoutSync = findViewById(R.id.layoutSync);
        relativeLayoutSync.setOnClickListener(v -> {
            if (Preference.getBoolean(AlreadyRegisteredActivity.this,
                    Constants.PreferenceFlag.REGISTERED)) {
                syncWithServer();
            }
        });

        RelativeLayout relativeLayoutDeviceInfo = findViewById(R.id.layoutDeviceInfo);
        relativeLayoutDeviceInfo.setOnClickListener(v -> loadDeviceInfoActivity());

        RelativeLayout relativeLayoutUserInfo = findViewById(R.id.layoutUserInfo);
        relativeLayoutUserInfo.setOnClickListener(v -> loadAgentInfoActivity());

        RelativeLayout relativeLayoutChangePIN = findViewById(R.id.layoutChangePIN);
        if (Constants.OWNERSHIP_BYOD.equals(Preference.getString(this, Constants.PreferenceFlag.SHARED_PREF_REG_TYPE))) {
            relativeLayoutChangePIN.setOnClickListener(v -> loadPinCodeActivity());
        } else {
            relativeLayoutChangePIN.setVisibility(View.GONE);
        }

        RelativeLayout relativeLayoutRegistration = findViewById(R.id.layoutRegistration);
        if (Constants.HIDE_UNREGISTER_BUTTON || Constants.OWNERSHIP_COPE
                .equals(Preference
                        .getString(getApplicationContext(), Constants.PreferenceFlag.SHARED_PREF_REG_TYPE))) {
            relativeLayoutRegistration.setVisibility(View.GONE);
        } else {
            relativeLayoutRegistration.setOnClickListener(v -> showUnregisterDialog());
        }

        String storedUser = "";
        if (Preference.hasPreferenceKey(this, Constants.PreferenceFlag.USERNAME_FROM_NOTIFICATION)) {
            storedUser = "of user: " + Preference.getString(this, Constants.PreferenceFlag.USERNAME_FROM_NOTIFICATION);
        }
        TextView textViewAgentVersion = findViewById(R.id.textViewVersion);
        String versionText = BuildConfig.BUILD_TYPE + " v" + BuildConfig.VERSION_NAME + " (" + BuildConfig.VERSION_CODE + ") "
                +  storedUser;
        textViewAgentVersion.setText(versionText);

        List<String> permissionsNotGranted = new ArrayList<>();
        for (String permission : Constants.ANDROID_GENERAL_PERMISSIONS) {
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
            Intent enrollmentServiceIntent = new Intent(this, EnrollmentService.class);
            enrollmentServiceIntent.setAction(Constants.PUBLIC_ENROLLMENT_ACTION);
            startService(enrollmentServiceIntent);
            bindService(enrollmentServiceIntent, mEnrollServiceConnection, BIND_AUTO_CREATE);
        } else {
            loadInitialActivity();
        }

        RelativeLayout relativeLayoutVersion = findViewById(R.id.versionAgent);
        relativeLayoutVersion.setOnClickListener(v -> {
            if (Preference.getBoolean(AlreadyRegisteredActivity.this, Constants.PreferenceFlag.REGISTERED)) {
                offlineUnregister++;
                if (offlineUnregister == 7) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                        startOfflineUnRegister();
                        offlineUnregister = 0;
                    }
                }
            }
        });

        RelativeLayout relativeLayoutChat = findViewById(R.id.chat);
        relativeLayoutChat.setOnClickListener(v -> loadChatActivity());

        RelativeLayout relativeLayoutApp = findViewById(R.id.appInfo);
        if (Preference.getBoolean(this,Constants.PreferenceFlag.FIREWALL_SERVICE_ENABLED)) {
            relativeLayoutApp.setOnClickListener(v -> loadAppUsageActivity());
        } else {
            relativeLayoutApp.setVisibility(View.GONE);
        }

        RelativeLayout secureFolder = findViewById(R.id.secureFolder);
        secureFolder.setOnClickListener(v -> loadSecureFolder());

        // If VPN is not active start it up, Or this could be the VPN initialisation during enrollment
        // FIREWALL_INSTALLATION_STARTED is used so see if the package was installed from agent.
        ApplicationManager applicationManager = new ApplicationManager(this.getApplicationContext());
        if (!CommonUtils.isVPNActive(this)
                && Preference.getBoolean(this, Constants
                .PreferenceFlag.FIREWALL_INSTALLATION_STARTED)
                && applicationManager.isPackageInstalled(Constants.FIREWALL.FIREWALL_PACKAGE)) {
            Intent firewallIntent = this
                .getPackageManager().getLaunchIntentForPackage(Constants.FIREWALL.FIREWALL_PACKAGE);
            startActivity(firewallIntent);
        } else {
            Preference.putBoolean(this, Constants.PreferenceFlag
                    .FIREWALL_INSTALLATION_COMPLETED, false);
        }
        checkFailedFCMInit();
        CommonUtils.startSCEP(this);
    }

    private void loadSecureFolder() {
        String payload = Preference.getString(this, Constants.PreferenceFlag.SECURE_FOLDER_POLICY);
        FileBrowserRules rules = new Gson().fromJson(payload, FileBrowserRules.class);
        boolean isAllowedToAccess = true;
        if (rules != null) {
            boolean timeWithinRange = DateUtils.isTimeWithinRange(rules.getFolderAllowedTimeStart(), rules.getFolderAllowedTimeEnd());
            boolean dayWithinRange = true;
            if (rules.getFolderAllowedDaysOfWeek() != null && !rules.getFolderAllowedDaysOfWeek().isEmpty()) {
                String[] split = rules.getFolderAllowedDaysOfWeek().split(Constants.COMMA_SYMBOL);
                int[] days = new int[split.length];
                for (int i = 0; i < split.length; i++) {
                    days[i] = Integer.parseInt(split[i].trim());
                }
                dayWithinRange = DateUtils.isTodayAmongDays(days);
            }

            if (!timeWithinRange) {
                String start = DateUtils.formatTime(rules.getFolderAllowedTimeStart());
                String end = DateUtils.formatTime(rules.getFolderAllowedTimeEnd());
                Toast.makeText(this, getString(R.string.folder_allowed_hours, start, end), Toast.LENGTH_SHORT).show();
                isAllowedToAccess = false;
            } else if (!dayWithinRange) {
                Toast.makeText(this, getString(R.string.folder_allowed_days), Toast.LENGTH_SHORT).show();
                isAllowedToAccess = false;
            }
        }

        if (isAllowedToAccess) {
            Intent intent = new Intent(this, BiometricAuthenticationActivity.class);
            startActivity(intent);
        }
    }

    private void checkFailedFCMInit() {
        String savedToken = Preference.getString(this, Constants.FCM_REG_ID);
        String notifierType = Preference.getString(this, Constants.PreferenceFlag.NOTIFIER_TYPE);
        if (Constants.NOTIFIER_FCM.equals(notifierType) && StringUtils.isEmpty(savedToken)) {
            try {
                FirebaseMessaging.getInstance().getToken().addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        String token = task.getResult();
                        Preference.putString(this, Constants.FCM_REG_ID, token);
                        syncWithServer();
                    }
                });
            } catch (Exception e) {
                Log.e(TAG, e.getMessage());
                // https://stackoverflow.com/questions/62562243/java-io-ioexception-authentication-failed-in-android-firebase-and-service-not
            }
        }
    }

    private void startOfflineUnRegister() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle(getResources().getString(R.string.txt_offline_unregistration));

        final EditText inputKey = new EditText(this);
        inputKey.setInputType(InputType.TYPE_CLASS_TEXT);
        builder.setView(inputKey);
        builder.setPositiveButton(getResources().getString(R.string.txt_unregistration), (dialog, which) -> {
            String dd = inputKey.getText().toString();

            if (dd.equals(Preference.getString(getApplicationContext(), Constants.OFFLINE_UNREGISTER_KEY))) {
                stopPolling();
                Preference.putBoolean(getApplicationContext(), Constants.PreferenceFlag.REGISTERED, false);
                try {
                    if (CommonUtils.isDeviceAdminActive(AlreadyRegisteredActivity.this)) {
                        CommonUtils.disableAdmin(AlreadyRegisteredActivity.this);
                    }
                    CommonUtils.clearAppData(AlreadyRegisteredActivity.this);
                } catch (AndroidAgentException e) {
                    Log.e(TAG, "Error in data cleanup", e);
                }
                loadInitialActivity();
                Preference.removePreference(getApplicationContext(), Constants.OFFLINE_UNREGISTER_KEY);
            } else {
                Toast.makeText(getApplicationContext(), "Invalid unregister KEY", Toast.LENGTH_LONG).show();
            }
        });
        builder.setNegativeButton(getResources().getString(R.string.button_cancel), (dialog, which) -> dialog.cancel());

        builder.show();
    }

    @RequiresApi(api = Build.VERSION_CODES.LOLLIPOP)
    private void requestDataUsagePermission() {
        if (!Constants.ASK_TO_PERMIT_NETWORK_USAGE_ACCESS) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N
                    && !Preference.getBoolean(this, Constants.ACCESSIBILITY_SERVICE_CHECKED_AT_ENROLLMENT)) {
                enableAccessibilityService();
            }else{
                requestDoNotDisturbPermission();
            }
            return;
        }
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
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N
                && !Preference.getBoolean(this, Constants.ACCESSIBILITY_SERVICE_CHECKED_AT_ENROLLMENT)) {
            enableAccessibilityService();
        }else{
            requestDoNotDisturbPermission();
        }
    }

    @RequiresApi(api = Build.VERSION_CODES.N)
    private void enableAccessibilityService() {
        if (!Constants.ASK_TO_ENABLE_ACCESSIBILITY_SERVICE) {
            requestDoNotDisturbPermission();
            return;
        }
        if(!checkAccessibilityServiceEnabled(this, GestureDispatchService.class)){
            CommonDialogUtils.getAlertDialogWithOneButtonAndTitle(this,
                    getResources().getString(R.string.accessibility_service_label),
                    getResources().getString(R.string.accessibility_service_description),
                    getResources().getString(R.string.button_ok), enableAccessibilityServiceClickListener);
            Preference.putBoolean(this, Constants.ACCESSIBILITY_SERVICE_CHECKED_AT_ENROLLMENT, true);
            return;
        }else{
            if (Constants.DEBUG_MODE_ENABLED) {
                Log.d(TAG, "Accessibility service is already enabled");
            }
        }
        requestDoNotDisturbPermission();
    }

    private void requestDoNotDisturbPermission() {
        if (!Constants.ASK_TO_PERMIT_DO_NOT_DISTURB_ACCESS) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT) {
                requestLocationAccess();
            }
            return;
        }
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
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
            Intent intent = new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS);
            startActivityForResult(intent, Constants.READ_NETWORK_USAGE_REQUEST_CODE);
        }
    };

    private final DialogInterface.OnClickListener enableAccessibilityServiceClickListener = (dialog, which) -> {
        // This is to enable accessibility service for remote touch inputs
        Intent intent = new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS);
        startActivityForResult(intent, Constants.ACCESSIBILITY_REQUEST_CODE);
    };

    private final DialogInterface.OnClickListener locationAccessClickListener = (dialog, which) -> {
        // This is to enable location services for better location reporting.
        Intent enableLocationIntent = new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS);
        startActivity(enableLocationIntent);
    };

    @Override
    protected void onDestroy() {
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);
        super.onDestroy();
        if (progressDialog != null && progressDialog.isShowing()) {
            progressDialog.dismiss();
            progressDialog = null;
        }
        if (mAgentForegroundServiceBound) {
            unbindService(mAgentForegroundServiceConnection);
            mAgentForegroundServiceBound = false;
        }
        if (mEnrollmentServiceBound) {
            unbindService(mEnrollServiceConnection);
            mEnrollmentServiceBound = false;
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

    private final DialogInterface.OnClickListener dialogClickListener = (dialog, which) -> {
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
    };

    /**
     * Send unregistration request.
     */
    private void startUnRegistration() {
        progressDialog = ProgressDialog.show(this,
                getResources().getString(R.string.dialog_message_unregistering),
                getResources().getString(R.string.dialog_message_please_wait),
                true);
        try {
            enrollmentService.unenroll(new IResultCallback() {
                @Override
                public IBinder asBinder() {
                    return null;
                }

                @Override
                public void onSuccess(final String msg) {
                    Log.i(TAG, "Unenrollment success: " + msg);
                    runOnUiThread(() -> {
                        Toast.makeText(AlreadyRegisteredActivity.this, msg, Toast.LENGTH_LONG).show();
                        if (progressDialog != null && progressDialog.isShowing()) {
                            progressDialog.dismiss();
                        }
                        loadInitialActivity();
                    });
                    if (mEnrollmentServiceBound) {
                        unbindService(mEnrollServiceConnection);
                        mEnrollmentServiceBound = false;
                    }
                }

                @Override
                public void onFail(final String msg) {
                    Log.e(TAG, "Unenrollment error: " + msg);
                    runOnUiThread(() -> {
                        Toast.makeText(AlreadyRegisteredActivity.this, msg, Toast.LENGTH_LONG).show();
                        if (progressDialog != null && progressDialog.isShowing()) {
                            progressDialog.dismiss();
                        }
                        startPolling();
                        AlertDialog.Builder alertDialog = CommonDialogUtils.getAlertDialogWithOneButtonAndTitle(
                                AlreadyRegisteredActivity.this,
                                getResources().getString(R.string.error_unregistration_failed),
                                msg,
                                getResources().getString(R.string.button_ok),
                                null);
                        alertDialog.show();
                    });
                    if (mEnrollmentServiceBound) {
                        unbindService(mEnrollServiceConnection);
                        mEnrollmentServiceBound = false;
                    }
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
                mHandler.post(() -> updateSyncText());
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

        // Error occurs when showing the dialog for a context that no longer exists (if activity is destroyed before shoe dialog)
        // checking activity is not finished before show dialog
        if (!this.isFinishing()) {
            alertDialog.show();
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
     * Display unregistration confirmation dialog.
     */
    private void showUnregisterDialog() {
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
        intent.putExtra(Constants.FROM_ACTIVITY_NAME, AlreadyRegisteredActivity.class.getSimpleName());
        startActivity(intent);
    }

    private void loadAgentInfoActivity(){
        Intent intent =
                new Intent(AlreadyRegisteredActivity.this,
                        AgentInformationActivity.class);
        intent.putExtra(Constants.FROM_ACTIVITY_NAME, AlreadyRegisteredActivity.class.getSimpleName());
        startActivity(intent);
    }

    private void loadDeviceDataLocalActivity() {
        Intent intent =
                new Intent(AlreadyRegisteredActivity.this,
                        DeviceDataLocal.class);
        intent.putExtra(Constants.FROM_ACTIVITY_NAME, AlreadyRegisteredActivity.class.getSimpleName());
        startActivity(intent);
    }

    /**
     * Load chat activity.
     */
    private void loadChatActivity() {
        Intent intent =
                new Intent(AlreadyRegisteredActivity.this,
                        ChatActivity.class);
        intent.putExtra(Constants.FROM_ACTIVITY_NAME, AlreadyRegisteredActivity.class.getSimpleName());
        startActivity(intent);
    }

    /**
     * Load app usage info activity.
     */
    private void loadAppUsageActivity() {
        Intent intent = new Intent(this, DisplayAppInfoActivity.class);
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
        intent.putExtra(Constants.FROM_ACTIVITY_NAME, AlreadyRegisteredActivity.class.getSimpleName());
        startActivity(intent);
    }

    /**
     * Stops server polling task.
     */
    private void stopPolling() {
        if (mAgentForegroundServiceBound) {
            try {
                agentForegroundService.stopAgentService();
            } catch (RemoteException e) {
                Log.e(TAG, "Remote exception thrown for agentForegroundService.stopAgentService", e);
            }
            unbindService(mAgentForegroundServiceConnection);
            mAgentForegroundServiceBound = false;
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
        bindService(agentServiceIntent, mAgentForegroundServiceConnection, BIND_AUTO_CREATE);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        Log.e(TAG, "Request code : " + requestCode);
        super.onActivityResult(requestCode, resultCode, data);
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
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                enableAccessibilityService();
            } else {
                requestDoNotDisturbPermission();
            }
        }

        if (requestCode == Constants.ACCESSIBILITY_REQUEST_CODE) {
            // Once we returned form read network usage settings, we need to request permissions for do not disturb.
            requestDoNotDisturbPermission();
        }

        if (requestCode == Constants.DO_NOT_DISTURB_REQUEST_CODE) {
            requestFullFillAccess();
        }

        if (requestCode == Constants.ALL_FILE_ACCESS_REQUEST_CODE) {
            // Once we enabled the do not disturb for agent, we are proceeding with pulling
            // configuration from the server.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT) {
                requestLocationAccess();
            }
        }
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
            Log.i(TAG, "Already has fille access or bellow Android 11");
            onActivityResult(Constants.ALL_FILE_ACCESS_REQUEST_CODE, -1, null);
        }
    }

    private void syncWithServer() {
        Animation rotate = AnimationUtils.loadAnimation(this, R.anim.clockwise_refresh);
        imageViewRefresh.startAnimation(rotate);
        textViewLastSync.setText(R.string.txt_sync);
        textViewLastSync.invalidate();
        if (mAgentForegroundServiceBound) {
            try {
                agentForegroundService.requestImmediateSync();
            } catch (RemoteException e) {
                Log.e(TAG, "Remote exception thrown for agentForegroundService.requestImmediateSync", e);
            }
        }
    }

}
