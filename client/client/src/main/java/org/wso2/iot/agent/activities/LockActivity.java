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
import android.util.Log;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import org.wso2.iot.agent.AgentLogSender;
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
    private TextView lockMessage, adminMessage;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN,
                             WindowManager.LayoutParams.FLAG_FULLSCREEN);
        setContentView(R.layout.activity_lock);
        AgentLogSender.log(this, "on create");

        IntentFilter filter = new IntentFilter();
        filter.addAction(Constants.PreferenceCOSUProfile.LOCK_TASK_MODE_CHANGE);
        filter.addAction(Constants.PreferenceCOSUProfile.DEVICE_LOCK_UPDATE);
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

        lockMessage = findViewById(R.id.txt_lock_message);
        adminMessage = findViewById(R.id.admin_message);
        if (extras != null && extras.getString(Constants.ADMIN_MESSAGE) != null) {
            adminMessage.setText(extras.getString(Constants.ADMIN_MESSAGE));
        }

        if (Preference.hasPreferenceKey(getApplicationContext(), Constants.PreferenceFlag.DEVICE_LOCK_SET)) {
            if (Preference.isValueInStringSet(getApplicationContext(), Constants.PreferenceFlag.DEVICE_LOCK_SET,
                    Constants.Operation.DISALLOW_CHANGE_DEFAULT_SIM)) {
                lockMessage.setVisibility(View.VISIBLE);
                lockMessage.setText(getResources().getString(R.string.txt_change_restricted_sim));
            } else {
                lockMessage.setVisibility(View.GONE);
            }
        }
    }

    private void enablePinnedActivity() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            startLockTask();
        }
        if (Constants.DEBUG_MODE_ENABLED) {
            Log.d(TAG, "Hard lock is enabled");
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

    public class ResponseReceiver extends BroadcastReceiver {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (Constants.PreferenceCOSUProfile.LOCK_TASK_MODE_CHANGE.equals(intent.getAction())) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                    Preference.putBoolean(context, Constants.POLICY_PASSWORD_IS_DEVICE_LOCKED, false);
                    Toast.makeText(LockActivity.this, R.string.toast_message_lock_task_disabled, Toast.LENGTH_LONG).show();
                    Log.i(TAG, "Lock task disabled");
                    stopLockTask();
                    finishActivity(Constants.DEVICE_LOCK_SETTINGS_REQUEST_CODE);
                    finish();
                }
            } else {
                if (Preference.hasPreferenceKey(getApplicationContext(), Constants.PreferenceFlag.DEVICE_LOCK_SET) &&
                        Preference.isValueInStringSet(getApplicationContext(), Constants.PreferenceFlag.DEVICE_LOCK_SET,
                                Constants.Operation.DISALLOW_CHANGE_DEFAULT_SIM) &&
                        Preference.getBoolean(context, Constants.POLICY_PASSWORD_IS_DEVICE_LOCKED)) {
                    finish();
                    startActivity(getIntent());
                } else {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                        Preference.putBoolean(context, Constants.POLICY_PASSWORD_IS_DEVICE_LOCKED, false);
                        Toast.makeText(LockActivity.this, R.string.toast_message_lock_task_disabled, Toast.LENGTH_LONG).show();
                        Log.i(TAG, "Lock task disabled");
                        stopLockTask();
                        finishActivity(Constants.DEVICE_LOCK_SETTINGS_REQUEST_CODE);
                        finish();
                    }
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
