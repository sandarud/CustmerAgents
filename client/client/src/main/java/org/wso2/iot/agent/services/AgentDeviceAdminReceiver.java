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

import android.app.KeyguardManager;
import android.app.admin.DeviceAdminReceiver;
import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.PersistableBundle;
import android.os.UserManager;
import android.util.Base64;
import android.util.Log;
import android.widget.Toast;

import androidx.annotation.RequiresApi;

import org.wso2.iot.agent.AndroidAgentException;
import org.wso2.iot.agent.R;
import org.wso2.iot.agent.activities.BackgroundActivity;
import org.wso2.iot.agent.activities.EnableProfileActivity;
import org.wso2.iot.agent.activities.KioskActivity;
import org.wso2.iot.agent.api.ResultCallBack;
import org.wso2.iot.agent.proxy.interfaces.APIResultCallBack;
import org.wso2.iot.agent.proxy.utils.Constants.HTTP_METHODS;
import org.wso2.iot.agent.utils.CommonUtils;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;

import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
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

    /**
     * Called when this application is approved to be a device administrator.
     */
    @Override
    public void onEnabled(final Context context, Intent intent) {
        super.onEnabled(context, intent);
        generateLockResetToken(context);
        Log.i(TAG, "Device administrator enabled");
    }

    /**
     * Called when this application is no longer the device administrator.
     */
    @Override
    public void onDisabled(Context context, Intent intent) {
        super.onDisabled(context, intent);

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
        Log.i(TAG, "Profile provisioning completed");
        DevicePolicyManager devicePolicyManager =
                (DevicePolicyManager) context.getSystemService(Context.DEVICE_POLICY_SERVICE);
        if (devicePolicyManager != null) {
            PersistableBundle persistableBundle;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                if (devicePolicyManager.isProfileOwnerApp(Constants.AGENT_PACKAGE)) {
                    generateLockResetToken(context);
                }
                ComponentName cdmDeviceAdmin = AgentDeviceAdminReceiver.getComponentName(context);
                persistableBundle = intent
                        .getParcelableExtra(DevicePolicyManager.EXTRA_PROVISIONING_ADMIN_EXTRAS_BUNDLE);
                if (persistableBundle != null) {
                    String ownership = persistableBundle.getString(Constants.PROVISIONING_DEFAULT_OWNERSHIP);
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP_MR1) {
                        Preference.putBoolean(context, Constants.WorkProfile.GOOGLE_ENTERPRISE_ENABLED,
                                persistableBundle.getBoolean(Constants.WorkProfile.GOOGLE_ENTERPRISE_ENABLED));
                    }
                    String defaultHost = persistableBundle.getString(Constants.PROVISIONING_SERVER_IP);
                    CommonUtils.saveHostDetails(context, defaultHost);
                    if (Constants.WORK_PROFILE.equals(ownership) || Constants.GOOGLE_ENTERPRISE.equals(ownership)
                            && devicePolicyManager.isProfileOwnerApp(Constants.AGENT_PACKAGE)) {
                        if (Preference.getBoolean(context, Constants.WorkProfile.GOOGLE_ENTERPRISE_ENABLED)) {
                            setUserRestriction(devicePolicyManager, cdmDeviceAdmin,
                                    UserManager.DISALLOW_INSTALL_UNKNOWN_SOURCES, true);
                            setUserRestriction(devicePolicyManager, cdmDeviceAdmin,
                                    UserManager.DISALLOW_DEBUGGING_FEATURES, true);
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
                        // Setting Agent App to Lock Task mode
                        devicePolicyManager.setLockTaskPackages(cdmDeviceAdmin, new String[]{Constants.AGENT_PACKAGE});
                        String token = (String) persistableBundle.get(Constants.PROVISIONING_TOKEN);

                        //save lock task applications
                        String kioskAppURL = (String) persistableBundle.get(Constants.KIOSK_APP_URL);
                        if (kioskAppURL != null && !kioskAppURL.equals("")) {
                            Preference.putString(context, Constants.KIOSK_APP_DOWNLOAD_URL, kioskAppURL);
                        }

                        Intent kioskIntent = new Intent(context, KioskActivity.class);
                        kioskIntent.putExtra(Constants.PROVISIONING_TOKEN, token);
                        kioskIntent.putExtra(Constants.PROVISIONING_SERVER_IP, defaultHost);
                        kioskIntent.putExtra(Constants.IS_ENROLLMENT_TYPE_QR, true);
                        kioskIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                        context.startActivity(kioskIntent);

                    } else if (Constants.OWNERSHIP_COPE.equals(ownership)) {
                        setPermissions(devicePolicyManager, cdmDeviceAdmin);
                        if (!devicePolicyManager.isAdminActive(cdmDeviceAdmin)) {
                            startDeviceAdminPrompt(context, cdmDeviceAdmin);
                        }

                        Intent agentServiceIntent = new Intent(context, AgentForegroundService.class);
                        if (org.wso2.iot.agent.proxy.utils.Constants.Authenticator.AUTHENTICATOR_IN_USE.
                                equals(org.wso2.iot.agent.proxy.utils.Constants.Authenticator.OAUTH_AUTHENTICATOR)) {
                            String token = (String) persistableBundle.get(Constants.PROVISIONING_TOKEN);
                            if (token != null && !token.equals("") && ownership != null && !ownership.equals("")) {
                                agentServiceIntent.putExtra(Constants.PROVISIONING_TOKEN, token);
                                agentServiceIntent.putExtra(Constants.PROVISIONING_DEFAULT_OWNERSHIP, ownership);
                            }
                        }
                        agentServiceIntent.setAction(Constants.AGENT_FOREGROUND_START_ENROLLMENT_ACTION);
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            context.startForegroundService(agentServiceIntent);
                        } else {
                            context.startService(agentServiceIntent);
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

    private void generateLockResetToken(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Log.i(TAG, "Generating secured token for lock reset operation");
            DevicePolicyManager devicePolicyManager =
                    (DevicePolicyManager) context.getSystemService(Context.DEVICE_POLICY_SERVICE);
            if (devicePolicyManager.isProfileOwnerApp(Constants.AGENT_PACKAGE)
                    || devicePolicyManager.isDeviceOwnerApp(Constants.AGENT_PACKAGE)) {
                ComponentName cdmDeviceAdmin = AgentDeviceAdminReceiver.getComponentName(context);
                try {
                    byte[] token = SecureRandom.getInstance("SHA1PRNG").generateSeed(32);
                    boolean isTokenRegistered = devicePolicyManager.setResetPasswordToken(cdmDeviceAdmin, token);
                    if (isTokenRegistered) {
                        KeyguardManager keyguardManager =
                                (KeyguardManager) context.getSystemService(Context.KEYGUARD_SERVICE);
                        Intent promptPwdIntent = keyguardManager.createConfirmDeviceCredentialIntent(
                                context.getString(R.string.txt_pswd_reset_authorization_title),
                                context.getString(R.string.txt_pswd_reset_authorization_msg));
                        if (promptPwdIntent != null) {
                            Intent wrapper = new Intent(context, BackgroundActivity.class);
                            wrapper.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                            wrapper.putExtra(Constants.CONFIRM_INTENT, promptPwdIntent);
                            context.startActivity(wrapper);
                        } else {
                            Log.i(TAG, "Device is not password protected, token " +
                                    "activated successfully!");
                            String tokenString = Base64.encodeToString(token, Base64.DEFAULT);
                            Preference.putString(context, Constants.LOCK_TOKEN, tokenString);
                        }
                    } else {
                        Log.w(TAG, "Token registration failed");
                    }
                } catch (NoSuchAlgorithmException e) {
                    Log.e(TAG, "Error occurred when generating secure random", e);
                }
            } else {
                Log.w(TAG, "Agent is not device owner or profile owner");
            }
        } else {
            Log.w(TAG, "No token is generated since the current SDK version (" +
                    Build.VERSION.SDK_INT + ") is below to target SDK version : " +
                    Build.VERSION_CODES.O);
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

}
