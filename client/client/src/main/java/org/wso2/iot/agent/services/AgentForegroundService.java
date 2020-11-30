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

package org.wso2.iot.agent.services;

import android.Manifest;
import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.app.admin.DevicePolicyManager;
import android.bluetooth.BluetoothDevice;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.ServiceConnection;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkRequest;
import android.net.wifi.WifiConfiguration;
import android.net.wifi.WifiManager;
import android.os.Binder;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.RemoteException;
import android.provider.Settings;
import android.util.Log;
import android.widget.Toast;

import androidx.annotation.RequiresApi;
import androidx.core.app.ActivityCompat;
import androidx.core.app.NotificationCompat;

import org.wso2.iot.agent.R;
import org.wso2.iot.agent.activities.FirewallStatusActivity;
import org.wso2.iot.agent.activities.KioskActivity;
import org.wso2.iot.agent.activities.LockActivity;
import org.wso2.iot.agent.activities.RingActivity;
import org.wso2.iot.agent.activities.SplashActivity;
import org.wso2.iot.agent.services.location.LocationService;
import org.wso2.iot.agent.services.operation.OperationManager;
import org.wso2.iot.agent.services.operation.OperationManagerFactory;
import org.wso2.iot.agent.utils.CommonUtils;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;

import java.util.List;

import static android.os.UserManager.DISALLOW_SAFE_BOOT;

/**
 * With limitations introduced in Android O, it is mandatory to run a foreground service to
 * schedule polling and keep alive required services. As we are compiling against API 28+, this
 * service will required to run on older devices as well.
 */
public class AgentForegroundService extends Service {

    private static final String TAG = AgentForegroundService.class.getSimpleName();
    private static final int SERVICE_ID = 1;

    private final IBinder mBinder = new AgentForegroundService.LocalBinder();
    private volatile boolean isServiceRunning = false;
    private boolean enrollmentServiceBound = false;
    private boolean unenrollmentServiceBound = false;
    private Handler mHandler;
    private Intent syncServiceIntent;
    private String accessToken = null;
    private ConnectivityManager.NetworkCallback networkCallback;
    private ConnectivityManager connectivityManager;
    private DeviceTimeChangeReceiver deviceTimeChangeReceiver;
    private BluetoothStatusReceiver bluetoothStatusReceiver;

    private final ServiceConnection mEnrollmentServiceBind = new ServiceConnection() {
        @Override
        public void onServiceDisconnected(ComponentName name) {
            enrollmentServiceBound = false;
        }

        @Override
        public void onServiceConnected(ComponentName name, IBinder service) {
            EnrollmentService.LocalBinder localBinder = (EnrollmentService.LocalBinder) service;
            EnrollmentService enrollmentService = localBinder.getService();
            enrollmentServiceBound = true;
            try {
                enrollmentService.startEnrollment(CommonUtils.getServerURL(AgentForegroundService.this), accessToken);
            } catch (RemoteException e) {
                Log.e(TAG, "Exception when starting enrollment", e);
            }
            stopAgentService();
        }
    };

    private final ServiceConnection mUnenrollmentServiceBind = new ServiceConnection() {

        @Override
        public void onServiceDisconnected(ComponentName name) {
            unenrollmentServiceBound = false;
        }

        @Override
        public void onServiceConnected(ComponentName name, IBinder service) {
            EnrollmentService.LocalBinder localBinder = (EnrollmentService.LocalBinder) service;
            EnrollmentService enrollmentService = localBinder.getService();
            unenrollmentServiceBound = true;
            enrollmentService.startUnenrollment();
            stopAgentService();
        }
    };

    private final Runnable syncMessages = new Runnable() {
        @Override
        public void run() {
            if (!isServiceRunning) {
                return;
            }
            if (CommonUtils.isNetworkAvailable(AgentForegroundService.this)) {
                startService(syncServiceIntent);
            } else {
                Log.w(TAG, "Ignoring polling attempt as network unavailable");
            }
            int interval;
            String notifierType = Preference.getString(AgentForegroundService.this,
                    Constants.PreferenceFlag.NOTIFIER_TYPE);
            if (notifierType == null) {
                notifierType = Constants.NOTIFIER_LOCAL;
            }
            if (Constants.NOTIFIER_LOCAL.equals(notifierType) ||
                    Preference.getString(AgentForegroundService.this, Constants.FCM_REG_ID) == null) {
                interval = Preference.getInt(AgentForegroundService.this,
                        Constants.PreferenceFlag.SHARED_PREF_FREQUENCY);
                if (interval <= 0) {
                    interval = Constants.DEFAULT_INTERVAL;
                }
            } else if (Constants.FCM_FALLBACK_PULL_ENABLED) {
                interval = Constants.DEFAULT_FCM_INTERVAL;
            }
            mHandler.postDelayed(this, interval);
        }
    };

