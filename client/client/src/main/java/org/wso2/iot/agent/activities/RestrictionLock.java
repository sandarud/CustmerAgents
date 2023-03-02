package org.wso2.iot.agent.activities;

import androidx.appcompat.app.AppCompatActivity;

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
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import org.wso2.iot.agent.AgentLogSender;
import org.wso2.iot.agent.R;
import org.wso2.iot.agent.utils.CommonUtils;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;

import java.util.Set;

public class RestrictionLock extends AppCompatActivity {

    private static final String TAG = RestrictionLock.class.getSimpleName();
    private RestrictionLock.ResponseReceiver receiver;
    private TextView txtMobileData, txtLocation, txtAirplaneMode;
    private Button btnAirplaneMode, btnLocation, btmMobileData;


    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_restriction_lock);
        AgentLogSender.log(this, "on create");

        txtAirplaneMode = findViewById(R.id.txt_airplane_mode);
        txtLocation = findViewById(R.id.txt_location);
        txtMobileData = findViewById(R.id.txt_mobile_data);
        btnAirplaneMode = findViewById(R.id.button_airplane);
        btnLocation = findViewById(R.id.button_location);
        btmMobileData = findViewById(R.id.button_mobile_data);

        IntentFilter filter = new IntentFilter();
        filter.addAction(Constants.PreferenceCOSUProfile.RESTRICTION_LOCK_UPDATE);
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

        if (Preference.hasPreferenceKey(getApplicationContext(), Constants.PreferenceFlag.DEVICE_LOCK_RESTRICTION_SET)) {
            if (Preference.isValueInStringSet(getApplicationContext(), Constants.PreferenceFlag.DEVICE_LOCK_RESTRICTION_SET,
                    Constants.Operation.DISALLOW_AIRPLANE_MODE)) {
                btnAirplaneMode.setVisibility(View.VISIBLE);
                txtAirplaneMode.setVisibility(View.VISIBLE);
                txtAirplaneMode.setText(getResources().getString(R.string.txt_enable_airplane_mode));

            }if (Preference.isValueInStringSet(getApplicationContext(), Constants.PreferenceFlag.DEVICE_LOCK_RESTRICTION_SET,
                    Constants.Operation.DISALLOW_DISABLE_MOBILE_DATA)) {
                btmMobileData.setVisibility(View.VISIBLE);
                txtMobileData.setVisibility(View.VISIBLE);
                txtMobileData.setText(getResources().getString(R.string.txt_enable_mobile_data));

            }if (Preference.isValueInStringSet(getApplicationContext(), Constants.PreferenceFlag.DEVICE_LOCK_RESTRICTION_SET,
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
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                Intent intentMobileData = new Intent(Settings.ACTION_DATA_USAGE_SETTINGS);
                this.startActivityForResult(intentMobileData, Constants.MOBILE_DATA_SETTINGS_REQUEST_CODE);
            } else {
                Intent intentMobileData = new Intent(Settings.ACTION_SETTINGS);
                this.startActivityForResult(intentMobileData, Constants.MOBILE_DATA_SETTINGS_REQUEST_CODE);
            }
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
                Preference.removeFromStringSet(this,Constants.PreferenceFlag.DEVICE_LOCK_RESTRICTION_SET,
                        Constants.Operation.DISALLOW_CONFIG_LOCATION);
                Set<String> set = Preference.getStringSet(this,Constants.PreferenceFlag.DEVICE_LOCK_RESTRICTION_SET);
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
                Preference.removeFromStringSet(this,Constants.PreferenceFlag.DEVICE_LOCK_RESTRICTION_SET,
                        Constants.Operation.DISALLOW_DISABLE_MOBILE_DATA);
                Set<String> set = Preference.getStringSet(this,Constants.PreferenceFlag.DEVICE_LOCK_RESTRICTION_SET);
                if (set.isEmpty()) {
                    exit();
                } else {
                    btmMobileData.setVisibility(View.GONE);
                    txtMobileData.setVisibility(View.GONE);
                }
            }
        } else if (requestCode == Constants.AIR_PLANE_MODE_SETTINGS_REQUEST_CODE){
            if (!CommonUtils.isAirplaneModeOn(this)) {
                Preference.removeFromStringSet(this,Constants.PreferenceFlag.DEVICE_LOCK_RESTRICTION_SET,
                        Constants.Operation.DISALLOW_AIRPLANE_MODE);
                Set<String> set = Preference.getStringSet(this,Constants.PreferenceFlag.DEVICE_LOCK_RESTRICTION_SET);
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
            Preference.putBoolean(getApplicationContext(), Constants.IS_RESTRICTION_LOCK_ENABLED, false);
            Toast.makeText(RestrictionLock.this, R.string.toast_message_lock_task_disabled, Toast.LENGTH_LONG).show();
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
            if (Constants.PreferenceCOSUProfile.RESTRICTION_LOCK_UPDATE.equals(intent.getAction())) {
                finish();
                startActivity(getIntent());
            }
            else {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                    Preference.putBoolean(context,Constants.POLICY_PASSWORD_IS_DEVICE_LOCKED,false);
                    Toast.makeText(RestrictionLock.this, R.string.toast_message_lock_task_disabled, Toast.LENGTH_LONG).show();
                    Log.i(TAG, "Lock task disabled");
                    stopLockTask();
                    finishActivity(Constants.DEVICE_LOCK_SETTINGS_REQUEST_CODE);
                    if (Preference.hasPreferenceKey(context,Constants.PreferenceFlag.DEVICE_LOCK_TYPE)){
                        Preference.removePreference(context, Constants.PreferenceFlag.DEVICE_LOCK_TYPE);
                    } else {
                        Intent splashActivityIntent = new Intent(RestrictionLock.this, SplashActivity.class);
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