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
import android.app.Activity;
import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.database.ContentObserver;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.util.Log;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.RequiresApi;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.apps.work.dpcsupport.AndroidForWorkAccountSupport;
import com.google.android.apps.work.dpcsupport.WorkingEnvironmentCallback;

import org.wso2.iot.agent.R;
import org.wso2.iot.agent.services.AgentDeviceAdminReceiver;
import org.wso2.iot.agent.utils.CommonDialogUtils;
import org.wso2.iot.agent.utils.CommonUtils;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;

import java.util.Timer;
import java.util.TimerTask;

import static android.app.admin.DevicePolicyManager.ACTION_PROVISION_MANAGED_DEVICE;
import static android.app.admin.DevicePolicyManager.EXTRA_PROVISIONING_DEVICE_ADMIN_COMPONENT_NAME;
import static android.app.admin.DevicePolicyManager.EXTRA_PROVISIONING_DEVICE_ADMIN_PACKAGE_NAME;

/**
 * Activity that holds enrollment until user enable device
 * device owner using ADB.
 */
public class DeviceOwnerEnableInfoActivity extends AppCompatActivity {
    private static final String DISALLOW_SAFE_BOOT = "no_safe_boot";
    private static final String TAG = DeviceOwnerEnableInfoActivity.class.getSimpleName();
    private Handler handler = new Handler();
    private DevicePolicyManager devicePolicyManager;
    private ComponentName cdmDeviceAdmin;
    private Timer timer = null;
    private boolean isProvisioningComplete = false;
    private static final int REQUEST_PROVISION_DEVICE_OWNER = 49;
    AndroidForWorkAccountSupport androidForWorkAccountSupport;

