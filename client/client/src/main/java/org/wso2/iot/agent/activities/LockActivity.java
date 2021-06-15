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
import android.content.BroadcastReceiver;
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
import org.wso2.iot.agent.utils.CommonUtils;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;

import java.util.Set;

/**
 * This activity is used to lock the device.
 * LockActivty only works if agent is registered as the device owner.
 *
 */
public class LockActivity extends Activity {

    private static final String TAG = LockActivity.class.getSimpleName();
    private ResponseReceiver receiver;
    private int lockTime ;
    private Button btnAirplaneMode, btnLocation, btmMobileData;
    private TextView txtMobileData, txtLocation, txtAirplaneMode;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN,
                             WindowManager.LayoutParams.FLAG_FULLSCREEN);
        setContentView(R.layout.activity_lock);
        lockTime = Preference.getInt(this, Constants.PreferenceFlag.DEVICE_LOCK_TIME);

        IntentFilter filter = new IntentFilter();
        filter.addAction(Constants.PreferenceCOSUProfile.LOCK_TASK_MODE_CHANGE);
        filter.addAction(Constants.PreferenceCOSUProfile.LOCK_TASK_UPDATE);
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
        btnAirplaneMode = findViewById(R.id.button_airplane);
        btnLocation = findViewById(R.id.button_location);
        btmMobileData = findViewById(R.id.button_mobile_data);
        txtAirplaneMode = findViewById(R.id.txt_airplane_mode);
        txtLocation = findViewById(R.id.txt_location);
        txtMobileData = findViewById(R.id.txt_mobile_data);

        if (Preference.hasPreferenceKey(getApplicationContext(), Constants.PreferenceFlag.DEVICE_LOCK_TYPE_SET)) {
            if (Preference.isValueInStringSet(getApplicationContext(), Constants.PreferenceFlag.DEVICE_LOCK_TYPE_SET,
                    Constants.Operation.DISALLOW_AIRPLANE_MODE)) {
                btnAirplaneMode.setVisibility(View.VISIBLE);
                txtAirplaneMode.setVisibility(View.VISIBLE);
                txtAirplaneMode.setText(getResources().getString(R.string.txt_enable_airplane_mode));

            }if (Preference.isValueInStringSet(getApplicationContext(), Constants.PreferenceFlag.DEVICE_LOCK_TYPE_SET,
                    Constants.Operation.DISALLOW_DISABLE_MOBILE_DATA)) {
                btmMobileData.setVisibility(View.VISIBLE);
                txtMobileData.setVisibility(View.VISIBLE);
                txtMobileData.setText(getResources().getString(R.string.txt_enable_mobile_data));

            }if (Preference.isValueInStringSet(getApplicationContext(), Constants.PreferenceFlag.DEVICE_LOCK_TYPE_SET,
                    Constants.Operation.DISALLOW_CONFIG_LOCATION)) {
                btnLocation.setVisibility(View.VISIBLE);
                txtLocation.setVisibility(View.VISIBLE);
                txtLocation.setText(getResources().getString(R.string.txt_enable_location));
            }
        }
        btnAirplaneMode.setOnClickListener(V -> {
            Intent intentAirplaneMode = new Intent(android.provider.Settings.ACTION_AIRPLANE_MODE_SETTINGS);
            this.startActivityForResult(intentAirplaneMode, Constants.AIR_PLANE_MODE_SETTINGS_REQUEST_CODE);
        });
        btmMobileData.setOnClickListener(V -> {
            Intent intentMobileData = new Intent(Settings.ACTION_DATA_USAGE_SETTINGS);
            this.startActivityForResult(intentMobileData, Constants.MOBILE_DATA_SETTINGS_REQUEST_CODE);
        });
        btnLocation.setOnClickListener(V -> {
            Intent intentLocation = new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS);
            this.startActivityForResult(intentLocation, Constants.DEVICE_LOCATION_SETTINGS_REQUEST_CODE);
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

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        if (requestCode == Constants.DEVICE_LOCATION_SETTINGS_REQUEST_CODE) {
            if (CommonUtils.isLocationEnabled(this)) {
                Preference.removeFromStringSet(this,Constants.PreferenceFlag.DEVICE_LOCK_TYPE_SET,
                        Constants.Operation.DISALLOW_CONFIG_LOCATION);
                Set<String> set = Preference.getStringSet(this,Constants.PreferenceFlag.DEVICE_LOCK_TYPE_SET);
                if (set.isEmpty()) {
                    exit();
                } else {
                    btnLocation.setVisibility(View.GONE);
                    txtLocation.setVisibility(View.GONE);
                }
            }
        } else if (requestCode == Constants.MOBILE_DATA_SETTINGS_REQUEST_CODE){
            if (CommonUtils.isMobileDataEnabled(getApplicationContext()) &&
                   CommonUtils.isMobileSettingEnabled(getApplicationContext())){
                Preference.removeFromStringSet(this,Constants.PreferenceFlag.DEVICE_LOCK_TYPE_SET,
                        Constants.Operation.DISALLOW_DISABLE_MOBILE_DATA);
                Set<String> set = Preference.getStringSet(this,Constants.PreferenceFlag.DEVICE_LOCK_TYPE_SET);
                if (set.isEmpty()) {
                    exit();
                } else {
                    btmMobileData.setVisibility(View.GONE);
                    txtMobileData.setVisibility(View.GONE);
                }
            }
        } else if (requestCode == Constants.AIR_PLANE_MODE_SETTINGS_REQUEST_CODE){
            if (!CommonUtils.isAirplaneModeOn(this)) {
                Preference.removeFromStringSet(this,Constants.PreferenceFlag.DEVICE_LOCK_TYPE_SET,
                        Constants.Operation.DISALLOW_AIRPLANE_MODE);
                Set<String> set = Preference.getStringSet(this,Constants.PreferenceFlag.DEVICE_LOCK_TYPE_SET);
                if (set.isEmpty()) {
                    exit();
                } else {
                    btnAirplaneMode.setVisibility(View.GONE);
                    txtAirplaneMode.setVisibility(View.GONE);
                }
            }
        }
    }

    public void exit(){
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            Preference.putBoolean(getApplicationContext(), Constants.POLICY_PASSWORD_IS_DEVICE_LOCKED, false);
            Toast.makeText(LockActivity.this, R.string.toast_message_lock_task_disabled, Toast.LENGTH_LONG).show();
            Log.i(TAG, "Lock task disabled");
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                stopLockTask();
            }
            finish();
        }
    }

    public class ResponseReceiver extends BroadcastReceiver{
        @Override
        public void onReceive(Context context, Intent intent) {
            if (Constants.PreferenceCOSUProfile.LOCK_TASK_UPDATE.equals(intent.getAction())) {
                finish();
                startActivity(getIntent());
            } else {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                    Preference.putBoolean(context,Constants.POLICY_PASSWORD_IS_DEVICE_LOCKED,false);
                    Toast.makeText(LockActivity.this, R.string.toast_message_lock_task_disabled, Toast.LENGTH_LONG).show();
                    Log.i(TAG, "Lock task disabled");
                    stopLockTask();
                    finishActivity(Constants.DEVICE_LOCK_SETTINGS_REQUEST_CODE);
                    if (Preference.hasPreferenceKey(context,Constants.PreferenceFlag.DEVICE_LOCK_TYPE)){
                        Preference.removePreference(context, Constants.PreferenceFlag.DEVICE_LOCK_TYPE);
                    } else {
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
    }

    @Override
    public void onBackPressed() {
        Toast.makeText(this, "Device is locked", Toast.LENGTH_LONG).show();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (receiver != null) {
            unregisterReceiver(receiver);
            receiver = null;
        }
    }
}
