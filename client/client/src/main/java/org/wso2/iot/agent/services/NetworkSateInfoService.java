/*
 * Copyright (c) 2018, WSO2 Inc. (http://www.wso2.org) All Rights Reserved.
 *
 * WSO2 Inc. licenses this file to you under the Apache License,
 * Version 2.0 (the "License"); you may not use this file except
 * in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied. See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */

package org.wso2.iot.agent.services;

import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.net.TrafficStats;
import android.net.wifi.WifiManager;
import android.os.Binder;
import android.os.Handler;
import android.os.IBinder;
import android.util.Log;
import com.google.gson.Gson;
import org.wso2.iot.agent.api.DeviceState;
import org.wso2.iot.agent.beans.NetworkStateInfo;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;
import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Timer;
import java.util.TimerTask;
import java.util.concurrent.TimeUnit;

/**
 * NetworkSateInfoService class is used to calculate the Daily
 * WIFI and MOBILE DATA usage and time.
 * And also used to save the daily Network Information
 * to Preferences.
 */
public class NetworkSateInfoService extends Service {

    private static final String TAG = NetworkSateInfoService.class.getSimpleName();
    private static String RESET_TIME = Constants.RESET_TIME;
    private SimpleDateFormat simpleDateFormat = new SimpleDateFormat("HH:mm");
    private static NetworkInfo activeNetwork;
    private static NetworkSateInfoService thisInstance;
    private DeviceState deviceState;
    private final IBinder mBinder = new NetworkSateInfoService.LocalBinder();
    private NetworkConnectedReceiver networkConnectedReceiver;
    private static Runnable mLaunchTask;
    private static Handler mLaunchHandler;
    private static long START_TOTAL_DATA_USAGE;
    private static long TOTAL_DATA_USAGE_FOR_DAY;
    private static long END_TOTAL_DATA_USAGE;
    private static long START_TOTAL_WIFI_DATA_USAGE;
    private static long TOTAL_DATA_WIFI_USAGE_FOR_DAY;
    private static long END_TOTAL_WIFI_DATA_USAGE;
    private static long END_TOTAL_MOBILE_DATA_USAGE;
    private static long TOTAL_DATA_MOBILE_USAGE_FOR_DAY;
    private static long START_TOTAL_MOBILE_DATA_USAGE;
    private static String SPENT_TIME_FOR_MOBILE_DATA;
    private static String SPENT_TIME_FOR_WIFI_DATA;
    private static boolean WIFI_ENABLE = false;
    private static boolean MOBILE_DATA_ENABLE = false;
    private static boolean IDEAL = false;
    private static int wifiTimeCount = 0;
    private static int mobileDataTimeCount = 0;


    class LocalBinder extends Binder {
        NetworkSateInfoService getService() {
            return NetworkSateInfoService.this;
        }
    }

    /**
     * Default Constructor is used to start the reset launcher which used to
     * calculate the network data and save to preferences on RESET_TIME.
     */
    public NetworkSateInfoService() {
        startResetLauncher();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (Constants.DEBUG_MODE_ENABLED) {
            Log.d(TAG, "Starting service with ID: " + startId);
        }
        return super.onStartCommand(intent, flags, startId);
    }

    @Override
    public void onCreate() {
        thisInstance = this;
        if (Constants.DEBUG_MODE_ENABLED) {
            Log.d(TAG, "Creating service");
        }
        activeNetwork = getNetworkInfo();
        deviceState=new DeviceState(thisInstance.getApplicationContext());
        //create the NetworkConnectedReceiver to Broadcast the
        // Network connection state (WIFI/MOBILE_DATA/NOT_CONNECTED)
        networkConnectedReceiver = new NetworkConnectedReceiver();
        IntentFilter filter = new IntentFilter();
        filter.addAction(WifiManager.NETWORK_STATE_CHANGED_ACTION);
        filter.addAction(ConnectivityManager.CONNECTIVITY_ACTION);
        registerReceiver(networkConnectedReceiver, filter);
        //Initialize the startup configurations
        //Calculate the start TOTAL/WIFI/MOBILE_DATA usages
        initConfig();
        startMobileDataTimer();
        startWIFITimer();
        startResetLauncher();
    }

