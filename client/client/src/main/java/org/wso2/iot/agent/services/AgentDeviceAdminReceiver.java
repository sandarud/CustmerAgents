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
package org.wso2.iot.agent.services;

import android.app.admin.DeviceAdminReceiver;
import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.database.ContentObserver;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.PersistableBundle;
import android.os.UserManager;
import android.util.Log;
import android.widget.Toast;

import androidx.annotation.RequiresApi;

import com.google.android.apps.work.dpcsupport.AndroidForWorkAccountSupport;
import com.google.android.apps.work.dpcsupport.WorkingEnvironmentCallback;

import org.wso2.iot.agent.AndroidAgentException;
import org.wso2.iot.agent.R;
import org.wso2.iot.agent.activities.DeviceOwnerEnableInfoActivity;
import org.wso2.iot.agent.activities.EnableProfileActivity;
import org.wso2.iot.agent.activities.GoogleActivationActivity;
import org.wso2.iot.agent.activities.KioskActivity;
import org.wso2.iot.agent.activities.LockActivity;
import org.wso2.iot.agent.api.ResultCallBack;
import org.wso2.iot.agent.proxy.interfaces.APIResultCallBack;
import org.wso2.iot.agent.proxy.utils.Constants.HTTP_METHODS;
import org.wso2.iot.agent.utils.CommonDialogUtils;
import org.wso2.iot.agent.utils.CommonUtils;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;

import java.util.Map;

/**
 * This is the component that is responsible for actual device administration.
 * It becomes the receiver when a policy is applied. It is important that we
 * subclass DeviceAdminReceiver class here and to implement its only required
 * method onEnabled().
 */
