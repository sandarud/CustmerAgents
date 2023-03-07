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
import android.app.Activity;
import android.app.AppOpsManager;
import android.app.NotificationManager;
import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.IBinder;
import android.os.Process;
import android.provider.Settings;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.RequiresApi;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;

import org.wso2.iot.agent.AgentLogSender;
import org.wso2.iot.agent.R;
import org.wso2.iot.agent.services.AgentDeviceAdminReceiver;
import org.wso2.iot.agent.services.EnrollmentService;
import org.wso2.iot.agent.services.GestureDispatchService;
import org.wso2.iot.agent.utils.CommonDialogUtils;
import org.wso2.iot.agent.utils.CommonUtils;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;

import java.io.File;
import java.io.FileWriter;
import java.util.ArrayList;
import java.util.List;

import static org.wso2.iot.agent.utils.CommonUtils.checkAccessibilityServiceEnabled;

/**
 * Activity which handles device administrator activation for enrollment service.
 */
public class EnableDeviceAdminActivity extends AppCompatActivity {

    private static final String TAG = EnableDeviceAdminActivity.class.getSimpleName();

    private static final int ACTIVATION_REQUEST = 47;
    private static final int PERMISSION_REQUEST = 48;
    private EnrollmentService enrollmentService;
    private ComponentName cdmDeviceAdmin;
    private boolean mServiceBound = false;

    private final ServiceConnection mServiceConnection = new ServiceConnection() {

        @Override
        public void onServiceDisconnected(ComponentName name) {
            Log.i(TAG, "Enrollment service disconnected");
            mServiceBound = false;
        }

        @Override
        public void onServiceConnected(ComponentName name, IBinder service) {
            Log.i(TAG, "Enrollment service connected");
            EnrollmentService.LocalBinder localBinder = (EnrollmentService.LocalBinder) service;
            enrollmentService = localBinder.getService();
            mServiceBound = true;
            grantRequiredPermissions();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        cdmDeviceAdmin = new ComponentName(this, AgentDeviceAdminReceiver.class);
        AgentLogSender.log(this, "on create");

        Intent intent = new Intent(this, EnrollmentService.class);
        intent.setAction(Constants.INTERNAL_ENROLLMENT_ACTION);
        bindService(intent, mServiceConnection, BIND_AUTO_CREATE);

        if (Constants.DEBUG_MODE_ENABLED) {
            Log.d(TAG, "Device Admin Enable Activity Created");
        }
    }

    private void grantRequiredPermissions() {

        Log.i(TAG, "Granting required permissions");

        if (CommonUtils.isDeviceAdminActive(this) || Constants.SKIP_DEVICE_ADMIN) {
            checkManifestPermissions();
        } else {
            boolean isPrivileged = false;
            boolean isDeviceAdminActive = false;
            PackageManager pm = getPackageManager();
            try {
                ApplicationInfo ai = pm.getApplicationInfo(Constants.AGENT_PACKAGE, 0);
                isPrivileged = ((ai.privateFlags & ApplicationInfo.PRIVATE_FLAG_PRIVILEGED) != 0);
                if (Constants.DEBUG_MODE_ENABLED) {
                    Log.d(TAG, "Application flags: " + ai.privateFlags);
                }
            } catch (PackageManager.NameNotFoundException e) {
                Log.e(TAG, "Unable to find agent package: " + Constants.AGENT_PACKAGE, e);
            }
            if (!isPrivileged) {
                Log.w(TAG, "Agent is not privileged via installation. Checking signature.");
                isPrivileged = CommonUtils.isSignedBySystem(getPackageManager(), Constants.AGENT_PACKAGE);
            }
            if (isPrivileged) {
                try {
                    /**
                     * TODO: setActiveAdmin and setDeviceOwner are unavailable in SDK 33.
                     * If needed to allow auto enroll, uncomment the following following block
                     * and downgrade the sdk level.
                      */

//                    DevicePolicyManager dpm = (DevicePolicyManager) getSystemService(Context.DEVICE_POLICY_SERVICE);
//                    dpm.setActiveAdmin(cdmDeviceAdmin, true);
//                    isDeviceAdminActive = true;
//                    Log.i(TAG, "Administration enabled silently");
//                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
//                        dpm.setDeviceOwner(cdmDeviceAdmin);
//                        Log.i(TAG, "Device owner enabled silently");
//                    } else {
                        String deviceOwnerConfig = "<?xml version='1.0' encoding='utf-8' standalone='yes' ?>\n" +
                                "<device-owner package=\"" + Constants.AGENT_PACKAGE + "\" />";
                        try {
                            File deviceOwnerFile = new File("/data/system/device_owner.xml");
                            FileWriter writer = new FileWriter(deviceOwnerFile);
                            writer.append(deviceOwnerConfig);
                            writer.flush();
                            writer.close();
                            Preference.putBoolean(this, Constants.PreferenceFlag.REBOOT_REQUIRED, true);
                            Log.i(TAG, "Device owner enabled silently via device_owner.xml. Reboot needed to activate.");
                        } catch (Exception e) {
                            Log.e(TAG, "Error in adding device owner config", e);
                        }
//                    }
                } catch (Exception e) {
                    Log.e(TAG, "Error in activating device owner silently", e);
                }
            }
            if (isDeviceAdminActive) {
                CommonUtils.callSystemApp(getApplicationContext(), null, null, null);
                checkManifestPermissions();
            } else {
                if (Constants.DEBUG_MODE_ENABLED) {
                    Log.d(TAG, "Admin not enabled automatically. Prompting user to activate admin.");
                }
                Intent deviceAdminIntent = new Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN);
                deviceAdminIntent.putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, cdmDeviceAdmin);
                deviceAdminIntent.putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                        getResources().getString(R.string.device_admin_enable_alert));
                startActivityForResult(deviceAdminIntent, ACTIVATION_REQUEST);
            }
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (mServiceBound) {
            unbindService(mServiceConnection);
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        Log.e(TAG, "Request code : " + requestCode);
        if (requestCode == ACTIVATION_REQUEST) {
            if (resultCode == Activity.RESULT_OK) {
                CommonUtils.callSystemApp(getApplicationContext(), null, null, null);
                Log.i(TAG, "Administration enabled!");
                checkManifestPermissions();
            } else {
                Log.i(TAG, "Administration enable FAILED!");
                if (mServiceBound) {
                    enrollmentService.handleError(Constants.AGENT_ENROLLMENT_FAILURE_ACTION, getString(R.string.device_admin_canceled));
                }
                finish();
            }
        } else if (requestCode == Constants.ACCESSIBILITY_REQUEST_CODE) {
            // Once we returned form accessibility settings, we need
            // to request permissions for do not disturb.
            requestDoNotDisturbPermission();
        } else if (requestCode == Constants.READ_NETWORK_USAGE_REQUEST_CODE) {
            // Once we returned form read network usage settings, we need to request
            // permissions for remote control
            requestRemoteControl();
        } else if (requestCode == Constants.DO_NOT_DISTURB_REQUEST_CODE) {
            // Ask for full file access ok Android 11 and above.
            requestFullFillAccess();
        } else if (requestCode == Constants.ALL_FILE_ACCESS_REQUEST_CODE) {
            if (mServiceBound) {
                enrollmentService.finishEnrollment();
            }
            finish();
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
            Log.i(TAG, "Already has file access or bellow Android 11");
            onActivityResult(Constants.ALL_FILE_ACCESS_REQUEST_CODE, -1, null);
        }
    }

