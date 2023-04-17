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

package org.wso2.iot.agent;

import android.Manifest;
import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.os.Build;
import android.os.Environment;
import android.util.Log;

import androidx.multidex.MultiDexApplication;

import com.google.firebase.analytics.FirebaseAnalytics;
import com.google.firebase.crashlytics.FirebaseCrashlytics;
import com.jakewharton.threetenabp.AndroidThreeTen;
import com.splunk.mint.Mint;

import org.wso2.iot.agent.services.AgentForegroundService;
import org.wso2.iot.agent.services.AgentStartupReceiver;
import org.wso2.iot.agent.services.EnrollmentService;
import org.wso2.iot.agent.utils.CommonUtils;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;

import java.io.IOException;

public class AgentApplication extends MultiDexApplication {

    // Configs
    private static final int REQUEST_CODE = 0;
    private static final int RELAUNCH_DELAY = 5000;
    private static final String TAG = AgentApplication.class.getSimpleName();

    public AgentApplication() {
        // setup handler for uncaught exception
        Thread.UncaughtExceptionHandler _unCaughtExceptionHandler = (thread, ex) -> {
            if (Constants.AUTO_ENROLLMENT_BACKGROUND_SERVICE_ENABLED) {
                PendingIntent pendingIntent;
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    pendingIntent = PendingIntent.getService(getApplicationContext(),
                            REQUEST_CODE, new Intent(getApplicationContext(), EnrollmentService.class),
                            PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_ONE_SHOT);
                } else {
                    pendingIntent = PendingIntent.getService(getApplicationContext(),
                            REQUEST_CODE, new Intent(getApplicationContext(), EnrollmentService.class),
                            PendingIntent.FLAG_ONE_SHOT);
                }
                AlarmManager alarmManager;
                alarmManager = (AlarmManager) getSystemService(Context.ALARM_SERVICE);
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    alarmManager.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP,
                            RELAUNCH_DELAY, pendingIntent);
                } else {
                    alarmManager.set(AlarmManager.ELAPSED_REALTIME_WAKEUP,
                            RELAUNCH_DELAY, pendingIntent);
                }
            } else {
                Intent intent = new Intent(AgentApplication.this, AgentStartupReceiver.class);
                intent.setAction("org.wso2.iot.agent.APPLICATION_CRASHED");
                sendBroadcast(intent);
            }
            AgentLogSender.log(this, "Agent error " + ex.getMessage());
            Log.e("AgentApplication", "UncaughtExceptionHandler got an exception", ex);
            System.exit(2);
        };
        Thread.setDefaultUncaughtExceptionHandler(_unCaughtExceptionHandler);
    }

    public void onCreate() {
        super.onCreate();
        Log.d(TAG, "Agent app starting");
        AndroidThreeTen.init(this);
        FirebaseAnalytics.getInstance(this);
        String crashUserId = Preference.getString(this, Constants
                .PreferenceFlag.CRASHLYTICS_USER_ID);
        if (crashUserId != null) {
            FirebaseCrashlytics.getInstance().setUserId(crashUserId);
        }
        CommonUtils.switchToMutualTLS(this);
        if (Preference.getBoolean(this, Constants.PreferenceFlag.REGISTERED)) {
            if (CommonUtils.isServiceNotRunning(this, AgentForegroundService.class)) {
                Intent intent = new Intent(this, AgentForegroundService.class);
                intent.setAction(Constants.AGENT_FOREGROUND_START_ACTION);
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    startForegroundService(intent);
                } else {
                    startService(intent);
                }
            }
        }

        //noinspection ConstantConditions
        if (Constants.LogPublisher.LOG_PUBLISHER_IN_USE.equals(Constants.LogPublisher.SPLUNK_PUBLISHER)) {
            if (Constants.SplunkConfigs.TYPE_MINT.equals(Constants.SplunkConfigs.DATA_COLLECTOR_TYPE)) {
                Mint.initAndStartSession(getApplicationContext(), Constants.SplunkConfigs.API_KEY);
            } else if (Constants.SplunkConfigs.TYPE_HTTP.equals(Constants.SplunkConfigs.DATA_COLLECTOR_TYPE)) {
                Mint.initAndStartSessionHEC(getApplicationContext(), Constants.SplunkConfigs
                        .HEC_MINT_ENDPOINT_URL, Constants.SplunkConfigs.HEC_TOKEN);
            }
            Mint.enableLogging(true);
            Mint.setLogging("*:D");
        }

        if (Constants.SYSTEM_APP_ENABLED) {
            CommonUtils.registerSystemAppReceiver(this);
        }

        if ((getApplicationInfo().flags & ApplicationInfo.FLAG_DEBUGGABLE) != 0) {
            String filePath;
            if (CommonUtils.hasPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE)) {
                filePath = Environment.getExternalStorageDirectory().getAbsolutePath();
            } else {
                filePath = getApplicationInfo().dataDir;
            }
            filePath += "/logcat-" + System.currentTimeMillis() + ".txt";
            try {
                Runtime.getRuntime().exec(new String[]{"logcat", "-f", filePath});
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
    }
}