    // this will run when timer elapses
    final TimerTask ownerCheckTimer = new TimerTask() {
        @Override
        public void run() {
            // post a runnable to the handler
            // waiting until user enables the device owner using ADB
            handler.post(() -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.JELLY_BEAN_MR2) {
                    if (isProvisioningComplete || devicePolicyManager.isDeviceOwnerApp(cdmDeviceAdmin.getPackageName())) {
                        CommonUtils.checkFirewallRequirement(DeviceOwnerEnableInfoActivity.this);
                        CommonUtils.generateLockResetToken(DeviceOwnerEnableInfoActivity.this);
                        enableActivity();
                        Intent intent = new Intent();
                        intent.putExtra(Constants.IS_DEVICE_OWNER_ENABLED, true);
                        setResult(RESULT_OK, intent);
                        Log.d(TAG, "Device owner enabled");
                        finish();
                    }
                }
            });
        }
    };

    @SuppressLint("SetTextI18n")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_admin_enable_info);
        devicePolicyManager = (DevicePolicyManager) this.getSystemService(Context.DEVICE_POLICY_SERVICE);
        cdmDeviceAdmin = AgentDeviceAdminReceiver.getComponentName(this);
        androidForWorkAccountSupport = new AndroidForWorkAccountSupport(this, cdmDeviceAdmin);

        isProvisioningComplete = Preference.getBoolean(this, Constants.PreferenceFlag.IS_PROVISIONING_COMPLETE);
        timer = new Timer();
        timer.schedule(ownerCheckTimer, 0, 1000);
        TextView adminComponentTextView = findViewById(R.id.adminComponent);
        if (Preference.getBoolean(this, Constants.PreferenceFlag.OWNERSHIP_FULLY_MANAGED)) {
            adminComponentTextView.setText(this.getResources()
                    .getString(R.string.txt_enable_fully_managed));
            maybeLaunchProvisioning(ACTION_PROVISION_MANAGED_DEVICE, REQUEST_PROVISION_DEVICE_OWNER);
        } else {
            adminComponentTextView.setText(
                    this.getResources().getString(R.string.txt_enable_device_owner) + " " + this.getBasePackageName() + "/"
                            + AgentDeviceAdminReceiver.getComponentName(this).getShortClassName());
        }
    }

    public void enableActivity() {
        if (Constants.OWNERSHIP_COSU.equals(Preference
                .getString(this, Constants.PreferenceFlag.SHARED_PREF_REG_TYPE))) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                // Setting Agent App to Lock Task mode
                devicePolicyManager.setLockTaskPackages(cdmDeviceAdmin, new String[] { Constants.AGENT_PACKAGE });
                Log.d(TAG, "Agent lock task mode enabled");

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
        }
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
        if (timer != null) {
            timer.cancel();
        }
    }

    private void maybeLaunchProvisioning(String intentAction, int requestCode) {
        try {
            Intent intent = new Intent(intentAction);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                intent.putExtra(EXTRA_PROVISIONING_DEVICE_ADMIN_COMPONENT_NAME,
                        CommonUtils.getComponentName(this));
            } else {
                intent.putExtra(EXTRA_PROVISIONING_DEVICE_ADMIN_PACKAGE_NAME,
                        this.getPackageName());
            }

//        if (!maybeSpecifyNExtras(intent)) {
//            // Unable to handle user-input - can't continue.
//            return;
//        }
//        PersistableBundle adminExtras = new PersistableBundle();
//        maybeSpecifySyncAuthExtras(intent, adminExtras);
//        maybePassAffiliationIds(intent, adminExtras);
//        specifySkipUserConsent(intent);
//        specifyKeepAccountMigrated(intent);
//        specifySkipEncryption(intent);
//        specifyDefaultDisclaimers(intent);
//
//        if (adminExtras.size() > 0) {
//            intent.putExtra(EXTRA_PROVISIONING_ADMIN_EXTRAS_BUNDLE, adminExtras);
//        }
            if (intent.resolveActivity(this.getPackageManager()) != null) {
                startActivityForResult(intent, requestCode);
            } else {
                Toast.makeText(this, "provisioning not supported", Toast.LENGTH_SHORT)
                        .show();
            }
        } catch (Exception e) {
            Toast.makeText(this, e.getMessage(), Toast.LENGTH_SHORT)
                    .show();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_PROVISION_DEVICE_OWNER) {
            initializeGooglePlay();
//            setResult(Activity.RESULT_OK);
            //finish();
        }
    }

    private void initializeGooglePlay() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {

            WorkingEnvironmentCallback callback = new WorkingEnvironmentCallback() {
                @Override
                public void onSuccess() {
                    Log.i(TAG, "Device supports work profiles");
                    if (CommonUtils.isNetworkAvailable(DeviceOwnerEnableInfoActivity.this)) {

                        DeviceOwnerEnableInfoActivity.AndroidIdObserver androidIdObserver =
                                new DeviceOwnerEnableInfoActivity.AndroidIdObserver(new Handler());
                        DeviceOwnerEnableInfoActivity.this.getContentResolver().registerContentObserver
                                (Uri.parse("content://com.google.android.gsf.gservices"),
                                        false, androidIdObserver);
                        String androidPlayId = androidIdObserver
                                .getGsfAndroidId(DeviceOwnerEnableInfoActivity.this);
                        while (androidPlayId == null) {
                            try {
                                Log.i(TAG, "Trying to fetch Android play EMM Id");
                                Thread.sleep(1000);
                                androidPlayId = androidIdObserver
                                        .getGsfAndroidId(DeviceOwnerEnableInfoActivity.this);
                            } catch (InterruptedException e) {
                                Log.i(TAG, "Error while getting Android play EMM Id");
                            }

                        }

                        Preference.putString(DeviceOwnerEnableInfoActivity.this,
                                Constants.PreferenceFlag.GOOGLE_AFW_EMM_ANDROID_ID, androidPlayId);
                        Preference.putString(DeviceOwnerEnableInfoActivity.this,
                                Constants.PreferenceFlag.GOOGLE_AFW_DEVICE_ID,
                                CommonUtils.getDeviceId(DeviceOwnerEnableInfoActivity.this));
                        Preference.putBoolean(DeviceOwnerEnableInfoActivity.this,
                                Constants.PreferenceFlag.IS_PROVISIONING_COMPLETE, true);
//                        changeDeviceName();
                    } else {
                        Log.e(TAG, "Lost network during Google account creation.");
                        CommonDialogUtils.showNetworkUnavailableMessage(DeviceOwnerEnableInfoActivity.this);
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
            String id = getGsfAndroidId(DeviceOwnerEnableInfoActivity.this);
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



}
