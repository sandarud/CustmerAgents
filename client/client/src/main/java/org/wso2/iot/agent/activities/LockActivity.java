/* Copyright (c) 2018, Entgra (Pvt) Ltd. (http://entgra.io) All Rights Reserved.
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

import android.app.Activity;
import android.app.admin.DevicePolicyManager;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.util.Log;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import org.wso2.iot.agent.R;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;

/**
 * This activity is used to lock the device.
 * LockActivty only works if agent is registered as the device owner.
 *
 */
public class LockActivity extends Activity {

    private static final String TAG = LockActivity.class.getSimpleName();
    private ResponseReceiver receiver;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN,
                             WindowManager.LayoutParams.FLAG_FULLSCREEN);
        setContentView(R.layout.activity_lock);

        IntentFilter filter = new IntentFilter();
        filter.addAction(Constants.PreferenceCOSUProfile.LOCK_TASK_MODE_CHANGE);
        receiver = new ResponseReceiver();
        registerReceiver(receiver, filter);

        Bundle extras = getIntent().getExtras();
        View decorView = getWindow().getDecorView();
        decorView.setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_FULLSCREEN
                | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
        enablePinnedActivity();

        TextView adminMessage = findViewById(R.id.admin_message);
        if (extras != null && extras.getString(Constants.ADMIN_MESSAGE) != null) {
            adminMessage.setText(extras.getString(Constants.ADMIN_MESSAGE));
        }
        Button locationButton = findViewById(R.id.enableLocation);
        Button airplaneModeButton = findViewById(R.id.enableAirplaneMode);
        Button mobileDataEnableButton = findViewById(R.id.enableMobileData);
        Intent intent = getIntent();
        if (intent.hasExtra(Constants.PreferenceFlag.DEVICE_LOCK_TYPE)){
            if (intent.getStringExtra(Constants.PreferenceFlag.DEVICE_LOCK_TYPE).equals(Constants.Operation.DISALLOW_CONFIG_LOCATION)){
                locationButton.setVisibility(View.VISIBLE);
                adminMessage.setText(R.string.txt_enable_location);
            }else if (intent.getStringExtra(Constants.PreferenceFlag.DEVICE_LOCK_TYPE).equals(Constants.Operation.DISALLOW_AIRPLANE_MODE)){
                airplaneModeButton.setVisibility(View.VISIBLE);
                adminMessage.setText(R.string.txt_enable_airplane_mode);
            }else if (intent.getStringExtra(Constants.PreferenceFlag.DEVICE_LOCK_TYPE).equals(Constants.Operation.DISALLOW_DISABLE_MOBILE_DATA)){
                mobileDataEnableButton.setVisibility(View.VISIBLE);
                adminMessage.setText(R.string.txt_enable_mobile_data);
            }else if (intent.getStringExtra(Constants.PreferenceFlag.DEVICE_LOCK_TYPE).equals(Constants.Operation.DISALLOW_RESTRICTED_SIM)){
                adminMessage.setText(R.string.txt_change_restricted_sim);
            }
        }

        locationButton.setOnClickListener(V -> {
            Intent intentLocation = new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS);
            this.startActivityForResult(intentLocation,Constants.DEVICE_LOCK_SETTINGS_REQUEST_CODE);
        });
        airplaneModeButton.setOnClickListener(V -> {
            Intent intentAirplaneMode = new Intent(android.provider.Settings.ACTION_AIRPLANE_MODE_SETTINGS);
            this.startActivityForResult(intentAirplaneMode,Constants.DEVICE_LOCK_SETTINGS_REQUEST_CODE);
        });
        mobileDataEnableButton.setOnClickListener(V -> {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
                Intent intentMobileData = new Intent(Settings.ACTION_DATA_USAGE_SETTINGS);
                this.startActivityForResult(intentMobileData,Constants.DEVICE_LOCK_SETTINGS_REQUEST_CODE);
            }else {
                Intent intentMobileData = new Intent();
                intentMobileData.setComponent(new ComponentName(
                        "com.android.settings",
                        "com.android.settings.Settings$DataUsageSummaryActivity"));
                this.startActivityForResult(intentMobileData,Constants.DEVICE_LOCK_SETTINGS_REQUEST_CODE);
            }
        });
    }

    private void enablePinnedActivity() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            startLockTask();
        }
        if (Constants.DEBUG_MODE_ENABLED) {
            Log.d(TAG, "Hard lock is enabled");
        }
    }
    public class ResponseReceiver extends BroadcastReceiver{
        @Override
        public void onReceive(Context context, Intent intent) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                Preference.putBoolean(context,Constants.POLICY_PASSWORD_IS_DEVICE_LOCKED,false);
                Toast.makeText(LockActivity.this, R.string.toast_message_lock_task_disabled, Toast.LENGTH_LONG).show();
                Log.i(TAG, "Lock task disabled");
                stopLockTask();
                finishActivity(Constants.DEVICE_LOCK_SETTINGS_REQUEST_CODE);
                if (Preference.hasPreferenceKey(context,Constants.PreferenceFlag.DEVICE_LOCK_TYPE)){
                    moveTaskToBack(true);
                    finishAndRemoveTask();
                    Preference.removePreference(context, Constants.PreferenceFlag.DEVICE_LOCK_TYPE);
                }else {
                    Intent splashActivityIntent = new Intent(LockActivity.this, SplashActivity.class);
                    splashActivityIntent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP |
                            Intent.FLAG_ACTIVITY_CLEAR_TASK |
                            Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(splashActivityIntent);
                }
                finish();

            }
        }
    }

    @Override
    public void onBackPressed() {
        Toast.makeText(this, "Device is locked", Toast.LENGTH_LONG).show();
    }

    @Override protected void onDestroy() {
        super.onDestroy();
        if (receiver != null) {
            unregisterReceiver(receiver);
        }
    }
}