public class AgentDeviceAdminReceiver extends DeviceAdminReceiver implements APIResultCallBack,
        ResultCallBack {

    private static final String TAG = AgentDeviceAdminReceiver.class.getSimpleName();
    private static final String DISALLOW_SAFE_BOOT = "no_safe_boot";
    private static Context context;
    AndroidForWorkAccountSupport androidForWorkAccountSupport;
    private static String defaultHost;

    /**
     * Called when this application is approved to be a device administrator.
     */
    @Override
    public void onEnabled(final Context context, Intent intent) {
        super.onEnabled(context, intent);
        CommonUtils.generateLockResetToken(context);
        Log.i(TAG, "Device administrator enabled");
    }

    /**
     * Called when this application is no longer the device administrator.
     */
    @Override
    public void onDisabled(Context context, Intent intent) {
        super.onDisabled(context, intent);
        Log.i(TAG, "Device administrator disabled");
        if (!Constants.OWNERSHIP_COSU
                .equals(Preference.getString(context, Constants.PreferenceFlag.SHARED_PREF_REG_TYPE))) {
            Toast.makeText(context, R.string.device_admin_disabled,
                    Toast.LENGTH_LONG).show();
            String regId = Preference.getString(context, Constants.PreferenceFlag.REG_ID);
            if (regId != null && !regId.isEmpty()) {
                startUnRegistration(context);
            } else {
                Log.e(TAG, "Registration ID is already null");
            }
        }
    }

    /**
     * Start un-registration process.
     *
     * @param context - Application context.
     */
    private void startUnRegistration(Context context) {
        if (!Constants.OWNERSHIP_COSU
                .equals(Preference.getString(context, Constants.PreferenceFlag.SHARED_PREF_REG_TYPE))) {
            String regId = Preference.getString(context, Constants.PreferenceFlag.REG_ID);
            if (regId != null && !regId.isEmpty()) {
                CommonUtils.callSecuredAPI(context,
                        CommonUtils.getServerURL(context) + Constants.UNREGISTER_ENDPOINT + regId,
                        HTTP_METHODS.DELETE,
                        null, AgentDeviceAdminReceiver.this,
                        Constants.UNREGISTER_REQUEST_CODE);
                try {
                    Intent serviceIntent = new Intent(context, AgentForegroundService.class);
                    serviceIntent.setAction(Constants.AGENT_FOREGROUND_STOP_ACTION);
                    context.startService(serviceIntent);
                    CommonUtils.unRegisterClientApp(context, AgentDeviceAdminReceiver.this);
                    CommonUtils.clearAppData(context);
                } catch (AndroidAgentException e) {
                    Log.e(TAG, "Error occurred while removing Oauth application", e);
                }
            }
        }
    }

    @Override
    public void onPasswordChanged(Context context, Intent intent) {
        super.onPasswordChanged(context, intent);
        if (Constants.DEBUG_MODE_ENABLED) {
            Log.d(TAG, "onPasswordChanged.");
        }
    }

    @Override
    public void onPasswordFailed(Context context, Intent intent) {
        super.onPasswordFailed(context, intent);
        DevicePolicyManager devicePolicyManager = (DevicePolicyManager) context
                .getSystemService(Context.DEVICE_POLICY_SERVICE);
        if (devicePolicyManager != null
                && Preference.getInt(context, Constants.POLICY_PASSWORD_MAX_FAILED_ATTEMPTS_FOR_DEVICE_LOCK) > 0) {
            if (devicePolicyManager.getCurrentFailedPasswordAttempts() >= Preference
                    .getInt(context, Constants.POLICY_PASSWORD_MAX_FAILED_ATTEMPTS_FOR_DEVICE_LOCK)) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                    // Setting Agent App to Lock Task mode
                    devicePolicyManager.setLockTaskPackages(AgentDeviceAdminReceiver.getComponentName(context),
                            new String[] { Constants.AGENT_PACKAGE });

                    // Disallowing Safe Boot
                    setUserRestriction(devicePolicyManager, AgentDeviceAdminReceiver.getComponentName(context),
                            DISALLOW_SAFE_BOOT, true);
                }

                Log.w(TAG, "Device Locked");
                Preference.putBoolean(context, Constants.POLICY_PASSWORD_IS_DEVICE_LOCKED, true);
                Intent lockIntent = new Intent(context, LockActivity.class);
                lockIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                context.startActivity(lockIntent);
            }
        } else {
            Log.w(TAG, "Device policy manager unavailable.");
        }

        if (Constants.DEBUG_MODE_ENABLED) {
            Log.d(TAG, "onPasswordFailed.");
        }
    }

    @Override
    public void onPasswordSucceeded(Context context, Intent intent) {
        super.onPasswordSucceeded(context, intent);
        if (Constants.DEBUG_MODE_ENABLED) {
            Log.d(TAG, "onPasswordSucceeded.");
        }
    }

    @Override
    public void onReceiveAPIResult(Map<String, String> arg0, int arg1) {
        if (Constants.DEBUG_MODE_ENABLED) {
            Log.d(TAG, "Unregistered." + arg0.toString());
        }
    }

    @Override
    public void onProfileProvisioningComplete(Context context, Intent intent) {
        Log.i(TAG, "On provisioning completed");
        this.context = context;
        DevicePolicyManager devicePolicyManager =
                (DevicePolicyManager) context.getSystemService(Context.DEVICE_POLICY_SERVICE);
        if (devicePolicyManager != null) {
            Log.i(TAG, "On provisioned - policy service available");
            PersistableBundle persistableBundle;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                if (devicePolicyManager.isDeviceOwnerApp(Constants.AGENT_PACKAGE)) {
                    CommonUtils.checkFirewallRequirement(context);
                }
                if (devicePolicyManager.isProfileOwnerApp(Constants.AGENT_PACKAGE)) {
                    CommonUtils.generateLockResetToken(context);
                }
                ComponentName cdmDeviceAdmin = AgentDeviceAdminReceiver.getComponentName(context);
                persistableBundle = intent
                        .getParcelableExtra(DevicePolicyManager.EXTRA_PROVISIONING_ADMIN_EXTRAS_BUNDLE);
                if (persistableBundle != null) {
                    Log.i(TAG, "On provisioned - bundle present");
                    String ownership = persistableBundle.getString(Constants.PROVISIONING_DEFAULT_OWNERSHIP);
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP_MR1) {
                        Preference.putBoolean(context, Constants.WorkProfile.GOOGLE_ENTERPRISE_ENABLED,
                                persistableBundle.getBoolean(Constants.WorkProfile.GOOGLE_ENTERPRISE_ENABLED));
                    }
                    defaultHost = persistableBundle.getString(Constants.PROVISIONING_SERVER_IP);
                    CommonUtils.saveHostDetails(context, defaultHost);

                    Log.i(TAG, "Device ownership: " + ownership);
                    if (Constants.WORK_PROFILE.equals(ownership) || Constants.GOOGLE_ENTERPRISE.equals(ownership)
                            && devicePolicyManager.isProfileOwnerApp(Constants.AGENT_PACKAGE)) {
                        if (Preference.getBoolean(context, Constants.WorkProfile.GOOGLE_ENTERPRISE_ENABLED)) {
                            applyDefaultSecurityPolicy(devicePolicyManager, cdmDeviceAdmin);
                        }
                        setPermissions(devicePolicyManager, cdmDeviceAdmin);
                        Intent intentEnableProfile = new Intent(context, EnableProfileActivity.class);
                        intentEnableProfile.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                        intentEnableProfile.putExtra(Constants.WorkProfile.IS_WORKPROFILE_ENABLED_QR, true);
                        intentEnableProfile.putExtra(Constants.PROVISIONING_TOKEN,
                                persistableBundle.getString(Constants.PROVISIONING_TOKEN));
                        intentEnableProfile.putExtra(Constants.PROVISIONING_SERVER_IP, defaultHost);
                        context.startActivity(intentEnableProfile);
                    } else if (Constants.OWNERSHIP_COSU.equals(ownership)) {
                        setPermissions(devicePolicyManager, cdmDeviceAdmin);
                        if (!devicePolicyManager.isAdminActive(cdmDeviceAdmin)) {
                            startDeviceAdminPrompt(context, cdmDeviceAdmin);
                        }
                        String kioskAppURL = (String) persistableBundle.get(Constants.KIOSK_APP_URL);
                        String token = (String) persistableBundle.get(Constants.PROVISIONING_TOKEN);
                        continueDedicatedEnrollment(token, kioskAppURL);

                    } else if (Constants.OWNERSHIP_COPE.equals(ownership) || Constants.OWNERSHIP_FULLY_MANAGED.equals(ownership)
                            || Constants.OWNERSHIP_DEDICATED.equals(ownership)) {
                        setPermissions(devicePolicyManager, cdmDeviceAdmin);
                        if (!devicePolicyManager.isAdminActive(cdmDeviceAdmin)) {
                            Log.i(TAG, "Device Admin is not active. Activating");
                            startDeviceAdminPrompt(context, cdmDeviceAdmin);
                        }

                        String token = (String) persistableBundle.get(Constants.PROVISIONING_TOKEN);
                        if (Constants.OWNERSHIP_FULLY_MANAGED.equals(ownership)) {
                            Log.i(TAG, "On provisioned - fully managed");
                            androidForWorkAccountSupport = new AndroidForWorkAccountSupport(context, cdmDeviceAdmin);
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP_MR1) {
                                applyDefaultSecurityPolicy(devicePolicyManager, cdmDeviceAdmin);
                                initializeGooglePlay(token, persistableBundle.
                                        getBoolean(Constants.PROVISIONING_DEFAULT_AGENT_QR), Constants.OWNERSHIP_FULLY_MANAGED);
                            }
                        } else if (Constants.OWNERSHIP_DEDICATED.equals(ownership)) {
                            Log.i(TAG, "On provisioned - fully dedicated device");
                            androidForWorkAccountSupport = new AndroidForWorkAccountSupport(context, cdmDeviceAdmin);
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP_MR1) {
                                applyDefaultSecurityPolicy(devicePolicyManager, cdmDeviceAdmin);
                                initializeGooglePlay(token, persistableBundle.
                                        getBoolean(Constants.PROVISIONING_DEFAULT_AGENT_QR), Constants.OWNERSHIP_DEDICATED);
                            }
                        } else {
                            continueCOPEEnrollment(token);
                        }
                    }
                } else if (!Preference.hasPreferenceKey(context, Constants.PreferenceFlag.REGISTERED)) {
                    if (devicePolicyManager.isProfileOwnerApp(Constants.AGENT_PACKAGE)) {
                        Preference.putString(context, Constants.PreferenceFlag.SHARED_PREF_REG_TYPE,
                                Constants.OWNERSHIP_BYOD);
                    }
                    Intent launch = new Intent(context, EnableProfileActivity.class);
                    launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    context.startActivity(launch);
                }
            }
        }
    }

    @RequiresApi(api = Build.VERSION_CODES.LOLLIPOP)
    private void applyDefaultSecurityPolicy(DevicePolicyManager devicePolicyManager,
                                            ComponentName cdmDeviceAdmin) {
        setUserRestriction(devicePolicyManager, cdmDeviceAdmin,
                UserManager.DISALLOW_INSTALL_UNKNOWN_SOURCES, true);
        setUserRestriction(devicePolicyManager, cdmDeviceAdmin,
                UserManager.DISALLOW_DEBUGGING_FEATURES, true);
    }

    @RequiresApi(api = Build.VERSION_CODES.LOLLIPOP)
    private void continueDedicatedEnrollment(String token, String kioskAppURL) {
        Log.i(TAG, "Starting EMM enrollment - dedicated");
        // Setting Agent App to Lock Task mode
        CommonUtils.getDevicePolicyManager(context).setLockTaskPackages(CommonUtils
                .getComponentName(context), new String[]{Constants.AGENT_PACKAGE});

        //save lock task applications
        if (kioskAppURL != null && !kioskAppURL.equals("")) {
            Preference.putString(context, Constants.KIOSK_APP_DOWNLOAD_URL, kioskAppURL);
        }

        Intent kioskIntent = new Intent(context, KioskActivity.class);
        kioskIntent.putExtra(Constants.PROVISIONING_TOKEN, token);
        kioskIntent.putExtra(Constants.PROVISIONING_SERVER_IP, defaultHost);
        kioskIntent.putExtra(Constants.IS_ENROLLMENT_TYPE_QR, true);
        kioskIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        context.startActivity(kioskIntent);

    }

    private void continueFullyManagedEnrollment(String token, boolean isAFWIdentifierEnrollment) {
        Log.i(TAG, "Starting EMM enrollment - fully managed");
        if (isAFWIdentifierEnrollment) {
            continueCOPEEnrollment(token);
        } else {
            Intent agentServiceIntent = new Intent(context, GoogleActivationActivity.class);
            agentServiceIntent.putExtra(Constants.PROVISIONING_TOKEN, token);
            agentServiceIntent.putExtra(Constants.PROVISIONING_DEFAULT_OWNERSHIP, Constants.OWNERSHIP_COPE);
            agentServiceIntent.setAction(Constants.AGENT_FOREGROUND_START_ENROLLMENT_ACTION);
            agentServiceIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(agentServiceIntent);
        }
    }

    /**
     * This is for the flow where AFW identifier is used or for non Google COPE enrollments
     *
     * @param token access token
     */
    private void continueCOPEEnrollment(String token) {
        Log.i(TAG, "Starting EMM enrollment - COPE");
        Intent agentServiceIntent = new Intent(context, AgentForegroundService.class);
        agentServiceIntent.putExtra(Constants.PROVISIONING_TOKEN, token);
        agentServiceIntent.putExtra(Constants.PROVISIONING_DEFAULT_OWNERSHIP, Constants.OWNERSHIP_COPE);
        agentServiceIntent.setAction(Constants.AGENT_FOREGROUND_START_ENROLLMENT_ACTION);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Log.i(TAG, "Starting as a foreground service - COPE");
            context.startForegroundService(agentServiceIntent);
        } else {
            context.startService(agentServiceIntent);
        }
    }

    private void setPermissions(DevicePolicyManager devicePolicyManager,
                                ComponentName cdmDeviceAdmin) {
        //Setting permissions
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            for (String permission : Constants.ANDROID_COSU_PERMISSIONS) {
                devicePolicyManager.setPermissionGrantState(cdmDeviceAdmin,
                        Constants.AGENT_PACKAGE, permission,
                        DevicePolicyManager.PERMISSION_GRANT_STATE_GRANTED);
            }
        }
    }

    private void startDeviceAdminPrompt(Context context, final ComponentName cdmDeviceAdmin) {
        Intent deviceAdminIntent = new Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN);
        deviceAdminIntent.putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, cdmDeviceAdmin);
        deviceAdminIntent.putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                context.getResources().getString(R.string.device_admin_enable_alert));
        context.startActivity(deviceAdminIntent);
    }

    /**
     * Generates a {@link ComponentName} that is used throughout the app.
     *
     * @return a {@link ComponentName}
     */
    public static ComponentName getComponentName(Context context) {
        return new ComponentName(context.getApplicationContext(), AgentDeviceAdminReceiver.class);
    }

    @RequiresApi(api = Build.VERSION_CODES.LOLLIPOP)
    private void setUserRestriction(DevicePolicyManager devicePolicyManager,
                                    ComponentName adminComponentName, String restriction, boolean disallow) {
        if (disallow) {
            devicePolicyManager.addUserRestriction(adminComponentName, restriction);
        } else {
            devicePolicyManager.clearUserRestriction(adminComponentName, restriction);
        }
    }

    @Override
    public void onSuccess(int requestCode, String msg) {
        if (Constants.DEBUG_MODE_ENABLED) {
            Log.d(TAG, "Dynamic client un-registration successful. " + msg);
        }
    }

    @Override
    public void onFail(int requestCode, String msg) {
        Log.e(TAG, "Dynamic client un-registration failed. " + msg);
    }

    private void initializeGooglePlay(String token, boolean isAFWBasedEnrollment, String enrolmentType) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            Log.i(TAG, "Initialize GooglePlay enrollment");
            WorkingEnvironmentCallback callback = new WorkingEnvironmentCallback() {
                @Override
                public void onSuccess() {
                    Log.i(TAG, "Device supports AFW");
                    if (CommonUtils.isNetworkAvailable(context)) {

                        AgentDeviceAdminReceiver.AndroidIdObserver androidIdObserver =
                                new AgentDeviceAdminReceiver.AndroidIdObserver(new Handler());
                        context.getContentResolver().registerContentObserver
                                (Uri.parse("content://com.google.android.gsf.gservices"),
                                        false, androidIdObserver);
                        String androidPlayId = androidIdObserver.getGsfAndroidId(context);
                        while (androidPlayId == null) {
                            try {
                                Log.i(TAG, "Trying to fetch Android play EMM Id");
                                Thread.sleep(1000);
                                androidPlayId = androidIdObserver
                                        .getGsfAndroidId(context);
                            } catch (InterruptedException e) {
                                Log.i(TAG, "Error while getting Android play EMM Id");
                            }
                        }

                        Preference.putString(context,
                                Constants.PreferenceFlag.GOOGLE_AFW_EMM_ANDROID_ID, androidPlayId);
                        Preference.putString(context,
                                Constants.PreferenceFlag.GOOGLE_AFW_DEVICE_ID,
                                CommonUtils.getDeviceId(context));
                        Preference.putBoolean(context,
                                Constants.PreferenceFlag.IS_PROVISIONING_COMPLETE, true);
                        if (Constants.OWNERSHIP_DEDICATED.equals(enrolmentType)) {
                            continueDedicatedEnrollment(token, null);
                        } else {
                            continueFullyManagedEnrollment(token, isAFWBasedEnrollment);
                        }
                    } else {
                        Log.e(TAG, "Lost network during Google account creation.");
                        try {
                            Thread.sleep(1000);
                            initializeGooglePlay(token, isAFWBasedEnrollment, enrolmentType);
                        } catch (InterruptedException e) {
                            Log.i(TAG, "Error while waiting for network");
                        }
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
            String id = getGsfAndroidId(context);
            Log.i(TAG, "android id: " + id);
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
