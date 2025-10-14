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

import android.accounts.Account;
import android.accounts.AccountManager;
import android.accounts.OnAccountsUpdateListener;
import android.annotation.SuppressLint;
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
import android.graphics.Color;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkRequest;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.PowerManager;
import android.os.RemoteException;
import android.util.Log;
import android.widget.Toast;

import androidx.annotation.RequiresApi;
import androidx.core.app.NotificationCompat;

import org.wso2.iot.agent.AgentLogSender;
import org.wso2.iot.agent.AndroidAgentException;
import org.wso2.iot.agent.BuildConfig;
import org.wso2.iot.agent.IAgentServiceInterface;
import org.wso2.iot.agent.R;
import org.wso2.iot.agent.activities.FirewallStatusActivity;
import org.wso2.iot.agent.activities.KioskActivity;
import org.wso2.iot.agent.activities.RestrictionLock;
import org.wso2.iot.agent.activities.SplashActivity;
import org.wso2.iot.agent.beans.AccountRestriction;
import org.wso2.iot.agent.beans.Operation;
import org.wso2.iot.agent.events.listeners.ApplicationUpdatesReceiver;
import org.wso2.iot.agent.file.secure.folder.FileMonitorService;
import org.wso2.iot.agent.services.location.LocationService;
import org.wso2.iot.agent.services.location.impl.OpenStreetMapService;
import org.wso2.iot.agent.services.operation.util.AlternateAppInstaller;
import org.wso2.iot.agent.utils.AppManagementRequestUtil;
import org.wso2.iot.agent.utils.CommonUtils;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;

import static android.os.UserManager.DISALLOW_SAFE_BOOT;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * With limitations introduced in Android O, it is mandatory to run a foreground service to
 * schedule polling and keep alive required services. As we are compiling against API 28+, this
 * service will required to run on older devices as well.
 */
public class AgentForegroundService extends Service {

