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
import android.annotation.SuppressLint;
import android.app.IntentService;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.content.Intent;
import android.net.ConnectivityManager;
import android.os.Build;
import android.telephony.TelephonyManager;
import android.util.Log;

import org.wso2.iot.agent.api.ApplicationManager;
import org.wso2.iot.agent.beans.DataUsageHistory;
import org.wso2.iot.agent.beans.DeviceAppInfo;
import org.wso2.iot.agent.beans.ScreenUsagePolicyControl;
import org.wso2.iot.agent.beans.ScreenUsageStatus;
import org.wso2.iot.agent.services.operation.OperationManager;
import org.wso2.iot.agent.services.operation.OperationManagerFactory;
import org.wso2.iot.agent.utils.CommonUtils;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.DateUtils;
import org.wso2.iot.agent.utils.Preference;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

// This is used to periodically get app data and screen usage and store
public class AppUsageAlarmService extends IntentService {
    private static final String TAG = AppUsageAlarmService.class.getName();
    private static int billingDate;
    private static boolean isTimestampsWithinSameDay = false;
    private static boolean isTimestampsWithinSameWeek = false;
    private static boolean isTimestampsWithinSameMonth = false;
    private static boolean isTimestampsWithinLastBillingCycle = false;
    private OperationManager operationManager;

    public AppUsageAlarmService() {
        super(TAG);
    }

    @Override
    protected void onHandleIntent(Intent intent) {
        calculateDataUsage();
        //calculateScreenUsage();
    }