    public void registerNetworkCallbackMethod() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            String authorizedSSID = Preference.getString(AgentForegroundService.this,
                    Constants.PreferenceFlag.AUTHORIZED_SSID);
            connectivityManager = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
            NetworkRequest networkRequest = new NetworkRequest.Builder().build();
            networkCallback = new ConnectivityManager.NetworkCallback() {
                @Override
                public void onAvailable(Network network) {
                    if (authorizedSSID != null) {
                        String authorizedSSID = Preference
                                .getString(AgentForegroundService.this, Constants.PreferenceFlag.AUTHORIZED_SSID);
                        if (authorizedSSID != null) {
                            WifiManager wifiManager = (WifiManager) getApplicationContext().
                                    getSystemService(Context.WIFI_SERVICE);
                            if (wifiManager != null) {
                                String connectedSSID = wifiManager.getConnectionInfo().getSSID();
                                String authorizedSSIDToCompare = "\"" + authorizedSSID + "\"";
                                if (!authorizedSSIDToCompare.equals(connectedSSID)) {
                                    WifiConfiguration conf = new WifiConfiguration();
                                    conf.SSID = "\"" + authorizedSSID + "\"";   // Please note the
                                    if (Preference.hasPreferenceKey(getApplicationContext(),
                                            Constants.PreferenceFlag.WIFI_PASSWORD)) {
                                        String networkPass = Preference.getString(getApplicationContext(),
                                                Constants.PreferenceFlag.WIFI_PASSWORD);
                                        conf.preSharedKey = "\"" + networkPass + "\"";
                                    }
                                    wifiManager.addNetwork(conf);
                                    if (ActivityCompat.checkSelfPermission(AgentForegroundService.this,
                                            Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
                                        // TODO: Consider calling
                                        //    ActivityCompat#requestPermissions
                                        // here to request the missing permissions, and then overriding
                                        //   public void onRequestPermissionsResult(int requestCode, String[] permissions,
                                        //                                          int[] grantResults)
                                        // to handle the case where the user grants the permission. See the documentation
                                        // for ActivityCompat#requestPermissions for more details.
                                        return;
                                    }
                                    List<WifiConfiguration> ssidList = wifiManager.getConfiguredNetworks();
                                        for( WifiConfiguration configuration : ssidList ) {
                                            if(configuration.SSID != null && configuration.SSID
                                                    .equals("\"" + authorizedSSID + "\"")) {
                                                wifiManager.disconnect();
                                                wifiManager.enableNetwork(configuration.networkId, true);
                                                wifiManager.reconnect();
                                                Toast.makeText(getApplicationContext(),
                                                        "Connected with \"" + authorizedSSID
                                                                + "\" Other Wi-Fi networks are not allowed by admin",
                                                        Toast.LENGTH_SHORT).show();
                                                break;
                                            }
                                        }
                                    } else {
                                        Log.i(TAG, "Connected to the " + authorizedSSID + " wifi network. ");
                                    }
                                }
                            }
                        }
                        if (!isAirplaneModeOn(getApplicationContext()) && Preference.getBoolean(getApplicationContext(),
                                Constants.PreferenceFlag.DISALLOW_TURN_ON_AIRPLANE_MODE) && Preference
                                .getBoolean(getApplicationContext(), Constants.POLICY_PASSWORD_IS_DEVICE_LOCKED) &&
                                Preference.getString(getApplicationContext(),Constants.PreferenceFlag.DEVICE_LOCK_TYPE).equals
                                        (Constants.Operation.DISALLOW_AIRPLANE_MODE)) {
                            Log.e(TAG,"airplane mode lock disabled");
                            Intent intentLock = new Intent(Constants.PreferenceCOSUProfile.LOCK_TASK_MODE_CHANGE);
                            getApplicationContext().sendBroadcast(intentLock);
                        }
                        else if(isMobileDataEnabled(getApplicationContext()) && Preference.getBoolean(getApplicationContext(),
                                Constants.PreferenceFlag.DISALLOW_TURN_OFF_MOBILE_DATA) && Preference
                                .getBoolean(getApplicationContext(), Constants.POLICY_PASSWORD_IS_DEVICE_LOCKED) &&
                                Preference.getString(getApplicationContext(),Constants.PreferenceFlag.DEVICE_LOCK_TYPE).equals
                                        (Constants.Operation.DISALLOW_DISABLE_MOBILE_DATA)){
                            Log.e(TAG,"mobile data lock disabled"+
                                    Preference.getString(getApplicationContext(),Constants.PreferenceFlag.DEVICE_LOCK_TYPE));
                            Log.e(TAG,"mobile data lock disabled");
                            Intent intentLock = new Intent(Constants.PreferenceCOSUProfile.LOCK_TASK_MODE_CHANGE);
                            getApplicationContext().sendBroadcast(intentLock);
                        }
                    }
                    @Override public void onLost(Network network) {
                        if (authorizedSSID == null && isAirplaneModeOn(getApplicationContext()) && Preference
                                .getBoolean(getApplicationContext(),
                                        Constants.PreferenceFlag.DISALLOW_TURN_ON_AIRPLANE_MODE)) {
                            Log.e(TAG, "airplane mode lock enabled");
                            Toast.makeText(getApplicationContext(), R.string.toast_message_turn_off_airplane_mode,
                                    Toast.LENGTH_LONG).show();
                            Preference.putString(getApplicationContext(), Constants.PreferenceFlag.DEVICE_LOCK_TYPE,
                                    Constants.Operation.DISALLOW_AIRPLANE_MODE);
                            enableDeviceLock(Constants.Operation.DISALLOW_AIRPLANE_MODE);
                        } else if (isMobileDataEnabled(getApplicationContext()) && authorizedSSID == null &&
                                !isAirplaneModeOn(getApplicationContext()) && Preference
                                    .getBoolean(getApplicationContext(),
                                            Constants.PreferenceFlag.DISALLOW_TURN_OFF_MOBILE_DATA) &&
                                !Preference.getBoolean(getApplicationContext(),Constants.PreferenceFlag.LOCATION_LOCK_ENABLED)) {
                                Log.e(TAG, "mobile data lock enabled");
                                Toast.makeText(getApplicationContext(), R.string.toast_message_turn_on_mobile_data,
                                        Toast.LENGTH_LONG).show();
                                Preference.putString(getApplicationContext(), Constants.PreferenceFlag.DEVICE_LOCK_TYPE,
                                        Constants.Operation.DISALLOW_DISABLE_MOBILE_DATA);
                                enableDeviceLock(Constants.Operation.DISALLOW_DISABLE_MOBILE_DATA);
                            }
                        }

                };
                connectivityManager.registerNetworkCallback(networkRequest, networkCallback);
                Log.i(TAG, "Register the network callback");
        }
        Log.e(TAG, "This feature support only for LOLLIPOP and above versions");
    }

    private static boolean isMobileDataEnabled(Context context){
        ConnectivityManager connectivityManager =
                (ConnectivityManager)context.getSystemService(Context.CONNECTIVITY_SERVICE);
        return connectivityManager.isActiveNetworkMetered();
    }

    private static boolean isAirplaneModeOn(Context context) {
        return Settings.System.getInt(context.getContentResolver(), Settings.Global.AIRPLANE_MODE_ON, 0) != 0;
    }

    public void unregisterNetworkCallbackMethod() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            String authorizedSSID = Preference.getString(AgentForegroundService.this,
                    Constants.PreferenceFlag.AUTHORIZED_SSID);
            if (authorizedSSID != null) {
                connectivityManager.unregisterNetworkCallback(networkCallback);
                Log.i(TAG, "Unregister the network callback");
            }
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        //register the network callback to force connect to authorized wifi network connection
        registerNetworkCallbackMethod();
        mHandler = new Handler();

        Log.i(TAG, "Creating agent foreground service");
        syncServiceIntent = new Intent(this, MessageSyncService.class);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel notificationChannel = new NotificationChannel(Constants.NOTIFICATION_CHANNEL_ID,
                    getResources().getString(R.string.app_name), NotificationManager.IMPORTANCE_LOW);
            notificationChannel.setLightColor(Color.BLUE);
            notificationChannel.setLockscreenVisibility(Notification.VISIBILITY_PRIVATE);
            NotificationManager manager = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            manager.createNotificationChannel(notificationChannel);
        }

        NotificationCompat.Builder notificationBuilder = new NotificationCompat.Builder(this,
                Constants.NOTIFICATION_CHANNEL_ID).setOngoing(true)
                .setSmallIcon(R.drawable.ic_notification_logo)
                .setContentTitle(getResources().getString(R.string.app_name))
                .setContentText(getResources().getString(R.string.background_service_message))
                .setPriority(NotificationCompat.PRIORITY_LOW);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            notificationBuilder.setCategory(Notification.CATEGORY_SERVICE);
        }
        Notification notification = notificationBuilder.build();
        startForeground(SERVICE_ID, notification);

        // Registering the broadcast reliever for firewall VPN shutdown by user
        IntentFilter intentFilter = new IntentFilter(Constants.FIREWALL.FIREWALL_RESTART_BROADCAST);
        FirewallStatusReciever firewallStatusReciever = new FirewallStatusReciever();
        registerReceiver(firewallStatusReciever, intentFilter);

        scheduleAppUsageAlarm();
    }

    private void scheduleAppUsageAlarm() {
        Intent intent = new Intent(this, AppUsageAlarmService.class);
        intent.setAction(Constants.PreferenceFlag.REGISTER_KEY);
        PendingIntent pendingIntent = PendingIntent.getService(this, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT);
        AlarmManager alarmManager = (AlarmManager) this.getSystemService(Context.ALARM_SERVICE);
        alarmManager.setInexactRepeating(AlarmManager.RTC_WAKEUP, System.currentTimeMillis(), 1000 * 60 * 2, pendingIntent);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        super.onStartCommand(intent, flags, startId);

        if (Constants.DEBUG_MODE_ENABLED) {
            Log.d(TAG, "Starting service with ID: " + startId);
        }

        if (intent != null && intent.getAction() != null) {
            if (Constants.DEBUG_MODE_ENABLED) {
                Log.d(TAG, " Action: " + intent.getAction());
            }
            Intent enrollmentServiceIntent = new Intent(this, EnrollmentService.class);
            switch (intent.getAction()) {
                case Constants.AGENT_FOREGROUND_STOP_ACTION:
                    stopAgentService();
                    return START_NOT_STICKY;
                case Constants.AGENT_ACTIVATE_ACTION:
                    enrollmentServiceIntent.setAction(Constants.AGENT_ACTIVATE_ACTION);
                    startService(enrollmentServiceIntent);
                    return START_NOT_STICKY;
                case Constants.AGENT_FOREGROUND_START_ENROLLMENT_ACTION:
                    if (intent.hasExtra(Constants.PROVISIONING_TOKEN) && intent
                            .hasExtra(Constants.PROVISIONING_DEFAULT_OWNERSHIP)) {
                        Preference.putString(getApplicationContext(), Constants.PreferenceFlag.SHARED_PREF_REG_TYPE,
                                intent.getStringExtra(Constants.PROVISIONING_DEFAULT_OWNERSHIP));
                        accessToken = intent.getStringExtra(Constants.PROVISIONING_TOKEN);
                        enrollmentServiceIntent.setAction(Constants.INTERNAL_ENROLLMENT_ACTION);
                        startService(enrollmentServiceIntent);
                        bindService(enrollmentServiceIntent, mEnrollmentServiceBind, BIND_AUTO_CREATE);

                        if (Constants.OWNERSHIP_COSU.equals(Preference.getString(this,
                                Constants.PreferenceFlag.SHARED_PREF_REG_TYPE))) {
                            Intent kioskIntent = new Intent(this, KioskActivity.class);
                            kioskIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                            startActivity(kioskIntent);
                        }

                    } else {
                        Intent launchAgentIntent = new Intent(this, SplashActivity.class);
                        launchAgentIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                        startActivity(launchAgentIntent);
                        stopAgentService();
                    }
                    return START_NOT_STICKY;
                case Constants.AGENT_FOREGROUND_START_UNENROLLMENT_ACTION:
                    enrollmentServiceIntent.setAction(Constants.INTERNAL_ENROLLMENT_ACTION);
                    startService(enrollmentServiceIntent);
                    bindService(enrollmentServiceIntent, mUnenrollmentServiceBind, BIND_AUTO_CREATE);
                    return START_NOT_STICKY;
                case Constants.Operation.FORCE_CONNECT_TO_WIFI_REGISTER_ACTION:
                    registerNetworkCallbackMethod();
                    break;
                case Constants.Operation.FORCE_CONNECT_TO_WIFI_UNREGISTER_ACTION:
                    unregisterNetworkCallbackMethod();
                    break;
                case Constants.PreferenceFlag.APP_USAGE_TIME_REGISTER_ACTION:
                    IntentFilter intentFilter = new IntentFilter();
                    intentFilter.addAction(Intent.ACTION_TIMEZONE_CHANGED);
                    intentFilter.addAction(Intent.ACTION_TIME_CHANGED);
                    intentFilter.addAction(Constants.PreferenceFlag.TIME_CHANGE_RECEIVER);
                    deviceTimeChangeReceiver = new DeviceTimeChangeReceiver(this);
                    registerReceiver(deviceTimeChangeReceiver, intentFilter);
                    break;
                case Constants.PreferenceFlag.APP_USAGE_TIME_UNREGISTER_ACTION:
                    if (deviceTimeChangeReceiver != null) {
                        unregisterReceiver(deviceTimeChangeReceiver);
                    }
                    break;
                case Constants.PreferenceFlag.BLUETOOTH_RECEIVER_REGISTER_ACTION:
                    intentFilter = new IntentFilter(BluetoothDevice.ACTION_ACL_CONNECTED);
                    intentFilter.addAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED);
                    bluetoothStatusReceiver = new BluetoothStatusReceiver();
                    registerReceiver(bluetoothStatusReceiver, intentFilter);
                    break;
                case Constants.FIREWALL.FIREWALL_RESTART_SERVICE_CALL:
                    if (!CommonUtils.isConnectedToVPN(this)) {
                        Intent ringInt = new Intent(this, FirewallStatusActivity.class);
                        ringInt.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP |
                                Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS);
                        this.startActivity(ringInt);
                    }
                    break;
                case Constants.PreferenceFlag.BLUETOOTH_RECEIVER_UNREGISTER_ACTION:
                    if (bluetoothStatusReceiver != null) {
                        unregisterReceiver(bluetoothStatusReceiver);
                    }
                    break;
            }
        }

        if (CommonUtils.isServiceNotRunning(this, LocationService.class)) {
            Intent serviceIntent = new Intent(this, LocationService.class);
            startService(serviceIntent);
        }

        if (CommonUtils.isServiceNotRunning(this, NetworkInfoService.class)) {
            Intent serviceIntent = new Intent(this, NetworkInfoService.class);
            startService(serviceIntent);
        }

        if (CommonUtils.isServiceNotRunning(this, NetworkSateInfoService.class)) {
            Intent serviceIntent = new Intent(this, NetworkSateInfoService.class);
            startService(serviceIntent);
        }

        if (CommonUtils.isServiceNotRunning(this, GestureDispatchService.class)) {
            Intent serviceIntent = new Intent(this, GestureDispatchService.class);
            startService(serviceIntent);
        }

        if (CommonUtils.isServiceNotRunning(this, OptimizedLocationService.class) && Preference
                .hasPreferenceKey(this, Constants.IS_CONTINUOUS_LOCATION_ENABLED) && Preference
                .getBoolean(this, Constants.IS_CONTINUOUS_LOCATION_ENABLED)) {
            Intent locationServiceIntent = new Intent(this, OptimizedLocationService.class);
            startService(locationServiceIntent);
        }

        IntentFilter intentFilter = new IntentFilter(Constants.FIREWALL.FIREWALL_RESTART_BROADCAST);
        FirewallStatusReciever firewallStatusReciever = new FirewallStatusReciever();
        registerReceiver(firewallStatusReciever, intentFilter);

        isServiceRunning = true;
        mHandler.post(syncMessages);
        return START_STICKY;
    }

    @Override
    public IBinder onBind(Intent intent) {
        return mBinder;
    }

    @Override
    public void onDestroy() {
        if (isServiceRunning) {
            stopAgentService();
        }
        super.onDestroy();
        Log.i(TAG, "Destroyed agent background service");
        //unregister the network callback
        unregisterNetworkCallbackMethod();
    }

    public void stopAgentService() {
        Log.i(TAG, "Stopping agent background service");
        if (enrollmentServiceBound) {
            unbindService(mEnrollmentServiceBind);
            enrollmentServiceBound = false;
        }
        if (unenrollmentServiceBound) {
            unbindService(mUnenrollmentServiceBind);
            unenrollmentServiceBound = false;
        }
        if (isServiceRunning) {
            isServiceRunning = false;
            stopForeground(true);
        }
        if (mHandler != null) {
            mHandler.removeCallbacks(syncMessages);
        }

        if (!CommonUtils.isServiceNotRunning(this, MessageSyncService.class)) {
            stopService(syncServiceIntent);
        }

        if (!CommonUtils.isServiceNotRunning(this, LocationService.class)) {
            Intent serviceIntent = new Intent(this, LocationService.class);
            stopService(serviceIntent);
        }

        if (!CommonUtils.isServiceNotRunning(this, NetworkInfoService.class)) {
            Intent serviceIntent = new Intent(this, NetworkInfoService.class);
            stopService(serviceIntent);
        }

        if (!CommonUtils.isServiceNotRunning(this, NetworkSateInfoService.class)) {
            Intent serviceIntent = new Intent(this, NetworkSateInfoService.class);
            stopService(serviceIntent);
        }

        if (CommonUtils.isServiceNotRunning(this, GestureDispatchService.class)) {
            Intent serviceIntent = new Intent(this, GestureDispatchService.class);
            stopService(serviceIntent);
        }
        if (CommonUtils.isServiceNotRunning(this, OptimizedLocationService.class) && Preference
                .hasPreferenceKey(this, Constants.IS_CONTINUOUS_LOCATION_ENABLED) && Preference
                .getBoolean(this, Constants.IS_CONTINUOUS_LOCATION_ENABLED)) {
            Intent locationServiceIntent = new Intent(this, OptimizedLocationService.class);
            stopService(locationServiceIntent);
        }
        stopSelf();
    }

    public void requestImmediateSync() {
        if (mHandler != null) {
            isServiceRunning = false;
            mHandler.removeCallbacks(syncMessages);
            isServiceRunning = true;
            mHandler.postDelayed(syncMessages, 5000);
        } else {
            Log.e(TAG, "mHandler is null");
        }
    }

    private void enableDeviceLock(String type){
        DevicePolicyManager devicePolicyManager = (DevicePolicyManager) getApplicationContext()
                .getSystemService(Context.DEVICE_POLICY_SERVICE);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            // Setting Agent App to Lock Task mode
            devicePolicyManager.setLockTaskPackages(AgentDeviceAdminReceiver.getComponentName(getApplicationContext()),
                    new String[] { Constants.AGENT_PACKAGE });

            // Disallowing Safe Boot
            setUserRestriction(devicePolicyManager, LocationUpdateReceiver.getComponentName(getApplicationContext()),
                    DISALLOW_SAFE_BOOT, true);
        }
        Log.w(TAG, "Device Locked");
        Preference.putBoolean(getApplicationContext(), Constants.POLICY_PASSWORD_IS_DEVICE_LOCKED, true);
        Intent lockIntent = new Intent(getApplicationContext(), LockActivity.class);
        lockIntent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP |
                Intent.FLAG_ACTIVITY_CLEAR_TASK |
                Intent.FLAG_ACTIVITY_NEW_TASK);
        lockIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        lockIntent.putExtra(Constants.PreferenceFlag.DEVICE_LOCK_TYPE, type);
        getApplicationContext().startActivity(lockIntent);
    }

    public class LocalBinder extends Binder {
        public AgentForegroundService getService() {
            return AgentForegroundService.this;
        }
    }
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

}