    private void checkManifestPermissions() {
        if (Constants.DEBUG_MODE_ENABLED) {
            Log.d(TAG, "Checking Manifest Permissions");
        }

        String ownership = Preference.getString(this, Constants.PreferenceFlag.SHARED_PREF_REG_TYPE);
        String[] requiredPermissions;
        if (Constants.WORK_PROFILE.equals(ownership) || Constants.GOOGLE_ENTERPRISE.equals(ownership)
                || Constants.OWNERSHIP_COSU.equals(ownership)) {
            requiredPermissions = Constants.ANDROID_COSU_PERMISSIONS;
        } else {
            requiredPermissions = Constants.ANDROID_GENERAL_PERMISSIONS;
        }

        List<String> permissionsNotGranted = new ArrayList<>();
        for (String permission : requiredPermissions) {
            if (ActivityCompat.checkSelfPermission(this, permission)
                    != PackageManager.PERMISSION_GRANTED) {
                permissionsNotGranted.add(permission);
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            DevicePolicyManager devicePolicyManager =
                    (DevicePolicyManager) getSystemService(Context.DEVICE_POLICY_SERVICE);
            if (devicePolicyManager.isProfileOwnerApp(Constants.AGENT_PACKAGE)
                    || devicePolicyManager.isDeviceOwnerApp(Constants.AGENT_PACKAGE)) {
                for (String permission : requiredPermissions) {
                    devicePolicyManager.setPermissionGrantState(cdmDeviceAdmin,
                            Constants.AGENT_PACKAGE, permission,
                            DevicePolicyManager.PERMISSION_GRANT_STATE_GRANTED);
                }
                if (Constants.DEBUG_MODE_ENABLED) {
                    Log.d(TAG, "Granted permissions via DPM. Re-calculating missing permissions");
                }
                permissionsNotGranted = new ArrayList<>();
                for (String permission : requiredPermissions) {
                    if (ActivityCompat.checkSelfPermission(this, permission)
                            != PackageManager.PERMISSION_GRANTED) {
                        permissionsNotGranted.add(permission);
                    }
                }
            }
        }

        if (permissionsNotGranted.isEmpty()) {
            Log.i(TAG, "All required runtime permissions are granted");
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                requestDataUsagePermission();
            } else {
                requestDoNotDisturbPermission();
            }
        } else {
            Log.i(TAG, "Requesting missing runtime permissions");
            ActivityCompat.requestPermissions(EnableDeviceAdminActivity.this,
                    permissionsNotGranted.toArray(new String[0]), PERMISSION_REQUEST);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        if (requestCode == PERMISSION_REQUEST) {
            if (Constants.DEBUG_MODE_ENABLED) {
                Log.d(TAG, "Permissions granting results received");
            }
            for (int i = 0; i < permissions.length; i++) {
                if (grantResults[i] == PackageManager.PERMISSION_DENIED) {
                    Log.w(TAG, permissions[i] + " is not granted");
                }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                requestDataUsagePermission();
            } else {
                requestDoNotDisturbPermission();
            }
        }
    }

    @RequiresApi(api = Build.VERSION_CODES.LOLLIPOP)
    private void requestDataUsagePermission() {
        if (Constants.DEBUG_MODE_ENABLED) {
            Log.d(TAG, "Checking data usage permissions");
        }
        if (!Constants.ASK_TO_PERMIT_NETWORK_USAGE_ACCESS) {
            Log.i(TAG, "Skipping data usage permissions");
            requestRemoteControl();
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
        requestDoNotDisturbPermission();
    }

    private void requestDoNotDisturbPermission() {
        if (Constants.DEBUG_MODE_ENABLED) {
            Log.d(TAG, "Checking do not disturb permissions");
        }
        if (!Constants.ASK_TO_PERMIT_DO_NOT_DISTURB_ACCESS) {
            Log.i(TAG, "Skipping do not disturb permissions");
            if (mServiceBound) {
                enrollmentService.finishEnrollment();
            } else {
                Log.w(TAG, "Enrollment service unbounded. This is unexpected!");
            }
            finish();
            return;
        }
        NotificationManager notificationManager = (NotificationManager) this
                .getSystemService(NOTIFICATION_SERVICE);
        DevicePolicyManager devicePolicyManager = (DevicePolicyManager) getSystemService(DEVICE_POLICY_SERVICE);
        if (Build.VERSION.SDK_INT > Build.VERSION_CODES.M
                && !devicePolicyManager.isProfileOwnerApp(Constants.AGENT_PACKAGE)
                && notificationManager != null
                && !notificationManager.isNotificationPolicyAccessGranted()) {
            Intent intent = new Intent(
                    Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS);
            if (intent.resolveActivity(getPackageManager()) != null) {
                CommonDialogUtils.getAlertDialogWithOneButtonAndTitle(this,
                        getResources().getString(R.string.dialog_do_not_distrub_title),
                        getResources().getString(R.string.dialog_do_not_distrub_message),
                        getResources().getString(R.string.button_ok), doNotDisturbClickListener);
                return;
            } else {
                Log.i(TAG, "Do not disturb permission does not support for this device.");
            }
        }
        if (mServiceBound) {
            enrollmentService.finishEnrollment();
        } else {
            Log.w(TAG, "Enrollment service unbounded. This is unexpected!");
        }
        finish();
    }

    private final DialogInterface.OnClickListener doNotDisturbClickListener = (dialog, which) -> {
        // This is to handle permission obtaining for Android N devices where operations such
        // as mute that can cause a device to go into "do not disturb" will need additional
        // permission.
        Intent intent = new Intent(
                Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS);
        startActivityForResult(intent, Constants.DO_NOT_DISTURB_REQUEST_CODE);
    };

    private final DialogInterface.OnClickListener readNetworkUsageClickListener = (dialog, which) -> {
        // This is to handle permission obtaining for Android Lollipop devices in order to grant network
        // usage monitoring.
        Intent intent = new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS);
        startActivityForResult(intent, Constants.READ_NETWORK_USAGE_REQUEST_CODE);
    };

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
                requestDoNotDisturbPermission();
            }
        }
    }

}
