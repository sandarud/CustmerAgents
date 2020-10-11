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
import android.app.admin.DevicePolicyManager;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.os.Build;
import android.telephony.TelephonyManager;
import android.util.Log;
import androidx.annotation.RequiresApi;
import eu.faircode.netguard.EntgraVpnService;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.wso2.iot.agent.AndroidAgentException;
import org.wso2.iot.agent.R;
import org.wso2.iot.agent.api.ApplicationManager;
import org.wso2.iot.agent.beans.DeviceAppInfo;
import org.wso2.iot.agent.services.operation.OperationManager;
import org.wso2.iot.agent.utils.CommonUtils;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class AppUsageTimeAlarmService extends IntentService {

    private Context context;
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
                    ArrayList<String> screenViolateList = new ArrayList<>();
                    ArrayList<String> allowToBlockScreenList = new ArrayList<>();
                    Map<String, String> screenUsageParameters = new HashMap<>();
                    boolean allowScreenNotification = false;

                    JSONArray applicationsDataUsagePayload;
                    JSONObject appNetworkUsagePayload;
                    ArrayList<String> dataViolateList = new ArrayList<>();
                    ArrayList<String> allowToBlockDataList = new ArrayList<>();
                    Map<String, String> networkUsageParameters = new HashMap<>();
                    boolean allowDataNotification = false;

                    ArrayList<String> globalScreenViolatePackageList = new ArrayList<>();
                    ArrayList<String> globalNetworkViolatePackageList = new ArrayList<>();

                    if (payloadData.getBoolean(Constants.SCREEN_USAGE_ENABLE)) {
                        allowScreenNotification = payloadData.
                                getBoolean(Constants.ALLOW_SCREEN_USAGE_NOTIFICATION);
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP_MR1) {
                            UsageStatsManager usageStatsManager = (UsageStatsManager)
                                    context.getSystemService(Context.USAGE_STATS_SERVICE);
                            if (usageStatsManager != null) {
                                applicationsUsageTimePayload = payloadData.
                                        getJSONArray(Constants.SCREEN_USAGE_TABLE_DATA);
                                Map<String, String> usageStartTimeStamp = Preference.
                                        getStringMap(context, Constants.PreferenceFlag.USAGE_START_TIME);
                                for (String key : usageStartTimeStamp.keySet()) {
                                    //Create a new hash map for every package and their start time.
                                    String timeValue = usageStartTimeStamp.get(key);
                                    screenUsageParameters.put(key, String.valueOf(timeValue));
                                }
                                for (int i = 0; i < applicationsUsageTimePayload.length(); i++) {
                                    appUsageTimePayload = new
                                            JSONObject(applicationsUsageTimePayload.getString(i));
                                    if (!appUsageTimePayload.isNull(Constants.APP_USAGE_PACKAGE_NAME)) {
                                        for (String key : usageStartTimeStamp.keySet()) {
                                            String packageTimeValue = usageStartTimeStamp.get(key);

                                            if (key.equals(appUsageTimePayload.
                                                    getString(Constants.APP_USAGE_PACKAGE_NAME))) {
                                                long allowedTimeValue = 1000L * appUsageTimePayload
                                                        .getInt(Constants.SCREEN_USAGE_ALLOWED_TIME) * appUsageTimePayload
                                                                                .getInt(Constants.SCREEN_USAGE_ALLOWED_TIME_TYPE);
                                                long periodTimeTypeValue = appUsageTimePayload.
                                                        getInt(Constants.APP_USAGE_PERIOD_TIME_TYPE);
                                                int periodTime = appUsageTimePayload.
                                                        getInt(Constants.APP_USAGE_PERIOD_TIME);
                                                long periodTimeValue = 1000L * periodTimeTypeValue *
                                                                       periodTime;

                                                //Checked whether the new period set is started or not
                                                long totalAppScreenUsage = 0;
                                                long startTimeStamp;
                                                if (!checkTimeChange && packageTimeValue != null) {
                                                    startTimeStamp = calculateStartTimeStamp(context,
                                                                                             Long.parseLong(packageTimeValue),
                                                                                             periodTimeValue,
                                                                                             periodTimeTypeValue,
                                                                                             periodTime,
                                                                                             Constants.SCREEN_USAGE_ENABLE);


                                                    String usageType = Preference.
                                                            getString(context,
                                                                      Constants.PreferenceFlag.APP_USAGE_TYPE);

                                                    if (usageType != null && usageType.equals(Constants.SCREEN_USAGE_ENABLE)) {
                                                        screenUsageParameters.
                                                                put(key, String.valueOf(currentTime));
                                                        Preference.
                                                                putStringMap(context,
                                                                             Constants.PreferenceFlag.USAGE_START_TIME,
                                                                             screenUsageParameters);
                                                    }

                                                    totalAppScreenUsage = getScreenUsage(context,
                                                                                   appUsageTimePayload.
                                                                                           getString(Constants.APP_USAGE_PACKAGE_NAME),
                                                                                   startTimeStamp,
                                                                                   currentTime);
                                                }

                                                if (allowedTimeValue < totalAppScreenUsage) {
                                                    screenViolateList.add(appUsageTimePayload
                                                                                  .getString(Constants.APP_USAGE_PACKAGE_NAME));
                                                    if (appUsageTimePayload
                                                            .getBoolean(Constants.ALLOW_TO_BLOCK_ENABLE)) {
                                                        allowToBlockScreenList.add(appUsageTimePayload
                                                                                           .getString(Constants.APP_USAGE_PACKAGE_NAME));
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (payloadData.getBoolean(Constants.NETWORK_USAGE_ENABLE)) {
                        allowDataNotification = payloadData.getBoolean(Constants.ALLOW_NETWORK_USAGE_NOTIFICATION);
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                            applicationsDataUsagePayload = payloadData.getJSONArray(Constants.NETWORK_USAGE_TABLE_DATA);
                            Map<String, String> dataUsageStartTimeStamp = Preference.
                                    getStringMap(context, Constants.PreferenceFlag.DATA_USAGE_START_TIME);
                            for (String key : dataUsageStartTimeStamp.keySet()) {
                                //Create a new hash map for every package and their start time.
                                String timeValue = dataUsageStartTimeStamp.get(key);
                                networkUsageParameters.put(key, String.valueOf(timeValue));
                            }

                            for (int i = 0; i < applicationsDataUsagePayload.length(); i++) {
                                appNetworkUsagePayload = new
                                        JSONObject(applicationsDataUsagePayload.getString(i));
                                if (!appNetworkUsagePayload.isNull(Constants.APP_USAGE_PACKAGE_NAME)) {
                                    for (String key : dataUsageStartTimeStamp.keySet()) {
                                        String packageTimeValue = dataUsageStartTimeStamp.get(key);
                                        if (key.equals(appNetworkUsagePayload.
                                                getString(Constants.APP_USAGE_PACKAGE_NAME))) {
                                            long allowedData = 1024L * appNetworkUsagePayload
                                                    .getInt(Constants.NETWORK_USAGE_ALLOWED_DATA_TYPE) *
                                                               appNetworkUsagePayload
                                                                       .getInt(Constants.NETWORK_USAGE_ALLOWED_DATA);
                                            long startTimeStamp, endTimeStamp;
                                            long periodTimeTypeValue = appNetworkUsagePayload.
                                                    getInt(Constants.APP_USAGE_PERIOD_TIME_TYPE);
                                            int periodTime = appNetworkUsagePayload.
                                                    getInt(Constants.APP_USAGE_PERIOD_TIME);
                                            long periodTimeValue = 1000L * periodTimeTypeValue *
                                                                   periodTime;
                                            long dataUsage = 0;
                                            if (!checkTimeChange && packageTimeValue != null) {
                                                startTimeStamp = calculateStartTimeStamp(context,
                                                                                         Long.parseLong(packageTimeValue),
                                                                                         periodTimeValue,
                                                                                         periodTimeTypeValue,
                                                                                         periodTime,
                                                                                         Constants.NETWORK_USAGE_ENABLE);
                                                String usageType = Preference.
                                                        getString(context,
                                                                  Constants.PreferenceFlag.APP_USAGE_TYPE);

                                                if (usageType != null && usageType.equals(Constants.NETWORK_USAGE_ENABLE)) {
                                                    networkUsageParameters.
                                                            put(key, String.valueOf(currentTime));
                                                    Preference.
                                                            putStringMap(context,
                                                                         Constants.PreferenceFlag.USAGE_START_TIME,
                                                                         networkUsageParameters);
                                                }

                                                endTimeStamp = startTimeStamp + periodTimeValue;
                                                dataUsage = getNetworkUsage(context,
                                                                            appNetworkUsagePayload.
                                                                                    getString(Constants.NETWORK_USAGE_NETWORK_TYPE),
                                                                            appNetworkUsagePayload.
                                                                                    getString(Constants.APP_USAGE_PACKAGE_NAME),
                                                                            startTimeStamp,
                                                                            endTimeStamp);
                                            }

                                            if (dataUsage > allowedData) {
                                                int activeType = getActiveNetworkType(context);
                                                //Filter the violated package which need to blacklist and apply the VPN
                                                if ((activeType == 1 &&
                                                      (appNetworkUsagePayload.
                                                              getString(Constants.NETWORK_USAGE_NETWORK_TYPE).
                                                              equals("wifi") ||
                                                       appNetworkUsagePayload.
                                                               getString(Constants.NETWORK_USAGE_NETWORK_TYPE).
                                                               equals("wifiAndMobile"))) ||
                                                     (activeType == 0 &&
                                                      (appNetworkUsagePayload.
                                                              getString(Constants.NETWORK_USAGE_NETWORK_TYPE).
                                                              equals("mobile") ||
                                                       appNetworkUsagePayload.
                                                               getString(Constants.NETWORK_USAGE_NETWORK_TYPE).
                                                               equals("wifiAndMobile")))) {
                                                    dataViolateList.add(appNetworkUsagePayload
                                                                                .getString(Constants.APP_USAGE_PACKAGE_NAME));
                                                    if (appNetworkUsagePayload
                                                            .getBoolean(Constants.ALLOW_TO_BLOCK_ENABLE)) {
                                                        allowToBlockDataList.add(appNetworkUsagePayload
                                                                                    .getString(Constants.APP_USAGE_PACKAGE_NAME));
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (payloadData.getBoolean(Constants.GLOBAL_SCREEN_USAGE_ENABLE) &&
                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP_MR1) {
                        long allowedTimeValue = 1000L * payloadData.getInt(Constants.GLOBAL_SCREEN_USAGE_ALLOWED_TIME) *
                                                payloadData.getInt(Constants.GLOBAL_SCREEN_USAGE_ALLOWED_TIME_TYPE);
                        long periodTimeTypeValue = payloadData.getInt(Constants.GLOBAL_SCREEN_USAGE_PERIOD_TIME_TYPE);
                        int periodTime = payloadData.getInt(Constants.GLOBAL_SCREEN_USAGE_PERIOD_TIME);
                        long periodTimeValue = 1000L * periodTimeTypeValue * periodTime;
                        long packageTimeValue = Preference.
                                getLong(context, Constants.PreferenceFlag.GLOBAL_SCREEN_USAGE_START_TIME);

                        long totalAppsScreenUsage = 0;
                        ApplicationManager applicationManager = new ApplicationManager(context.getApplicationContext());
                        ArrayList<DeviceAppInfo> apps = new ArrayList<>(applicationManager.getInstalledApps().values());

                        if (!checkTimeChange && packageTimeValue != 0) {
                            long startTimeStamp = calculateStartTimeStamp(context, packageTimeValue,
                                                                          periodTimeValue,
                                                                          periodTimeTypeValue,
                                                                          periodTime,
                                                                          Constants.GLOBAL_SCREEN_USAGE_ENABLE);

                            String usageType = Preference.
                                    getString(context, Constants.PreferenceFlag.APP_USAGE_TYPE);

                            if (usageType != null && usageType.equals(Constants.GLOBAL_SCREEN_USAGE_ENABLE)) {
                                Preference.putLong(context,
                                                   Constants.PreferenceFlag.GLOBAL_SCREEN_USAGE_START_TIME,
                                                   currentTime);
                                String globalScreenUsageViolatedList = Preference.getString(context,
                                                      Constants.PreferenceFlag.GLOBAL_SCREEN_USAGE_VIOLATE_LIST);
                                if (globalScreenUsageViolatedList != null) {
                                    String blockedApps = globalScreenUsageViolatedList.replaceAll(Constants.LIST_SYMBOL,
                                                                                                  "$1");
                                    String[] violatedApps = blockedApps.split(", ");
                                    for (String packages : violatedApps) {
                                        blockViolateApps(context, packages, false);
                                    }
                                }
                            }

                            for (DeviceAppInfo infoApp : apps) {
                                if (!infoApp.getPackagename().equals(context.getPackageName())) {
                                    totalAppsScreenUsage += getScreenUsage(context, infoApp.getPackagename(),
                                                                           startTimeStamp, currentTime);
                                }
                            }
                        }

                        if (totalAppsScreenUsage > allowedTimeValue) {
                            if (payloadData.
                                    getBoolean(Constants.GLOBAL_SCREEN_USAGE_ALLOW_BLOCK_ENABLE)) {
                                for (DeviceAppInfo infoApp : apps) {
                                    if (!infoApp.getPackagename().equals(context.getPackageName())) {
                                        globalScreenViolatePackageList.add(infoApp.getPackagename());
                                        blockViolateApps(context, infoApp.getPackagename(),
                                                         true);
                                    }
                                }
                                Preference.putString(context,
                                                     Constants.PreferenceFlag.GLOBAL_SCREEN_USAGE_VIOLATE_LIST,
                                                     String.valueOf(globalScreenViolatePackageList));
                            }
                        }
                    }
                    if (payloadData.getBoolean(Constants.GLOBAL_NETWORK_USAGE_ENABLE) &&
                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP_MR1) {

                        long allowedDataValue = 1024L * payloadData.getInt(Constants.GLOBAL_NETWORK_USAGE_ALLOWED_DATA_TYPE) *
                                           payloadData.getInt(Constants.GLOBAL_NETWORK_USAGE_ALLOWED_DATA);
                        long periodTimeTypeValue = payloadData.getInt(Constants.GLOBAL_NETWORK_USAGE_PERIOD_TIME_TYPE);
                        int periodTime = payloadData.getInt(Constants.GLOBAL_NETWORK_USAGE_PERIOD_TIME);
                        long periodTimeValue = 1000L * periodTimeTypeValue * periodTime;
                        long packageTimeValue = Preference.
                                getLong(context, Constants.PreferenceFlag.GLOBAL_NETWORK_USAGE_START_TIME);
                        long totalAppsNetworkUsage = 0;
                        List<String> installedAppPackages = CommonUtils.getInstalledAppPackages(context);

                        if (!checkTimeChange && packageTimeValue != 0) {
                            long startTimeStamp = calculateStartTimeStamp(context, packageTimeValue,
                                                                          periodTimeValue,
                                                                          periodTimeTypeValue,
                                                                          periodTime,
                                                                          Constants.GLOBAL_NETWORK_USAGE_ENABLE);

                            String usageType = Preference.getString(context,
                                                                    Constants.PreferenceFlag.APP_USAGE_TYPE);
                            if (usageType != null && usageType.equals(Constants.GLOBAL_NETWORK_USAGE_ENABLE)) {
                                Preference.putLong(context,
                                                   Constants.PreferenceFlag.GLOBAL_NETWORK_USAGE_START_TIME,
                                                   currentTime);
                            }
                            long endTimeStamp = startTimeStamp + periodTimeValue;

                            for (String packageName : installedAppPackages) {
                                if (!packageName.equals(context.getPackageName())) {
                                    totalAppsNetworkUsage += getNetworkUsage(context,
                                                                             payloadData.getString(Constants.GLOBAL_NETWORK_USAGE_NETWORK_TYPE),
                                                                             packageName, startTimeStamp,
                                                                             endTimeStamp);
                                }
                            }
                        }
                        if (totalAppsNetworkUsage > allowedDataValue) {
                            if (payloadData.
                                    getBoolean(Constants.GLOBAL_NETWORK_USAGE_ALLOW_VPN_ENABLE)) {
                                for (String packageName : installedAppPackages) {
                                    if (!packageName.equals(context.getPackageName())) {
                                        globalNetworkViolatePackageList.add(packageName);
                                    }
                                }
                                //Apply the VPN for all packages.
                                Intent intent = new Intent(context, EntgraVpnService.class);
                                intent.putStringArrayListExtra("packages", globalNetworkViolatePackageList);
                                context.startService(intent);
                                Preference.putBoolean(context,
                                                   Constants.PreferenceFlag.GLOBAL_NETWORK_USAGE_VIOLATE,
                                                   true);
                            }
                        } else {
                            Preference.putBoolean(context,
                                                  Constants.PreferenceFlag.GLOBAL_NETWORK_USAGE_VIOLATE,
                                                  false);
                        }
                    }

                    if (screenViolateList.size() != 0) {
                        Preference.putString(context, Constants.PreferenceFlag.VIOLATE_APPS_DATA,
                                             String.valueOf(screenViolateList));
                        String disallowedApps = Preference.
                                getString(context, Constants.AppRestriction.DISALLOWED_APPS);
                        String blockedScreenViolateApps = Preference.
                                getString(context, Constants.PreferenceFlag.BLOCK_SCREEN_VIOLATE_APPS);

                        String[] disallowedAppsArray;
                        String[] blockedScreenViolateAppsArray;

                        //Removing the already blocked apps which are used in-app restriction policy
                        //from the screen violated package list
                        if (disallowedApps != null) {
                            disallowedAppsArray = disallowedApps.split(Constants.COMMA_SYMBOL);
                            screenViolateList.removeAll(Arrays.asList(disallowedAppsArray));
                            allowToBlockScreenList.removeAll(Arrays.asList(disallowedAppsArray));
                        }
                        if (blockedScreenViolateApps != null) {
                            String alreadyBlockedList = blockedScreenViolateApps.
                                    replaceAll(Constants.LIST_SYMBOL, "$1");
                            blockedScreenViolateAppsArray = alreadyBlockedList.split(", ");

                            // Removing blacklisting from the none violated packages which are already blocked before
                            List<String> itemList = new ArrayList<>(Arrays.asList(blockedScreenViolateAppsArray));
                            itemList.removeAll(allowToBlockScreenList);
                            if (itemList.size() != 0) {
                                for (String appName : itemList) {
                                    blockViolateApps(context, appName, false);
                                }
                            }
                            List<String> notificationList = new ArrayList<>(Arrays.asList(blockedScreenViolateAppsArray));
                            screenViolateList.removeAll(notificationList);
                        }

                        ArrayList<String> screenViolateAppsNames = getAppsNames(screenViolateList);
                        if (allowToBlockScreenList.size() != 0) {
                            for (int x = 0; x < allowToBlockScreenList.size(); x++) {
                                blockViolateApps(context, allowToBlockScreenList.get(x), true);
                            }
                        }
                        if (allowScreenNotification && screenViolateAppsNames.size() != 0) {
                            String appNames = String.valueOf(screenViolateAppsNames).
                                    replaceAll(Constants.LIST_SYMBOL, "$1");
                            CommonUtils.displayNotification(context,
                                                            R.drawable.ic_warning_white_24dp,
                                                            context.getResources().getString(R.string.policy_violation_title_app_usage),
                                                            context.getResources().
                                                                    getString(R.string.policy_violation_app_usage_tail_screen) +
                                                            appNames,
                                                            null,
                                                            null,
                                                            Constants.APP_SCREEN_USAGE_VIOLATION_ID);
                        }
                        Preference.putString(context, Constants.PreferenceFlag.BLOCK_SCREEN_VIOLATE_APPS,
                                             String.valueOf(allowToBlockScreenList));
                    } else {
                        String unBlockedScreenAppsList = Preference.
                                getString(context, Constants.PreferenceFlag.BLOCK_SCREEN_VIOLATE_APPS);
                        if (unBlockedScreenAppsList != null) {//Apply the VPN for violated packages which are not allowed to block
                        Intent intent = new Intent(context, EntgraVpnService.class);
                        intent.putStringArrayListExtra("packages", dataViolateList);
                        context.startService(intent);
                            String blockedApps = unBlockedScreenAppsList.
                                    replaceAll(Constants.LIST_SYMBOL, "$1");
                            String[] blockedAppsArray = blockedApps.split(", ");
                            //Enabling previously hidden apps due to none violation.
                            for (String appName : blockedAppsArray) {
                                blockViolateApps(context, appName, false);
                            }
                            Preference.putString(context, Constants.PreferenceFlag.BLOCK_SCREEN_VIOLATE_APPS,null);
                        }
                    }

                    if (dataViolateList.size() != 0) {
                        Preference.putString(context, Constants.PreferenceFlag.VIOLATE_DATA_USAGE_APPS,
                                             String.valueOf(dataViolateList));
                        String disallowedApps = Preference.
                                getString(context, Constants.AppRestriction.DISALLOWED_APPS);

                        String blockedDataViolateApps = Preference.
                                getString(context, Constants.PreferenceFlag.BLOCK_DATA_VIOLATE_APPS);

                        String[] disallowedAppsArray;
                        String[] blockedDataViolateAppsArray;

                        //Removing the already blocked apps which are used in-app restriction policy
                        //from the data violated package list
                        if (disallowedApps != null) {
                            disallowedAppsArray = disallowedApps.split(Constants.COMMA_SYMBOL);
                            allowToBlockDataList.removeAll(Arrays.asList(disallowedAppsArray));
                            dataViolateList.removeAll(Arrays.asList(disallowedAppsArray));
                        }

                        if (blockedDataViolateApps != null) {
                            String alreadyBlockedList = blockedDataViolateApps.
                                    replaceAll(Constants.LIST_SYMBOL, "$1");
                            blockedDataViolateAppsArray = alreadyBlockedList.split(", ");

                            // Removing blacklisting from the none violated packages which are already blocked before
                            List<String> itemList = new ArrayList<>(Arrays.asList(blockedDataViolateAppsArray));
                            itemList.removeAll(allowToBlockScreenList);
                            if (itemList.size() != 0) {
                                for (String appName : itemList) {
                                    blockViolateApps(context, appName, false);
                                }
                            }

                            List<String> notificationList = new ArrayList<>(Arrays.asList(blockedDataViolateAppsArray));
                            dataViolateList.removeAll(notificationList);
                        }

                        //Apply the VPN for violated packages which are not allowed to block
                        Intent intent = new Intent(context, EntgraVpnService.class);
                        intent.putStringArrayListExtra("packages", dataViolateList);
                        context.startService(intent);
                        ArrayList<String> dataViolateAppsNames = getAppsNames(dataViolateList);

                        if (allowToBlockDataList.size() != 0) {
                            for (int x = 0; x < allowToBlockDataList.size(); x++) {
                                blockViolateApps(context, allowToBlockDataList.get(x), true);
                            }
                        }
                        if (allowDataNotification && dataViolateAppsNames.size() != 0) {
                            String appNames = String.valueOf(dataViolateAppsNames).
                                    replaceAll(Constants.LIST_SYMBOL, "$1");
                            CommonUtils.displayNotification(context,
                                                            R.drawable.ic_warning_white_24dp,
                                                            context.getResources().
                                                                    getString(R.string.policy_violation_title_app_usage),
                                                            context.getResources().
                                                                    getString(R.string.policy_violation_app_usage_tail_data) +
                                                            appNames,
                                                            null,
                                                            null,
                                                            Constants.APP_DATA_USAGE_VIOLATION_ID);
                        }
                        Preference.putString(context, Constants.PreferenceFlag.BLOCK_DATA_VIOLATE_APPS,
                                             String.valueOf(allowToBlockScreenList));
                    } else {
                        String unBlockedDataAppsList = Preference.
                                getString(context, Constants.PreferenceFlag.BLOCK_DATA_VIOLATE_APPS);
                        if (unBlockedDataAppsList != null) {
                            String blockedApps = unBlockedDataAppsList.
                                    replaceAll(Constants.LIST_SYMBOL, "$1");
                            String[] blockedDataAppsArray = blockedApps.split(", ");
                            //Enabling previously hidden apps due to revoking the app usage.
                            for (String appName : blockedDataAppsArray) {
                                blockViolateApps(context, appName, false);
                            }
                            Preference.putString(context, Constants.PreferenceFlag.BLOCK_DATA_VIOLATE_APPS,null);
                        }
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
    private static String getSubscriberId(Context context, int networkType) {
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

    private void blockViolateApps(Context context, String packageName, boolean blockApplication) {
        DevicePolicyManager devicePolicyManager = (DevicePolicyManager) getSystemService(Context.DEVICE_POLICY_SERVICE);
        ComponentName cdmDeviceAdmin = AgentDeviceAdminReceiver.getComponentName(context);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP && devicePolicyManager.
                isDeviceOwnerApp(cdmDeviceAdmin.getPackageName())) {
            devicePolicyManager.setApplicationHidden(cdmDeviceAdmin, packageName, blockApplication);
        }
    }

    private ArrayList<String> getAppsNames(ArrayList<String> violateList) throws AndroidAgentException {
        PackageManager pm;
        ApplicationInfo appInfo;
        ArrayList<String> violateAppsNames = new ArrayList<>();
        if (violateList.size() != 0) {
            for (int i = 0; i < violateList.size(); i++) {
                pm = getPackageManager();
                try {
                    appInfo = pm.getApplicationInfo(violateList.get(i), 0);
                } catch (PackageManager.NameNotFoundException e) {
                    String msg = "Error in parsing package name.";
                    Log.e(TAG, msg, e);
                    throw new AndroidAgentException(msg, e);
                }
                String packageName = getPackageManager().
                        getApplicationLabel(appInfo).toString();
                violateAppsNames.add(packageName);
            }
        }
        return violateAppsNames;
    }

    @RequiresApi(api = Build.VERSION_CODES.LOLLIPOP_MR1)
    private static long getScreenUsage(Context context, String packageName, long startTimeStamp,
                                       long endTimeStamp) {

        UsageStatsManager usageStatsManager = (UsageStatsManager)
                context.getSystemService(Context.USAGE_STATS_SERVICE);
        UsageEvents usageEvents = usageStatsManager.
                queryEvents(startTimeStamp, endTimeStamp);
        UsageEvents.Event event = new UsageEvents.Event();
        long eventUsageTime = 0, totalAppUsage;

        ArrayList<Integer> events = new ArrayList<>();
        //Run all events one by one and calculate the usage
        while (usageEvents.hasNextEvent()) {
            usageEvents.getNextEvent(event);
            String currentPackage = event.getPackageName();
            long foreGroundTimeStamp = 0, backGroundTimeStamp = 0;
            if (currentPackage.equals(packageName)) {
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
                                      endTimeStamp,
                                      startTimeStamp,
                                      eventUsageTime,
                                      packageName);

        return totalAppUsage;
    }

    private static long getNetworkUsage(Context context, String networkType, String packageName,
                                        long startTimeStamp, long endTimeStamp) throws AndroidAgentException{

        long wifiBytes, mobileBytes, dataUsage=0;
//        if (networkType.equals("wifi")) {
//            dataUsage = CommonUtils.getAppsDataUsage(context, ConnectivityManager.TYPE_WIFI,
//                                                     getSubscriberId(context,
//                                                                     ConnectivityManager.TYPE_WIFI),
//                                                     packageName, startTimeStamp, endTimeStamp);
//        } else if (networkType.equals("mobile")) {
//            dataUsage = CommonUtils.getAppsDataUsage(context, ConnectivityManager.TYPE_MOBILE,
//                                                     getSubscriberId(context,
//                                                                     ConnectivityManager.TYPE_MOBILE),
//                                                     packageName, startTimeStamp, endTimeStamp);
//        } else {
//            wifiBytes = CommonUtils.getAppsDataUsage(context, ConnectivityManager.TYPE_WIFI,
//                                                     getSubscriberId(context,
//                                                                     ConnectivityManager.TYPE_WIFI),
//                                                     packageName, startTimeStamp, endTimeStamp);
//            mobileBytes = CommonUtils.getAppsDataUsage(context, ConnectivityManager.TYPE_MOBILE,
//                                                       getSubscriberId(context,
//                                                                       ConnectivityManager.TYPE_MOBILE),
//                                                     packageName, startTimeStamp, endTimeStamp);
//            dataUsage = wifiBytes + mobileBytes;
//        }
        return dataUsage;
    }

    private static long calculateStartTimeStamp(Context context, long packageTimeValue,
                                                long periodTimeValue, long periodTimeTypeValue,
                                                int periodTime, String usageType) {
        int monthTypeValue = Constants.APP_USAGE_MONTH_TYPE_VALUE;
        Calendar calendar = Calendar.getInstance();
        long currentTime = calendar.getTimeInMillis();
        int monthCurrentDate = calendar.get(Calendar.DAY_OF_MONTH);
        long startTimeStamp = 0, monthCurrentDateTimeStamp = 0;
        if (periodTimeTypeValue == monthTypeValue) {
            int currentMonth = calendar.get(Calendar.MONTH);
            // Get the 5 minutes ahead of fixed date.So then
            // can get the new period when the service run
            // between the fixed date start time and below time
            calendar.set(calendar.get(Calendar.YEAR), currentMonth, periodTime, 0,
                         5);
            monthCurrentDateTimeStamp = calendar.getTime().getTime();
        }

        //Checked whether the new period set is started or not
        if (packageTimeValue != 0) {
            if ((periodTimeValue <= (currentTime - packageTimeValue) &&
                 periodTimeTypeValue != monthTypeValue) || (periodTimeTypeValue == monthTypeValue &&
                 monthCurrentDate == periodTime && currentTime <= monthCurrentDateTimeStamp)) {
                //Store the new period start time for specific package
                Preference.putString(context, Constants.PreferenceFlag.APP_USAGE_TYPE, usageType);

                startTimeStamp = currentTime;
            } else {
                startTimeStamp = packageTimeValue;
            }
        }
        return startTimeStamp;
    }
}