    /**
     *Initialize the startup configurations
     * Calculate the initial state of TOTAL/WIFI
     * MOBILE_DATA usages.
     */
    private void initConfig(){
        TrafficStats trafficStats=new TrafficStats();
        START_TOTAL_DATA_USAGE=trafficStats.getTotalRxBytes()+trafficStats.getTotalTxBytes();
        Log.i(TAG+1, "START_TOTAL_DATA_USAGE:"+deviceState.formatSizeInGb(START_TOTAL_DATA_USAGE));
        START_TOTAL_MOBILE_DATA_USAGE=trafficStats.getMobileRxBytes()+trafficStats.getMobileTxBytes();
        Log.i(TAG+1, "START_TOTAL_MOBILE_DATA_USAGE:"+deviceState.formatSizeInGb(START_TOTAL_MOBILE_DATA_USAGE));
        START_TOTAL_WIFI_DATA_USAGE=(trafficStats.getTotalRxBytes()-trafficStats.getMobileRxBytes())
                +(trafficStats.getTotalTxBytes()-trafficStats.getMobileTxBytes());
        Log.i(TAG+1, "START_TOTAL_WIFI_DATA_USAGE:"+deviceState.formatSizeInGb(START_TOTAL_WIFI_DATA_USAGE));
    }

    /**
     * When the RESET_TIME came it's trigger this method
     * which is used to extract the network information
     * and assign that data to variables.
     * Calculate the state of the TOTAL/WIFI/MOBILE_DATA
     * at the END of the day.
     * Calculate the TOTAL WIFI AND MOBILE DATA usage for Day.
     * Calculate the time spent on WIFI and MOBILE_DATA.
     *
     */
    private void extractNetworkInfo(){
        TrafficStats trafficStats=new TrafficStats();
        END_TOTAL_DATA_USAGE=trafficStats.getTotalRxBytes()+trafficStats.getTotalTxBytes();
        Log.i(TAG+1, "END_TOTAL_DATA_USAGE:"+deviceState.formatSizeInGb(END_TOTAL_DATA_USAGE));
        END_TOTAL_MOBILE_DATA_USAGE=trafficStats.getMobileRxBytes()+trafficStats.getMobileTxBytes();
        END_TOTAL_WIFI_DATA_USAGE=(trafficStats.getTotalRxBytes()-trafficStats.getMobileRxBytes())
                +(trafficStats.getTotalTxBytes()-trafficStats.getMobileTxBytes());

        TOTAL_DATA_USAGE_FOR_DAY=END_TOTAL_DATA_USAGE-START_TOTAL_DATA_USAGE;
        TOTAL_DATA_MOBILE_USAGE_FOR_DAY=END_TOTAL_MOBILE_DATA_USAGE-START_TOTAL_MOBILE_DATA_USAGE;
        TOTAL_DATA_WIFI_USAGE_FOR_DAY=END_TOTAL_WIFI_DATA_USAGE-START_TOTAL_WIFI_DATA_USAGE;
        if(deviceState.formatSizeInGb(START_TOTAL_DATA_USAGE)==deviceState.formatSizeInGb(END_TOTAL_DATA_USAGE)){
            TOTAL_DATA_WIFI_USAGE_FOR_DAY=0;
        }
        SPENT_TIME_FOR_WIFI_DATA = formatSecondsToTimeString(wifiTimeCount);
        Log.i(TAG+1, "TOTAL_DATA_WIFI_USAGE_FOR_DAY:"+deviceState.formatSizeInGb(TOTAL_DATA_WIFI_USAGE_FOR_DAY));
        SPENT_TIME_FOR_MOBILE_DATA = formatSecondsToTimeString(mobileDataTimeCount);
        Log.i(TAG+1, "TOTAL_DATA_MOBILE_USAGE_FOR_DAY:"+deviceState.formatSizeInGb(TOTAL_DATA_MOBILE_USAGE_FOR_DAY));
        Log.i(TAG+1, "TOTAL_DATA_USAGE_FOR_DAY:"+deviceState.formatSizeInGb(TOTAL_DATA_USAGE_FOR_DAY));
    }

