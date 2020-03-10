/*
 *  Copyright (c) 2019 Entgra (pvt) Ltd. (http://entgra.io) All Rights Reserved.
 *
 *  Entgra (pvt) Ltd. licenses this file to you under the Apache License,
 *  Version 2.0 (the "License"); you may not use this file except
 *  in compliance with the License.
 *  You may obtain a copy of the License at
 *
 *        http://www.apache.org/licenses/LICENSE-2.0
 *
 *  Unless required by applicable law or agreed to in writing,
 *  software distributed under the License is distributed on an
 *  "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 *  KIND, either express or implied. See the License for the
 *  specific language governing permissions and limitations
 *  under the License.
 */

package org.wso2.iot.agent.services;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.graphics.Color;
import android.os.Binder;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.RemoteException;
import android.util.Log;

import androidx.core.app.NotificationCompat;

import org.wso2.iot.agent.R;
import org.wso2.iot.agent.activities.KioskActivity;
import org.wso2.iot.agent.activities.SplashActivity;
import org.wso2.iot.agent.services.location.LocationService;
import org.wso2.iot.agent.utils.CommonUtils;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;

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

    @Override
    public void onCreate() {
        super.onCreate();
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
                .setSmallIcon(R.drawable.ic_stat_entgra_logo)
                .setContentTitle(getResources().getString(R.string.app_name))
                .setContentText(getResources().getString(R.string.background_service_message))
                .setPriority(NotificationCompat.PRIORITY_LOW);
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.LOLLIPOP) {
            notificationBuilder.setCategory(Notification.CATEGORY_SERVICE);
        }
        Notification notification = notificationBuilder.build();
        startForeground(SERVICE_ID, notification);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        super.onStartCommand(intent, flags, startId);

        if (Constants.DEBUG_MODE_ENABLED) {
            Log.d(TAG, "Starting service with ID: " + startId);
        }

        if (intent != null) {
            if (Constants.DEBUG_MODE_ENABLED) {
                Log.d(TAG, " Action: " + intent.getAction());
            }
            if (Constants.AGENT_FOREGROUND_STOP_ACTION.equals(intent.getAction())) {
                stopAgentService();
                return START_NOT_STICKY;
            } else if (Constants.AGENT_FOREGROUND_START_ENROLLMENT_ACTION.equals(intent.getAction())) {
                if (intent.hasExtra(Constants.PROVISIONING_TOKEN)) {
                    accessToken = intent.getStringExtra(Constants.PROVISIONING_TOKEN);
                    Intent enrollmentServiceIntent = new Intent(this, EnrollmentService.class);
                    enrollmentServiceIntent.setAction(Constants.INTERNAL_ENROLLMENT_ACTION);
                    startService(enrollmentServiceIntent);
                    bindService(enrollmentServiceIntent, mEnrollmentServiceBind, BIND_AUTO_CREATE);

                    //noinspection ConstantConditions
                    if (Constants.OWNERSHIP_COSU
                            .equals(Preference.getString(this, Constants.PreferenceFlag.SHARED_DEFAULT_OWNERSHIP))) {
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
            } else if (Constants.AGENT_FOREGROUND_START_UNENROLLMENT_ACTION.equals(intent.getAction())) {
                Intent enrollmentServiceIntent = new Intent(this, EnrollmentService.class);
                enrollmentServiceIntent.setAction(Constants.INTERNAL_ENROLLMENT_ACTION);
                startService(enrollmentServiceIntent);
                bindService(enrollmentServiceIntent, mUnenrollmentServiceBind, BIND_AUTO_CREATE);
                return START_NOT_STICKY;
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

        isServiceRunning = true;
        mHandler = new Handler();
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
        stopSelf();
    }

    public void requestImmediateSync() {
        isServiceRunning = false;
        mHandler.removeCallbacks(syncMessages);
        isServiceRunning = true;
        mHandler.postDelayed(syncMessages, 5000);
    }

    public class LocalBinder extends Binder {
        public AgentForegroundService getService() {
            return AgentForegroundService.this;
        }
    }

}
