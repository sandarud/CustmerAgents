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

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Bundle;
import android.os.Handler;
import android.util.Log;
import android.view.View;
import android.widget.TextView;

import org.wso2.iot.agent.AgentLogSender;
import org.wso2.iot.agent.BuildConfig;
import org.wso2.iot.agent.R;
import org.wso2.iot.agent.api.DeviceState;
import org.wso2.iot.agent.services.AgentForegroundService;
import org.wso2.iot.agent.services.EnrollmentService;
import org.wso2.iot.agent.services.LocationUpdateReceiver;
import org.wso2.iot.agent.utils.CommonUtils;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;
import org.wso2.iot.agent.utils.Response;

import java.util.Calendar;

/**
 * An example full-screen activity that shows and hides the system UI (i.e.
 * status bar and navigation/system bar) with user interaction.  sharedPreferences
 */
public class SplashActivity extends Activity {

    private static final String TAG = SplashActivity.class.getSimpleName();

    private static final int AUTO_HIDE_DELAY_MILLIS = 3000;
    private static Class<?> instantiatedActivityClass = null;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_splash);
        AgentLogSender.log(this, "on create");
        AgentLogSender.log(this, "Authenticator : "
                + org.wso2.iot.agent.proxy.utils.Constants.Authenticator.AUTHENTICATOR_IN_USE);
        AgentLogSender.log(this, "Client : "
                + org.wso2.iot.agent.proxy.utils.Constants.HttpClient.HTTP_CLIENT_IN_USE);
        AgentLogSender.log(this, "Is SCEP : "
                + String.valueOf(org.wso2.iot.agent.proxy.utils.Constants.TRUSTSTORE_WITH_SCEP));

        String footerText = String.format(
                getResources().getString(R.string.footer_text),
                BuildConfig.VERSION_NAME,
                Calendar.getInstance().get(Calendar.YEAR)
        );
        TextView textViewFooter = findViewById(R.id.textViewFooter);
        textViewFooter.setText(footerText);
                 DeviceState state = new DeviceState(this);
        Response deviceCompatibility = state.evaluateCompatibility();
        if (!deviceCompatibility.getCode() && deviceCompatibility != Response.ANDROID_FOR_WORK_INCOMPATIBLE) {
            Log.e(TAG,"WWWWWWWWWWWWWWWWWWWWWWWWWWW");
            AlertDialog alertDialog = new AlertDialog.Builder(this).create(); //Use context
            alertDialog.setTitle(getResources().getString(R.string.device_not_compatible_error_title));
            alertDialog.setMessage(getResources().getString(deviceCompatibility.getDescriptionResourceID()));
            alertDialog.setButton(AlertDialog.BUTTON_NEUTRAL, getResources().getString(R.string.button_exit),
                    (dialog, which) -> {
                        dialog.dismiss();
                        CommonUtils.disableAdmin(SplashActivity.this);
                        Preference.putBoolean(SplashActivity.this, Constants.PreferenceFlag.REGISTERED, false);
                        finish();
                    });
            alertDialog.show();
            return;
        }

        if (Constants.AUTO_ENROLLMENT_BACKGROUND_SERVICE_ENABLED) {
            if (!Preference.getBoolean(this, Constants.PreferenceFlag.REGISTERED)) {
                Intent intent;
                if (Constants.ACTIVATION_REQUIRED) {
                    intent = new Intent(this, AgentForegroundService.class);
                    intent.setAction(Constants.AGENT_ACTIVATE_ACTION);
                } else {
                    intent = new Intent(this, EnrollmentService.class);
                }
                startService(intent);
                Log.i(TAG, "Enrollment service started");
                finish();
            } else {
                Log.i(TAG, "Device is already enrolled");
                startActivity();
            }
        } else if (instantiatedActivityClass != null) {
            startActivity();
        } else {
            View decorView = getWindow().getDecorView();
            // Hide the status bar.
            int uiOptions = View.SYSTEM_UI_FLAG_FULLSCREEN;
            decorView.setSystemUiVisibility(uiOptions);
            new Handler().postDelayed(this::startActivity, AUTO_HIDE_DELAY_MILLIS);
        }
    }

    private void startActivity() {
        if (Preference.getBoolean(this,Constants.IS_RESTRICTION_LOCK_ENABLED) &&
                Preference.getBoolean(this, Constants.PreferenceFlag.REGISTERED)){
            Log.i(TAG, "RestrictionLock");

            instantiatedActivityClass = RestrictionLock.class;
            Intent lockIntent = new Intent(this, RestrictionLock.class);
            lockIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            this.startActivity(lockIntent);

        }
        if (Preference.getBoolean(this, Constants.IS_RESTRICTION_LOCK_ENABLED)) {
            Intent lockIntent = new Intent(this, RestrictionLock.class);
            this.startActivity(lockIntent);
        }
        if (Preference.getBoolean(this,Constants.POLICY_PASSWORD_IS_DEVICE_LOCKED) &&
                Preference.getBoolean(this, Constants.PreferenceFlag.REGISTERED)){
            Log.i(TAG, "POLICY_PASSWORD_IS_DEVICE_LOCKED");

            Intent lockIntent = new Intent(this, LockActivity.class);
            lockIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            this.startActivity(lockIntent);

        }else if (Constants.OWNERSHIP_COSU
                .equals(Preference.getString(this, Constants.PreferenceFlag.SHARED_PREF_REG_TYPE)) && Preference
                .getBoolean(this, Constants.PreferenceFlag.REGISTERED)) {
            instantiatedActivityClass = KioskActivity.class;
        } else if (Preference.getBoolean(this, Constants.PreferenceFlag.REGISTERED)) {
            instantiatedActivityClass = AlreadyRegisteredActivity.class;
        } else if (Preference.hasPreferenceKey(this, Constants.TOKEN_EXPIRED)) {
            instantiatedActivityClass = AuthenticationActivity.class;
        } else if (Constants.DISCLAIMER_ENABLED) {
            instantiatedActivityClass = DisclaimerActivity.class;
        } else if (Constants.DEFAULT_OWNERSHIP != null && !Constants.DEFAULT_OWNERSHIP.isEmpty()) {
            Preference.putString(this, Constants.PreferenceFlag.SHARED_PREF_REG_TYPE,
                    Constants.DEFAULT_OWNERSHIP);
            instantiatedActivityClass = ServerConfigsActivity.class;
        } else if (CommonUtils.hasWorkProfileCapability(this)) {
            instantiatedActivityClass = WorkProfileSelectionActivity.class;
        } else {
            instantiatedActivityClass = EnrollmentSelectionActivity.class;
        }
        Intent intent = new Intent(getApplicationContext(), instantiatedActivityClass);
        intent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
        startActivity(intent);
        finish();
    }

}
