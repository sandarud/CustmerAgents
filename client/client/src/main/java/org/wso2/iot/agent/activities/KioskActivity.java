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

import static com.android.volley.DefaultRetryPolicy.DEFAULT_BACKOFF_MULT;
import static org.wso2.iot.agent.utils.CommonUtils.checkAccessibilityServiceEnabled;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.admin.DevicePolicyManager;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.ServiceConnection;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.RemoteException;
import android.provider.Settings;
import android.text.InputType;
import android.text.TextUtils;
import android.util.Log;
import android.util.Patterns;
import android.util.TypedValue;
import android.view.Display;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.Surface;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.webkit.CookieManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.GridView;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupWindow;
import android.widget.ProgressBar;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.RequiresApi;

import com.android.volley.DefaultRetryPolicy;
import com.android.volley.NetworkResponse;
import com.android.volley.Request;
import com.android.volley.RequestQueue;
import com.android.volley.Response;
import com.android.volley.VolleyError;
import com.android.volley.toolbox.HttpHeaderParser;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.google.gson.Gson;

import org.apache.commons.lang3.StringUtils;
import org.json.JSONException;
import org.json.JSONObject;
import org.wso2.iot.agent.AgentLogSender;
import org.wso2.iot.agent.AndroidAgentException;
import org.wso2.iot.agent.IAgentServiceInterface;
import org.wso2.iot.agent.R;
import org.wso2.iot.agent.adapters.AppDrawerAdapter;
import org.wso2.iot.agent.api.ApplicationManager;
import org.wso2.iot.agent.api.DeviceState;
import org.wso2.iot.agent.api.InputStreamVolleyRequest;
import org.wso2.iot.agent.beans.BrowserProperties;
import org.wso2.iot.agent.beans.KioskProfile;
import org.wso2.iot.agent.beans.KioskProfile.UserAppConfigurations;
import org.wso2.iot.agent.beans.Operation;
import org.wso2.iot.agent.beans.Power;
import org.wso2.iot.agent.events.EventRegistry;
import org.wso2.iot.agent.proxy.IDPTokenManagerException;
import org.wso2.iot.agent.proxy.utils.ServerUtilities;
import org.wso2.iot.agent.services.AgentDeviceAdminReceiver;
import org.wso2.iot.agent.services.AgentForegroundService;
import org.wso2.iot.agent.services.GestureDispatchService;
import org.wso2.iot.agent.utils.CommonDialogUtils;
import org.wso2.iot.agent.utils.CommonUtils;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;
import org.wso2.iot.agent.utils.StreamHandler;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import io.entgra.iot.agent.api.IEnrollmentService;
import io.entgra.iot.agent.api.IResultCallback;

public class KioskActivity extends Activity {

    private final String TAG = KioskActivity.class.getSimpleName();

    private static final int BUFFER_SIZE = 1024;
    private static final int READ_FAILED = -1;
    private static final int BUFFER_OFFSET = 0;
    private static InputStreamVolleyRequest volleyDownloadRequest;
    private final Set<String> primaryUserApps = new HashSet<>();
    private ResponseReceiver receiver;
    private ImageView imageViewBatteryPlugged,imageViewBrightness;
    private TextView textViewNoApps;
    private TextView textViewTime;
    private TextView textViewDate;
    private TextView textViewInitializingMsg;
    private TextView textViewBattery;
    private ProgressBar progressBarDeviceInitializing;
    private int kioskExit, offlineKioskExit;
    private int kioskExitProdVal1;
    private GridView gridView;
    private AppDrawerAdapter appDrawerAdapter;
    private int brightness = 0;
    private float idleTime = 30;
    private boolean isIdleGraphicsEnabled = false;
    private final Set<String> kioskAllowedAppList = new HashSet<>();
    private final List<Integer> flags = new ArrayList<>();
    private Button btnKioskMultiUserSignIn;
    private ImageButton btnKioskDeviceInfo;
    private ImageButton btnKioskSettings;
    private ImageButton closeButton;
    private ImageButton wifiButton;
    private ImageButton rebootButton;
    private ImageButton powerButton;
    private ImageButton dataButton;
    private KioskProfile kioskProfile;
    private List<UserAppConfigurations> kioskUserAppConfigurationList;
    private Handler idleTimerHandler;
    private String singleModeApplication = null;
    private String wallpaperName;
    private String logoName;
    private String appTitle;
    private String ks_app_package = null;
    private Runnable idleTimer;
    private boolean isInitializing = false;
    private String token;
    private boolean mServiceBound = false;
    private String defaultHost;
    private View popupView;
    private volatile IAgentServiceInterface agentForegroundService;

    private final ServiceConnection mServiceConnection = new ServiceConnection() {

        @Override
        public void onServiceDisconnected(ComponentName name) {
            mServiceBound = false;
            Log.i(TAG, "Service disconnected");
        }

        @Override
        public void onServiceConnected(ComponentName name, IBinder service) {
            Log.i(TAG, "Service connected");
            mServiceBound = true;
            IEnrollmentService enrollmentService = IEnrollmentService.Stub.asInterface(service);
            agentForegroundService = IAgentServiceInterface.Stub.asInterface(service);


            try {
                enrollmentService.enrollWithToken(defaultHost, Constants.OWNERSHIP_COSU, token, null, new IResultCallback() {
                    @Override
                    public void onSuccess(String msg) {
                        isInitializing = true;
                        Toast.makeText(KioskActivity.this, "Device Enrolled", Toast.LENGTH_LONG).show();
                    }

                    @Override
                    public void onFail(String msg) {
                        Log.e(TAG, "Enrollment failed" + msg);
                    }

                    @Override
                    public IBinder asBinder() {
                        return null;
                    }
                });
            } catch (Exception e) {
                Log.e(TAG, "Exception when registering IResultCallback", e);
            }
        }
    };

