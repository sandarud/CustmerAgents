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

import android.annotation.SuppressLint;
import android.app.IntentService;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.content.Intent;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.os.Build;
import android.telephony.TelephonyManager;
import android.util.Log;
import eu.faircode.netguard.EntgraVpnService;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.wso2.iot.agent.AndroidAgentException;
import org.wso2.iot.agent.services.operation.OperationManager;
import org.wso2.iot.agent.utils.CommonUtils;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.Map;

public class AppUsageTimeAlarmService extends IntentService {

    private Context context;
    private static final String VIOLATE_APP_PACKAGE = "package";
    private static final String DATA_VIOLATE_APP_PACKAGE = "networkViolatePackage";
    private static final String TAG = OperationManager.class.getSimpleName();

    public AppUsageTimeAlarmService() {
        super(AppUsageTimeAlarmService.class.getName());
        context = AppUsageTimeAlarmService.this;
    }

    @Override
    protected void onHandleIntent(Intent intent) {
        try {
            checkViolateApps();
        } catch (AndroidAgentException e) {
            String msg = "Error in parsing app usage time configuration payload.";
            Log.e(TAG, msg, e);
        }
    }

    /**
     * Check the violate application based on their usage
     *
     * @throws AndroidAgentException - On invalid operation payload.
     */
    public void checkViolateApps() throws AndroidAgentException {
        Calendar calendar = Calendar.getInstance();
        long currentTime = calendar.getTimeInMillis();
        try {
            String payloadTest = Preference.getString(context,
                                                      Constants.PreferenceFlag.APP_USAGE_TIME_POLICY_PAYLOAD);
            boolean checkTimeChange = Preference.
                    getBoolean(context, Constants.PreferenceFlag.DETECT_TIME_CHANGE);
            if (payloadTest != null) {
                JSONObject payloadData = new JSONObject(payloadTest);
                if (payloadData.length() != 0) {
                    JSONArray applicationsUsageTimePayload;
                    JSONObject appUsageTimePayload;
                    JSONArray violateAppsResult = new JSONArray();
                    JSONObject violateApps;
                    ArrayList<String> screenViolateList = new ArrayList<>();
                    Map<String, String> params = new HashMap<>();

                    JSONArray applicationsDataUsagePayload;
                    JSONObject appNetworkUsagePayload;
                    JSONObject networkViolateApps;
                    ArrayList<String> dataViolateList = new ArrayList<>();
                    Map<String, String> dataParams = new HashMap<>();
                    JSONArray violateDataUsageAppsResult = new JSONArray();

                    if (payloadData.getBoolean("isScreenUsageEnabled")) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP_MR1) {
                            UsageStatsManager usageStatsManager = (UsageStatsManager)
                                    context.getSystemService(Context.USAGE_STATS_SERVICE);
                            if (usageStatsManager != null) {
                                applicationsUsageTimePayload = payloadData.
                                        getJSONArray("appTimeData");
                                UsageEvents usageEvents = null;
                                long monthUsageStartTimeStamp = Preference.
                                        getLong(context, Constants.PreferenceFlag.MONTH_USAGE_START_TIME);
                                Map<String, String> usageStartTimeStamp = Preference.
                                        getStringMap(context, Constants.PreferenceFlag.USAGE_START_TIME);
                                for (String key : usageStartTimeStamp.keySet()) {
                                    //Create a new hash map for every package and their start time.
                                    String timeValue = usageStartTimeStamp.get(key);
                                    params.put(key, String.valueOf(timeValue));
                                }
                                for (int i = 0; i < applicationsUsageTimePayload.length(); i++) {
                                    violateApps = new JSONObject();
                                    appUsageTimePayload = new
                                            JSONObject(applicationsUsageTimePayload.getString(i));
                                    if (!appUsageTimePayload.isNull("packageName")) {
                                        for (String key : usageStartTimeStamp.keySet()) {
                                            String packageTimeValue = usageStartTimeStamp.get(key);

                                            if (key.equals(appUsageTimePayload.
                                                    getString("packageName"))) {
                                                long allowedTimeValue = 1000L * appUsageTimePayload
                                                        .getInt("allowedTime") * appUsageTimePayload
                                                                                .getInt("allowedTimeType");
                                                long startTimeStamp = 0;
                                                long periodTimeTypeValue = appUsageTimePayload.
                                                        getInt("periodTimeType");
                                                int periodTime = appUsageTimePayload.
                                                        getInt("periodTime");
                                                long periodTimeValue = 1000L * periodTimeTypeValue *
                                                                       periodTime;
                                                int monthCurrentDate = calendar.get(Calendar.DAY_OF_MONTH);
                                                long monthCurrentDateTimeStamp = 0;
                                                int monthTypeValue = 2592000;

                                                // Calculated the average allowed time when user apply
                                                // the policy before and after the fixed date. So this
                                                // average allowed time is the new allowed time until
                                                // the fixed date reach.
                                                if (periodTimeTypeValue == monthTypeValue) {
                                                    int currentMonth = calendar.get(Calendar.MONTH);
                                                    calendar.set(calendar.get(Calendar.YEAR),
                                                                 currentMonth, periodTime);
                                                    long fixedCurrentTime = calendar.getTime().
                                                            getTime();
                                                    calendar.set(calendar.get(Calendar.YEAR),
                                                                 currentMonth + 1, periodTime);
                                                    long fixedNextTime = calendar.getTime().getTime();
                                                    long monthDateDifference = fixedNextTime -
                                                                               fixedCurrentTime;
                                                    long currentDateDifference = fixedCurrentTime -
                                                                                 currentTime;
                                                    long datesDiff, totalDatesDif;
                                                    if (currentDateDifference < 0) {
                                                        datesDiff = monthDateDifference +
                                                                    currentDateDifference;
                                                        totalDatesDif = fixedNextTime -
                                                                        monthUsageStartTimeStamp;
                                                    } else {
                                                        datesDiff = currentDateDifference;
                                                        totalDatesDif = fixedCurrentTime -
                                                                        monthUsageStartTimeStamp;
                                                    }
                                                    // calculated the average allowed time for month period
                                                    if (datesDiff >= currentTime -
                                                                     monthUsageStartTimeStamp) {
                                                        allowedTimeValue =
                                                                ((allowedTimeValue * totalDatesDif) /
                                                                 monthDateDifference);
                                                    }
                                                    // Get the 5 minutes ahead of fixed date.So then
                                                    // can get the new period when the service run
                                                    // between the fixed date start time and this time
                                                    calendar.set(calendar.get(Calendar.YEAR),
                                                                 currentMonth, periodTime,
                                                                 0, 5);
                                                    monthCurrentDateTimeStamp = calendar.getTime().
                                                            getTime();
                                                }

                                                //Checked whether the new period set is started or not
                                                if (!checkTimeChange && packageTimeValue != null) {
                                                    if ((periodTimeValue <= (currentTime -
                                                                             Long.parseLong(packageTimeValue)) &&
                                                         periodTimeTypeValue != monthTypeValue) ||
                                                        (periodTimeTypeValue == monthTypeValue &&
                                                         monthCurrentDate == periodTime &&
                                                         currentTime <= monthCurrentDateTimeStamp)) {
                                                        //Store the new period start time for specific package
                                                        params.put(key, String.valueOf(currentTime));
                                                        Preference.
                                                                putStringMap(context,
                                                                             Constants.PreferenceFlag.USAGE_START_TIME,
                                                                             params);
                                                        startTimeStamp = currentTime;
                                                    } else {
                                                        startTimeStamp = Long.parseLong(packageTimeValue);
                                                    }

                                                    usageEvents = usageStatsManager.
                                                            queryEvents(startTimeStamp, currentTime);
                                                }

                                                UsageEvents.Event event = new UsageEvents.Event();
                                                long eventUsageTime = 0, totalAppUsage;

                                                if (usageEvents != null) {
                                                    ArrayList<Integer> events = new ArrayList<>();
                                                    //Run all events one by one and calculate the usage
                                                    while (usageEvents.hasNextEvent()) {
                                                        usageEvents.getNextEvent(event);
                                                        String currentPackage = event.getPackageName();
                                                        long foreGroundTimeStamp = 0, backGroundTimeStamp = 0;
                                                        if (currentPackage.equals(appUsageTimePayload.
                                                                getString("packageName"))) {
                                                            //Single event has only a single event type
                                                            events.add(event.getEventType());
                                                            if (event.getEventType() ==
                                                                UsageEvents.Event.MOVE_TO_FOREGROUND) {
                                                                foreGroundTimeStamp = event.getTimeStamp();
                                                            } else if (event.getEventType() ==
                                                                       UsageEvents.Event.MOVE_TO_BACKGROUND) {
                                                                backGroundTimeStamp = event.getTimeStamp();
                                                            }
                                                            eventUsageTime += backGroundTimeStamp -
                                                                              foreGroundTimeStamp;
                                                        }
                                                    }
                                                    //Call the method to calculate the final app usage time
                                                    totalAppUsage = CommonUtils.
                                                            calculateAppUsageTime(context, events,
                                                                                  currentTime,
                                                                                  startTimeStamp,
                                                                                  eventUsageTime,
                                                                                  appUsageTimePayload.
                                                                                          getString("packageName"));
                                                    if (allowedTimeValue < totalAppUsage) {
                                                        violateApps.put(VIOLATE_APP_PACKAGE,
                                                                        appUsageTimePayload
                                                                                .getString("packageName"));
                                                        screenViolateList.add(appUsageTimePayload
                                                                                      .getString("packageName"));
                                                    }
                                                }
                                            }
                                        }
                                        if (violateApps.length() != 0) {
                                            violateAppsResult.put(violateApps);
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (payloadData.getBoolean("isNetworkUsageEnabled")) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                            applicationsDataUsagePayload = payloadData.getJSONArray("appsNetworkUsageData");
                            long monthUsageStartTimeStamp = Preference.
                                    getLong(context, Constants.PreferenceFlag.MONTH_USAGE_START_TIME);
                            Map<String, String> dataUsageStartTimeStamp = Preference.
                                    getStringMap(context, Constants.PreferenceFlag.DATA_USAGE_START_TIME);
                            for (String key : dataUsageStartTimeStamp.keySet()) {
                                //Create a new hash map for every package and their start time.
                                String timeValue = dataUsageStartTimeStamp.get(key);
                                dataParams.put(key, String.valueOf(timeValue));
                            }
                            for (int i = 0; i < applicationsDataUsagePayload.length(); i++) {
                                networkViolateApps = new JSONObject();
                                appNetworkUsagePayload = new
                                        JSONObject(applicationsDataUsagePayload.getString(i));
                                if (!appNetworkUsagePayload.isNull("packageName")) {
                                    for (String key : dataUsageStartTimeStamp.keySet()) {
                                        String packageTimeValue = dataUsageStartTimeStamp.get(key);
                                        if (key.equals(appNetworkUsagePayload.
                                                getString("packageName"))) {
                                            long allowedData = 1024L * appNetworkUsagePayload
                                                    .getInt("allowedDataType") * appNetworkUsagePayload
                                                                       .getInt("allowedData");
                                            long startTimeStamp, endTimeStamp;
                                            long periodTimeTypeValue = appNetworkUsagePayload.
                                                    getInt("periodTimeType");
                                            int periodTime = appNetworkUsagePayload.
                                                    getInt("periodTime");
                                            long periodTimeValue = 1000L * periodTimeTypeValue *
                                                                   periodTime;

                                            int monthCurrentDate = calendar.get(Calendar.DAY_OF_MONTH);
                                            long monthCurrentDateTimeStamp = 0;
                                            int monthTypeValue = 2592000;

                                            // Calculated the average allowed data when user apply
                                            // the policy before and after the fixed date. So this
                                            // average allowed data is the new allowed data until
                                            // the fixed date reach.
                                            if (periodTimeTypeValue == monthTypeValue) {
                                                int currentMonth = calendar.get(Calendar.MONTH);
                                                calendar.set(calendar.get(Calendar.YEAR),
                                                             currentMonth, periodTime);
                                                long fixedCurrentTime = calendar.getTime().
                                                        getTime();
                                                calendar.set(calendar.get(Calendar.YEAR),
                                                             currentMonth + 1, periodTime);
                                                long fixedNextTime = calendar.getTime().getTime();
                                                long monthDateDifference = fixedNextTime -
                                                                           fixedCurrentTime;
                                                long currentDateDifference = fixedCurrentTime -
                                                                             currentTime;
                                                long datesDiff, totalDatesDif;
                                                if (currentDateDifference < 0) {
                                                    datesDiff = monthDateDifference +
                                                                currentDateDifference;
                                                    totalDatesDif = fixedNextTime -
                                                                    monthUsageStartTimeStamp;
                                                } else {
                                                    datesDiff = currentDateDifference;
                                                    totalDatesDif = fixedCurrentTime -
                                                                    monthUsageStartTimeStamp;
                                                }
                                                // calculated the average allowed time for month period
                                                if (datesDiff >= currentTime -
                                                                 monthUsageStartTimeStamp) {
                                                    allowedData = ((allowedData * totalDatesDif) /
                                                                   monthDateDifference);
                                                }
                                                // Get the 5 minutes ahead of fixed date.So then
                                                // can get the new period when the service run
                                                // between the fixed date start time and this time
                                                calendar.set(calendar.get(Calendar.YEAR),
                                                             currentMonth, periodTime,
                                                             0, 5);
                                                monthCurrentDateTimeStamp = calendar.getTime().
                                                        getTime();
                                            }

                                            long dataUsage = 0;
                                            //Checked whether the new period set is started or not
                                            if (!checkTimeChange && packageTimeValue != null) {
                                                if ((periodTimeValue <= (currentTime -
                                                                         Long.parseLong(packageTimeValue)) &&
                                                     periodTimeTypeValue != monthTypeValue) ||
                                                    (periodTimeTypeValue == monthTypeValue &&
                                                     monthCurrentDate == periodTime &&
                                                     currentTime <= monthCurrentDateTimeStamp)) {
                                                    //Store the new period start time for specific package
                                                    dataParams.put(key, String.valueOf(currentTime));
                                                    Preference.
                                                            putStringMap(context,
                                                                         Constants.PreferenceFlag.DATA_USAGE_START_TIME,
                                                                         dataParams);
                                                    startTimeStamp = currentTime;
                                                    endTimeStamp = currentTime + 1000 * 60 * 60 * 24;
                                                } else {
                                                    startTimeStamp = Long.parseLong(packageTimeValue);
                                                    endTimeStamp = Long.parseLong(packageTimeValue) + 1000 * 60 * 60 * 24;
                                                }

                                                long wifiBytes, mobileBytes;
                                                if (appNetworkUsagePayload.
                                                        getString("networkType").equals("wifi")) {
                                                    dataUsage = CommonUtils.
                                                            getAppsDataUsage(context, 1,
                                                                             getSubscriberId(context,
                                                                                             1),
                                                                             appNetworkUsagePayload.
                                                                                     getString("packageName"),
                                                                             startTimeStamp,
                                                                             endTimeStamp);
                                                } else if (appNetworkUsagePayload.
                                                        getString("networkType").equals("mobile")) {
                                                    dataUsage = CommonUtils.
                                                            getAppsDataUsage(context, 0,
                                                                             getSubscriberId(context,
                                                                                             0),
                                                                             appNetworkUsagePayload.
                                                                                     getString("packageName"),
                                                                             startTimeStamp,
                                                                             currentTime);
                                                } else {
                                                    wifiBytes = CommonUtils.
                                                            getAppsDataUsage(context, 1,
                                                                             getSubscriberId(context,
                                                                                             1),
                                                                             appNetworkUsagePayload.
                                                                                     getString("packageName"),
                                                                             startTimeStamp,
                                                                             endTimeStamp);
                                                    mobileBytes = CommonUtils.
                                                            getAppsDataUsage(context, 0,
                                                                             getSubscriberId(context,
                                                                                             0),
                                                                             appNetworkUsagePayload.
                                                                                     getString("packageName"),
                                                                             startTimeStamp,
                                                                             endTimeStamp);

                                                    dataUsage = wifiBytes + mobileBytes;
                                                }
                                            }

                                            if (dataUsage > allowedData) {
                                                int activeType = getActiveNetworkType(context);
                                                if (appNetworkUsagePayload.
                                                        getBoolean("allowBlock") &&
                                                    ((activeType == 1 &&
                                                      (appNetworkUsagePayload.
                                                              getString("networkType").
                                                              equals("wifi") ||
                                                       appNetworkUsagePayload.
                                                               getString("networkType").
                                                               equals("wifi&mobile"))) ||
                                                     (activeType == 0 &&
                                                      (appNetworkUsagePayload.
                                                              getString("networkType").
                                                              equals("mobile") ||
                                                       appNetworkUsagePayload.
                                                               getString("networkType").
                                                               equals("wifi&mobile"))))) {
                                                    networkViolateApps.put(DATA_VIOLATE_APP_PACKAGE,
                                                                           appNetworkUsagePayload
                                                                                   .getString("packageName"));
                                                    dataViolateList.add(appNetworkUsagePayload
                                                                                .getString("packageName"));
                                                }
                                            }
                                        }
                                    }
                                    if (networkViolateApps.length() != 0) {
                                        violateDataUsageAppsResult.put(networkViolateApps);
                                    }
                                }
                            }
                        }
                    }
                    if (violateAppsResult.length() != 0) {
                        Preference.putString(context, Constants.PreferenceFlag.VIOLATE_APPS_DATA,
                                             String.valueOf(violateAppsResult));
                        Intent restrictionIntent = new Intent(context, AppLockService.class);
                        restrictionIntent.setAction(Constants.APP_LOCK_SERVICE);
                        restrictionIntent.putStringArrayListExtra(Constants.AppRestriction.APP_LIST,
                                                                  screenViolateList);
                    }
                    if (violateDataUsageAppsResult.length() != 0) {
                        Preference.putString(context, Constants.PreferenceFlag.VIOLATE_DATA_USAGE_APPS,
                                             String.valueOf(violateDataUsageAppsResult));
                        Intent intent = new Intent(context, EntgraVpnService.class);
                        intent.putStringArrayListExtra("packages", dataViolateList);
                        context.startService(intent);
                    }
                }
            }
        } catch (JSONException e) {
            String msg = "Error in parsing app usage time configuration payload.";
            Log.e(TAG, msg, e);
            throw new AndroidAgentException(msg, e);
        }
    }

    @SuppressLint({"MissingPermission", "HardwareIds"})
    private String getSubscriberId(Context context, int networkType) {
        if (ConnectivityManager.TYPE_MOBILE == networkType) {
            TelephonyManager tm = (TelephonyManager) context.getSystemService(Context.TELEPHONY_SERVICE);
            return tm.getSubscriberId();
        }
        return "";
    }

    private static int getActiveNetworkType(Context context) {
        ConnectivityManager cm = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
        NetworkInfo ni = (cm == null ? null : cm.getActiveNetworkInfo());
        int type = 0;
        if (ni != null) {
            type = ni.getType();
        }
        return type;
    }
}