    /**
     *  Calculate the data usage of each application using previously stored values for the same
     *  package. The OS provides an API to fetch data usage per app. However the API is only
     *  reliable when start time is given as 0 and end time is given in a future date. Hence, we are
     *  pulling the total data usage per app from 0 till next day and storing this in the database,
     *  in mobile_last_total and wifi_last_total columns. With every alarm wake up, when calculating
     *  data usage, this value is kept as a reference so that in the next cycle, we can use this
     *  value to subtract from the new value to get the data usage for the period.
     */
    private void calculateDataUsage() {// Custom range or a billing date
        Log.d(TAG, "calculate data usage start");
        List<DataUsageHistory> latestUsageList = new ArrayList<>();
        ApplicationManager applicationManager = new ApplicationManager(this.getApplicationContext());
        // Get apps which has internet access permission
        ArrayList<DeviceAppInfo> apps = new ArrayList<>(applicationManager
                .getInstalledAppsWithPermission(Manifest.permission.INTERNET).values());
        long timeNow = System.currentTimeMillis();
        DataUsageDBService dataUsageDBService = DataUsageDBService.getInstance(this);
        Calendar nextDay = Calendar.getInstance();
        /*
        This is to add the latest changes as well.
        Without this increment, the API seems to return the same value continuously
        */
        nextDay.add(Calendar.DATE, 1);

        /* This is to store if the calculation was done to check if the current time is within the
        last cycle's day/week/month/billing date. Since all app details in the DB is calculated
        using the same timeNow or share the same last updated time, this calculation is only needed
        to be done once.
         */
        boolean isCycleCalculationDone = false;
        isTimestampsWithinSameDay = false;
        isTimestampsWithinSameWeek = false;
        isTimestampsWithinSameMonth = false;
        isTimestampsWithinLastBillingCycle = false;
        billingDate = Preference.getInt(this, Constants.PreferenceFlag
                .NETWORK_USAGE_BILLING_DATE);

        String subscriberIdMobile = getSubscriberId(ConnectivityManager.TYPE_MOBILE);
        String subscriberIdWiFi = getSubscriberId(ConnectivityManager.TYPE_WIFI);
        for (DeviceAppInfo infoApp : apps) {
            if (infoApp.isPermissionGranted()) {

                long wifiBytes = CommonUtils
                        .getAppsDataUsage(this, ConnectivityManager.TYPE_WIFI,
                                subscriberIdWiFi,
                                infoApp.getPackagename(), 0, nextDay.getTimeInMillis());
                long mobileBytes = CommonUtils
                        .getAppsDataUsage(this, ConnectivityManager.TYPE_MOBILE,
                                subscriberIdMobile, infoApp.getPackagename(), 0,
                                nextDay.getTimeInMillis());
                DataUsageHistory dataUsageHistory = dataUsageDBService
                        .getAppUsage(infoApp.getPackagename()); // fetch data usage of app last time

                DataUsageHistory latestUsage = new DataUsageHistory();
                latestUsage.setPackageName(infoApp.getPackagename());
                latestUsage.setLastUpdated(timeNow);
                latestUsage.setMobileLastTotal(mobileBytes);
                latestUsage.setWifiLastTotal(wifiBytes);
                if (dataUsageHistory == null) { // Very first time data usage calculation
                    latestUsage.setMobileDailyTotal(0);
                    latestUsage.setMobileWeeklyTotal(0);
                    latestUsage.setMobileMonthlyTotal(0);
                    latestUsage.setWifiDailyTotal(0);
                    latestUsage.setWifiWeeklyTotal(0);
                    latestUsage.setWifiMonthlyTotal(0);
                    latestUsage.setWifiCustomRangeTotal(0);
                    latestUsage.setMobileCustomRangeTotal(0);
                } else {
                    if (wifiBytes < dataUsageHistory.getWifiLastTotal()) {
                        Log.w(TAG, "Counter reset detected");
                        /** Due to some reason the OS counters has been reset. This has been observed
                         * happening during factory reset/OS patch updates even without a reset.
                         * Lets reset out wifi and mobile total counters to fix this issue
                         */
                        Log.e(TAG, "Counter App " + infoApp.getAppname() + ", mobile :"
                                + mobileBytes + ", Wifi:" + wifiBytes);
                    }

                    if (!isCycleCalculationDone) {
                        isTimestampsWithinSameDay = DateUtils
                                .isTimestampsWithinSameDay(dataUsageHistory.getLastUpdated(), timeNow);
                        isTimestampsWithinSameWeek = DateUtils
                                .isTimestampsWithinSameWeek(dataUsageHistory.getLastUpdated(), timeNow);
                        isTimestampsWithinSameMonth = DateUtils
                                .isTimestampsWithinSameMonth(dataUsageHistory.getLastUpdated(), timeNow);


                        if (0 < billingDate) {
                            // TODO: test billing date change in policy revoke
                            isTimestampsWithinLastBillingCycle = DateUtils
                                    .isTimestampsWithinLastBillingCycle(dataUsageHistory
                                            .getLastUpdated(), timeNow, billingDate);
                        }
                        /** Last updated time is same for all app records since they are inserted
                         * as a batch. So that this is calculation is not needed to be
                         * done again for this cycle
                         */
                        isCycleCalculationDone = true;
                    }

                    long latestUsageMobile = 0;
                    long latestUsageWifi = 0;
                    if (mobileBytes < dataUsageHistory.getMobileLastTotal()
                            || wifiBytes < dataUsageHistory.getWifiLastTotal()) {
                        latestUsage.setMobileLastTotal(dataUsageHistory.getMobileLastTotal());
                        latestUsage.setWifiLastTotal(dataUsageHistory.getWifiLastTotal());
                    } else {
                        /** The from the CommonUtils.getAppsDataUsage we get the total usage of
                         * mobile/wifi of an app from the beginning of a factory reset. We store the last
                         * time/cycle total and subtract the new total to get the usage from the
                         * last time. i.e, this gives the data usage since the last time we calculated.
                         */
                        latestUsageMobile = mobileBytes - dataUsageHistory.getMobileLastTotal();
                        latestUsageWifi = wifiBytes - dataUsageHistory.getWifiLastTotal();
                    }


                    updateUsages(dataUsageHistory, latestUsage, latestUsageMobile, latestUsageWifi);

                }

                // TODO: remove this log
                if ("com.google.android.youtube".equals(infoApp.getPackagename())) {
                    Log.e(TAG, "App " + infoApp.getAppname() + ", mobile :"
                            + mobileBytes + ", Wifi:" + wifiBytes);
                    Log.e(TAG, latestUsage.toString());
                }
                latestUsageList.add(latestUsage);

            }
        }
        dataUsageDBService.addAppUsages(latestUsageList, this);
        String payload = Preference.getString(this, Constants
                .PreferenceFlag.APP_USAGE_TIME_POLICY_PAYLOAD);
        if (payload != null) { // Enforcing policy
            OperationManagerFactory operationManagerFactory = new OperationManagerFactory(this);
            operationManager = operationManagerFactory.getOperationManager();
            operationManager.setAppDataUsage(payload, false);
        }
        Log.d(TAG, "calculate data usage end");
    }

    private void updateUsages(DataUsageHistory lastUsage, DataUsageHistory newUsage,
                              long mobileBytes, long wifiBytes) {
        // Update Daily usage
        if (isTimestampsWithinSameDay) {
            // If current time is also within the same time as previous execution of alarm day,
            // add the current usage to old usage
            newUsage.setMobileDailyTotal(lastUsage.getMobileDailyTotal() + mobileBytes);
            newUsage.setWifiDailyTotal(lastUsage.getWifiDailyTotal() + wifiBytes);
        } else {
            // It a new day
            newUsage.setMobileDailyTotal(mobileBytes);
            newUsage.setWifiDailyTotal(wifiBytes);
        }

        // Update weekly usage
        if (isTimestampsWithinSameWeek) {
            // If current time is also within the same time as previous execution of alarm day,
            // add the current usage to old usage
            newUsage.setMobileWeeklyTotal(lastUsage.getMobileWeeklyTotal() + mobileBytes);
            newUsage.setWifiWeeklyTotal(lastUsage.getWifiWeeklyTotal() + wifiBytes);
        } else {
            // It a new day
            newUsage.setMobileWeeklyTotal(mobileBytes);
            newUsage.setWifiWeeklyTotal(wifiBytes);
        }

        // Update monthly usage
        if (isTimestampsWithinSameMonth) {
            // If current time is also within the same time as previous execution of alarm day,
            // add the current usage to old usage
            newUsage.setMobileMonthlyTotal(lastUsage.getMobileMonthlyTotal() + mobileBytes);
            newUsage.setWifiMonthlyTotal(lastUsage.getWifiMonthlyTotal() + wifiBytes);
        } else {
            // It a new day
            newUsage.setMobileMonthlyTotal(mobileBytes);
            newUsage.setWifiMonthlyTotal(wifiBytes);
        }

        // Update custom billing date usage
        if (billingDate > 0) {
            if (isTimestampsWithinLastBillingCycle) {
                // If current time is also within the same time as previous execution of alarm day,
                // add the current usage to old usage
                newUsage.setMobileCustomRangeTotal(lastUsage.getMobileCustomRangeTotal() + mobileBytes);
                newUsage.setWifiCustomRangeTotal(lastUsage.getWifiCustomRangeTotal() + wifiBytes);
            } else {
                // It a new billing cycle
                newUsage.setMobileCustomRangeTotal(mobileBytes);
                newUsage.setWifiCustomRangeTotal(wifiBytes);
            }
        }

    }