    private final BroadcastReceiver syncUpdateReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (isInitializing) {
                runOnUiThread(() -> {
                    textViewInitializingMsg.setVisibility(View.INVISIBLE);
                    progressBarDeviceInitializing.setVisibility(View.INVISIBLE);
                    refreshAppDrawer();
                    Toast.makeText(KioskActivity.this, "Device synced", Toast.LENGTH_LONG).show();
                });
                isInitializing = false;
            }
        }
    };

    @RequiresApi(api = Build.VERSION_CODES.N)
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_kiosk);
        AgentLogSender.log(this, "on create");
        Intent intent = getIntent();

        LayoutInflater inflater = (LayoutInflater) getSystemService(LAYOUT_INFLATER_SERVICE);
        popupView = inflater.inflate(R.layout.kiosk_setting_popup, null);
        closeButton = popupView.findViewById(R.id.closeButton);
        wifiButton = popupView.findViewById(R.id.btnWifi);
        rebootButton = popupView.findViewById(R.id.btnReboot);
        powerButton = popupView.findViewById(R.id.btnPowerOff);
        dataButton = popupView.findViewById(R.id.btnMobileData);
        btnKioskSettings = findViewById(R.id.btnKioskSettings);

        powerButton.setVisibility(View.GONE);
        rebootButton.setVisibility(View.GONE);
        wifiButton.setVisibility(View.GONE);
        dataButton.setVisibility(View.GONE);
        btnKioskSettings.setVisibility(View.GONE);

        if (intent.hasExtra(Constants.IS_ENROLLMENT_TYPE_QR) && intent
                .getBooleanExtra(Constants.IS_ENROLLMENT_TYPE_QR, false)) {
            defaultHost = intent.getStringExtra(Constants.PROVISIONING_SERVER_IP);
            token = intent.getStringExtra(Constants.PROVISIONING_TOKEN);
            Preference.putString(this, Constants.PreferenceFlag.SHARED_PREF_REG_TYPE, Constants.OWNERSHIP_COSU);
            startEnrollementService();
        }
        TextView textViewKiosk = findViewById(R.id.textViewKiosk);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        textViewTime = findViewById(R.id.textTime);
        textViewDate = findViewById(R.id.textViewDate);
        textViewBattery = findViewById(R.id.textViewBattery);
        textViewKiosk = findViewById(R.id.textViewKiosk);
        textViewInitializingMsg = findViewById(R.id.textViewInitializingMsg);
        imageViewBatteryPlugged = findViewById(R.id.imageViewBatteryPlugged);
        imageViewBrightness = findViewById(R.id.brightness);
        ImageView imageViewLogo = findViewById(R.id.imageViewLogo);
        /*
         * Event on which user clicks sign in to login as kiosk multi user.
         */
        btnKioskDeviceInfo = findViewById(R.id.btnKioskDeviceInfo);
        btnKioskDeviceInfo.setOnClickListener(v -> {
            Intent intentDeviceInfo = new Intent(KioskActivity.this, DisplayDeviceInfoActivity.class);
            intentDeviceInfo.putExtra(Constants.COSUProfilePolicy.KIOSK_DEVICE_INFO, DisplayDeviceInfoActivity.class.getSimpleName());
            startActivity(intentDeviceInfo);
        });
        btnKioskSettings.setOnClickListener(v -> {
            launchSettingsPopUp();
        });
        btnKioskMultiUserSignIn = findViewById(R.id.btnKioskMultiUserSignIn);
        btnKioskMultiUserSignIn.setOnClickListener(v -> {
            Intent intent1 = new Intent(KioskActivity.this, KioskMultipleUserAuthenticationActivity.class);
            intent1.putExtra(Constants.COSUProfilePolicy.KIOSK_PROFILE, kioskProfile);
            startActivity(intent1);
        });
        progressBarDeviceInitializing =
                findViewById(R.id.progressBarDeviceInitializing);
        SeekBar seekBarBrightness = findViewById(R.id.seekBarBrightness);
        seekBarBrightness.setMax(255);
        keepDisplayAwake();

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            if (!checkAccessibilityServiceEnabled(this, GestureDispatchService.class)
                    && Constants.ASK_TO_ENABLE_ACCESSIBILITY_SERVICE) {
                CommonDialogUtils.getAlertDialogWithOneButtonAndTitle(this,
                        getResources().getString(R.string.accessibility_service_label),
                        getResources().getString(R.string.accessibility_service_description),
                        getResources().getString(R.string.button_ok), enableAccessibilityServiceClickListener);
            } else {
                if (Constants.DEBUG_MODE_ENABLED) {
                    Log.d(TAG, "Accessibility service is already enabled or " +
                            "enabling accessibility service is disabled from build config");
                }
            }
        }

        if (Preference.getBoolean(this, Constants.SCREEN_SHARE_KEYBOARD_ENABLE)) {
            CommonDialogUtils.
                    getAlertDialogWithOneButtonAndTitle(this,
                                                        getResources().
                                                                getString(R.string.managed_keyboard_label),
                                                        getResources().
                                                                getString(R.string.managed_keyboard_description),
                                                        getResources().
                                                                getString(R.string.button_ok), manageKeyboard);
        }

        if (Constants.COSU_SECRET_EXIT) {
            textViewKiosk.setOnClickListener(v -> {
                kioskExit++;
                if (kioskExit == 6) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                        stopLockTask();
                        Preference.putBoolean(getApplicationContext(), Constants.PreferenceCOSUProfile.LOCK_TASK_REMOVED, true);
                    }
                }
            });
        }
        if (Constants.COSU_OFFLINE_EXIT) {
            imageViewBrightness.setOnClickListener(v -> {
                if (Preference.getBoolean(KioskActivity.this, Constants.PreferenceFlag.REGISTERED)) {
                    offlineKioskExit++;
                    if (offlineKioskExit == 7) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                            offlineUnlock();
                            offlineKioskExit = 0;
                        }
                    }
                }
            });
        }
        if (Constants.COSU_SECRET_EXIT_PROD_MODE) {
            textViewDate.setOnClickListener(v -> {
                if (Preference.getBoolean(KioskActivity.this, Constants.PreferenceFlag.REGISTERED)) {
                    kioskExitProdVal1++;
                    if (kioskExitProdVal1 == 12) {
                        kioskExitProdVal1 = 0;
                        stopLockTask();
                        System.exit(0);
                    }
                }
            });
        }

        //broadcast intent receiver
        IntentFilter filter = new IntentFilter();
        filter.addAction(Constants.PreferenceCOSUProfile.NOTIFICATION);
        filter.addAction(Constants.PreferenceCOSUProfile.WEB_CLIP_UPDATED_INTENT);
        filter.addAction(Constants.PreferenceCOSUProfile.COSU_PROFILE_UPDATED_INTENT);
        filter.addAction(Constants.PreferenceCOSUProfile.PUBLIC_APP_INSTALL_ON_KIOSK);
        filter.addAction(Constants.PreferenceCOSUProfile.LOCK_TASK_MODE_CHANGE);
        receiver = new ResponseReceiver();
        registerReceiver(receiver, filter);

        //Brightness seekbar operation
        try {
            //Get the current system brightness state
            brightness = Settings.System.getInt(
                    getContentResolver(), Settings.System.SCREEN_BRIGHTNESS);
            seekBarBrightness.setProgress(brightness);
        } catch (Exception e) {
            e.printStackTrace();
        }
        seekBarBrightness.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {

            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                brightness = progress;
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {

            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
                Settings.System.putInt(getApplicationContext().getContentResolver(), Settings.System.SCREEN_BRIGHTNESS,
                        brightness);
            }
        });

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                Preference.putBoolean(getApplicationContext(), Constants.PreferenceCOSUProfile.LOCK_TASK_REMOVED, false);
                startLockTask();
            }
        } catch (Exception e) {
            Log.e(TAG, e.getMessage());
        }

        TextView textViewWipeData = this.findViewById(R.id.textViewWipeData);
        if (Preference.getString(this, Constants.PreferenceFlag.SHARED_PREF_REG_TYPE)
                .equals(Constants.OWNERSHIP_COSU) && Constants.DISPLAY_WIPE_DEVICE_BUTTON) {
            textViewWipeData.setVisibility(View.VISIBLE);
            textViewWipeData.setOnClickListener(view -> new AlertDialog.Builder(KioskActivity.this)
                    .setTitle(getString(R.string.app_name))
                    .setMessage(R.string.wipe_confirmation)
                    .setPositiveButton(android.R.string.yes, (dialog, whichButton) -> {
                        DevicePolicyManager devicePolicyManager = (DevicePolicyManager)
                                getSystemService(DEVICE_POLICY_SERVICE);
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP_MR1) {
                            devicePolicyManager.
                                    wipeData(DevicePolicyManager.WIPE_EXTERNAL_STORAGE |
                                            DevicePolicyManager.
                                                    WIPE_RESET_PROTECTION_DATA);
                        }
                    })
                    .setNegativeButton(android.R.string.no, null)
                    .show());
        }

        gridView = findViewById(R.id.gridview);
        textViewNoApps = findViewById(R.id.textViewNoApps);
        appDrawerAdapter = new AppDrawerAdapter(KioskActivity.this);
        gridView.setAdapter(appDrawerAdapter);
        gridView.setOnItemClickListener((parent, v, position, id) -> launchKioskApp((String) appDrawerAdapter.getItem(position)));

        IntentFilter syncFilter = new IntentFilter(Constants.SYNC_BROADCAST_ACTION);
        registerReceiver(syncUpdateReceiver, syncFilter);

        if (!Preference.getBoolean(this, Constants.PreferenceFlag.REGISTERED)) {
            textViewNoApps.setVisibility(View.INVISIBLE);
            textViewInitializingMsg.setVisibility(View.VISIBLE);
            progressBarDeviceInitializing.setVisibility(View.VISIBLE);
        }
        displayDeviceInfo();
        installKioskApp();
        if (Preference.getBoolean(KioskActivity.this, Constants.AGENT_FRESH_START)) {
            launchKioskAppIfExists();
        }

        idleTimerHandler = new Handler();
        idleTimer = () -> {
            if (isIdleGraphicsEnabled) {
                Intent kioskVideoAct = new Intent(KioskActivity.this,
                        KioskVideoActivity.class);
                kioskVideoAct.putExtra(Constants.KIOSK.KIOSK_APP_PACKAGE_NAME, ks_app_package);
                startActivity(kioskVideoAct);
                stopHandler();
                ks_app_package = null;
            }
        };
        applyKioskPolicy();
        //getting write settings permission
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.System.canWrite(this)) {
            Intent permissionIntent = new Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS);
            startActivityForResult(permissionIntent, Constants.WRITE_SETTINGS_REQUEST_CODE);
        }
    }

    private void offlineUnlock() {
        if (Preference.hasPreferenceKey(this, Constants.OFFLINE_UNREGISTER_KEY)){
            AlertDialog.Builder builder = new AlertDialog.Builder(this);
            builder.setTitle(getResources().getString(R.string.txt_offline_unregistration));

            final EditText inputKey = new EditText(this);
            inputKey.setInputType(InputType.TYPE_CLASS_TEXT);
            builder.setView(inputKey);
            builder.setPositiveButton(getResources().getString(R.string.txt_offline_kiosk_exit), (dialog, which) -> {
                String dd = inputKey.getText().toString();

                if (dd.equals(Preference.getString(getApplicationContext(), Constants.OFFLINE_UNREGISTER_KEY))) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                        stopLockTask();
                    }
                    Preference.putBoolean(getApplicationContext(), Constants.PreferenceCOSUProfile.LOCK_TASK_REMOVED, true);
                    Preference.putBoolean(getApplicationContext(), Constants.PreferenceCOSUProfile.OFFLINE_KIOSK_EXIT_USED, true);

                } else {
                    Toast.makeText(getApplicationContext(), "Invalid unregister KEY", Toast.LENGTH_LONG).show();
                }
            });
            builder.setNegativeButton(getResources().getString(R.string.button_cancel), (dialog, which) -> dialog.cancel());
            builder.show();
        }
    }

    private void startEnrollementService() {
        //Starting the IEnrollmentService with action io.entgra.iot.agent.enrollment.START_SERVICE
        //and bind with it.
        Intent intent = new Intent(Constants.PUBLIC_ENROLLMENT_ACTION);
        intent.setPackage(Constants.AGENT_PACKAGE);
        startService(intent);
        bindService(intent, mServiceConnection, BIND_AUTO_CREATE);

        // Register for org.wso2.iot.agent.SERVER_SYNC broadcast.
        IntentFilter syncFilter = new IntentFilter(Constants.SYNC_BROADCAST_ACTION);
        registerReceiver(syncUpdateReceiver, syncFilter);
    }

    private void applyKioskPolicy() {
        kioskProfile = getSavedCOSUPolicyOperation();
        runOnUiThread(() -> {
            if (kioskProfile != null) {
                setIdleMedia(kioskProfile);
                checkThemeDirectory(kioskProfile);
                setOrientation(kioskProfile);
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                    provisionSingleModeApp();
                    provisionKioskMultiUser();
                    provisionNetworkData();
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    if (kioskProfile.getDeviceGlobalConfigurations().getIsEnableNotificationPanel()) {
                        enableNotificationPanel();
                    }
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    if (kioskProfile.getDeviceGlobalConfigurations().getIsSettingsEnabled()) {
                        enableSettingsMenu();
                    }
                }
                if (kioskProfile.isDeviceGlobalConfigEnabled()) {
                    if (!kioskProfile.getDeviceGlobalConfigurations().getKeepDisplayAwake()) {
                        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                    }
                    BrowserProperties properties = kioskProfile.getEffectiveBrowserProperties(null);
                    if (properties != null && properties.isBrowserPropertyEnabled()
                            && properties.isLockedToBrowser()
                            && StringUtils.isNotEmpty(properties.getPrimaryURL())) {
                        JSONObject jsonObject = new JSONObject();
                        try {
                            jsonObject.put(Constants.COSUProfilePolicy.IDENTITY,
                                    properties.getPrimaryURL());
                            launchKioskApp(jsonObject.toString());
                        } catch (JSONException e) {
                            Log.e(TAG, "Error when adding primary URL.");
                        }
                    }
                }
            } else {
                revokePolicy();
            }
        });
    }

    private void revokePolicy() {
        isIdleGraphicsEnabled = false;
        keepDisplayAwake();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            loadDefaultTheme();
        }
        btnKioskDeviceInfo.setVisibility(View.GONE);
        btnKioskMultiUserSignIn.setVisibility(View.GONE);
        primaryUserApps.clear();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            flags.clear();
            flags.add(DevicePolicyManager.LOCK_TASK_FEATURE_NONE);
            setLockTaskFeatures(flags);
            Log.d(TAG, "revoke policy done" );
        }
        if (!TextUtils.isEmpty(singleModeApplication)) {
            if (CommonUtils.isValidJson(singleModeApplication)) {
                Intent intent = new Intent(Constants.PreferenceCOSUProfile.REVOKE_KIOSK_POLICY);
                sendBroadcast(intent);
            }
        }
        singleModeApplication = null;

        powerButton.setVisibility(View.GONE);
        rebootButton.setVisibility(View.GONE);
        wifiButton.setVisibility(View.GONE);
        dataButton.setVisibility(View.GONE);
        btnKioskSettings.setVisibility(View.GONE);
    }

    @RequiresApi(api = Build.VERSION_CODES.LOLLIPOP)
    private void loadDefaultTheme() {

        TextView textViewAppName = findViewById(R.id.textViewKiosk);
        ImageView imageViewLogo = findViewById(R.id.imageViewLogo);
        ImageView imageViewWallpaper = findViewById(R.id.wallpaperimage);
        textViewAppName.setText(getString(R.string.app_name));
        imageViewWallpaper.setImageResource(android.R.color.white);
        imageViewLogo.setImageResource(R.drawable.logo);
    }

    private void keepDisplayAwake() {
        final Window window = getWindow();
        window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                        | WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD
                        | WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
                        | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
                        | WindowManager.LayoutParams.FLAG_ALLOW_LOCK_WHILE_SCREEN_ON);
    }

    private void showDialog(final int id, String title, String message, String buttonText) {
        Intent intent = new Intent(this, Dialog.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT | Intent.FLAG_ACTIVITY_NEW_TASK);
        intent.putExtra(Constants.PreferenceCOSUProfile.NOTIFICATION_ID,id);
        intent.putExtra(Constants.PreferenceCOSUProfile.NOTIFICATION_TITLE,title);
        intent.putExtra(Constants.PreferenceCOSUProfile.NOTIFICATION_MESSAGE,message);
        this.getApplicationContext().startActivity(intent);
    }

    private void displayDeviceInfo() {
        Thread thread = new Thread() {
            final DeviceState phoneState = new DeviceState(KioskActivity.this);
            Power power = phoneState.getBatteryDetails();
            String time;
            String date;

            @Override
            public void run() {
                try {
                    while (!isInterrupted()) {
                        Thread.sleep(1000);
                        runOnUiThread(() -> {
                            power = phoneState.getBatteryDetails();
                            time = new SimpleDateFormat(Constants.LAUNCHER_TIME_FORMAT,
                                    Locale.ENGLISH).format(Calendar.getInstance().getTime());
                            date = new SimpleDateFormat(Constants.LAUNCHER_DATE_FORMAT,
                                    Locale.ENGLISH).format(Calendar.getInstance().getTime());
                            textViewTime.setText(time);
                            textViewDate.setText(date);
                            String batteryStatus = power.getLevel() + Constants.LAUNCHER_PERCENTAGE_MARK;
                            textViewBattery.setText(batteryStatus);
                            //Add an icon to indicate charging
                            String plugged = power.getPlugged();
                            if (plugged.equals(DeviceState.AC) ||
                                    plugged.equals(DeviceState.CHARGING) ||
                                    plugged.equals(DeviceState.CHARGING_USB)) {
                                imageViewBatteryPlugged.setVisibility(View.VISIBLE);
                            } else {
                                imageViewBatteryPlugged.setVisibility(View.INVISIBLE);
                            }
                            refreshAppDrawer();
                        });
                    }
                } catch (InterruptedException e) {
                    Log.e(TAG, "Thread is interrupted");
                }
            }
        };
        thread.start();
    }

    @Override
    public void onBackPressed() {

    }

    private void startEvents() {
        if (!EventRegistry.eventListeningStarted) {
            EventRegistry registerEvent = new EventRegistry(this);
            registerEvent.register();
        }
    }

    /*Checks whether there is an already installed app and if exists the app will be launched*/
    private void launchKioskAppIfExists() {
        Preference.putBoolean(KioskActivity.this, Constants.AGENT_FRESH_START, false);
        String appList = Preference.
                getString(KioskActivity.this, Constants.KIOSK_APP_PACKAGE_NAME);
        if (!TextUtils.isEmpty(appList)) {
            String[] packageName = appList.split(Constants.UNDERSCORE_SYMBOL);
            Intent launchIntent = getApplicationContext().getPackageManager()
                    .getLaunchIntentForPackage(packageName[packageName.length - 1]);
            if (launchIntent != null) {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                getApplicationContext().startActivity(launchIntent);
            } else {
                Log.e(TAG, "Launch intent is null");
            }
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshAppDrawer();
        startEvents();
        startHandler();
    }

    @Override
    protected void onPause() {
        super.onPause();
        stopHandler();
    }

    private void installKioskApp() {
        String appUrl = Preference.getString(this, Constants.KIOSK_APP_DOWNLOAD_URL);
        if (appUrl != null) {
            Preference.removePreference(this, Constants.KIOSK_APP_DOWNLOAD_URL);
            ApplicationManager applicationManager = new ApplicationManager(KioskActivity.this);
            try {
                String packageName = null;
                String appList = Preference.
                        getString(KioskActivity.this, Constants.KIOSK_APP_PACKAGE_NAME);
                if (!TextUtils.isEmpty(appList)) {
                    String[] packageNames = appList.split(Constants.UNDERSCORE_SYMBOL);
                    packageName = packageNames[packageNames.length - 1];
                }
                applicationManager.installApp(appUrl, null, null, packageName);
            } catch (AndroidAgentException e) {
                Log.e(TAG, "Error while uninstalling personal profile agent. ", e);
            }
        }
    }

    private void launchKioskApp(String packageName) {
        String appUrl = null;
        Log.i(TAG, "Clicked");
        if ((packageName != null && !packageName.equals(""))) {

            Log.i(TAG, "Clicked " + packageName);
            try {
                JSONObject webClipData = new JSONObject(packageName);
                appUrl = webClipData.getString(Constants.COSUProfilePolicy.IDENTITY);
            } catch (JSONException e) {
                Log.i(TAG, "Package: " + packageName + " is not a web clip");
            }
            if (appUrl != null) {
                Log.i(TAG, "Clicked webclip");
                BrowserProperties browserProperties = null;
                KioskProfile kioskProfile = getSavedCOSUPolicyOperation();
                if (kioskProfile != null) {
                    browserProperties = kioskProfile.getEffectiveBrowserProperties(appUrl);
                }
                if (browserProperties == null) {
                    browserProperties = BrowserProperties.getDefaultBrowserProperties();
                }
                browserProperties.setPrimaryURL(appUrl);
                Intent intent = new Intent(this, SecureBrowserActivity.class);
                intent.putExtra(Constants.KIOSK.KIOSK_BROWSER_DATA, browserProperties);
                intent.putExtra(Constants.KIOSK.KIOSK_BROWSER_IDLE_MEDIA_DATA, kioskProfile);
                startActivity(intent);
            } else {
                Log.i(TAG, "Clicked not a webclip");
                Log.i(TAG, "SDK int " + Build.VERSION.SDK_INT);
                Set<String> appList = new HashSet<>();
                appList.add(Constants.AGENT_PACKAGE);
                appList.add(packageName);
                appList.addAll(Preference.getStringSet(KioskActivity.this, Constants.KIOSK_ITEMS));
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                    Log.i(TAG, "Calling set lock task");
                    setLockTaskPackages(appList);
                }

                Intent launchIntent = getPackageManager().getLaunchIntentForPackage(packageName);
                if (launchIntent != null) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                        startActivity(launchIntent);
                    } else {
                        launchIntent.setFlags(0);
                        startActivityForResult(launchIntent, 154);
                    }
                    ks_app_package = packageName;
                } else {
                    Log.e(TAG, "Launch intent is null");
                }
            }
        }
    }

    private void refreshAppDrawer() {
        if (Constants.DEBUG_MODE_ENABLED) {
            Log.v(TAG, "Refreshing app drawer");
        }
        if (!Preference.getBoolean(this, Constants.PreferenceFlag.REGISTERED)) {
            Log.w(TAG, "Device not registered");
            return;
        }
        runOnUiThread(() -> {
            Set<String> existingItems = null;
            if (Preference.getStringSet(KioskActivity.this, Constants.KIOSK_ITEMS) != null) {
                existingItems = new HashSet<>(Preference.getStringSet(KioskActivity.this, Constants.KIOSK_ITEMS));
            }
            if (!TextUtils.isEmpty(singleModeApplication)) {
                if (CommonUtils.isAppInstalled(KioskActivity.this, singleModeApplication)) {
                    // null checks are not done for kiosk profile since it can be entered to
                    // this condition only if the kiosk profile is not null
                    if (kioskProfile.getDeviceGlobalConfigurations()
                            .getIsSingleModeAppBuiltForKiosk()) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                            stopLockTask();
                            Preference.putBoolean(getApplicationContext(), Constants.PreferenceCOSUProfile.LOCK_TASK_REMOVED, true);
                        }
                    } else {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                            startLockTask();
                            Preference.putBoolean(getApplicationContext(), Constants.PreferenceCOSUProfile.LOCK_TASK_REMOVED, false);
                        }
                    }
                    launchKioskApp(singleModeApplication);
                }
            }
            if (!primaryUserApps.isEmpty()) {
                existingItems = new HashSet<>(primaryUserApps);
            }
            if (existingItems == null || existingItems.isEmpty()) {
                gridView.setVisibility(View.INVISIBLE);
                textViewNoApps.setVisibility(View.VISIBLE);
            } else {
                if (Constants.APPS_HIDE_ON_KIOSK.length > 0) {
                    for (int i = 0; i < Constants.APPS_HIDE_ON_KIOSK.length; i++) {
                        existingItems.remove(Constants.APPS_HIDE_ON_KIOSK[i]);
                    }
                }
                existingItems.remove(Constants.AGENT_PACKAGE);
                Set<String> availableItems = new HashSet<>();
                String validAppIdentifierRegex = "^([A-Za-z]{1}[A-Za-z\\d_]*\\.)+[A-Za-z][A-Za-z\\d_]*$";
                for (String appId : existingItems) {
                    if (appId.matches(validAppIdentifierRegex)) {
                        if (CommonUtils.isAppInstalled(KioskActivity.this, appId)) {
                            availableItems.add(appId);
                        }
                    } else {
                        availableItems.add(appId);
                    }
                }
                appDrawerAdapter.setAppList(availableItems);
                appDrawerAdapter.notifyDataSetChanged();
                textViewNoApps.setVisibility(View.INVISIBLE);
                gridView.setVisibility(View.VISIBLE);
            }

            if (Constants.DEBUG_MODE_ENABLED) {
                Log.v(TAG, "App drawer refreshed");
            }
        });
    }

    private KioskProfile getSavedCOSUPolicyOperation() {
        String payload = Preference.getString(this, Constants.PreferenceFlag.APPLIED_POLICY);
        ObjectMapper mapper = new ObjectMapper();
        mapper.configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
        mapper.configure(SerializationFeature.FAIL_ON_EMPTY_BEANS, false);

        try {
            if (payload != null) {
                List<Operation> operations = mapper.readValue(
                        payload,
                        mapper.getTypeFactory().constructCollectionType(List.class,
                                org.wso2.iot.agent.beans.Operation.class));
                for (org.wso2.iot.agent.beans.Operation operation : operations) {
                    if ((operation.getCode().equals(Constants.Operation.COSU_PROFILE_POLICY))) {
                        Gson operationPayload = new Gson();
                        return operationPayload.fromJson(operation.getPayLoad().toString(),
                                KioskProfile.class);
                    }
                }
            }

        } catch (IOException e) {
            Log.e(TAG, "Error occurred while parsing the saved policy operation.", e);
        }
        return null;
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            Preference.putBoolean(this, Constants.PreferenceCOSUProfile.LOCK_TASK_REMOVED, true);
        }
        if (receiver != null) {
            unregisterReceiver(receiver);
        }
        unregisterReceiver(syncUpdateReceiver);
        if (mServiceBound) {
            unbindService(mServiceConnection);
        }
    }

    @Override
    public void onUserInteraction() {
        super.onUserInteraction();
        stopHandler();
        startHandler();
    }

    private void stopHandler() {
        idleTimerHandler.removeCallbacks(idleTimer);
    }

    private void startHandler() {
        idleTimerHandler.postDelayed(idleTimer, (long) idleTime * 1000);
    }

    /***
     * Check the download directory and download links
     * @param kioskProfile Kiosk policy global configurations
     */
    private void setIdleMedia(KioskProfile kioskProfile) {
        KioskProfile.DeviceGlobalConfigurations globalConfigurations = kioskProfile.
                getDeviceGlobalConfigurations();
        if (globalConfigurations != null) {
            if (globalConfigurations.getIsIdleGraphicsEnabled()) {
                String mediaFolderPath = getFilesDir().getAbsolutePath() + File.separator +
                        Constants.KIOSK_MEDIA_DOWNLOAD_DIRECTORY;
                File mediaFolder = new File(mediaFolderPath);
                boolean isDirCreated = mediaFolder.exists();
                if (!isDirCreated) {
                    isDirCreated = mediaFolder.mkdir();
                    if (!isDirCreated) {
                        Log.e(TAG, "kiosk media directory not created");
                    }
                }
                if (isDirCreated) {
                    if (mediaFolder.isDirectory()) {
                        for (File child : mediaFolder.listFiles()) {
                            //noinspection ResultOfMethodCallIgnored
                            child.delete();
                        }
                    }
                    String mediaUrl = globalConfigurations.getIdleMediaURL();
                    if (globalConfigurations.getIdleTimeout() != 0) {
                        idleTime = globalConfigurations.getIdleTimeout();
                    }
                    if (!TextUtils.isEmpty(mediaUrl) && Patterns.WEB_URL.matcher(mediaUrl).matches()) {
                        isIdleGraphicsEnabled = globalConfigurations.getIsIdleGraphicsEnabled();
                        String[] extension = {".jpg", ".png", ".jpeg", ".mp4", ".3gp", ".wmv", ".mkv"};
                        for (String ext : extension) {
                            if (mediaUrl.endsWith(ext)) {
                                mediaDownload(mediaUrl, "media" + ext, mediaFolderPath);
                                break;
                            }
                        }
                    }
                    startHandler();
                }
            }
        }
    }

    /***
     * Check theme media download directory , download links and pass data to download method
     * @param kioskProfile Kiosk policy global configurations
     */
    private void checkThemeDirectory(KioskProfile kioskProfile) {

        String themeFolderPath = getFilesDir().getAbsolutePath() + File.separator +
                Constants.KIOSK_THEME_DIRECTORY;
        File themeFolder = new File(themeFolderPath);
        boolean isDirCreated = themeFolder.exists();
        if (!isDirCreated) {
            isDirCreated = themeFolder.mkdir();
            if (!isDirCreated) {
                Log.e(TAG, "kiosk media directory not created");
            }
        }
        KioskProfile.DeviceGlobalConfigurations globalConfigurations = kioskProfile.
                getDeviceGlobalConfigurations();
        if (globalConfigurations != null && isDirCreated) {
            String[] extension = {".jpg", ".png", ".jpeg"};
            String wallpaperUrl = globalConfigurations.getKioskBackgroundImage();
            String logoUrl = globalConfigurations.getKioskLogoImage();
            if (!TextUtils.isEmpty(wallpaperUrl) && Patterns.WEB_URL.matcher(wallpaperUrl).matches()) {
                for (String ext : extension) {
                    if (wallpaperUrl.endsWith(ext)) {
                        wallpaperName = "wallpaper" + ext;
                        mediaDownload(wallpaperUrl, wallpaperName, themeFolderPath);
                        break;
                    }
                }
            }
            if (!TextUtils.isEmpty(logoUrl) && Patterns.WEB_URL.matcher(logoUrl).matches()) {
                for (String ext : extension) {
                    if (logoUrl.endsWith(ext)) {
                        logoName = "logo" + ext;
                        mediaDownload(logoUrl, logoName, themeFolderPath);
                        break;
                    }
                }
            }
            appTitle = globalConfigurations.getKioskAppName();
        }
    }

    /**
     * Change kiosk theme components according to theme changes
     */
    private void setTheme() {
        KioskProfile.DeviceGlobalConfigurations globalConfigurations = kioskProfile.
                getDeviceGlobalConfigurations();
        if (!TextUtils.isEmpty(globalConfigurations.getKioskAppName())) {
            TextView textViewAppName = findViewById(R.id.textViewKiosk);
            textViewAppName.setText(appTitle);
            textViewAppName.getBackground().setAlpha(180);
        }
        if (!TextUtils.isEmpty(globalConfigurations.getKioskBackgroundImage())) {
            LinearLayout bannerLayout = findViewById(R.id.main_layout);
            bannerLayout.getBackground().setAlpha(170);
            ImageView imageViewWallpaper = findViewById(R.id.wallpaperimage);
            Bitmap bitmapWall = BitmapFactory.decodeFile(getFilesDir().getAbsolutePath() +
                    File.separator + Constants.KIOSK_THEME_DIRECTORY +
                    File.separator + wallpaperName);
            imageViewWallpaper.setImageBitmap(bitmapWall);
        }
        if (!TextUtils.isEmpty(globalConfigurations.getKioskLogoImage())) {
            ImageView imageViewLogo = findViewById(R.id.imageViewLogo);
            Bitmap bitmap = BitmapFactory.decodeFile(getFilesDir().getAbsolutePath() +
                    File.separator + Constants.KIOSK_THEME_DIRECTORY +
                    File.separator + logoName);
            imageViewLogo.setImageBitmap(bitmap);
        }
    }

    /***
     * Change device display orientation according to configurations
     * @param kioskProfile Kiosk policy global configurations
     */
    public void setOrientation(KioskProfile kioskProfile) {
        if (kioskProfile.getDeviceGlobalConfigurations() != null) {
            if (!TextUtils.isEmpty(kioskProfile.getDeviceGlobalConfigurations().getDisplayOrientation())) {
                String displayOrientation = kioskProfile.getDeviceGlobalConfigurations().getDisplayOrientation();
                try {
                    if (!"auto".equals(displayOrientation)) {
                        Display display = getWindowManager().getDefaultDisplay();
                        Settings.System.putInt(this.getContentResolver(),
                                Settings.System.ACCELEROMETER_ROTATION, 0);
                        if (!Preference.getBoolean(this, Constants.KIOSK_IS_DISPLAY_ROTATED)) {
                            if (display.getRotation() == Surface.ROTATION_0 && displayOrientation.
                                    equals(Constants.KIOSK_ORIENTATION_LANDSCAPE)) {
                                Settings.System.putInt(getContentResolver(), Settings.System.USER_ROTATION,
                                        Surface.ROTATION_90);
                                Preference.putBoolean(this, Constants.KIOSK_IS_DISPLAY_ROTATED, true);
                            } else if (display.getRotation() == Surface.ROTATION_90 && displayOrientation.
                                    equals(Constants.KIOSK_ORIENTATION_PORTRAIT)) {
                                Settings.System.putInt(getContentResolver(), Settings.System.USER_ROTATION,
                                        Surface.ROTATION_0);
                                Preference.putBoolean(this, Constants.KIOSK_IS_DISPLAY_ROTATED, true);
                            } else if (display.getRotation() == Surface.ROTATION_270 && displayOrientation.
                                    equals(Constants.KIOSK_ORIENTATION_PORTRAIT)) {
                                Settings.System.putInt(getContentResolver(), Settings.System.USER_ROTATION,
                                        Surface.ROTATION_0);
                                Preference.putBoolean(this, Constants.KIOSK_IS_DISPLAY_ROTATED, true);
                            } else if (display.getRotation() == Surface.ROTATION_180 && displayOrientation.
                                    equals(Constants.KIOSK_ORIENTATION_PORTRAIT)) {
                                Settings.System.putInt(getContentResolver(), Settings.System.USER_ROTATION,
                                        Surface.ROTATION_0);
                                Preference.putBoolean(this, Constants.KIOSK_IS_DISPLAY_ROTATED, true);
                            } else if (display.getRotation() == Surface.ROTATION_180 && displayOrientation.
                                    equals(Constants.KIOSK_ORIENTATION_LANDSCAPE)) {
                                Settings.System.putInt(getContentResolver(), Settings.System.USER_ROTATION,
                                        Surface.ROTATION_90);
                                Preference.putBoolean(this, Constants.KIOSK_IS_DISPLAY_ROTATED, true);
                            }
                        } else {
                            Preference.removePreference(this, Constants.KIOSK_IS_DISPLAY_ROTATED);
                        }
                    } else {
                        Settings.System.putInt(this.getContentResolver(),
                                Settings.System.ACCELEROMETER_ROTATION, 1);
                    }
                } catch (Exception ex) {
                    Log.e(TAG, "Write settings permission not enabled for change screen orientation " + ex);
                }
            }
        }
    }

    private void mediaDownload(final String url, final String fileName, final String directory) {
        final String savePath = directory + File.separator + fileName;
        if (Constants.DEBUG_MODE_ENABLED) {
            Log.d(TAG, savePath);
        }
        RequestQueue queue = null;
        try {
            queue = ServerUtilities.getCertifiedHttpClient(url);
        } catch (IDPTokenManagerException e) {
            Log.e(TAG, "Failed to retrieve HTTP client", e);
        }

        volleyDownloadRequest = new InputStreamVolleyRequest(Request.Method.GET, url,
                response -> {
                    if (response != null) {
                        FileOutputStream outStream = null;
                        InputStream inStream = null;
                        try {
                            final File outputFile = new File(savePath);
                            outStream = new FileOutputStream(outputFile);
                            inStream = new ByteArrayInputStream(response);

                            byte[] buffer = new byte[BUFFER_SIZE];
                            int lengthFile;
                            while ((lengthFile = inStream.read(buffer)) != READ_FAILED) {
                                outStream.write(buffer, BUFFER_OFFSET, lengthFile);
                            }
                            Log.i(TAG, "download complete");
                            setTheme();
                        } catch (IOException e) {
                            Log.e(TAG, "File download/save failure.", e);
                        } finally {
                            StreamHandler.closeOutputStream(outStream, TAG);
                            StreamHandler.closeInputStream(inStream, TAG);
                        }
                    } else {
                        Log.i(TAG, "download failed");
                    }
                    volleyDownloadRequest = null;
                },
                error -> {
                    Log.e(TAG, error.toString());
                    volleyDownloadRequest = null;
                }, null) {
            @Override
            public Map<String, String> getHeaders() {
                Map<String, String> headers = new HashMap<>();
                headers.put("Accept", "*/*");
                String cookies = CookieManager.getInstance().getCookie(url +
                        File.separator + fileName);
                headers.put("cookie", cookies);
                return headers;
            }

            @Override
            protected Response<byte[]> parseNetworkResponse(NetworkResponse response) {
                //Pass the response data here
                if (response.statusCode == 200) {
                    return Response.success(response.data, HttpHeaderParser.parseCacheHeaders(response));
                } else {
                    VolleyError error = new VolleyError("Invalid application file URL.");
                    return Response.error(error);
                }
            }
        };

        volleyDownloadRequest.setRetryPolicy(new DefaultRetryPolicy(10000, 5, DEFAULT_BACKOFF_MULT) {
            public void retry(VolleyError error) throws VolleyError {
                String message = "Download failed due to '" + error.toString() +
                        "'. Retrying to download again. Attempt: " + getCurrentRetryCount();
                Log.w(TAG, message);
                super.retry(error);
            }
        });

        if (queue != null) {
            queue.add(volleyDownloadRequest);
        } else {
            Log.e(TAG, "Volly queue unavailable");
        }
    }

    //Broadcast receiver for Ring and message operations
    public class ResponseReceiver extends BroadcastReceiver {

        @Override
        public void onReceive(Context context, Intent intent) {
            if (Constants.PreferenceCOSUProfile.WEB_CLIP_UPDATED_INTENT.equals(intent.getAction())) {
                refreshAppDrawer();
            } else if (Constants.PreferenceCOSUProfile.COSU_PROFILE_UPDATED_INTENT.equals(intent.getAction())) {
                applyKioskPolicy();
            } else if (Constants.PreferenceCOSUProfile.NOTIFICATION.equals(intent.getAction())) {
                String msg = intent.getStringExtra(Constants.PreferenceCOSUProfile.ACTIVITY_MSG);
                String title = intent.getStringExtra(Constants.PreferenceCOSUProfile.ACTIVITY_TITLE);
                if (title.equals("KILL_AGENT")) {
                    Log.e(TAG, "KILL_AGENT");
                    try {
                        agentForegroundService.stopAgentService();
                    } catch (RemoteException e) {
                        Log.e(TAG, "Remote exception thrown for agentForegroundService.stopAgentService", e);
                    }
                    Intent stopServiceIntent = new Intent(context, AgentForegroundService.class);
                    context.stopService(stopServiceIntent);
                    finish();
                }
                int id = intent.getIntExtra(Constants.PreferenceCOSUProfile.NOTIFICATION_ID, -1);
                showDialog(id, title, msg, "OK");
            } else if (Constants.PreferenceCOSUProfile.PUBLIC_APP_INSTALL_ON_KIOSK.equals(intent.getAction())) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                    stopLockTask();
                    Preference.putBoolean(context, Constants.PreferenceCOSUProfile.LOCK_TASK_REMOVED, true);
                    Toast.makeText(KioskActivity.this, R.string.msg_public_app_install_request, Toast.LENGTH_LONG).show();
                    Log.i(TAG, "Lock task disabled");
                }
            } else if (Constants.PreferenceCOSUProfile.LOCK_TASK_MODE_CHANGE.equals(intent.getAction())) {
                if (!Preference.getBoolean(context, Constants.PreferenceCOSUProfile.LOCK_TASK_REMOVED)) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                        Preference.putBoolean(context, Constants.PreferenceCOSUProfile.LOCK_TASK_REMOVED, true);
                        Toast.makeText(KioskActivity.this, R.string.toast_message_lock_task_disabled, Toast.LENGTH_LONG).show();
                        Log.i(TAG, "Lock task disabled");
                        stopLockTask();
                    }
                } else {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                        Preference.putBoolean(context, Constants.PreferenceCOSUProfile.LOCK_TASK_REMOVED, false);
                        Toast.makeText(KioskActivity.this, R.string.toast_message_lock_task_enabled, Toast.LENGTH_LONG).show();
                        Preference.putBoolean(context, Constants.PreferenceCOSUProfile.LOCK_TASK_REMOVED, false);
                        Log.i(TAG, "Lock task enabled");
                        startLockTask();
                    }
                }
            }
        }
    }

    /**
     * Set lock task packages for Kiosk.
     *
     * @param packages - to lock in Kiosk mode
     */
    @RequiresApi(api = Build.VERSION_CODES.LOLLIPOP)
    private void setLockTaskPackages(Set<String> packages) {
        if (packages != null && !packages.isEmpty()) {
            Log.i(TAG, "setLockTaskPackages");
            DevicePolicyManager devicePolicyManager = (DevicePolicyManager) getSystemService(Context.DEVICE_POLICY_SERVICE);
            ComponentName adminComponent = new ComponentName(this, AgentDeviceAdminReceiver.class);
            devicePolicyManager.setLockTaskPackages(adminComponent, packages.toArray(new String[0]));
            for (String packageName : packages) {
                Log.i(TAG, "setLockTaskPackages success for " + devicePolicyManager.isLockTaskPermitted(packageName));
            }
        }
    }

    /**
     * Set lock task features for kiosk
     *
     * @param flags - to set features in kiosk mode
     */
    @RequiresApi(api = Build.VERSION_CODES.P)
    private void setLockTaskFeatures(List<Integer> flags) {
        if (flags != null && !flags.isEmpty()) {
            DevicePolicyManager devicePolicyManager = (DevicePolicyManager) getSystemService(Context.DEVICE_POLICY_SERVICE);
            ComponentName adminComponent = new ComponentName(this, AgentDeviceAdminReceiver.class);
            int flagsValue = 0;
            for (Integer flag : flags) {
                flagsValue |= flag;
            }
            devicePolicyManager.setLockTaskFeatures(adminComponent, flagsValue);
            Log.i(TAG, "setLockTaskFeatures combination " + (DevicePolicyManager.LOCK_TASK_FEATURE_HOME | DevicePolicyManager.LOCK_TASK_FEATURE_NOTIFICATIONS));
            for (Integer flag : flags) {
                Log.i(TAG, "setLockTaskFeatures success for " + flag);
            }
        }
    }

    /**
     *Notification panel enable for kiosk mode
     */
    @RequiresApi(api = Build.VERSION_CODES.P)
    public void enableNotificationPanel() {
        if (kioskProfile.getDeviceGlobalConfigurations() != null) {
            if (kioskProfile != null && kioskProfile.getDeviceGlobalConfigurations().getIsEnableNotificationPanel()) {
                flags.add(DevicePolicyManager.LOCK_TASK_FEATURE_HOME);
                flags.add(DevicePolicyManager.LOCK_TASK_FEATURE_NOTIFICATIONS);
                // Ensure that LOCK_TASK_FEATURE_HOME is included
                if (!flags.contains(DevicePolicyManager.LOCK_TASK_FEATURE_HOME)) {
                    flags.add(DevicePolicyManager.LOCK_TASK_FEATURE_HOME);
                    Log.e(TAG, "LOCK_TASK_FEATURE_NOTIFICATIONS requires LOCK_TASK_FEATURE_HOME");
                }
                String appList = kioskProfile.getKioskPackageNames();
                if (appList != null) {
                    kioskAllowedAppList.addAll(Arrays.asList(appList.split(Constants.COMMA_SYMBOL)));
                    kioskAllowedAppList.add("io.entgra.iot.agent");
                    setLockTaskPackages(kioskAllowedAppList);
                }
                setLockTaskFeatures(flags);
                startLockTask();
            } else {
                flags.clear();
                flags.add(DevicePolicyManager.LOCK_TASK_FEATURE_NONE);
                setLockTaskPackages(kioskAllowedAppList);
                setLockTaskFeatures(flags);
            }
        }
    }

    public void enableSettingsMenu() {
        btnKioskSettings.setVisibility(View.VISIBLE);
        if (kioskProfile.getDeviceGlobalConfigurations() != null) {
            if (kioskProfile.getDeviceGlobalConfigurations().getIsPowerOffEnabled()) {
//                Disabled due to only capable with system app privileges
//                powerButton.setVisibility(View.VISIBLE);
            }
            if (kioskProfile.getDeviceGlobalConfigurations().getIsRebootEnabled()) {
                rebootButton.setVisibility(View.VISIBLE);
            }
            if (kioskProfile.getDeviceGlobalConfigurations().getIsWiFiEnabled()) {
                wifiButton.setVisibility(View.VISIBLE);
            }
            if (kioskProfile.getDeviceGlobalConfigurations().getIsMobileDataEnabled()) {
                dataButton.setVisibility(View.VISIBLE);
            }
        }
    }

    /**
     * Provision single mode app for Kiosk user based on Kiosk Profile policy.
     */
    @RequiresApi(api = Build.VERSION_CODES.LOLLIPOP)
    private void provisionSingleModeApp() {
        if (kioskProfile.getDeviceGlobalConfigurations() != null) {
            if (kioskProfile.getDeviceGlobalConfigurations().getIsSingleModeApp()) {
                String singleModeApp = kioskProfile.getDeviceGlobalConfigurations()
                        .getSingleModeApp();
                if (!TextUtils.isEmpty(singleModeApp)) {
                    singleModeApplication = singleModeApp;
                    if (!CommonUtils.isValidJson(singleModeApp)) {
                        Set<String> singleModeApps = new HashSet<>();
                        singleModeApps.add(Constants.AGENT_PACKAGE);
                        singleModeApps.add(singleModeApp);
                        setLockTaskPackages(singleModeApps);
                    } else {
                        String appUrl = null;
                        try {
                            JSONObject webClipData = new JSONObject(singleModeApp);
                            appUrl = webClipData.getString(Constants.COSUProfilePolicy.IDENTITY);
                        } catch (JSONException e) {
                            Log.e(TAG, "Package: " + singleModeApp + " is not a web clip");
                        }
                        if (!TextUtils.isEmpty(appUrl)) {
                            BrowserProperties browserProperties = kioskProfile
                                    .getEffectiveBrowserProperties(appUrl);
                            if (browserProperties == null) {
                                browserProperties = BrowserProperties.getDefaultBrowserProperties();
                            }
                            browserProperties.setPrimaryURL(appUrl);
                            browserProperties.setLockedToBrowser(true);
                            Intent intent = new Intent(this, SecureBrowserActivity.class);
                            intent.putExtra(Constants.KIOSK.KIOSK_BROWSER_DATA, browserProperties);
                            intent.putExtra(Constants.KIOSK.KIOSK_BROWSER_IDLE_MEDIA_DATA, kioskProfile);
                            startActivity(intent);
                        }
                    }
                }
            } else {
                startLockTask();
                Preference.putBoolean(getApplicationContext(), Constants.PreferenceCOSUProfile.LOCK_TASK_REMOVED, false);
            }
        }
    }

    /**
     * Provision kiosk multi users based on Kiosk Profile policy.
     */
    @RequiresApi(api = Build.VERSION_CODES.LOLLIPOP)
    private void provisionKioskMultiUser() {
        if (kioskProfile != null) {
            if (isKioskMultiUserEnabled()) {
                kioskUserAppConfigurationList = kioskProfile.getUserAppConfigurations();
                if (isKioskMultiUserEnabled() && kioskUserAppConfigurationList != null) {
                    for (UserAppConfigurations userAppConfiguration : kioskUserAppConfigurationList) {
                        if (Constants.COSUProfilePolicy.PRIMARY_USER
                                .equals(userAppConfiguration.getUsername())) {
                            Set<String> appList = new HashSet<>(userAppConfiguration
                                    .getVisibleAppList());
                            Set<String> webClipApps = new HashSet<>();
                            for (String app : appList) {
                                if (CommonUtils.isValidJson(app)) {
                                    webClipApps.add(app);
                                } else {
                                    int separatorIndex = app.lastIndexOf(Constants.COLON);
                                    if (separatorIndex == -1) {
                                        if (CommonUtils.isAppInstalled(this, app)) {
                                            primaryUserApps.add(app);
                                        }
                                    } else {
                                        String packageName = app.substring(0, separatorIndex);
                                        if (CommonUtils.isAppInstalled(this, packageName)) {
                                            primaryUserApps.add(packageName);
                                        }
                                    }
                                }
                            }
                            primaryUserApps.add(Constants.AGENT_PACKAGE);
                            setLockTaskPackages(primaryUserApps);
                            if (!webClipApps.isEmpty()) {
                                primaryUserApps.addAll(webClipApps);
                            }
                            break;
                        }
                    }
                }
                updateKioskMultiUserMap();
                btnKioskMultiUserSignIn.setVisibility(View.VISIBLE);
            }
        }
    }

    /**
     * Check if kiosk device info is enabled through Kiosk Profile.
     */
    private void provisionNetworkData() {
        if (kioskProfile != null) {
            if (kioskProfile.getDeviceGlobalConfigurations() != null) {
                if (kioskProfile.getDeviceGlobalConfigurations().getIsAvailableDeviceInfo()) {
                    btnKioskDeviceInfo.setVisibility(View.VISIBLE);
                } else {
                    btnKioskDeviceInfo.setVisibility(View.GONE);
                }
            }
        }
    }

    @RequiresApi(api = Build.VERSION_CODES.N)
    private void launchSettingsPopUp() {

        int width = (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 300, getResources().getDisplayMetrics());
        int height = (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 300, getResources().getDisplayMetrics());

        PopupWindow popupWindow = new PopupWindow(popupView, width, height, true);
        View parentLayout = findViewById(R.id.activityKiosk);
        popupWindow.showAtLocation(parentLayout, Gravity.CENTER, 0, 0);

        closeButton.setOnClickListener(close -> popupWindow.dismiss());
        wifiButton.setOnClickListener(v2 -> {
            Log.i(TAG, "Launching WiFi settings");
            Intent intentWiFi = new Intent(Settings.ACTION_WIFI_SETTINGS);
            startActivity(intentWiFi);
        });
        rebootButton.setOnClickListener(v2 -> {
            DevicePolicyManager devicePolicyManager = (DevicePolicyManager)
                    getSystemService(DEVICE_POLICY_SERVICE);
            if (devicePolicyManager != null) {
                devicePolicyManager.reboot(AgentDeviceAdminReceiver.getComponentName(KioskActivity.this));
            }
        });
        powerButton.setOnClickListener(v2 -> {
            DevicePolicyManager devicePolicyManager = (DevicePolicyManager)
                    getSystemService(DEVICE_POLICY_SERVICE);
            if (devicePolicyManager != null) {
                devicePolicyManager.reboot(AgentDeviceAdminReceiver.getComponentName(KioskActivity.this));
            }
        });
        dataButton.setOnClickListener(v2 -> {
            Log.i(TAG, "Launching WiFi settings");
            Intent intentData = new Intent();
            intentData.setAction(Settings.ACTION_DATA_ROAMING_SETTINGS);
            intentData.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intentData);
        });
    }

    /**
     * Check if kiosk multi user is enabled through Kiosk Profile.
     *
     * @return boolean if kiosk multi user enabled or not
     */
    private boolean isKioskMultiUserEnabled() {
        if (kioskProfile != null) {
            if (kioskProfile.getDeviceGlobalConfigurations() != null) {
                return kioskProfile.getDeviceGlobalConfigurations().getIsMultiUserDevice();
            }
        }
        return false;
    }

    /**
     * Update kiosk multi user map which contains multi users username against access token.
     */
    private void updateKioskMultiUserMap() {
        if (kioskUserAppConfigurationList != null) {
            String tenantDomainName = "carbon.super";
            if (kioskProfile.getDeviceGlobalConfigurations() != null) {
                if (!TextUtils.isEmpty(kioskProfile.getDeviceGlobalConfigurations()
                        .getTenantDomainName())) {
                    tenantDomainName = kioskProfile.getDeviceGlobalConfigurations()
                            .getTenantDomainName();
                }
            }
            Map<String, String> userAccessTokenMap = Preference.getStringMap(this,
                    Constants.PreferenceCOSUProfile.KIOSK_MULTI_USER_ACCESS_TOKENS);
            if (userAccessTokenMap != null && !userAccessTokenMap.isEmpty()) {
                for (String key : userAccessTokenMap.keySet()) {
                    boolean isUserAvailable = false;
                    for (UserAppConfigurations userAppConfiguration :
                            kioskUserAppConfigurationList) {
                        if (key.equals(tenantDomainName + userAppConfiguration.getUsername())) {
                            isUserAvailable = true;
                            break;
                        }
                    }
                    if (!isUserAvailable) {
                        userAccessTokenMap.remove(key);
                    }
                }
                Preference.putStringMap(this, Constants.PreferenceCOSUProfile.KIOSK_MULTI_USER_ACCESS_TOKENS,
                        userAccessTokenMap);
            }
        }
    }

    private final DialogInterface.OnClickListener enableAccessibilityServiceClickListener = (dialog, which) -> {
        // This is to enable accessibility service for remote touch inputs
        Intent intent = new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS);
        startActivity(intent);
    };

    private final DialogInterface.OnClickListener manageKeyboard = (dialog, which) -> {
        // This is to enable accessibility service for remote touch inputs
        Toast.makeText(
                KioskActivity.this,
                "Please turn on Entgra Remote Keyboard to use the custom keyboard",
                Toast.LENGTH_LONG).show();
        Intent intent = new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS);
        startActivityForResult(intent, Constants.IME_REQUEST_CODE);
    };
}