    private static final String TAG = AgentForegroundService.class.getSimpleName();
    private static final int SERVICE_ID = 1;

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
    private PowerManager.WakeLock wakeLock;
    private FirewallStatusReciever firewallStatusReciever;
    private SimChangeListener simChangeListener;
    private ApplicationUpdatesReceiver applicationStateReceiver;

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
                AgentLogSender.log(AgentForegroundService.this, "onServiceConnected");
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
            //stopAgentService();
        }
    };

    private final Runnable syncMessages = new Runnable() {
        @Override
        public void run() {
            if (!isServiceRunning) {
                Log.e(TAG, "service is not running");
                return;
            }
            if (CommonUtils.isNetworkAvailable(AgentForegroundService.this)) {
                Log.e(TAG, "Syncing service started");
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
            Log.e(TAG, "End of sync message thread with frequency: " + interval);
            mHandler.postDelayed(this, interval);
        }
    };

    public void requestImmediateSync() {
        Log.i(TAG, "requestImmediateSync start");
        if (mHandler != null) {
            if (Constants.NOTIFIER_FCM.equals(Preference.getString(this,
                    Constants.PreferenceFlag.NOTIFIER_TYPE))) {
                if (wakeLock == null || !wakeLock.isHeld()) {
                    PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
                    wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, TAG);
                    wakeLock.acquire();
                }
            }
            isServiceRunning = false;
            mHandler.removeCallbacks(syncMessages);
            isServiceRunning = true;
            mHandler.postDelayed(syncMessages, 5000);
        } else {
            Log.e(TAG, "mHandler is null");
        }
    }

    public void endSync() {
        if (Constants.NOTIFIER_FCM.equals(Preference.getString(this,
                Constants.PreferenceFlag.NOTIFIER_TYPE))) {
            String appInstallLastStatus = Preference.getString(this,
                    Constants.PreferenceFlag.APP_INSTALLATION_LAST_STATUS);
            Log.i(TAG, "App Install Last Status: " + appInstallLastStatus);
            if (!Constants.AppState.DOWNLOAD_STARTED.equals(appInstallLastStatus)
                    && !Constants.AppState.DOWNLOAD_RETRY.equals(appInstallLastStatus)) {
                releaseWakeLock();
            }
        }
    }

    @SuppressLint("MissingPermission")
    public void registerNetworkCallbackMethod() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            String authorizedSSID = Preference.getString(AgentForegroundService.this,
                    Constants.PreferenceFlag.AUTHORIZED_SSID);

            NetworkRequest.Builder builder = new NetworkRequest.Builder();
            builder.addTransportType(NetworkCapabilities.TRANSPORT_WIFI);
            builder.addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
            NetworkRequest networkRequest = builder.build();

            ConnectivityManager connectivityManager = (ConnectivityManager) this.getSystemService(Context.CONNECTIVITY_SERVICE);
            connectivityManager.registerNetworkCallback(networkRequest,
                new ConnectivityManager.NetworkCallback() {
                    @Override
                    public void onAvailable(Network network) {
                        Log.i(TAG, "connected network");
                        if (authorizedSSID != null) {
                            String authorizedSSID = Preference.getString(AgentForegroundService.this,
                                            Constants.PreferenceFlag.AUTHORIZED_SSID);
                            if (authorizedSSID != null) {
                                WifiManager wifiManager = (WifiManager) getApplicationContext().
                                        getSystemService(Context.WIFI_SERVICE);
                                if (wifiManager != null) {
                                    String connectedSSID = wifiManager.getConnectionInfo().getSSID();
                                    String authorizedSSIDToCompare = "\"" + authorizedSSID + "\"";
                                    if (!authorizedSSIDToCompare.equals(connectedSSID)) {
                                        //to restrict the other unauthorized wifi networks
                                        wifiManager.disconnect();
                                        Toast.makeText(getApplicationContext(),
                                                "Disconnected! Please connect with \"" + authorizedSSID + "\"",
                                                Toast.LENGTH_SHORT).show();
                                        Log.i(TAG, "Disconnected from the " + connectedSSID + "  wifi network");
                                    } else {
                                        Log.i(TAG, "Connected to the " + authorizedSSID + " wifi network");
                                    }
                                }
                            }
                        }
                    }
                }
            );
        }
        Log.e(TAG, "This feature support only for LOLLIPOP and above versions");
    }

    public void registerMobileNetworkCallbackMethod() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            NetworkRequest.Builder builder = new NetworkRequest.Builder();
            builder.addTransportType(NetworkCapabilities.TRANSPORT_WIFI);
            builder.addTransportType(NetworkCapabilities.TRANSPORT_CELLULAR);
            builder.addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
            NetworkRequest networkRequest = builder.build();

            ConnectivityManager connectivityManager = (ConnectivityManager) this.getSystemService(Context.CONNECTIVITY_SERVICE);
            connectivityManager.registerNetworkCallback(networkRequest,new ConnectivityManager.NetworkCallback() {
            @Override
            public void onAvailable(Network network) {
                super.onAvailable(network);
                Log.i(TAG, "Mobile data connection available");
            }
            @Override
            public void onLost(Network network) {
                super.onLost(network);
                if (!Preference.getBoolean(getApplicationContext(), Constants.IS_RESTRICTION_LOCK_ENABLED)
                        && !CommonUtils.isMobileDataEnabled(getApplicationContext())
                        && !CommonUtils.isMobileSettingEnabled(getApplicationContext())
                        && !CommonUtils.isAirplaneModeOn(getApplicationContext())
                        && !CommonUtils.isNetworkAvailable(getApplicationContext())
                        && Preference.getBoolean(getApplicationContext(),
                        Constants.PreferenceFlag.DISALLOW_TURN_OFF_MOBILE_DATA) && CommonUtils
                        .isSimAvailable(getApplicationContext())) {
                    Log.d(TAG, "mobile data lock enabled");
                    Toast.makeText(getApplicationContext(), R.string.toast_message_turn_on_mobile_data,
                            Toast.LENGTH_LONG).show();
                    Preference.upsertStringSet(getApplicationContext(), Constants.PreferenceFlag.DEVICE_LOCK_RESTRICTION_SET,
                            Constants.Operation.DISALLOW_DISABLE_MOBILE_DATA);
                    Preference.putInt(getApplicationContext(), Constants.PreferenceFlag.DEVICE_LOCK_TIME,
                            30000);
                    enableDeviceLock(Constants.Operation.DISALLOW_DISABLE_MOBILE_DATA);
                } else {
                    Intent changeLockTask = new Intent(Constants.PreferenceCOSUProfile.RESTRICTION_LOCK_UPDATE);
                    getApplicationContext().sendBroadcast(changeLockTask);
                }
            }});
        }
    }

        public void unregisterNetworkCallbackMethod() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            String authorizedSSID = Preference.getString(AgentForegroundService.this,
                    Constants.PreferenceFlag.AUTHORIZED_SSID);
            if (authorizedSSID != null && connectivityManager != null) {
                connectivityManager.unregisterNetworkCallback(networkCallback);
                Log.i(TAG, "Unregister the network callback");
            }
        }
    }

    public void registerOnAccountsUpdateListenerMethod() {
        AccountManager am = AccountManager.get(getApplicationContext());
        am.addOnAccountsUpdatedListener(onAccountsUpdateListener, null, false);
        Log.i(TAG, "Register the OnAccountsUpdateListener");
    }

    public void unregisterOnAccountsUpdateListenerMethod() {
        AccountManager accountManager = AccountManager.get(this);
        accountManager.removeOnAccountsUpdatedListener(onAccountsUpdateListener);
        Log.i(TAG, "Unregister the OnAccountsUpdateListener");
    }

    private final OnAccountsUpdateListener onAccountsUpdateListener = new OnAccountsUpdateListener() {
        @Override
        public void onAccountsUpdated(Account[] accounts) {
            String accResData = Preference
                    .getString(getApplicationContext(), Constants.PreferenceFlag.ACCOUNT_RESTRICTION_PAYLOAD);
            if (accResData != null){// check there is active account restriction policy
                // create operation from APPLIED_POLICY
                String payload = Preference.getString(getApplicationContext(), Constants.PreferenceFlag.APPLIED_POLICY);
                ObjectMapper mapper = new ObjectMapper();
                mapper.configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
                mapper.configure(SerializationFeature.FAIL_ON_EMPTY_BEANS, false);
                if (payload != null) {
                    //Operation operation = payload;
                    List<Operation> operations = null;
                    try {
                        operations = mapper.readValue(payload, mapper.getTypeFactory().constructCollectionType(List.class, Operation.class));
                    } catch (JsonProcessingException e) {
                        Log.e(TAG, "Error occurred while parsing stream", e);
                    }
                    for (org.wso2.iot.agent.beans.Operation op : operations) {
                        // get related operation only
                        if (Constants.Operation.ACCOUNT_RESTRICTION.equals(op.getCode())){
                            AccountRestriction accountRestriction = null;
                            try {
                                accountRestriction = CommonUtils.getAccountRestrictedConditionList(getApplicationContext(), op, null, null);
                                Context context = getApplicationContext();
                                if (CommonUtils.isDeviceOrProfileOwner(context)) {
                                    List<Account> a = accountRestriction.getDisallowAccountList();
                                    if (accountRestriction.getDisallowAccountList() != null)
                                        CommonUtils.removeAccounts(context, accountRestriction.getDisallowAccountList());
                                } else {
                                    Log.e(TAG, "This device ownership type not supported for remove accounts of policy.");
                                }
                            } catch (AndroidAgentException e) {
                                Log.e(TAG, "Exception when get ACCOUNT_RESTRICTION_CONDITIONS data", e);
                            }
                        }
                    }
                } else {
                    Log.e(TAG, "Exception when get APPLIED_POLICY data");
                }
            } else {
                Log.e(TAG, "No active ACCOUNT_RESTRICTION_CONDITIONS data in Preference");
            }
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();

        Log.i(TAG, "Creating agent foreground service");
        AgentLogSender.log(this, "on create");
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
                .setPriority(NotificationCompat.PRIORITY_MAX);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            notificationBuilder.setCategory(Notification.CATEGORY_SERVICE);
        }
        Notification notification = notificationBuilder.build();
        startForeground(SERVICE_ID, notification);

        //DO NOT ADD ANYTHING ABOVE THIS AS ANY DELAY TO CALL startForeground CAN CAUSE ANR

        PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, TAG);
        wakeLock.acquire();

        // Before the message syncing start, check if this service start up is happening as a
        // result of an agent upgrade
        int storedAgentVersion = Preference
                .getInt(this, Constants.PreferenceFlag.IS_AGENT_UPGRADING);
        if (storedAgentVersion != 0 &&  BuildConfig.VERSION_CODE > storedAgentVersion) {
            Preference.removePreference(this, Constants.PreferenceFlag.IS_AGENT_UPGRADING);
            Preference.putLong(this, Constants.PreferenceFlag.INSTALLATION_INITIATED_AT, 0);
            AppManagementRequestUtil.completeInstallation(this);
        }

        //register the network callback to force connect to authorized wifi network connection
        registerNetworkCallbackMethod();
        mHandler = new Handler();

        // Registering the broadcast reliever for firewall VPN shutdown by user
        IntentFilter intentFilter = new IntentFilter(Constants.FIREWALL.FIREWALL_RESTART_BROADCAST);
        firewallStatusReciever = new FirewallStatusReciever();
        registerReceiver(firewallStatusReciever, intentFilter);

        if (!(CommonUtils.isProfileOwner(this) && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q)) {
            // Registering the broadcast reliever for device SIM change done by user
            simChangeListener = new SimChangeListener(this);
            IntentFilter intentFilterSim = new IntentFilter();
            intentFilterSim.addAction(Constants.PUBLIC_SIM_CHANGE_ACTION);
            registerReceiver(simChangeListener, intentFilterSim);
        }

        // Register the implicit broadcast
        applicationStateReceiver = new ApplicationUpdatesReceiver();
        IntentFilter appChangeIntentFilter = new IntentFilter();
        appChangeIntentFilter.addDataScheme("package");
        appChangeIntentFilter.addAction(Constants.PACKAGE_ADDED_ACTION);
        appChangeIntentFilter.addAction(Constants.PACKAGE_REMOVED_ACTION);
        appChangeIntentFilter.addAction(Constants.PACKAGE_REPLACED_ACTION);
        appChangeIntentFilter.addAction(Constants.PACKAGE_DATA_CLEARED_ACTION);

        registerReceiver(applicationStateReceiver, appChangeIntentFilter);

        if (Preference.getBoolean(this,Constants.PreferenceFlag.FIREWALL_SERVICE_ENABLED)) {
            scheduleAppUsageAlarm();
        }

        // Ignore any previous downloads and restart the queue
        Preference.removePreference(this, Constants
                .PreferenceFlag.APP_ALTERNATE_INSTALL_OPERATION);
        AlternateAppInstaller.updateQueueOnAgentRestart(getApplicationContext());
        AlternateAppInstaller.restartQueue(getApplicationContext());
        if (Preference.getStringSet(this, Constants.PreferenceFlag.DEFAULT_APP_LIST_STORED) == null) {
            List<String> allInstalledAppsAtEnrollment = CommonUtils.getInstalledAppPackages(this);
            Set<String> allApps = new HashSet<>(allInstalledAppsAtEnrollment);
            Preference.putStringSet(this, Constants.PreferenceFlag.DEFAULT_APP_LIST_STORED, allApps);
        }
        CommonUtils.startSCEP(this);
    }

    private void scheduleAppUsageAlarm() {
        Intent intent = new Intent(this, AppUsageAlarmService.class);
        intent.setAction(Constants.PreferenceFlag.REGISTER_KEY);
        PendingIntent pendingIntent;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            pendingIntent = PendingIntent.getService(this, 0, intent,
                    PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        } else {
            pendingIntent = PendingIntent.getService(this, 0, intent,
                    PendingIntent.FLAG_UPDATE_CURRENT);
        }
        AlarmManager alarmManager = (AlarmManager) this.getSystemService(Context.ALARM_SERVICE);
        alarmManager.setInexactRepeating(AlarmManager.RTC_WAKEUP, System.currentTimeMillis(), 1000 * 60 * 2, pendingIntent);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        super.onStartCommand(intent, flags, startId);

        Log.i(TAG, "Starting service with ID: " + startId);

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
                case Constants.Operation.MOBILE_NETWORK_REGISTER_ACTION:
                    registerMobileNetworkCallbackMethod();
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
                case Constants.NOTIFY_APP_CHANGE:
                    if (syncMessages != null) {
                        requestImmediateSync();
                    }
                    break;
                case Constants.PreferenceFlag.ACCOUNT_UPDATE_LISTENER_REGISTER_ACTION:
                    registerOnAccountsUpdateListenerMethod();
                    break;
                case Constants.PreferenceFlag.ACCOUNT_UPDATE_LISTENER_UNREGISTER_ACTION:
                    unregisterOnAccountsUpdateListenerMethod();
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

        if (CommonUtils.isServiceNotRunning(this, FileMonitorService.class)) {
            Intent serviceIntent = new Intent(this, FileMonitorService.class);
            startService(serviceIntent);
        }

        if (CommonUtils.isServiceNotRunning(this, OptimizedLocationService.class) && Preference
                .hasPreferenceKey(this, Constants.IS_CONTINUOUS_LOCATION_ENABLED) && Preference
                .getBoolean(this, Constants.IS_CONTINUOUS_LOCATION_ENABLED)) {
            Intent locationServiceIntent = new Intent(this, OptimizedLocationService.class);
            startService(locationServiceIntent);
        }

        isServiceRunning = true;
        mHandler.post(syncMessages);
        return START_STICKY;
    }

    @Override
    public IBinder onBind(Intent intent) {
        return new IAgentServiceInterface.Stub() {
            @Override
            public void requestImmediateSync() throws RemoteException {
                AgentForegroundService.this.requestImmediateSync();
            }

            @Override
            public void stopAgentService() throws RemoteException {
                AgentForegroundService.this.stopAgentService();
            }

            @Override
            public void endSync() throws RemoteException {
                AgentForegroundService.this.endSync();
            }
        };
    }

    @Override
    public void onDestroy() {
        releaseWakeLock();
        if (applicationStateReceiver != null) {
            unregisterReceiver(applicationStateReceiver);
            applicationStateReceiver = null;
        }
        if (firewallStatusReciever != null) {
            unregisterReceiver(firewallStatusReciever);
            firewallStatusReciever = null;
        }
        if (simChangeListener != null) {
            unregisterReceiver(simChangeListener);
            simChangeListener = null;
        }
        if (isServiceRunning) {
            stopAgentService();
        }
        super.onDestroy();
        Log.i(TAG, "Destroyed agent background service");
        //unregister the network callback
        unregisterNetworkCallbackMethod();
    }

    private void releaseWakeLock() {
        if (wakeLock != null) {
            Log.i(TAG, "Wake lock released");
            wakeLock.release();
            wakeLock = null;
        }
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

        if (!CommonUtils.isServiceNotRunning(this, GestureDispatchService.class)) {
            Intent serviceIntent = new Intent(this, GestureDispatchService.class);
            stopService(serviceIntent);
        }
        if (!CommonUtils.isServiceNotRunning(this, OpenStreetMapService.class)) {
            Intent serviceIntent = new Intent(this, OpenStreetMapService.class);
            stopService(serviceIntent);
        }
        stopSelf();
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
        Intent lockIntent = new Intent(getApplicationContext(), RestrictionLock.class);
        lockIntent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP |
                Intent.FLAG_ACTIVITY_CLEAR_TASK |
                Intent.FLAG_ACTIVITY_NEW_TASK);
        lockIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        getApplicationContext().startActivity(lockIntent);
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