    /**
     * Returns the subscriber id.
     * @return - Device subscriber id.
     */
    @SuppressLint("HardwareIds")
    // We are checking the permission with hasPermission()
    public String getSubscriberId(int networkType) {
        TelephonyManager telephonyManager = (TelephonyManager) this.getSystemService(Context.TELEPHONY_SERVICE);
        if (ConnectivityManager.TYPE_MOBILE == networkType) {
            if (telephonyManager != null &&
                    CommonUtils.hasPermission(this, Manifest.permission.READ_PHONE_STATE)) {
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q
                        || (Build.VERSION_CODES.Q <= Build.VERSION.SDK_INT && CommonUtils.isDeviceOrProfileOwner(this))) {
                    return telephonyManager.getSubscriberId();
                } else {
                    Log.e(TAG, "Could not fetch IMSI due to enrollment type or OS version");
                }

            } else {
                Log.e(TAG, "Could not fetch IMSI due to permission or service unavailability.");
            }
        } else {
            return "";
        }
        return null;
    }


    ///////////////////// App Screen usage time related methods /////////////////////


    private void calculateScreenUsage() {

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP_MR1) {
            UsageStatsManager usageStatsManager = (UsageStatsManager) this
                    .getSystemService(Context.USAGE_STATS_SERVICE);
            if (usageStatsManager != null) {

                long currentTime = Calendar.getInstance().getTimeInMillis();
                long start = currentTime - (1000 * 60);
                int billingDate = 10;
                ScreenUsageDBService screenUsageDBService = ScreenUsageDBService.getInstance(this);
                // Get all app usages saved in the database
                HashMap<String, ScreenUsageStatus> calculatedPackages = screenUsageDBService.getAllAppUsage();
                UsageEvents usageEvents = usageStatsManager.queryEvents(start, currentTime);
                ScreenUsagePolicyControl policyControl = new ScreenUsagePolicyControl();
                policyControl.setSameHour(DateUtils.isTimestampsWithinSameHour(start, currentTime));
                policyControl.setSameDay(DateUtils.isTimestampsWithinSameDay(start, currentTime));
                policyControl.setSameWeek(DateUtils.isTimestampsWithinSameWeek(start, currentTime));
                policyControl.setSameMonth(DateUtils.isTimestampsWithinSameMonth(start, currentTime));
                policyControl.setSameMonth(DateUtils.isTimestampsWithinLastBillingCycle(start, currentTime, billingDate));

                // TODO: if only one app is in usageEvents this means only one app may be in foreground
                while (usageEvents.hasNextEvent()) {
                    UsageEvents.Event event = new UsageEvents.Event();
                    usageEvents.getNextEvent(event);
                    if (event.getEventType() == UsageEvents.Event.MOVE_TO_FOREGROUND
                            || event.getEventType() == UsageEvents.Event.MOVE_TO_BACKGROUND) {
                        String currentPackage = event.getPackageName();


                        if (calculatedPackages.containsKey(currentPackage)) {
                            calculatedPackages.get(currentPackage).addEvent(event, currentTime, policyControl);
                        } else {
                            // TODO: Here call DB to get values from last cycle

                            ScreenUsageStatus screenUsageStatus = new ScreenUsageStatus(event.getPackageName());
                            screenUsageStatus.addEvent(event, currentTime, policyControl);

                            calculatedPackages.put(event.getPackageName(), screenUsageStatus);
                        }
                    }
                }
                print(calculatedPackages);
            }
        }
    }

    private void print(HashMap<String, ScreenUsageStatus> calculatedPackages) {
        String x = "[";
        Iterator it = calculatedPackages.entrySet().iterator();
        int y =0;
        while (it.hasNext()) {
            if (y > 0) {
                x += ",";
            }
            Map.Entry pair = (Map.Entry)it.next();
            ScreenUsageStatus value = (ScreenUsageStatus) pair.getValue();
            x += value.toString();
            y++;
        }
        x += "]";
        Log.e(TAG, x);
    }
}