    /**
     *Save Network Information to Preferences .
     * KEY VALUE = CURRENT DATE
     */
    private void saveNetworkInfo(){
        Gson gson=new Gson();
        NetworkStateInfo networkStateInfo=new NetworkStateInfo(
            getCurrentDateAndTime(),
            TOTAL_DATA_WIFI_USAGE_FOR_DAY,
            TOTAL_DATA_MOBILE_USAGE_FOR_DAY,
            TOTAL_DATA_USAGE_FOR_DAY,
            SPENT_TIME_FOR_WIFI_DATA,
            SPENT_TIME_FOR_MOBILE_DATA
        );
        String jsonString = gson.toJson(networkStateInfo);
        String[] key = getCurrentDateAndTime().split(" ");
        Preference.putString(thisInstance.getApplicationContext(),key[0],jsonString);
        String string = Preference.getString(thisInstance.getApplicationContext(), key[0]);
        Log.i(TAG+2,string);
    }

    /**
     * Rest all the data when the RESET_TIME is came.
     * Stop the Reset Launcher Handler to IDEAL state for 1 min
     */
    private void resetData(){
        initConfig();
        wifiTimeCount=0;
        mobileDataTimeCount=0;
        IDEAL=true;
        new Handler().postDelayed(new Runnable() {
            @Override
            public void run() {
                IDEAL=false;
            }
        }, 60000);
    }

    /**
     * Format seconds to Human Readable Time Values
     * @param seconds - long valued that represent the seconds.
     * @return - The Human Readable Time.
     */
    private String formatSecondsToTimeString(long seconds){
        long milliseconds = TimeUnit.SECONDS.toMillis(seconds);
        int days = (int) (milliseconds / (1000 * 60 * 60 * 24));
        int hours = (int) ((milliseconds - (1000 * 60 * 60 * 24 * days)) / (1000 * 60 * 60));
        int min = (int) (milliseconds - (1000 * 60 * 60 * 24 * days) - (1000 * 60 * 60 * hours)) / (1000 * 60);
        Log.i(TAG+1, "DAYS:"+days+" ,HOURS: " + hours + ", MINS: " + min);
        return String.valueOf(days+":"+hours+":"+min);
    }

    /**
     *  Trigger the Handler when RESET_TIME came.
     *  get MilliSeconds to RESET_TIME and Delay Handler .
     *  Fire extractNetworkInfo()
     *  Fire saveNetworkInfo()
     *  Fire resetData()
     */
    private void startResetLauncher(){
        mLaunchHandler =new Handler();
        mLaunchTask = new Runnable() {
            public void run() {
                if(!IDEAL) {
                    Calendar calendar = Calendar.getInstance();
                    Log.d(TAG + 1, "started at "
                            + calendar.get(Calendar.HOUR_OF_DAY) + " "
                            + calendar.get(Calendar.MINUTE) + " "
                            + calendar.get(Calendar.SECOND)
                    );
                    extractNetworkInfo();
                    saveNetworkInfo();
                    resetData();
                }
            }
        };
        mLaunchHandler.postDelayed(mLaunchTask, getMilliSecToResetTime());
    }

    @Override
    public void onDestroy() {
        thisInstance = null;
        if (Constants.DEBUG_MODE_ENABLED) {
            Log.d(TAG, "Service destroyed.");
        }
        unregisterReceiver(networkConnectedReceiver);
    }

    @Override
    public IBinder onBind(Intent intent) {
        return mBinder;
    }

