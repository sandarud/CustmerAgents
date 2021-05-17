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
import android.app.NotificationManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Build;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.util.Log;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import org.wso2.iot.agent.R;
import org.wso2.iot.agent.beans.Operation;
import org.wso2.iot.agent.services.CheckRestriction;
import org.wso2.iot.agent.services.NotificationService;
import org.wso2.iot.agent.services.ResultPayload;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;

import java.util.Locale;
import java.util.concurrent.TimeUnit;

/**
 * This activity is used to lock the device.
 * LockActivty only works if agent is registered as the device owner.
 *
 */
public class LockActivity extends Activity {

    private static final String TAG = LockActivity.class.getSimpleName();
    private ResponseReceiver receiver;
    private int lockTime ;
    private Button exitLockButton ;
    private Button btnAck ;
    private TextView countDown;
    private  int LOCK_TIMER_INCREMENT = 1000 * 30;
    private static final int DEFAULT_VALUE = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN,
                             WindowManager.LayoutParams.FLAG_FULLSCREEN);
        setContentView(R.layout.activity_lock);
        lockTime = Preference.getInt(this, Constants.PreferenceFlag.DEVICE_LOCK_TIME);
        countDown = findViewById(R.id.countDown);
        btnAck = findViewById(R.id.btn_ack);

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
        exitLockButton = findViewById(R.id.exitLock);
        Intent intent = getIntent();
        if (intent.hasExtra(Constants.PreferenceFlag.DEVICE_LOCK_TYPE)) {
            if (Constants.Operation.DISALLOW_CONFIG_LOCATION.
                    equals(intent.getStringExtra(Constants.PreferenceFlag.DEVICE_LOCK_TYPE))) {
                startLockTimer();
                adminMessage.setText(getResources().getString(R.string.txt_enable_location));
            } else if (Constants.Operation.DISALLOW_AIRPLANE_MODE.
                    equals(intent.getStringExtra(Constants.PreferenceFlag.DEVICE_LOCK_TYPE))) {
                startLockTimer();
                adminMessage.setText(getResources().getString(R.string.txt_enable_airplane_mode));
            } else if (Constants.Operation.DISALLOW_DISABLE_MOBILE_DATA.
                    equals(intent.getStringExtra(Constants.PreferenceFlag.DEVICE_LOCK_TYPE))) {
                startLockTimer();
                adminMessage.setText(getResources().getString(R.string.txt_enable_mobile_data));
            } else if (Constants.DISALLOW_RESTRICTED_SIM.
                    equals(intent.getStringExtra(Constants.PreferenceFlag.DEVICE_LOCK_TYPE))) {
                adminMessage.setText(getResources().getString(R.string.txt_change_restricted_sim));
            } else if (Constants.INTENT_EXTRA_PRIORITIZED_MESSAGE.
                    equals(intent.getStringExtra(Constants.PreferenceFlag.DEVICE_LOCK_TYPE))) {
                adminMessage.setText(intent.getStringExtra(Constants.INTENT_EXTRA_MESSAGE_TITLE));
                countDown.setText(intent.getStringExtra(Constants.INTENT_EXTRA_MESSAGE_TEXT));
                btnAck.setVisibility(View.VISIBLE);
            }
        }
        exitLockButton.setOnClickListener(V -> {
            Intent restrictionIntent = new Intent(getApplicationContext(), CheckRestriction.class);
            startService(restrictionIntent);
            Preference.putBoolean(getApplicationContext(), Constants.POLICY_PASSWORD_IS_DEVICE_LOCKED, false);
            Toast.makeText(LockActivity.this, R.string.toast_message_lock_task_disabled, Toast.LENGTH_LONG).show();
            Log.i(TAG, "Lock task disabled");
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                stopLockTask();
            }
            finish();
        });
        btnAck.setOnClickListener(V -> {
            int operationId = Preference.getInt(getApplicationContext(),Constants.PRIORITIZED_NOTIFICATION_OP_ID);
            NotificationService.getInstance(getApplicationContext()).updateNotification(operationId); // updating notification state to DISMISSED
            NotificationManager notificationManager = (NotificationManager)getSystemService(Context.NOTIFICATION_SERVICE);
            if (notificationManager != null) {
                notificationManager.cancel(operationId);
            }
            Preference.putBoolean(getApplicationContext(), Constants.POLICY_PASSWORD_IS_DEVICE_LOCKED, false);
            Preference.removePreference(LockActivity.this, Constants.INTENT_EXTRA_PRIORITIZED_MESSAGE_TITLE);
            Preference.removePreference(LockActivity.this, Constants.INTENT_EXTRA_PRIORITIZED_MESSAGE_DATA);
            Toast.makeText(LockActivity.this, R.string.toast_message_lock_task_disabled, Toast.LENGTH_LONG).show();
            Log.i(TAG, "Lock task disabled");
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                stopLockTask();
            }
            finish();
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

    private void startLockTimer() {
        new CountDownTimer(lockTime, 1000) {

            public void onTick(long millisUntilFinished) {
                String text = String.format(Locale.getDefault(), "Device will be unlocked in %02d min : %02d sec",
                        TimeUnit.MILLISECONDS.toMinutes(millisUntilFinished) % 60,
                        TimeUnit.MILLISECONDS.toSeconds(millisUntilFinished) % 60);
                countDown.setText(text);
            }

            public void onFinish() {
                exitLockButton.setVisibility(View.VISIBLE);
                countDown.setVisibility(View.INVISIBLE);
                lockTime = lockTime + LOCK_TIMER_INCREMENT;
                Preference.putInt(getApplicationContext(), Constants.PreferenceFlag.DEVICE_LOCK_TIME, lockTime);
            }

        }.start();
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