    /**
     * This is method call by the [NetworkConnectedReceiver] to notify the
     * connection state whether its WIFI/MOBILE_DATA or NOT_CONNECTED.
     * @param context - Context value to pass the broadcast context.
     */
    public static void notifyService(Context context) {
        ConnectivityManager cm = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
        NetworkInfo activeNetwork = cm.getActiveNetworkInfo();
        if (null != activeNetwork) {
            if (activeNetwork.getType() == ConnectivityManager.TYPE_WIFI) {
                Log.i(TAG, "WIFI");
                if (!WIFI_ENABLE) {
                    WIFI_ENABLE = true;
                    MOBILE_DATA_ENABLE = false;
                }
            } else if (activeNetwork.getType() == ConnectivityManager.TYPE_MOBILE) {
                Log.i(TAG, "MOBILE_DATA");
                if (!MOBILE_DATA_ENABLE) {
                    MOBILE_DATA_ENABLE = true;
                    WIFI_ENABLE = false;
                }
            }

        } else {
            MOBILE_DATA_ENABLE = false;
            WIFI_ENABLE = false;
            Log.i(TAG, "NOT_CONNECTED");
        }
    }

    /**
     * Calculate the time spent on WIFI
     */
    private void startWIFITimer() {
        final Handler handler = new Handler();
        Timer timer = new Timer(false);
        TimerTask timerTask = new TimerTask() {
            @Override
            public void run() {
                handler.post(new Runnable() {
                    @Override
                    public void run() {
                        if (WIFI_ENABLE) {
                            Log.i(TAG, "WIFI Timer:" + wifiTimeCount++);
                        }
                    }
                });
            }
        };
        timer.scheduleAtFixedRate(timerTask, 1000, 1000);  // 1000 = 1 second.
    }

    /**
     * Calculate the time spent on MOBILE_DATA
     */
    private void startMobileDataTimer() {
        final Handler handler = new Handler();
        Timer timer = new Timer(false);
        TimerTask timerTask = new TimerTask() {
            @Override
            public void run() {
                handler.post(new Runnable() {
                    @Override
                    public void run() {
                        if (MOBILE_DATA_ENABLE) {
                            Log.i(TAG, "MOBILE DATA Timer:" + mobileDataTimeCount++);
                        }
                    }
                });
            }
        };
        timer.scheduleAtFixedRate(timerTask, 1000, 1000);  // 1000 = 1 second.
    }

    /**
     * Get the NetworkInformation from the connectivity manager
     * @return - NetworkInformation
     */
    private NetworkInfo getNetworkInfo() {
        ConnectivityManager connectivityManager =
                (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
        return connectivityManager.getActiveNetworkInfo();
    }

    /**
     * Calculate the different between current time and RESET_TIME
     * @return - send the milliseconds to RESET_TIME from current time.
     */
    private long getMilliSecToResetTime() {
        try {
            Date startTime = simpleDateFormat.parse(RESET_TIME);
            Date currentTime = new Date();
            String dateFormat = simpleDateFormat.format(currentTime);
            currentTime = simpleDateFormat.parse(dateFormat);
            long difference = currentTime.getTime() - startTime.getTime();
            if (difference < 0) {
                difference = startTime.getTime() - currentTime.getTime();
            }
            int days = (int) (difference / (1000 * 60 * 60 * 24));
            int hours = (int) ((difference - (1000 * 60 * 60 * 24 * days)) / (1000 * 60 * 60));
            int min = (int) (difference - (1000 * 60 * 60 * 24 * days) - (1000 * 60 * 60 * hours)) / (1000 * 60);
            Log.i(TAG, "Hours: " + hours + ", Mins: " + min);
            return difference;
        } catch (Exception e) {
            Log.e(TAG, e.getMessage());
        }
        return 0;
    }

    /**
     * Get the Current Date and Time
     * @return - Send the Date and Time yyyy/MM/dd HH:mm:ss format.
     */
    private String getCurrentDateAndTime() {
        DateFormat dateFormat = new SimpleDateFormat("yyyy/MM/dd HH:mm:ss");
        Date date = new Date();
        return dateFormat.format(date);
    }

}
