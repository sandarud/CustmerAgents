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
package org.wso2.iot.agent.services.operation;

import static android.content.Context.ACCOUNT_SERVICE;
import static android.content.Context.INPUT_METHOD_SERVICE;
import static android.content.Context.WINDOW_SERVICE;
import static com.android.volley.DefaultRetryPolicy.DEFAULT_BACKOFF_MULT;

import android.Manifest;
import android.accounts.Account;
import android.accounts.AccountManager;
import android.annotation.TargetApi;
import android.annotation.SuppressLint;
import android.app.AlarmManager;
import android.app.KeyguardManager;
import android.app.PendingIntent;
import android.app.admin.DevicePolicyManager;
import android.app.admin.FactoryResetProtectionPolicy;
import android.app.admin.FreezePeriod;
import android.app.admin.SystemUpdatePolicy;
import android.app.admin.WifiSsidPolicy;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStats;
import android.app.usage.UsageStatsManager;
import android.app.WallpaperManager;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Point;
import android.location.Location;
import android.media.AudioManager;
import android.net.ConnectivityManager;
import android.net.NetworkCapabilities;
import android.net.NetworkInfo;
import android.net.ProxyInfo;
import android.net.Uri;
import android.net.wifi.WifiManager;
import android.net.wifi.WifiSsid;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.FileUtils;
import android.os.IBinder;
import android.os.PowerManager;
import android.os.RemoteException;
import android.provider.Settings;
import android.telephony.TelephonyManager;
import android.telephony.data.ApnSetting;
import android.text.TextUtils;
import android.util.Base64;
import android.util.Log;
import android.util.Patterns;
import android.view.Display;
import android.view.MotionEvent;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodInfo;
import android.view.inputmethod.InputMethodManager;
import android.webkit.CookieManager;

import androidx.annotation.RequiresApi;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.localbroadcastmanager.content.LocalBroadcastManager;

import com.android.volley.DefaultRetryPolicy;
import com.android.volley.NetworkResponse;
import com.android.volley.Request;
import com.android.volley.RequestQueue;
import com.android.volley.Response;
import com.android.volley.VolleyError;
import com.android.volley.toolbox.HttpHeaderParser;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import org.apache.commons.io.input.ReversedLinesFileReader;
import org.apache.commons.net.ftp.FTPClient;
import org.apache.commons.net.ftp.FTPFile;
import org.apache.commons.lang3.StringUtils;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.wso2.iot.agent.AndroidAgentException;
import org.wso2.iot.agent.R;
import org.wso2.iot.agent.activities.BackgroundActivity;
import org.wso2.iot.agent.activities.KioskActivity;
import org.wso2.iot.agent.activities.LockActivity;
import org.wso2.iot.agent.activities.OpenVPNPermissionActivity;
import org.wso2.iot.agent.activities.RingActivity;
import org.wso2.iot.agent.activities.ScreenShareActivity;
import org.wso2.iot.agent.activities.SplashActivity;
import org.wso2.iot.agent.activities.VideoActivity;
import org.wso2.iot.agent.api.ApplicationManager;
import org.wso2.iot.agent.api.DeviceState;
import org.wso2.iot.agent.api.InputEventHandler;
import org.wso2.iot.agent.api.InputStreamVolleyRequest;
import org.wso2.iot.agent.api.RootChecker;
import org.wso2.iot.agent.api.RuntimeInfo;
import org.wso2.iot.agent.api.WiFiConfig;
import org.wso2.iot.agent.beans.AccountRestriction;
import org.wso2.iot.agent.beans.Address;
import org.wso2.iot.agent.beans.AlternateAppInstall;
import org.wso2.iot.agent.beans.ApnProfile;
import org.wso2.iot.agent.beans.AppRestriction;
import org.wso2.iot.agent.beans.Application;
import org.wso2.iot.agent.beans.ComplianceFeature;
import org.wso2.iot.agent.beans.DataUsageHistory;
import org.wso2.iot.agent.beans.DataUsagePolicyApp;
import org.wso2.iot.agent.beans.DataUsageRule;
import org.wso2.iot.agent.beans.DeviceAppInfo;
import org.wso2.iot.agent.beans.Notification;
import org.wso2.iot.agent.beans.Operation;
import org.wso2.iot.agent.beans.SSLCertificate;
import org.wso2.iot.agent.beans.ScreenUsagePolicyApp;
import org.wso2.iot.agent.beans.WifiProfile;
import org.wso2.iot.agent.events.beans.EventPayload;
import org.wso2.iot.agent.file.browser.FileBrowserRules;
import org.wso2.iot.agent.file.secure.folder.FileMonitorService;
import org.wso2.iot.agent.file.secure.folder.KeyStoreManagerException;
import org.wso2.iot.agent.file.secure.folder.SecureFolderManager;
import org.wso2.iot.agent.proxy.IDPTokenManagerException;
import org.wso2.iot.agent.file.browser.FileBrowserUtils;
import org.wso2.iot.agent.file.browser.FileListItem;
import org.wso2.iot.agent.proxy.interfaces.APIResultCallBack;
import org.wso2.iot.agent.proxy.utils.ServerUtilities;
import org.wso2.iot.agent.services.AgentDeviceAdminReceiver;
import org.wso2.iot.agent.services.AgentForegroundService;
import org.wso2.iot.agent.services.DataUsageDBService;
import org.wso2.iot.agent.services.DeviceInfoPayload;
import org.wso2.iot.agent.services.FileDownloadService;
import org.wso2.iot.agent.services.FileUploadService;
import org.wso2.iot.agent.services.GestureDispatchService;
import org.wso2.iot.agent.services.HighPriorityNotificationService;
import org.wso2.iot.agent.services.InputMethodEditor;
import org.wso2.iot.agent.services.LogPublisherFactory;
import org.wso2.iot.agent.services.NotificationService;
import org.wso2.iot.agent.services.OptimizedLocationService;
import org.wso2.iot.agent.services.PolicyComplianceChecker;
import org.wso2.iot.agent.services.PolicyOperationsMapper;
import org.wso2.iot.agent.services.ResultPayload;
import org.wso2.iot.agent.services.location.DeviceLocation;
import org.wso2.iot.agent.services.operation.util.AlternateAppInstaller;
import org.wso2.iot.agent.services.operation.util.FileDownloader;
import org.wso2.iot.agent.services.screenshare.ScreenSharingService;
import org.wso2.iot.agent.services.shell.RemoteShellExecutor;
import org.wso2.iot.agent.transport.exception.TransportHandlerException;
import org.wso2.iot.agent.transport.websocket.WebSocketSessionHandler;
import org.wso2.iot.agent.utils.CommonUtils;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.DateUtils;
import org.wso2.iot.agent.utils.PayloadParseUtil;
import org.wso2.iot.agent.utils.Preference;
import org.wso2.iot.agent.utils.UnitConversionUtil;
import org.wso2.iot.agent.utils.StreamHandler;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.time.LocalDate;
import java.time.MonthDay;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.Timer;
import java.util.TimerTask;
import java.util.concurrent.TimeUnit;

import io.entgra.entgrabrowser.BrowserAidlInterface;

public abstract class OperationManager implements APIResultCallBack, VersionBasedOperations {

    public static final String WIFI = "wifi";
    public static final String WIFI_AND_MOBILE = "wifiAndMobile";
    public static final String MOBILE = "mobile";
    public static final String MB = "1024";
    public static final String Minutes = "Minutes";
    public static final String Hours = "Hours";
    private final Context context;
    private final DevicePolicyManager devicePolicyManager;
    private final ComponentName cdmDeviceAdmin;
    private final ApplicationManager applicationManager;
    private final Resources resources;
    private final ResultPayload resultBuilder;
    private FileBrowserUtils fileBrowserUtils;

    private final NotificationService notificationService;

    private static final String TAG = OperationManager.class.getSimpleName();

    private static final String APP_INFO_TAG_NAME = "name";
    private static final String APP_INFO_TAG_PACKAGE = "package";
    private static final String APP_INFO_TAG_VERSION = "version";
    private static final String APP_INFO_TAG_SYSTEM = "isSystemApp";
    private static final String APP_INFO_TAG_RUNNING = "isActive";
    private static final String APP_INFO_TAG_USAGE_TIME = "appUsageTimeOfLast24h";
    private static final String APP_INFO_LAST_APP_USAGE_TIME = "lastAppUsageTime";
    private static final String APP_INFO_TAG_USAGE_LAUNCH_COUNT = "appLaunchCount";
    private static final String APP_INFO_TAG_SCREEN_USAGE = "screenUsage";
    private static final String APP_INFO_HOURLY_APP_USAGE = "hourlyUsage";
    private static final String APP_INFO_DAILY_APP_USAGE = "dailyUsage";
    private static final String APP_INFO_DAILY_APP_WIFI_DATA_USAGE = "dailyWifiDataUsage";
    private static final String APP_INFO_DAILY_APP_MOBILE_DATA_USAGE = "dailyMobileDataUsage";
    private static final String STATUS = "status";
    private static final String TIMESTAMP = "timestamp";
    private List<String> previouslyScreenUsageViolatedApps = new ArrayList<>();

    private static final int DEFAULT_PASSWORD_LENGTH = 0;
    private static final int DEFAULT_VOLUME = 0;
    private static final int DEFAULT_FLAG = 0;
    private static final int DEFAULT_PASSWORD_MIN_LENGTH = 4;
    private static final long DAY_MILLISECONDS_MULTIPLIER = 24 * 60 * 60 * 1000;
    private static double preLatitude;
    private static double preLongitude;
    private final PowerManager powerManager;
    private BrowserAidlInterface service;
    private RemoteServiceConnection serviceConnection;

    private AudioManager audioManager;
    private WifiManager wifiManager;
    private static InputStreamVolleyRequest volleyDownloadRequest;
    private static final int BUFFER_SIZE = 1024;
    private static final int READ_FAILED = -1;
    private static final int BUFFER_OFFSET = 0;

    private static FileDownloader fileDownloader;

    private float xPrev;
    private float yPrev;

    GestureDispatchService gestureDispatchService = new GestureDispatchService();

    public OperationManager(Context context) {
        this.context = context;
        this.resources = context.getResources();
        this.powerManager = (PowerManager) context.getSystemService(Context.POWER_SERVICE);
        this.devicePolicyManager =
                (DevicePolicyManager) context.getSystemService(Context.DEVICE_POLICY_SERVICE);
        this.cdmDeviceAdmin = new ComponentName(context, AgentDeviceAdminReceiver.class);
        this.applicationManager = new ApplicationManager(context.getApplicationContext());
        this.resultBuilder = new ResultPayload();
        notificationService = NotificationService.getInstance(context.getApplicationContext());
        audioManager = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
        if (Constants.DEBUG_MODE_ENABLED) {
            Log.d(TAG, "New OperationManager created.");
        }
    }

    /**
     * Methods used by child classes to retrieve values of private variables in Parent Class
     */

    /* Retrieve context resources. */
    Resources getContextResources() {
        return resources;
    }

    /* Retrieve resultBuilder. */
    ResultPayload getResultBuilder() {
        return resultBuilder;
    }

    public void buildErrorPayload(Operation operation, String message) {
        operation.setStatus(Constants.OPERATION_VALUE_ERROR);
        operation.setOperationResponse(message);
        getResultBuilder().build(operation);
    }

    public void buildSuccessPayload(Operation operation, String message) {
        operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
        operation.setOperationResponse(message);
        getResultBuilder().build(operation);
    }

    /* Retrieve devicePolicyManager. */
    public DevicePolicyManager getDevicePolicyManager() {
        return devicePolicyManager;
    }

    /* Retrieve parent profile devicePolicyManager. */
    DevicePolicyManager getParentDevicePolicyManager() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N
                && devicePolicyManager.isProfileOwnerApp(Constants.AGENT_PACKAGE)) {
            return devicePolicyManager.getParentProfileInstance(cdmDeviceAdmin);
        }
        return null;
    }

    /* Retrieve cdmDeviceAdmin */
    ComponentName getCdmDeviceAdmin() {
        return cdmDeviceAdmin;
    }

    /* Retrieve default password length */
    int getDefaultPasswordLength() {
        return DEFAULT_PASSWORD_LENGTH;
    }

    /* Retrieve applicationManager */
    ApplicationManager getApplicationManager() {
        return applicationManager;
    }

    /* Retrieve Default Password Minimum Length */
    int getDefaultPasswordMinLength() {
        return DEFAULT_PASSWORD_MIN_LENGTH;
    }

    /* Retrieve Day Milliseconds Multiplier */
    long getDayMillisecondsMultiplier() {
        return DAY_MILLISECONDS_MULTIPLIER;
    }

    /* Retrieve Context */
    public Context getContext() {
        return this.context;
    }

    /* Retrieve notification service instance*/
    NotificationService getNotificationService() {
        return notificationService;
    }
    /* End of methods used by child classes to access private variables in Parent Class */

    /**
     * Retrieve device information.
     *
     * @param operation - Operation object.
     */
    void getDeviceInfo(org.wso2.iot.agent.beans.Operation operation) throws AndroidAgentException {
        DeviceInfoPayload deviceInfoPayload = new DeviceInfoPayload(context);
        deviceInfoPayload.build();
        String replyPayload = deviceInfoPayload.getDeviceInfoPayload();
        operation.setOperationResponse(replyPayload);
        operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
        resultBuilder.build(operation);
        if (Constants.DEBUG_MODE_ENABLED) {
            Log.d(TAG, "getDeviceInfo executed.");
        }
    }

    /**
     * Retrieve location device information.
     *
     * @param operation Operation object
     */
    void getLocationInfo(org.wso2.iot.agent.beans.Operation operation) throws AndroidAgentException {
        DeviceLocation deviceLocation = new DeviceLocation(context);
        Location currentLocation = deviceLocation.getCurrentLocation();
        Address currentAddress = deviceLocation.getCurrentAddress();

        JSONObject result = new JSONObject();
        float[] results = new float[2];
        double distance;
        try {
            if (currentLocation != null) {
                double currLatitude;
                double currLongitude;
                if (preLatitude == 0 && preLongitude == 0) {
                    preLatitude = currentLocation.getLatitude();
                    preLongitude = currentLocation.getLongitude();
                    currLatitude = currentLocation.getLatitude();
                    currLongitude = currentLocation.getLongitude();
                    Location.distanceBetween(preLatitude, preLongitude, currLatitude,
                            currLongitude, results);
                    distance = results[0];
                } else {
                    currLatitude = currentLocation.getLatitude();
                    currLongitude = currentLocation.getLongitude();
                    Location.distanceBetween(preLatitude, preLongitude, currLatitude,
                            currLongitude, results);
                    distance = results[0];
                    preLatitude = currLatitude;
                    preLongitude = currLongitude;
                }
                float speed = currentLocation.getSpeed();
                float bearing = currentLocation.getBearing();
                double altitude = currentLocation.getAltitude();

                if (currLatitude != 0 && currLongitude != 0) {
                    result.put(Constants.LocationInfo.LATITUDE, currLatitude);
                    result.put(Constants.LocationInfo.LONGITUDE, currLongitude);
                    result.put(Constants.LocationInfo.ALTITUDE, altitude);
                    result.put(Constants.LocationInfo.SPEED, speed);
                    result.put(Constants.LocationInfo.BEARING, bearing);
                    result.put(Constants.LocationInfo.DISTANCE, distance);
                }
                if (currentAddress != null) {
                    result.put(Constants.LocationInfo.CITY, currentAddress.getCity());
                    result.put(Constants.LocationInfo.COUNTRY, currentAddress.getCountry());
                    result.put(Constants.LocationInfo.STATE, currentAddress.getState());
                    result.put(Constants.LocationInfo.STREET1, currentAddress.getStreet1());
                    result.put(Constants.LocationInfo.STREET2, currentAddress.getStreet2());
                    result.put(Constants.LocationInfo.ZIP, currentAddress.getZip());
                } else {
                    Log.e(TAG, "Address is not available for the given coordinates");
                }
                operation.setOperationResponse(result.toString());
                operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
                resultBuilder.build(operation);

                if (Constants.DEBUG_MODE_ENABLED) {
                    Log.d(TAG, "Device location sent");
                }
            } else {
                operation.setStatus(Constants.OPERATION_VALUE_ERROR);
                String errorMessage = "Location service is not enabled in the device";
                JSONObject errorResult = new JSONObject();
                errorResult.put(STATUS, errorMessage);
                errorResult.put(TIMESTAMP, Calendar.getInstance().getTime().toString());
                operation.setOperationResponse(errorMessage);
                resultBuilder.build(operation);
                Log.e(TAG, errorMessage);
            }
        } catch (JSONException e) {
            operation.setStatus(Constants.OPERATION_VALUE_ERROR);
            resultBuilder.build(operation);
            throw new AndroidAgentException("Invalid JSON format.", e);
        }
        if (Constants.DEBUG_MODE_ENABLED) {
            Log.d(TAG, "getLocationInfo executed.");
        }
    }

    public void setPackagesSuspended(Operation operation) {
        try {
            if (!CommonUtils.isDeviceOrProfileOwner(context)) {
                operation.setOperationResponse("Not Device or profile owner");
                operation.setStatus(Constants.OPERATION_VALUE_ERROR);
                resultBuilder.build(operation);
            } else {
                JSONObject appData = new JSONObject(operation.getPayLoad().toString());
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                    if (appData.has(Constants.ENABLED_PACKAGES)) {
                        JSONArray enabled = appData.getJSONArray(Constants.ENABLED_PACKAGES);
                        String[] enabledPackageNameList = PayloadParseUtil.toStringArray(enabled);
                        CommonUtils.getDevicePolicyManager(context)
                                .setPackagesSuspended(CommonUtils.getComponentName(context), enabledPackageNameList, false);
                    }

                    if (appData.has(Constants.DISABLED_PACKAGES)) {
                        JSONArray disabled = appData.getJSONArray(Constants.DISABLED_PACKAGES);
                        String[] disabledPackageNameList = PayloadParseUtil.toStringArray(disabled);
                        CommonUtils.getDevicePolicyManager(context)
                                .setPackagesSuspended(CommonUtils.getComponentName(context), disabledPackageNameList, true);
                    }
                }
                operation.setOperationResponse(operation.getPayLoad().toString());
                operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
                resultBuilder.build(operation);
            }
        } catch (JSONException e) {
            operation.setOperationResponse(e.toString());
            operation.setStatus(Constants.OPERATION_VALUE_ERROR);
            resultBuilder.build(operation);
        }
    }

    void getApplicationList(Operation operation,
                            boolean buildOperation) throws AndroidAgentException {
        ArrayList<DeviceAppInfo> apps = new ArrayList<>(applicationManager.getInstalledApps().values());
        JSONArray result = new JSONArray();
        RuntimeInfo runtimeInfo = new RuntimeInfo(context);
        Map<String, Application> applications = runtimeInfo.getAppMemory();
        DevicePolicyManager devicePolicyManager = CommonUtils.getDevicePolicyManager(context);
        ComponentName componentName = CommonUtils.getComponentName(context);
        for (DeviceAppInfo infoApp : apps) {
            JSONObject app = new JSONObject();
            try {
                Application application = applications.get(infoApp.getPackagename());
                app.put(APP_INFO_TAG_NAME, Uri.encode(infoApp.getAppname()));
                app.put(APP_INFO_TAG_PACKAGE, infoApp.getPackagename());
                app.put(APP_INFO_TAG_VERSION, infoApp.getVersionName());
                app.put(APP_INFO_TAG_SYSTEM, infoApp.isSystemApp());
                try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && CommonUtils.isDeviceOrProfileOwner(context)) {
                        app.put(APP_INFO_TAG_RUNNING,  !devicePolicyManager
                                .isPackageSuspended(componentName, infoApp.getPackagename()));
                    } else {
                        app.put(APP_INFO_TAG_RUNNING, infoApp.isRunning());
                    }
                } catch (PackageManager.NameNotFoundException e) {
                }
                if (application != null) {
                    app.put(Constants.Device.USS, application.getUss());
                }
                result.put(app);
            } catch (JSONException e) {
                operation.setStatus(Constants.OPERATION_VALUE_ERROR);
                operation.setOperationResponse("Error in parsing application list.");
                if (buildOperation) {
                    resultBuilder.build(operation);
                }
                throw new AndroidAgentException("Invalid JSON format.", e);
            }
        }
        operation.setOperationResponse(result.toString());
        operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
        if (buildOperation) {
            resultBuilder.build(operation);
        }

        if (Constants.DEBUG_MODE_ENABLED) {
            Log.d(TAG, "Application list sent");
        }
    }

    public static boolean isNetworkMetered(Context context) {
        ConnectivityManager connectivityManager = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
        if (connectivityManager != null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                NetworkCapabilities networkCapabilities = connectivityManager.getNetworkCapabilities(connectivityManager.getActiveNetwork());
                if (networkCapabilities != null) {
                    return !networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED);
                }
            } else {
                NetworkInfo activeNetworkInfo = connectivityManager.getActiveNetworkInfo();
                if (activeNetworkInfo != null && activeNetworkInfo.getType() == ConnectivityManager.TYPE_WIFI) {
                    return false;
                }
                return true;
            }
        }
        return true;
    }

    public static String getForegroundAppPackage(Context context) {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.LOLLIPOP) {
            UsageStatsManager usageStatsManager = (UsageStatsManager) context.getSystemService(Context.USAGE_STATS_SERVICE);
            if (usageStatsManager != null) {
                long currentTime = System.currentTimeMillis();
                long startTime = currentTime - 1000 * 60 * 10;
                List<UsageStats> appList = usageStatsManager.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, startTime, currentTime);
                if (appList != null && !appList.isEmpty()) {
                    UsageStats recentUsageStats = null;
                    for (UsageStats usageStats : appList) {
                        if (recentUsageStats == null || usageStats.getLastTimeUsed() > recentUsageStats.getLastTimeUsed()) {
                            recentUsageStats = usageStats;
                        }
                    }
                    if (recentUsageStats != null) {
                        return recentUsageStats.getPackageName();
                    }
                }
            }
        }
        return null;
    }

    private WifiManager getWifiManager(Context context) {
        if (wifiManager == null) {
            wifiManager = (WifiManager) context.getSystemService(Context.WIFI_SERVICE);
        }
        return wifiManager;
    }

    public void setAppDataUsage(String payload, boolean changeToPolicy) {
        JSONObject operationData;
        boolean enableNotificationsMeteredConnection = false;
        boolean enableNotificationsNetworkUsage = false;
        boolean enableNotificationsScreenUsage = false;
        if (payload != null) {
            try {
                operationData = new JSONObject(payload);

                // This is for blocking data usage of all apps or a set of apps completely without
                // considering the type of network, or usage limits.+
                 /*
                Todo: Improve Block net usage
                */
                /*
                if (operationData.getBoolean(Constants.BLOCK_NET_USAGE_ENABLE)) {
                    JSONArray applicationsUsageBlockPayload = operationData.
                            getJSONArray(Constants.BLOCK_NETWORK_USAGE_TABLE_DATA);
                    String restrictionType =
                            operationData.getString(Constants.BLOCK_NET_USAGE_RESTRICTION_TYPE);
                    enforceDataUsageBlackListWhitelist(applicationsUsageBlockPayload, restrictionType);
                }
                */
                // This is to selectively block data usage of apps based on the network and a given
                // predefined data usage limit.
                if (operationData.getBoolean(Constants.NETWORK_USAGE_ENABLE)) {
                    JSONArray applicationsUsageTimePayload = operationData
                            .getJSONArray(Constants.NETWORK_USAGE_TABLE_DATA);
                    if (operationData.has(Constants.NETWORK_USAGE_BILLING_DATE)) {
                        int currentBillingDate = Preference.getInt(context, Constants.PreferenceFlag
                                .NETWORK_USAGE_BILLING_DATE);
                        int policyBillingDate = operationData.getInt(Constants
                                .NETWORK_USAGE_BILLING_DATE);
                        if (0 < policyBillingDate && policyBillingDate <= 31) {
                            if (currentBillingDate != policyBillingDate) {
                                // Change of a billing date.
                                Log.w(TAG, "Critical change: A change of billing date from "
                                        + currentBillingDate + " to " + policyBillingDate);
                                DataUsageDBService dataUsageDBService = DataUsageDBService.getInstance(this.context);
                                dataUsageDBService.resetBillingCycle(0);

                            }
                            Preference.putInt(context, Constants.PreferenceFlag
                                    .NETWORK_USAGE_BILLING_DATE, policyBillingDate);
                        }
                    }
                    if (operationData.getBoolean(Constants.NETWORK_USAGE_NOTIFICATION)) {
                        enableNotificationsNetworkUsage = true;
                    }
                    enforceDataUsagePerAppPerNetwork(applicationsUsageTimePayload.toString(), enableNotificationsNetworkUsage);
                }
                if (operationData.getBoolean(Constants.SCREEN_USAGE_TRACK_ENABLE)) {
                    Log.i(TAG, "Screen Usage Policy triggered");
                    JSONArray screenUsageTimePayload = operationData
                            .getJSONArray(Constants.SCREEN_USAGE_TABLE_DATA);
                    if (operationData.getBoolean(Constants.SCREEN_USAGE_NOTIFICATION)) {
                        enableNotificationsScreenUsage = true;
                    }
                    enforceAppScreenUsage(screenUsageTimePayload.toString(), enableNotificationsScreenUsage);
                }
                if (operationData.getBoolean(Constants.BLOCK_METERED_CONNECTION)) {
                    JSONArray meteredConnectionBlockPayload = operationData.
                            getJSONArray(Constants.BLOCK_METERED_CONNECTION_TABLE_DATA);
                    if (operationData.getBoolean(Constants.BLOCK_METERED_CONNECTION_NOTIFICATION)) {
                        enableNotificationsMeteredConnection = true;
                    }
                    if(isNetworkMetered(context)){
                        enforceMeteredConnectionBlacklist(context, meteredConnectionBlockPayload, enableNotificationsMeteredConnection);
                    } else {
                        revokeMeteredConnectionBlacklist(context, meteredConnectionBlockPayload);
                    }
                }
                Preference.putString(context, Constants.PreferenceFlag.APP_USAGE_TIME_POLICY_PAYLOAD, payload);
            } catch (JSONException e) {
                Log.e(TAG, "Invalid App usage policy");
            }
        }
    }

    private void revokeMeteredConnectionBlacklist(Context context, JSONArray meteredConnectionBlockPayload) {
        List<String> appListInPolicy = new ArrayList<>();
        List<String> revokeRestrictedPackages= new ArrayList<>();
        List<String> unableToRevokeRestrictPackages = new ArrayList<>();
        List<String> unableToRevokeSuspendPackages = new ArrayList<>();
        for (int i = 0; i < meteredConnectionBlockPayload.length(); i++) {
            JSONObject jsonobject = null;
            try {
                jsonobject = meteredConnectionBlockPayload.getJSONObject(i);
                appListInPolicy.add(jsonobject.getString(Constants.APP_USAGE_PACKAGE_NAME));
            } catch (JSONException e) {
                String msg = String.valueOf(e);
                Log.e(TAG, "Error occured while adding apps to a list" + msg);
            }
        }
        if (devicePolicyManager != null) {
            revokeRestrictedPackages.add(Constants.METERED_DATA_APP_PKG);
            ComponentName cdmDeviceAdmin = AgentDeviceAdminReceiver.getComponentName(context);
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    unableToRevokeRestrictPackages = devicePolicyManager.setMeteredDataDisabledPackages(cdmDeviceAdmin, revokeRestrictedPackages);
                    Log.i(TAG, "Restriction applied for metered connection" + revokeRestrictedPackages);
                    String[] unableToSuspendArray = devicePolicyManager.setPackagesSuspended(cdmDeviceAdmin, appListInPolicy.toArray(new String[0]), false);
                    unableToRevokeSuspendPackages = Arrays.asList(unableToSuspendArray);
                    Log.i(TAG, "Packages cannot be revoked from suspended" + unableToRevokeSuspendPackages);
                }
            } catch (SecurityException e) {
                String msg = String.valueOf(e);
                Log.e(TAG, "Error occured while revoking apps from metered connection" + msg);
            }
        }
        Log.i(TAG, "Unable to revoke apps" + unableToRevokeRestrictPackages);
    }

    private void enforceMeteredConnectionBlacklist(Context context, JSONArray meteredConnectionBlockPayload, boolean enableNotificationsMeteredConnection) {
        List<String> appListInPolicy = new ArrayList<>();
        ArrayList<DeviceAppInfo> installedApps = new ArrayList<>(applicationManager
                .getInstalledApps().values());
        List<String> installedAppsPackageNames = new ArrayList<>();
        for(DeviceAppInfo app : installedApps) {
            installedAppsPackageNames.add(app.getPackagename());
        }
        for (int i = 0; i < meteredConnectionBlockPayload.length(); i++) {
            JSONObject jsonobject = null;
            try {
                String policyAppName;
                jsonobject = meteredConnectionBlockPayload.getJSONObject(i);
                policyAppName = jsonobject.getString(Constants.APP_USAGE_PACKAGE_NAME);
                if(installedAppsPackageNames.contains(policyAppName)){
                    appListInPolicy.add(policyAppName);
                }
            } catch (JSONException e) {
                String msg = String.valueOf(e);
                Log.e(TAG, "Error occured while adding apps to a list" + msg);
            }
        }
        enforceMeteredDataDisabledPackages(appListInPolicy);
        if(enableNotificationsMeteredConnection) {
            enableMeteredRestrictionNotifications(appListInPolicy);
        }
    }

    private List<String> enforceMeteredDataDisabledPackages(List<String> restrictionAppList) {
        List<String> unableToRestrictPackages = new ArrayList<>();
        if (devicePolicyManager != null) {
            ComponentName cdmDeviceAdmin = AgentDeviceAdminReceiver.getComponentName(context);
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    unableToRestrictPackages = devicePolicyManager.setMeteredDataDisabledPackages(cdmDeviceAdmin, restrictionAppList);
                    Log.i(TAG, "Restriction applied for metered connection" + restrictionAppList);
                }
            } catch (SecurityException e) {
                String msg = String.valueOf(e);
                Log.e(TAG, "Error occured while enforcing metered data disabled package" + msg);
            }
        }
        Log.i(TAG, "Unable to block apps" + unableToRestrictPackages);
        // Return the list of package names that could not be restricted
        return unableToRestrictPackages;
    }

    private List<String> hideViolatedApps(List<String> packageList, boolean suspended) {
        List<String> unableToSuspendPackages = new ArrayList<>();
        if (devicePolicyManager != null) {
            ComponentName cdmDeviceAdmin = AgentDeviceAdminReceiver.getComponentName(context);
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                    String[] unableToSuspendArray = devicePolicyManager.setPackagesSuspended(cdmDeviceAdmin, packageList.toArray(new String[0]), suspended);
                    unableToSuspendPackages = Arrays.asList(unableToSuspendArray);
                    Log.i(TAG, "Packages suspension applied: " + packageList);
                }
            } catch (SecurityException e) {
                String msg = String.valueOf(e);
                Log.e(TAG, "Error occured while suspending apps" + msg);
            }
        }
        Log.i(TAG, "Unable to suspend packages: " + unableToSuspendPackages);
        // Return the list of package names that could not be suspended
        return unableToSuspendPackages;
    }

    private void enableDataUsageNotifications(List<String> restrictionAppList) {
        if (!restrictionAppList.isEmpty()) {
            String appNames = String.valueOf(restrictionAppList).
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
    }

    private void enableScreenUsageNotifications(List<String> restrictionAppList) {
        if (!restrictionAppList.isEmpty()) {
            String appNames = String.valueOf(restrictionAppList).
                    replaceAll(Constants.LIST_SYMBOL, "$1");
            CommonUtils.displayNotification(context,
                    R.drawable.ic_warning_white_24dp,
                    context.getResources().
                            getString(R.string.policy_violation_title_screen_usage),
                    context.getResources().
                            getString(R.string.policy_violation_screen_usage_tail_data) +
                            appNames,
                    null,
                    null,
                    Constants.APP_SCREEN_USAGE_VIOLATION_ID);
        }
    }

    private void enableMeteredRestrictionNotifications(List<String> restrictionAppList) {
        if (!restrictionAppList.isEmpty()) {
            String appNames = String.valueOf(restrictionAppList).
                    replaceAll(Constants.LIST_SYMBOL, "$1");
            CommonUtils.displayNotification(context,
                    R.drawable.ic_warning_white_24dp,
                    context.getResources().
                            getString(R.string.policy_violation_title_app_usage),
                    context.getResources().
                            getString(R.string.policy_violation_metered_connection_data) +
                            appNames,
                    null,
                    null,
                    Constants.APP_DATA_USAGE_VIOLATION_ID);
        }
    }

    private void enforceDataUsageBlackListWhitelist(JSONArray applicationsUsageBlockPayload,
                                                    String restrictionType) throws JSONException {
        List<DataUsageRule> usageRules = new ArrayList<>();

        // Fetch all installed apps
        ArrayList<DeviceAppInfo> apps = new ArrayList<>(applicationManager.getInstalledApps().values());

        if (restrictionType.equals(Constants.ALLOW_NET_USAGE_RESTRICTION_ALLOW)) {
            // Block all apps outside of the given list
            List<String> appListInPolicy = new ArrayList<>();
            for (int i = 0; i < applicationsUsageBlockPayload.length(); i++) {
                JSONObject jsonobject = applicationsUsageBlockPayload.getJSONObject(i);
                appListInPolicy.add(jsonobject.getString(Constants.APP_USAGE_PACKAGE_NAME));
            }
            appListInPolicy.add(Constants.AGENT_PACKAGE);
            appListInPolicy.add(Constants.FIREWALL.FIREWALL_PACKAGE);

            for (DeviceAppInfo infoApp : apps) {
                DataUsageRule dataUsageRule;
                if (appListInPolicy.contains(infoApp.getPackagename())) {
                    dataUsageRule = new DataUsageRule(infoApp
                            .getPackagename(), false, false);
                } else {
                    dataUsageRule = new DataUsageRule(infoApp
                            .getPackagename(), true, true);
                }
                usageRules.add(dataUsageRule);
            }
        } else {
            // Block only a given app list
            for (int i = 0; i < applicationsUsageBlockPayload.length(); i++) {
                JSONObject usageBlockedAppsPayload = new JSONObject(applicationsUsageBlockPayload.getString(i));
                if (!usageBlockedAppsPayload.isNull(Constants.APP_USAGE_PACKAGE_NAME)) {
                    DataUsageRule dataUsageRule = new DataUsageRule(usageBlockedAppsPayload
                            .getString(Constants.APP_USAGE_PACKAGE_NAME), true, true);
                    usageRules.add(dataUsageRule);
                }
            }
        }
        Gson gson = new Gson();
        CommonUtils.messageFirewallService(context, Constants.APPLY_APP_USAGE_POLICY, gson.toJson(usageRules));
    }

    private void enforceDataUsagePerAppPerNetwork(String policy, boolean enableNotificationsNetworkUsage) {
        ArrayList<DataUsagePolicyApp> appUsagePolicyAppList = PayloadParseUtil
                .getAppUsagePolicyAppList(policy);
        ArrayList<DeviceAppInfo> installedApps = new ArrayList<>(applicationManager
                .getInstalledApps().values());
        List<String> installedAppsPackageNames = new ArrayList<>();
        for(DeviceAppInfo app : installedApps) {
            installedAppsPackageNames.add(app.getPackagename());
        }
        DataUsageDBService dataUsageDBService = DataUsageDBService.getInstance(this.context);
        List<String> appsInPolicy = new ArrayList<>();
        List<String> mobileAndWifiViolatedAppList = new ArrayList<>();
        List<String> wifiViolatedAppList = new ArrayList<>();
        List<String> mobileViolatedAppList = new ArrayList<>();

        for (DataUsagePolicyApp dataUsagePolicyApp : appUsagePolicyAppList) {
            if(installedAppsPackageNames.contains(dataUsagePolicyApp.getPackageName())){
                DataUsageHistory storedAppUsage = dataUsageDBService.
                        getAppUsage(dataUsagePolicyApp.getPackageName());

                // Calculate how many bytes allowed per app
                long allowedDataInBytes;
                if (dataUsagePolicyApp.getAllowedDataType().equals(MB)) { // MB
                    allowedDataInBytes = UnitConversionUtil.bytesToMB(dataUsagePolicyApp.getAllowedData());
                } else { // GB
                    allowedDataInBytes = UnitConversionUtil.bytesToGB(dataUsagePolicyApp.getAllowedData());
                }

                if (storedAppUsage != null) {
                    appsInPolicy.add(dataUsagePolicyApp.getPackageName());
                    long wifiUsageOfApp = 0;
                    long mobileUsageOfApp = 0;
                    long wifiAndMobileUsageOfApp = 0;
                    // Calculate data usage
                    switch (dataUsagePolicyApp.getPeriodTimeType()) {
                        case 86400: // Per day
                            switch (dataUsagePolicyApp.getNetworkType()) {
                                case WIFI:
                                    wifiUsageOfApp = storedAppUsage.getWifiDailyTotal();
                                    break;
                                case MOBILE:
                                    mobileUsageOfApp = storedAppUsage.getMobileDailyTotal();
                                    break;
                                case WIFI_AND_MOBILE:
                                    wifiAndMobileUsageOfApp = storedAppUsage.getMobileDailyTotal()
                                            + storedAppUsage.getWifiDailyTotal();
                                    break;
                            }
                            break;
                        case 604800: // Per week
                            switch (dataUsagePolicyApp.getNetworkType()) {
                                case WIFI:
                                    wifiUsageOfApp = storedAppUsage.getWifiWeeklyTotal();
                                    break;
                                case MOBILE:
                                    mobileUsageOfApp = storedAppUsage.getMobileWeeklyTotal();
                                    break;
                                case WIFI_AND_MOBILE:
                                    wifiAndMobileUsageOfApp = storedAppUsage.getMobileWeeklyTotal()
                                            + storedAppUsage.getWifiWeeklyTotal();
                                    break;
                            }
                            break;
                        case 2592000: // Per month
                            switch (dataUsagePolicyApp.getNetworkType()) {
                                case WIFI:
                                    wifiUsageOfApp = storedAppUsage.getWifiMonthlyTotal();
                                    break;
                                case MOBILE:
                                    mobileUsageOfApp = storedAppUsage.getMobileMonthlyTotal();
                                    break;
                                case WIFI_AND_MOBILE:
                                    wifiAndMobileUsageOfApp = storedAppUsage.getMobileMonthlyTotal()
                                            + storedAppUsage.getWifiMonthlyTotal();
                                    break;
                            }
                            break;
                        case 300: // Per custom billing date
                            switch (dataUsagePolicyApp.getNetworkType()) {
                                case WIFI:
                                    wifiUsageOfApp = storedAppUsage.getWifiCustomRangeTotal();
                                    break;
                                case MOBILE:
                                    mobileUsageOfApp = storedAppUsage.getMobileCustomRangeTotal();
                                    break;
                                case WIFI_AND_MOBILE:
                                    wifiAndMobileUsageOfApp = storedAppUsage.getMobileCustomRangeTotal()
                                            + storedAppUsage.getWifiCustomRangeTotal();
                                    break;
                            }
                            break;
                        default:
                            break;
                    }

                    // Check policy violated apps
                    switch (dataUsagePolicyApp.getNetworkType()) {
                        case WIFI:
                            if (wifiUsageOfApp != 0 && wifiUsageOfApp > allowedDataInBytes) {
                                wifiViolatedAppList.add(dataUsagePolicyApp.getPackageName());
                            }
                            break;
                        case MOBILE:
                            if (mobileUsageOfApp != 0 && mobileUsageOfApp > allowedDataInBytes) {
                                mobileViolatedAppList.add(dataUsagePolicyApp.getPackageName());
                            }
                            break;
                        case WIFI_AND_MOBILE:
                            if (wifiAndMobileUsageOfApp != 0
                                    && wifiAndMobileUsageOfApp > allowedDataInBytes) {
                                mobileAndWifiViolatedAppList.add(dataUsagePolicyApp.getPackageName());
                            }
                            break;
                    }

                    // Actions for network policy limit violations
                    if (!wifiViolatedAppList.isEmpty()) {
                        Log.i(TAG, "Block apps from WiFi triggered");
                        String currentAppPackageName = getForegroundAppPackage(context);
                        if(wifiViolatedAppList.contains(currentAppPackageName)){
                            WifiManager wifiManager = getWifiManager(context);
                            wifiManager.setWifiEnabled(false);
                            Log.i(TAG, "WiFi disabled for current foreground application");
                        }
                        Set<String> wifiViolatedAppSet = new HashSet<>(wifiViolatedAppList);
                        Preference.removePreference(context, Constants.PreferenceFlag.WIFI_BLOCKED_PACKAGES);
                        Preference.putStringSet(context, Constants.PreferenceFlag.WIFI_BLOCKED_PACKAGES, wifiViolatedAppSet);
                        if(enableNotificationsNetworkUsage) {
                            enableDataUsageNotifications(wifiViolatedAppList);
                        }
                    } else if(!mobileViolatedAppList.isEmpty()) {
                        Log.i(TAG, "Block apps from metered network triggered");
                        enforceMeteredDataDisabledPackages(mobileViolatedAppList);
                        if(enableNotificationsNetworkUsage) {
                            enableDataUsageNotifications(mobileViolatedAppList);
                        }
                    } else if(!mobileAndWifiViolatedAppList.isEmpty()) {
                        Log.i(TAG, "Block apps from WiFi and metered network triggered");
                        String currentAppPackageName = getForegroundAppPackage(context);
                        if(wifiViolatedAppList.contains(currentAppPackageName)){
                            WifiManager wifiManager = getWifiManager(context);
                            wifiManager.setWifiEnabled(false);
                            Log.i(TAG, "WiFi disabled for current foreground application");
                        }
                        enforceMeteredDataDisabledPackages(mobileAndWifiViolatedAppList);
                        Set<String> mobileAndWifiblockedPackagesSet = new HashSet<>(mobileAndWifiViolatedAppList);
                        Preference.removePreference(context, Constants.PreferenceFlag.WIFI_BLOCKED_PACKAGES);
                        Preference.putStringSet(context, Constants.PreferenceFlag.WIFI_BLOCKED_PACKAGES, mobileAndWifiblockedPackagesSet);
                        if(enableNotificationsNetworkUsage) {
                            enableDataUsageNotifications(mobileAndWifiViolatedAppList);
                        }
                    }
                }
            }
        }
    }

    public void enforceAppScreenUsage(String policy, boolean enableNotificationsScreenUsage) {
        ArrayList<ScreenUsagePolicyApp> screenUsagePolicyAppList = PayloadParseUtil
                .getScreenUsagePolicyAppList(policy);
        ArrayList<DeviceAppInfo> installedApps = new ArrayList<>(applicationManager
                .getInstalledApps().values());
        List<String> installedAppsPackageNames = new ArrayList<>();
        for (DeviceAppInfo app : installedApps) {
            installedAppsPackageNames.add(app.getPackagename());
        }
        List<String> screenUsageViolatedAppList = new ArrayList<>();
        List<String> appsToRevoke = new ArrayList<>();

        // Calculate screen usage time
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            UsageStatsManager usageStatsManager = (UsageStatsManager) context.getSystemService(Context.USAGE_STATS_SERVICE);
            Calendar calendar = Calendar.getInstance();
            long endTime = System.currentTimeMillis();
            SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault());

            for (ScreenUsagePolicyApp screenUsagePolicyApp : screenUsagePolicyAppList) {
                if (installedAppsPackageNames.contains(screenUsagePolicyApp.getPackageName())) {
                    appsToRevoke.add(screenUsagePolicyApp.getPackageName());
                    // Calculate milliseconds allowed per app
                    long allowedTimeInMilliSeconds;
                    if (screenUsagePolicyApp.getAllowedTimeType().equals(Minutes)) { // Minutes
                        allowedTimeInMilliSeconds = TimeUnit.MINUTES.toMillis(screenUsagePolicyApp.getAllowedTime());
                    } else if (screenUsagePolicyApp.getAllowedTimeType().equals(Hours)) { // Hours
                        allowedTimeInMilliSeconds = TimeUnit.HOURS.toMillis(screenUsagePolicyApp.getAllowedTime());
                    } else {
                        allowedTimeInMilliSeconds = screenUsagePolicyApp.getAllowedTime();
                    }
                    Log.i(TAG, "Package: " + screenUsagePolicyApp.getPackageName() + ", Allowed Screen Time: " + allowedTimeInMilliSeconds + " milliseconds");

                    long startTime = 0;
                    switch (screenUsagePolicyApp.getPeriodTimeType()) {
                        case 86400: // Per day
                            calendar.set(Calendar.HOUR_OF_DAY, 0);
                            calendar.set(Calendar.MINUTE, 0);
                            calendar.set(Calendar.SECOND, 0);
                            calendar.set(Calendar.MILLISECOND, 0);
                            startTime = calendar.getTimeInMillis();
                            break;
                        case 604800: // Per week
                            calendar.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY);
                            calendar.set(Calendar.HOUR_OF_DAY, 0);
                            calendar.set(Calendar.MINUTE, 0);
                            calendar.set(Calendar.SECOND, 0);
                            calendar.set(Calendar.MILLISECOND, 0);
                            startTime = calendar.getTimeInMillis();
                            break;
                        case 2592000: // Per month
                            calendar.set(Calendar.DAY_OF_MONTH, 1);
                            calendar.set(Calendar.HOUR_OF_DAY, 0);
                            calendar.set(Calendar.MINUTE, 0);
                            calendar.set(Calendar.SECOND, 0);
                            calendar.set(Calendar.MILLISECOND, 0);
                            startTime = calendar.getTimeInMillis();
                            break;
                        default:
                            break;
                    }

                    UsageEvents usageEvents = usageStatsManager.queryEvents(startTime, endTime);
                    long totalScreenTime = 0;
                    Log.i(TAG, "Querying usage events from " + sdf.format(startTime) + " to " + sdf.format(endTime));

                    // Calculate total screen time for the app
                    UsageEvents.Event event = new UsageEvents.Event();
                    long startForegroundTime = -1;
                    boolean isAppInForeground = false;

                    while (usageEvents.hasNextEvent()) {
                        usageEvents.getNextEvent(event);
                        if (event.getPackageName().equals(screenUsagePolicyApp.getPackageName())) {
                            if (event.getEventType() == UsageEvents.Event.MOVE_TO_FOREGROUND) {
                                startForegroundTime = event.getTimeStamp();
                                isAppInForeground = true;
                                Log.i(TAG, "App moved to foreground: " + screenUsagePolicyApp.getPackageName() + " at " + sdf.format(startForegroundTime));
                            } else if (event.getEventType() == UsageEvents.Event.MOVE_TO_BACKGROUND && startForegroundTime != -1) {
                                long endForegroundTime = event.getTimeStamp();
                                totalScreenTime += (endForegroundTime - startForegroundTime);
                                Log.i(TAG, "App moved to background: " + screenUsagePolicyApp.getPackageName() + " at " + sdf.format(endForegroundTime) + ". Session duration: " + (endForegroundTime - startForegroundTime) + " ms");
                                startForegroundTime = -1;
                                isAppInForeground = false;
                            }
                        }
                    }

                    // If the app is still in the foreground, add the time from the last startForegroundTime to now
                    if (isAppInForeground && startForegroundTime != -1) {
                        totalScreenTime += (endTime - startForegroundTime);
                        Log.i(TAG, "App still in foreground: " + screenUsagePolicyApp.getPackageName() + ". Adding current session duration: " + (endTime - startForegroundTime) + " ms");
                    }
                    Log.i(TAG, "Package: " + screenUsagePolicyApp.getPackageName() + ", Total Screen Time: " + totalScreenTime + " milliseconds");

                    // Check if the app violates the policy
                    if (totalScreenTime > allowedTimeInMilliSeconds) {
                        screenUsageViolatedAppList.add(screenUsagePolicyApp.getPackageName());
                        Log.i(TAG, "Policy violation detected for app: " + screenUsagePolicyApp.getPackageName());
                    }
                }
            }
        }
        if (!appsToRevoke.isEmpty()) {
            Log.i(TAG, "Revoke actions for apps in the policy");
            hideViolatedApps(appsToRevoke, false);
        }
        // Actions for screen usage policy violation
        if (!screenUsageViolatedAppList.isEmpty()) {
            Log.i(TAG, "Suspend apps from foreground is triggered");
            hideViolatedApps(screenUsageViolatedAppList, true);
            if (enableNotificationsScreenUsage) {
                enableScreenUsageNotifications(screenUsageViolatedAppList);
            }
        }
    }

    // There can be 2 entries per app example, mobile and wifi seperately defined
    // Therefore, we need to check if such condition is met and if so merge
    private void appendUsageRule(DataUsageRule usageRule, List<DataUsageRule> usageRules) {
        if (usageRule.getPackageName().equals(Constants.AGENT_PACKAGE)
                || usageRule.getPackageName().equals(Constants.FIREWALL.FIREWALL_PACKAGE)) {
            return;
        }
        boolean packageAlreadyInRules = false;
        for (DataUsageRule rule : usageRules) {
            if (rule.getPackageName().equals(usageRule.getPackageName())) {
                if(usageRule.isMobileOff()) {
                    rule.setMobileOff(true);
                }
                if(usageRule.isWifiOff()) {
                    rule.setWifiOff(true);
                }
                packageAlreadyInRules = true;
            }
        }

        // This is the first insert of the package related rule to the rule list
        if (!packageAlreadyInRules) {
            usageRules.add(usageRule);
        }
    }

//    /**
//     * Retrieve device application information.
//     *
//     * @param operation - Operation object.
//     */
//    void getApplicationList(org.wso2.iot.agent.beans.Operation operation) throws AndroidAgentException {
//        ArrayList<DeviceAppInfo> apps = new ArrayList<>(applicationManager.getInstalledApps().values());
//        JSONArray result = new JSONArray();
//        RuntimeInfo runtimeInfo = new RuntimeInfo(context);
//        Map<String, Application> applications = runtimeInfo.getAppMemory();
//        UsageStatsManager usageStatsManager = null;
//        Map<String, UsageStats> stats24Hr = null;
//        long lastHourStart = DateUtils.getLastHourMinute(0, 0);
//        long lastHourEnd = DateUtils.getLastHourMinute(59, 59);
//        long lastDayStart = DateUtils.getMinuteOfADay(-1,  0, 0, 0);
//        long lastDayEnd = DateUtils.getMinuteOfADay(-1,  23, 59, 59);
//        long lastHourStartPrefVal = Preference.getLong(context, Constants.PreferenceFlag.APP_USAGE_LAST_HOUR_START);
//        long lastDayStartPrefVal = Preference.getLong(context, Constants.PreferenceFlag.APP_USAGE_LAST_DAY_START);
//        Calendar calendar = Calendar.getInstance();
//        long currentTime = calendar.getTimeInMillis();
//        calendar.add(Calendar.DATE, -1);
//        long startTime = calendar.getTimeInMillis();
//        long wifiBytes, mobileBytes;
//
//        if (android.os.Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP_MR1) {
//            usageStatsManager = (UsageStatsManager) context.getSystemService(Context.USAGE_STATS_SERVICE);
//            stats24Hr = usageStatsManager.queryAndAggregateUsageStats(startTime, currentTime);
//        }
//
//        JSONArray applicationsUsageTimePayload;
//        JSONArray applicationsUsageBlockPayload;
//        JSONObject usageBlockedAppsPayload;
//        JSONObject appUsageTimePayload;
//        JSONObject payloadData;
//        JSONObject operationData;
//        UsageEvents usageEvents;
//        Intent intent;
//        Map<String, String> params = new HashMap<>();
//        Map<String, String> dataUsageParams = new HashMap<>();
//        String payload = null;
//
//        boolean checkMonitor = Preference.
//                getBoolean(context, Constants.PreferenceFlag.CHECK_POLICY_REAPPLY);
//        if (operation.getPayLoad() != null) {
//            try {
//                operationData = new JSONObject(operation.getPayLoad().toString());
//                Preference.putString(context, Constants.
//                        PreferenceFlag.APP_USAGE_TIME_POLICY_PAYLOAD, operationData.toString());
//                payload = operationData.toString();
//                //apply when net work block is not enabled
//                if (!checkMonitor) {
//                    Intent serviceIntent = new Intent(context, AgentForegroundService.class);
//                    serviceIntent.setAction(Constants.PreferenceFlag.APP_USAGE_TIME_REGISTER_ACTION);
//                    context.startService(serviceIntent);
//
//                    intent = new Intent(Constants.PreferenceFlag.TIME_CHANGE_RECEIVER);
//                    context.sendBroadcast(intent);
//                }
//                boolean checkTimeChange = Preference.
//                        getBoolean(context, Constants.PreferenceFlag.DETECT_TIME_CHANGE);
//                if (!checkMonitor && !checkTimeChange) {
//                    Preference.putLong(context, Constants.PreferenceFlag.MONTH_USAGE_START_TIME,
//                                       currentTime);
//                }
//            } catch (JSONException e) {
//                throw new AndroidAgentException("Invalid JSON format.", e);
//            }
//        }
//        boolean checkTimeChange = Preference.getBoolean(context,
//                                                        Constants.PreferenceFlag.DETECT_TIME_CHANGE);
//        if (payload != null) {
//            try {
//                payloadData = new JSONObject(payload);
//                if (payloadData.length() != 0) {
//                    if (payloadData.getBoolean(Constants.BLOCK_NET_USAGE_ENABLE)) {
//                        ArrayList<String> appsToBlockNetUsage = new ArrayList<>();
//                        applicationsUsageBlockPayload = payloadData.
//                                getJSONArray(Constants.BLOCK_NETWORK_USAGE_TABLE_DATA);
//                        if (payloadData.getString(Constants.BLOCK_NET_USAGE_RESTRICTION_TYPE)
//                                .equals(Constants.ALLOW_NET_USAGE_RESTRICTION_ALLOW)) {
//                            for (DeviceAppInfo infoApp : apps) {
//                                for (int i = 0; i < applicationsUsageBlockPayload.length(); i++) {
//                                    JSONObject jsonobject = applicationsUsageBlockPayload.getJSONObject(i);
//                                    if (!infoApp.getPackagename().equals(jsonobject.getString("packageName"))
//                                            && !infoApp.getPackagename().equals(Constants.AGENT_PACKAGE)
//                                            && !infoApp.getPackagename().equals("eu.faircode.netguard")) {
//                                        appsToBlockNetUsage.add(infoApp.getPackagename());
//                                    }
//                                }
//                            }
//                        } else {
//                            for (int i = 0; i < applicationsUsageBlockPayload.length(); i++) {
//                                usageBlockedAppsPayload = new JSONObject(applicationsUsageBlockPayload.getString(i));
//                                if (!usageBlockedAppsPayload.isNull(Constants.APP_USAGE_PACKAGE_NAME)) {
//                                    appsToBlockNetUsage.add(usageBlockedAppsPayload.getString(Constants.APP_USAGE_PACKAGE_NAME));
//                                }
//                            }
//                        }
//                        if(!appsToBlockNetUsage.isEmpty()){
//                            Intent intentVPN = new Intent(context, EntgraVpnService.class);
//                            intentVPN.putStringArrayListExtra("packages", appsToBlockNetUsage);
//                            context.startService(intentVPN);
//                            Preference.putString(context, Constants.PreferenceFlag.DATA_USAGE_BLOCKED_APPS, String.valueOf(appsToBlockNetUsage));
//                            Log.e(TAG,"BLOCKED_APPS___"+appsToBlockNetUsage);
//                        }else {
//                            Log.e(TAG,"BLOCKED_APPS___"+"empty");
//                        }
//
//
//                    } else {
//                        for (DeviceAppInfo infoApp : apps) {
//                            JSONObject app = new JSONObject();
//                            try {
//                                Application application = applications.get(infoApp.getPackagename());
//                                app.put(APP_INFO_TAG_NAME, Uri.encode(infoApp.getAppname()));
//                                app.put(APP_INFO_TAG_PACKAGE, infoApp.getPackagename());
//                                app.put(APP_INFO_TAG_VERSION, infoApp.getVersionName());
//                                app.put(APP_INFO_TAG_SYSTEM, infoApp.isSystemApp());
//                                app.put(APP_INFO_TAG_RUNNING, infoApp.isRunning());
//                                if (application != null) {
//                                    app.put(Constants.Device.USS, application.getUss());
//                                }
//
//                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP_MR1) {
//                                    if (stats24Hr != null) {
//                                        UsageStats usageStats = stats24Hr.get(infoApp.getPackagename());
//                                        if (usageStats != null) {
//                                            app.put(APP_INFO_LAST_APP_USAGE_TIME, usageStats.getLastTimeUsed());
//                                            app.put(APP_INFO_TAG_USAGE_TIME, usageStats.getTotalTimeInForeground());
//                                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
//                                                app.put(APP_INFO_TAG_USAGE_LAUNCH_COUNT, usageStats.getAppLaunchCount());
//                                            }
//                                        }
//                                    }
//                                    if (lastHourStart != lastHourStartPrefVal) {
//                                        app.put(APP_INFO_HOURLY_APP_USAGE, calculateAppUsage(usageStatsManager, infoApp.getPackagename(),
//                                                lastHourStart, lastHourEnd));
//                                    }
//                                    if (lastDayStart != lastDayStartPrefVal) {
//                                        app.put(APP_INFO_DAILY_APP_USAGE, calculateAppUsage(usageStatsManager, infoApp.getPackagename(),
//                                                lastDayStart, lastDayEnd));
//                                        wifiBytes = CommonUtils.
//                                                getAppsDataUsage(context, ConnectivityManager.TYPE_WIFI,
//                                                        getSubscriberId(context, ConnectivityManager.TYPE_WIFI), infoApp.getPackagename(),
//                                                        lastDayStart, lastDayEnd);
//                                        mobileBytes = CommonUtils.
//                                                getAppsDataUsage(context, ConnectivityManager.TYPE_MOBILE,
//                                                        getSubscriberId(context, ConnectivityManager.TYPE_MOBILE),
//                                                        infoApp.getPackagename(), lastDayStart, lastDayEnd);
//                                        app.put(APP_INFO_DAILY_APP_WIFI_DATA_USAGE, wifiBytes);
//                                        app.put(APP_INFO_DAILY_APP_MOBILE_DATA_USAGE, mobileBytes);
//                                    }
//                                }
//                                if (payloadData.getBoolean(Constants.SCREEN_USAGE_ENABLE)) {
//                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP_MR1) {
//                                        usageStatsManager = (UsageStatsManager) context.getSystemService(Context.USAGE_STATS_SERVICE);
//                                        if (usageStatsManager != null) {
//                                            applicationsUsageTimePayload = payloadData.
//                                                    getJSONArray(Constants.SCREEN_USAGE_TABLE_DATA);
//                                            for (int i = 0; i < applicationsUsageTimePayload.length(); i++) {
//                                                appUsageTimePayload = new JSONObject(
//                                                        applicationsUsageTimePayload.getString(i));
//                                                if (!appUsageTimePayload.isNull(Constants.APP_USAGE_PACKAGE_NAME)) {
//                                                    if (!checkMonitor && operation.getPayLoad() != null) {
//                                                        //store the usage start time one by one for every
//                                                        // packages.Because start time is depend on the period
//                                                        params.put(appUsageTimePayload.
//                                                                        getString(Constants.APP_USAGE_PACKAGE_NAME),
//                                                                String.valueOf(currentTime));
//                                                        Preference.putStringMap(context, Constants.PreferenceFlag.USAGE_START_TIME,
//                                                                params);
//                                                    }
//                                                    Map<String, String> usageStartTime = Preference.
//                                                            getStringMap(context, Constants.PreferenceFlag.USAGE_START_TIME);
//                                                    ArrayList<Integer> events = new ArrayList<>();
//                                                    for (Map.Entry mapElement : usageStartTime.entrySet()) {
//                                                        String packageTimeValue = ((String) mapElement.getValue());
//                                                        usageEvents = usageStatsManager.
//                                                                queryEvents(Long.parseLong(packageTimeValue),
//                                                                        currentTime);
//                                                        UsageEvents.Event event = new UsageEvents.Event();
//                                                        long eventUsageTime = 0, totalAppUsage;
//                                                        while (usageEvents.hasNextEvent()) {
//                                                            usageEvents.getNextEvent(event);
//                                                            String currentPackage = event.getPackageName();
//                                                            long foreGroundTimeStamp = 0, backGroundTimeStamp = 0;
//                                                            if (currentPackage.equals(infoApp.getPackagename())
//                                                                    && currentPackage.equals(appUsageTimePayload.
//                                                                    getString(Constants.APP_USAGE_PACKAGE_NAME))) {
//                                                                events.add(event.getEventType());
//                                                                //Single event has only a single event type.
//                                                                // It can be a foreground or a background
//                                                                if (event.getEventType() == UsageEvents.Event.MOVE_TO_FOREGROUND) {
//                                                                    foreGroundTimeStamp = event.getTimeStamp();
//                                                                } else
//                                                                    if (event.getEventType() == UsageEvents.Event.MOVE_TO_BACKGROUND) {
//                                                                        backGroundTimeStamp = event.getTimeStamp();
//                                                                    }
//                                                                    eventUsageTime += backGroundTimeStamp - foreGroundTimeStamp;
//                                                            }
//                                                        }
//                                                        //Call the method to calculate the final app usage time
//                                                        totalAppUsage = CommonUtils.
//                                                                calculateAppUsageTime(context, events,
//                                                                        currentTime, Long.parseLong(packageTimeValue),
//                                                                        eventUsageTime, appUsageTimePayload.
//                                                                                getString(Constants.APP_USAGE_PACKAGE_NAME));
//                                                        if (totalAppUsage > 0) {
//                                                            app.put(APP_INFO_TAG_SCREEN_USAGE, totalAppUsage);
//                                                        }
//                                                    }
//                                                }
//                                            }
//                                        }
//                                    }
//                                }
//                                if (payloadData.getBoolean(Constants.NETWORK_USAGE_ENABLE)) {
//                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
//                                        applicationsUsageTimePayload = payloadData.
//                                                getJSONArray(Constants.NETWORK_USAGE_TABLE_DATA);
//                                        for (int i = 0; i < applicationsUsageTimePayload.length(); i++) {
//                                            appUsageTimePayload = new JSONObject(applicationsUsageTimePayload.getString(i));
//                                            if (!appUsageTimePayload.isNull(Constants.APP_USAGE_PACKAGE_NAME)) {
//                                                if (!checkMonitor && operation.getPayLoad() != null) {
//                                                    //store the usage start time one by one for every
//                                                    // packages.Because start time is depend on the period
//                                                    dataUsageParams.put(appUsageTimePayload.
//                                                            getString(Constants.APP_USAGE_PACKAGE_NAME), String.valueOf(currentTime));
//                                                    Preference.putStringMap(context, Constants.PreferenceFlag.DATA_USAGE_START_TIME,
//                                                            dataUsageParams);
//                                                }
//                                            }
//                                        }
//                                    }
//                                }
//                                if (payloadData.has(Constants.GLOBAL_SCREEN_USAGE_ENABLE)) {
//                                    if (!checkMonitor && operation.getPayLoad() != null) {
//                                        //Store the usage start time of the all packages.
//                                        //Because start time is depend on the period
//                                        Preference.putLong(context, Constants.PreferenceFlag.GLOBAL_SCREEN_USAGE_START_TIME,
//                                                currentTime);
//                                    }
//                                }
//                                if (payloadData.has(Constants.GLOBAL_NETWORK_USAGE_ENABLE)) {
//                                    if (!checkMonitor && operation.getPayLoad() != null) {
//                                        //Store the usage start time of the all packages.
//                                        //Because start time is depend on the period
//                                        Preference.putLong(context, Constants.PreferenceFlag.GLOBAL_NETWORK_USAGE_START_TIME,
//                                                currentTime);
//                                    }
//                                }
//                                result.put(app);
//                            } catch (JSONException e) {
//                                operation.setStatus(Constants.OPERATION_VALUE_ERROR);
//                                operation.setOperationResponse("Error in parsing application list.");
//                                resultBuilder.build(operation);
//                                throw new AndroidAgentException("Invalid JSON format.", e);
//                            }
//                        }
//
//                        if (operation.getPayLoad() != null && !checkMonitor && !payloadData.getBoolean(Constants.BLOCK_NET_USAGE_ENABLE)) {
//                            intent = new Intent(getContext(), AppUsageTimeAlarmService.class);
//                            intent.setAction(Constants.PreferenceFlag.REGISTER_KEY);
//                            PendingIntent pendingIntent = PendingIntent.getService(getContext(), 0, intent, PendingIntent.FLAG_UPDATE_CURRENT);
//                            AlarmManager alarmManager = (AlarmManager) getContext().getSystemService(Context.ALARM_SERVICE);
//                            alarmManager.setInexactRepeating(AlarmManager.RTC, currentTime, 1000 * 300, pendingIntent);
//                        }
//                        Preference.putLong(context, Constants.PreferenceFlag.APP_USAGE_LAST_HOUR_START, lastHourStart);
//                        Preference.putLong(context, Constants.PreferenceFlag.APP_USAGE_LAST_DAY_START, lastDayStart);
//                        operation.setOperationResponse(result.toString());
//                        operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
//                        resultBuilder.build(operation);
//
//                        if (Constants.DEBUG_MODE_ENABLED) {
//                            Log.d(TAG, "Application list sent");
//                        }
//                    }
//                }
//            } catch (JSONException e) {
//                throw new AndroidAgentException("Invalid JSON format.", e);
//            }
//        }
//    }

    @SuppressLint({"MissingPermission", "HardwareIds"})
    private String getSubscriberId(Context context, int networkType) {
        if (ConnectivityManager.TYPE_MOBILE == networkType) {
            TelephonyManager tm = (TelephonyManager) context.getSystemService(Context.TELEPHONY_SERVICE);
            return tm.getSubscriberId();
        }
        return "";
    }

    private long calculateAppUsage(UsageStatsManager usageStatsManager, String packageName,
                                   long startTime, long endTime) {
        long appUsageTime = 0;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP_MR1) {
            if (usageStatsManager != null) {
                UsageEvents.Event usageEvent = new UsageEvents.Event();
                long appBackgroundTime = 0;
                long appForegroundTime = 0;
                long appLastBackgroundTime = 0;
                long appLastForegroundTime = 0;
                UsageEvents usageEvents = usageStatsManager.queryEvents(startTime, endTime);
                while (usageEvents.hasNextEvent()) {
                    usageEvents.getNextEvent(usageEvent);
                    if (usageEvent.getPackageName().equals(packageName)
                            && usageEvent.getTimeStamp() > 0) {
                        if (appForegroundTime == 0
                                && UsageEvents.Event.MOVE_TO_FOREGROUND == usageEvent.getEventType()) {
                            appForegroundTime = usageEvent.getTimeStamp();
                        } else if (appBackgroundTime == 0
                                && UsageEvents.Event.MOVE_TO_BACKGROUND == usageEvent.getEventType()) {
                            appBackgroundTime = usageEvent.getTimeStamp();
                        }
                    }
                    if (appForegroundTime != 0 && appBackgroundTime != 0) {
                        if (appForegroundTime < appBackgroundTime) {
                            appUsageTime += appBackgroundTime - appForegroundTime;
                            appForegroundTime = 0;
                            appBackgroundTime = 0;
                        } else {
                            appUsageTime += appBackgroundTime - startTime;
                            appBackgroundTime = 0;
                        }
                    }
                    appLastForegroundTime = appForegroundTime;
                    appLastBackgroundTime = appBackgroundTime;
                }
                if (appLastForegroundTime != 0) {
                    appUsageTime = appUsageTime + (endTime - appLastForegroundTime);
                } else if (appLastBackgroundTime != 0) {
                    appUsageTime = appUsageTime + (appLastBackgroundTime - startTime);
                }
            }
        }
        return appUsageTime;
    }

    /**
     * Set server version
     *
     * @param operation - Operation object.
     */
    void setServerVersion(Operation operation) {
        operation.setStatus(Constants.OPERATION_VALUE_ERROR);
        if (operation.getPayLoad() != null) {
            String serverVersion = operation.getPayLoad().toString();
            if (!TextUtils.isEmpty(serverVersion)) {
                Preference.putInt(context, Constants.SERVER_VERSION,
                        CommonUtils.getServerVersionCode(serverVersion));
                operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
            }
        }
        resultBuilder.build(operation);
    }

    /**
     * Clear application user data
     *
     * @param operation - Operation object.
     */
    public void clearApplicationData(Operation operation) throws AndroidAgentException {
        String packageName;
        if (Constants.DEBUG_MODE_ENABLED) {
            Log.d(TAG, "Clear application data started. Payload - " +
                    operation.getPayLoad().toString());
        }
        if (CommonUtils.isDeviceOrProfileOwner(context) && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            try {
                JSONObject appData = new JSONObject(operation.getPayLoad().toString());
                operation.setStatus(Constants.OPERATION_VALUE_PROGRESS);
                getResultBuilder().build(operation);

                packageName = appData.getString(Constants.APP_IDENTIFIER);
                if (StringUtils.isEmpty(packageName)) {
                    buildErrorPayload(operation, "The package name not specified");
                } else {
                    if (Constants.AGENT_PACKAGE.equals(packageName)) {
                        buildErrorPayload(operation, "Cannot clear agent's data");
                    } else {
                        DevicePolicyManager.OnClearApplicationUserDataListener
                                listener = new DevicePolicyManager.OnClearApplicationUserDataListener() {
                            @Override
                            public void onApplicationUserDataCleared(String packageName, boolean succeeded) {
                                buildSuccessPayload(operation, "Cleared data of package " + packageName);
                            }
                        };
                        getDevicePolicyManager().clearApplicationUserData(
                                getCdmDeviceAdmin(),
                                packageName,
                                context.getMainExecutor(),
                                listener);
                        if (Constants.DEBUG_MODE_ENABLED) {
                            Log.d(TAG, "Clear application data started");
                        }
                    }
                }
            } catch (JSONException e) {
                buildErrorPayload(operation, "Error in parsing APPLICATION payload.");
                throw new AndroidAgentException("Invalid JSON format.", e);
            } catch (SecurityException e) {
                buildErrorPayload(operation, "Admin should be device owner / profile owner");
                throw new AndroidAgentException("Admin is not the device owner.", e);
            }
        } else {
            buildErrorPayload(operation, "Unsupported operation.");
        }
    }

    @Override
    public void wipeDevice(Operation operation) throws AndroidAgentException {
        String savedPin = Preference.getString(getContext(), Constants.PreferenceFlag.SHARED_PREF_PIN);
        JSONObject result = new JSONObject();
        String ownershipType = Preference.getString(getContext(), Constants.PreferenceFlag.SHARED_PREF_REG_TYPE);
        try {
            String status;
            if (Constants.OWNERSHIP_COPE.equals(ownershipType.trim())) {
                status = Constants.PreferenceFlag.SHARED_PREF_DEFAULT_STATUS;
                result.put(Constants.OPERATION_STATUS, status);
            } else if (savedPin != null) {
                status = Constants.PreferenceFlag.SHARED_PREF_DEFAULT_STATUS;
                result.put(Constants.OPERATION_STATUS, status);
            } else {
                status = Constants.PreferenceFlag.SHARED_PREF_FALSE_STATUS;
                result.put(Constants.OPERATION_STATUS, status);
            }

            operation.setPayLoad(result.toString());

            if (status.equals(Constants.PreferenceFlag.SHARED_PREF_DEFAULT_STATUS)) {
                operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
                getResultBuilder().build(operation);
                if (Constants.DEBUG_MODE_ENABLED) {
                    Log.d(TAG, "Starting wipe data");
                }
            } else {
                operation.setStatus(Constants.OPERATION_VALUE_ERROR);
                operation.setOperationResponse("Invalid PIN code entered.");
                getResultBuilder().build(operation);
                if (Constants.DEBUG_MODE_ENABLED) {
                    Log.d(TAG, "Invalid PIN code!");
                }
            }
        } catch (JSONException e) {
            operation.setStatus(Constants.OPERATION_VALUE_ERROR);
            operation.setOperationResponse("Error in parsing WIPE payload.");
            getResultBuilder().build(operation);
            throw new AndroidAgentException("Invalid JSON format.", e);
        }
    }

    @Override
    public void changeLockCode(Operation operation) throws AndroidAgentException {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            // password quality cannot be unspecified when a minimum password length is set
            getDevicePolicyManager()
                    .setPasswordQuality(getCdmDeviceAdmin(),
                            DevicePolicyManager.PASSWORD_QUALITY_NUMERIC);
            getDevicePolicyManager()
                    .setPasswordMinimumLength(getCdmDeviceAdmin(), getDefaultPasswordMinLength());
            getDevicePolicyManager()
                    .setPasswordQuality(getCdmDeviceAdmin(),
                            DevicePolicyManager.PASSWORD_QUALITY_UNSPECIFIED);
            String password = null;
            String lockToken;
            try {
                JSONObject lockData = new JSONObject(operation.getPayLoad().toString());
                if (!lockData.isNull(Constants.LOCK_CODE)) {
                    password = (String) lockData.get(Constants.LOCK_CODE);
                }
                if (!lockData.isNull(Constants.LOCK_TOKEN)) {
                    lockToken = (String) lockData.get(Constants.LOCK_TOKEN);
                } else {
                    lockToken = Preference.getString(this.context, Constants.LOCK_TOKEN);
                }
                operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
                getResultBuilder().build(operation);
                if (password != null && !password.isEmpty()
                        && lockToken != null && !lockToken.isEmpty()) {
                    byte[] token = Base64.decode(lockToken, Base64.DEFAULT);
                    DevicePolicyManager devicePolicyManager = getDevicePolicyManager();

                    if (devicePolicyManager.isResetPasswordTokenActive(getCdmDeviceAdmin())) {
                        devicePolicyManager.resetPasswordWithToken
                                (getCdmDeviceAdmin(), password, token, DevicePolicyManager
                                        .RESET_PASSWORD_REQUIRE_ENTRY);
                        getDevicePolicyManager().lockNow();
                        if (Constants.DEBUG_MODE_ENABLED) {
                            Log.d(TAG, "Lock code changed");
                        }
                    } else {
                        operation.setStatus(Constants.OPERATION_VALUE_ERROR);
                        String msg = "Reset Password Token is not active";
                        Log.e(TAG, msg);
                        getResultBuilder().build(operation);
                        throw new AndroidAgentException(msg);
                    }
                } else {
                    operation.setStatus(Constants.OPERATION_VALUE_ERROR);
                    String msg = "Lock token or Lock code is not found";
                    Log.e(TAG, msg);
                    getResultBuilder().build(operation);
                    throw new AndroidAgentException(msg);
                }
            } catch (JSONException e) {
                operation.setStatus(Constants.OPERATION_VALUE_ERROR);
                operation.setOperationResponse("Error in parsing CHANGE_LOCK_CODE payload.");
                getResultBuilder().build(operation);
                throw new AndroidAgentException("Invalid JSON format.", e);
            }
        } else {
            operation.setStatus(Constants.OPERATION_VALUE_ERROR);
            String msg = "Lock reset operation cannot be executed on this android version : "
                    + Build.VERSION.SDK_INT;
            Log.e(TAG, msg);
            getResultBuilder().build(operation);
            throw new AndroidAgentException(msg);
        }
    }

    @Override
    public void clearPassword(Operation operation) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            // password quality cannot be unspecified when a minimum password length is set
            // but has to be unspecified during password reset else password won't be empty.
            getDevicePolicyManager()
                    .setPasswordQuality(getCdmDeviceAdmin(),
                            DevicePolicyManager.PASSWORD_QUALITY_NUMERIC);
            getDevicePolicyManager()
                    .setPasswordMinimumLength(getCdmDeviceAdmin(), getDefaultPasswordLength());
            getDevicePolicyManager()
                    .setPasswordQuality(getCdmDeviceAdmin(),
                            DevicePolicyManager.PASSWORD_QUALITY_UNSPECIFIED);
            String lockToken;
            try {
                JSONObject lockData = new JSONObject(operation.getPayLoad().toString());
                if (!lockData.isNull(Constants.LOCK_TOKEN)) {
                    lockToken = (String) lockData.get(Constants.LOCK_TOKEN);
                } else {
                    lockToken = Preference.getString(this.context, Constants.LOCK_TOKEN);
                }
                getResultBuilder().build(operation);
                if (lockToken != null && !lockToken.isEmpty()) {
                    byte[] token = Base64.decode(lockToken, Base64.DEFAULT);
                    DevicePolicyManager devicePolicyManager = getDevicePolicyManager();
                    if (devicePolicyManager.isResetPasswordTokenActive(getCdmDeviceAdmin())) {
                        devicePolicyManager.resetPasswordWithToken(
                                getCdmDeviceAdmin(), null, token,
                                DevicePolicyManager.RESET_PASSWORD_REQUIRE_ENTRY);
                        operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
                        if (Constants.DEBUG_MODE_ENABLED) {
                            Log.d(TAG, "Password cleared");
                        }
                    } else {
                        operation.setStatus(Constants.OPERATION_VALUE_ERROR);
                        String msg = "Reset Password Token is not active";
                        Log.e(TAG, msg);
                        getResultBuilder().build(operation);
                    }
                } else {
                    operation.setStatus(Constants.OPERATION_VALUE_ERROR);
                    String msg = "Lock token is not found";
                    Log.e(TAG, msg);
                    getResultBuilder().build(operation);
                }
            } catch (JSONException e) {
                operation.setStatus(Constants.OPERATION_VALUE_ERROR);
                operation.setOperationResponse("Error in parsing CLEAR_PASSWORD payload.");
                getResultBuilder().build(operation);
            }
        } else {
            operation.setStatus(Constants.OPERATION_VALUE_ERROR);
            String msg = "Clear password operation cannot be executed on this android version : "
                    + Build.VERSION.SDK_INT;
            Log.e(TAG, msg);
            getResultBuilder().build(operation);
        }
    }

    /**
     * Ring the device.
     *
     * @param operation - Operation object.
     */
    @RequiresApi(api = Build.VERSION_CODES.JELLY_BEAN_MR2)
    public void ringDevice(Operation operation) {
        operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
        resultBuilder.build(operation);
        if (!devicePolicyManager.isDeviceOwnerApp(cdmDeviceAdmin.getPackageName()) &&
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent intent = new Intent(context, HighPriorityNotificationService.class);
            context.startForegroundService(intent);
        } else {
            Intent ringInt = new Intent(context, RingActivity.class);
            ringInt.putExtra(Constants.INTENT_EXTRA_TYPE, Constants.INTENT_EXTRA_RING);
            ringInt.putExtra(Constants.INTENT_EXTRA_MESSAGE_TEXT, context.getResources().getString(R.string.dialog_device_ringing));
            ringInt.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(ringInt);
            if (Constants.DEBUG_MODE_ENABLED) {
                Log.d(TAG, "Ringing is activated on the device");
            }
        }
    }

    /**
     * Upload file to server by calling fileUpload service.
     *
     * @param operation - operation object
     */
    public void uploadFile(Operation operation) {
        operation.setStatus(Constants.OPERATION_VALUE_PROGRESS);
        Intent upload = new Intent(context, FileUploadService.class);
        upload.putExtra(Constants.FileTransfer.intent_extra_operation_object, operation);
        context.startService(upload);
    }

    /**
     * Download file from server by calling file download service
     *
     * @param operation - operation object
     */
    void downloadFile(Operation operation) {
        operation.setStatus(Constants.OPERATION_VALUE_PROGRESS);
        Intent upload = new Intent(context, FileDownloadService.class);
        upload.putExtra(Constants.FileTransfer.intent_extra_operation_object, operation);
        context.startService(upload);
    }

    /**
     * Set response for file transfer operations by saving in a shared preference.
     *
     * @param operation - operation object
     */
    public void setResponse(Operation operation) {
        Preference.putInt(context, Constants.FileTransfer.FILE_UPLOAD_ID, operation.getId());
        Preference.putString(context, Constants.FileTransfer.FILE_UPLOAD_STATUS, operation.getStatus());
        Preference.putString(context, Constants.FileTransfer.FILE_UPLOAD_RESPONSE, operation.getOperationResponse());
    }

    public ComplianceFeature checkInputMethods(final Operation operation, ComplianceFeature policy) {
        if (CommonUtils.isDeviceOrProfileOwner(context) && Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            JSONObject inputMethodData;
            try {
                inputMethodData = new JSONObject(operation.getPayLoad().toString());
                if (!inputMethodData.isNull(Constants.InputMethod.BLOCK_TYPE)) {
                    String blockType = inputMethodData.getString(Constants.InputMethod.BLOCK_TYPE);
                    List<String> permittedInputMethods = CommonUtils.getDevicePolicyManager(context)
                            .getPermittedInputMethods(CommonUtils.getComponentName(context));
                    switch (blockType) {
                        case Constants.InputMethod.BLOCK_TYPE_ALLOW_SYSTEM:
                            // Calling with an empty list disables all but the system's own input methods
                            if (permittedInputMethods != null && !permittedInputMethods.isEmpty()) {
                                policy.setCompliance(false);
                                return policy;
                            }
                            break;
                        case Constants.InputMethod.BLOCK_TYPE_ALLOW_ALL:
                            if (permittedInputMethods != null) {
                                policy.setCompliance(false);
                                return policy;
                            }
                            break;
                        case Constants.InputMethod.BLOCK_TYPE_ALLOW_CUSTOM:
                            String allowedPackages = inputMethodData.getString(Constants.InputMethod.BLOCKED_PACKAGES);
                            String[] allowedPackagesList = allowedPackages.split(",");
                            if (permittedInputMethods != null && !permittedInputMethods.isEmpty()) {
                                for (String packageName : allowedPackagesList) {
                                    if (!permittedInputMethods.contains(packageName.trim())) {
                                        policy.setCompliance(false);
                                        return policy;
                                    }
                                }
                            }
                            break;

                    }
                    ;
                }
            } catch (JSONException e) {
                String msg = "Error in parsing device theme input method payload.";
                Log.e(TAG, msg, e);
            }
        }
        policy.setCompliance(true);
        return policy;
    }

    void configureInputMethods(final Operation operation) {
        if (CommonUtils.isDeviceOrProfileOwner(context) && Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            JSONObject inputMethodData;
            try {
                inputMethodData = new JSONObject(operation.getPayLoad().toString());
                if (!inputMethodData.isNull(Constants.InputMethod.BLOCK_TYPE)) {
                    // First remove all restrictions. This is equal to handling,
                    // Constants.InputMethod.BLOCK_TYPE_ALLOW_ALL so not handling again in switch
                    CommonUtils.getDevicePolicyManager(context)
                            .setPermittedInputMethods(CommonUtils.getComponentName(context), null);
                    String blockType = inputMethodData.getString(Constants.InputMethod.BLOCK_TYPE);
                    switch (blockType) {
                        case Constants.InputMethod.BLOCK_TYPE_ALLOW_SYSTEM:
                            // Calling with an empty list disables all but the system's own input methods
                            CommonUtils.getDevicePolicyManager(context)
                                    .setPermittedInputMethods(CommonUtils.getComponentName(context), new ArrayList<>());
                            break;
                        case Constants.InputMethod.BLOCK_TYPE_ALLOW_CUSTOM:
                            String blockedPackages = inputMethodData.getString(Constants.InputMethod.BLOCKED_PACKAGES);
                            String[] packageList = blockedPackages.replace(" ","").split(",");
                            CommonUtils.getDevicePolicyManager(context)
                                    .setPermittedInputMethods(CommonUtils.getComponentName(context), Arrays.asList(packageList));
                            break;

                    }
                    ;
                    operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
                    resultBuilder.build(operation);
                }
            } catch (JSONException e) {
                operation.setStatus(Constants.OPERATION_VALUE_ERROR);
                operation.setOperationResponse("Error in parsing input method payload.");
                getResultBuilder().build(operation);
            }

        }
    }

    /**
     * Apn configurations
     * @param operation Operation object
     */
    void configureAPN(final Operation operation) throws AndroidAgentException {
        ApnProfile apnProfile;
        try {
            JSONObject apnData = new JSONObject(operation.getPayLoad().toString());
            apnProfile = new ApnProfile();
            if(apnData.isNull(ApnProfile.APN_NAME) || apnData.isNull(ApnProfile.APN_APN)){
                String message = "APN or Name cannot be empty";
                Log.e(TAG, message);
                operation.setStatus(Constants.OPERATION_VALUE_ERROR);
                operation.setOperationResponse(message);
                resultBuilder.build(operation);
                throw new AndroidAgentException(message);
            }
            if (!apnData.isNull(ApnProfile.APN_NAME)) {
                apnProfile.setApnName(apnData.getString(ApnProfile.APN_NAME));
            }
            if (!apnData.isNull(ApnProfile.APN_APN)) {
                apnProfile.setApnApn(apnData.getString(ApnProfile.APN_APN));
            }
            if (!apnData.isNull(ApnProfile.APN_PROXY_ADDRESS)) {
                InetAddress apnProxy;
                try {
                    apnProxy = generateProxyAddress(apnData.getString(ApnProfile.APN_PROXY_ADDRESS));
                    apnProfile.setApnProxyAddress(apnProxy);
                } catch (UnknownHostException e) {
                    String message = "APN proxy address is not valid";
                    Log.e(TAG, message, e);
                    operation.setStatus(Constants.OPERATION_VALUE_ERROR);
                    operation.setOperationResponse(message);
                    resultBuilder.build(operation);
                    throw new AndroidAgentException(message);
                }
            }
            if (!apnData.isNull(ApnProfile.APN_PROXY_PORT)) {
                apnProfile.setApnProxyPort(apnData.getInt(ApnProfile.APN_PROXY_PORT));
            }
            if (!apnData.isNull(ApnProfile.APN_USERNAME)) {
                apnProfile.setApnUserName(apnData.getString(ApnProfile.APN_USERNAME));
            }
            if (!apnData.isNull(ApnProfile.APN_PASSWORD)) {
                apnProfile.setApnPassword(apnData.getString(ApnProfile.APN_PASSWORD));
            }
            if (!apnData.isNull(ApnProfile.APN_MMSC)) {
                apnProfile.setApnMMSC(Uri.parse(apnData.getString(ApnProfile.APN_MMSC)));
            }
            if (!apnData.isNull(ApnProfile.APN_MMS_PROXY_ADDRESS)) {
                InetAddress mmsProxyAddress = null;
                try {
                    mmsProxyAddress = generateProxyAddress(apnData.getString(ApnProfile.APN_MMS_PROXY_ADDRESS));
                } catch (UnknownHostException e) {
                    e.printStackTrace();
                }
                apnProfile.setApnMMSProxyAddress(mmsProxyAddress);
            }
            if (!apnData.isNull(ApnProfile.APN_MMS_PORT)) {
                apnProfile.setApnMMSProxyPort(apnData.getInt(ApnProfile.APN_MMS_PORT));
            }
            if (!apnData.isNull(ApnProfile.APN_AUTHENTICATION_TYPE)) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    String authenticationType = apnData.getString(ApnProfile.APN_AUTHENTICATION_TYPE);
                    int authenticationTypeToInt = 0;
                    if (authenticationType != null) {
                        switch (authenticationType) {
                            case "none":
                                authenticationTypeToInt = ApnSetting.AUTH_TYPE_NONE; //return 0
                                break;
                            case "pap":
                                authenticationTypeToInt = ApnSetting.AUTH_TYPE_PAP; //return 1
                                break;
                            case "chap":
                                authenticationTypeToInt = ApnSetting.AUTH_TYPE_CHAP;//return 2
                                break;
                            case "pap_or_chap":
                                authenticationTypeToInt = ApnSetting.AUTH_TYPE_PAP_OR_CHAP;//return 3
                                break;
                            default:
                                String message = "APN autheticaion type is not valid";
                                Log.e(TAG, message);
                                operation.setStatus(Constants.OPERATION_VALUE_ERROR);
                                operation.setOperationResponse(message);
                                resultBuilder.build(operation);
                                throw new AndroidAgentException(message);
                        }
                    }
                    apnProfile.setAuthenticationType(authenticationTypeToInt);
                } else {
                    Log.e(TAG, "This APN policy does only support Andoid 9 onwords");
                }
            }
            if (!apnData.isNull(ApnProfile.APN_MCC)) {
                apnProfile.setApnMCC(apnData.getString(ApnProfile.APN_MCC));
            }
            if (!apnData.isNull(ApnProfile.APN_MNC)) {
                apnProfile.setApnMNC(apnData.getString(ApnProfile.APN_MNC));
            }
            if (!apnData.isNull(ApnProfile.APN_TYPE)) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    String apnType = apnData.getString(ApnProfile.APN_TYPE);
                    int apnTypeToInt = 0;
                    if (apnType != null) {
                        switch (apnType) {
                            case "default":
                                apnTypeToInt = ApnSetting.TYPE_DEFAULT;
                                break;
                            case "cbs":
                                apnTypeToInt = ApnSetting.TYPE_CBS;
                                break;
                            case "dun":
                                apnTypeToInt = ApnSetting.TYPE_DUN;
                                break;
                            case "ims":
                                apnTypeToInt = ApnSetting.TYPE_IMS;
                                break;
                            case "mms":
                                apnTypeToInt = ApnSetting.TYPE_MMS;
                                break;
                            case "supl":
                                apnTypeToInt = ApnSetting.TYPE_SUPL;
                                break;
                            case "ia":
                                apnTypeToInt = ApnSetting.TYPE_IA;
                                break;
                            case "hipri":
                                apnTypeToInt = ApnSetting.TYPE_HIPRI;
                                break;
                            case "fota":
                                apnTypeToInt = ApnSetting.TYPE_FOTA;
                                break;
                            case "emergency":
                                apnTypeToInt = ApnSetting.TYPE_EMERGENCY;
                                break;
                            default:
                                String message = "APN type is not valid";
                                Log.e(TAG, message);
                                operation.setStatus(Constants.OPERATION_VALUE_ERROR);
                                operation.setOperationResponse(message);
                                resultBuilder.build(operation);
                                throw new AndroidAgentException(message);
                        }
                    }
                    apnProfile.setApnType(apnTypeToInt);
                } else {
                    Log.e(TAG, "This APN policy does only support Andoid 9 onwords");
                }
            }
            if (!apnData.isNull(ApnProfile.APN_PROTOCOL)) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    String apnProtocol = apnData.getString(ApnProfile.APN_PROTOCOL);
                    int apnProtocolToInt = 0;
                    if (apnProtocol != null) {
                        switch (apnProtocol) {
                            case "ip":
                                apnProtocolToInt = ApnSetting.PROTOCOL_IP; //return 0
                                break;
                            case "ipv6":
                                apnProtocolToInt = ApnSetting.PROTOCOL_IPV6; //return 1
                                break;
                            case "ipv4v6":
                                apnProtocolToInt = ApnSetting.PROTOCOL_IPV4V6;//return 2
                                break;
                            case "ppp":
                                apnProtocolToInt = ApnSetting.PROTOCOL_PPP;//return 3
                                break;
                            default:
                                String message = "APN protocol is not valid";
                                Log.e(TAG, message);
                                operation.setStatus(Constants.OPERATION_VALUE_ERROR);
                                operation.setOperationResponse(message);
                                resultBuilder.build(operation);
                                throw new AndroidAgentException(message);
                        }
                    }
                    apnProfile.setApnProtocol(apnProtocolToInt);
                } else {
                    Log.e(TAG, "This APN policy does only support Andoid 9 onwords");
                }
            }
            if (!apnData.isNull(ApnProfile.APN_ROAMING_PROTOCOL)) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    String apnRoamingProtocol = apnData.getString(ApnProfile.APN_ROAMING_PROTOCOL);
                    int apnRoamingProtocolToInt = 0;
                    if (apnRoamingProtocol != null) {
                        switch (apnRoamingProtocol) {
                            case "ip":
                                apnRoamingProtocolToInt = ApnSetting.PROTOCOL_IP; //return 0
                                break;
                            case "ipv6":
                                apnRoamingProtocolToInt = ApnSetting.PROTOCOL_IPV6; //return 1
                                break;
                            case "ipv4v6":
                                apnRoamingProtocolToInt = ApnSetting.PROTOCOL_IPV4V6;//return 2
                                break;
                            case "ppp":
                                apnRoamingProtocolToInt = ApnSetting.PROTOCOL_PPP;//return 3
                                break;
                            default:
                                String message = "APN roaming protocol is not valid";
                                Log.e(TAG, message);
                                operation.setStatus(Constants.OPERATION_VALUE_ERROR);
                                operation.setOperationResponse(message);
                                resultBuilder.build(operation);
                                throw new AndroidAgentException(message);
                        }
                    }
                    apnProfile.setApnRoamingProtocol(apnRoamingProtocolToInt);
                } else {
                    Log.e(TAG, "This APN policy does only support Andoid 9 onwords");
                }
            }
            if (!apnData.isNull(ApnProfile.APN_BEARER)) {
                String apnBearer = apnData.getString(ApnProfile.APN_BEARER);
                int apnBearerToInt = 0;
                if (apnBearer != null) {
                    switch (apnBearer) {
                        case "unspecified":
                            apnBearerToInt = TelephonyManager.NETWORK_TYPE_UNKNOWN;
                            break;
                        case "lte":
                            apnBearerToInt = TelephonyManager.NETWORK_TYPE_LTE;
                            break;
                        case "hspa":
                            apnBearerToInt = TelephonyManager.NETWORK_TYPE_HSPA;
                            break;
                        case "hsupa":
                            apnBearerToInt = TelephonyManager.NETWORK_TYPE_HSUPA;
                            break;
                        case "hsdpa":
                            apnBearerToInt = TelephonyManager.NETWORK_TYPE_HSDPA;
                            break;
                        case "umts":
                            apnBearerToInt = TelephonyManager.NETWORK_TYPE_UMTS;
                            break;
                        case "edge":
                            apnBearerToInt = TelephonyManager.NETWORK_TYPE_EDGE;
                            break;
                        case "gprs":
                            apnBearerToInt = TelephonyManager.NETWORK_TYPE_GPRS;
                            break;
                        case "ehrpd":
                            apnBearerToInt = TelephonyManager.NETWORK_TYPE_EHRPD;
                            break;
                        case "evdo_a":
                            apnBearerToInt = TelephonyManager.NETWORK_TYPE_EVDO_A;
                            break;
                        case "evdo_b":
                            apnBearerToInt = TelephonyManager.NETWORK_TYPE_EVDO_B;
                            break;
                        case "evdo_0":
                            apnBearerToInt = TelephonyManager.NETWORK_TYPE_EVDO_0;
                            break;
                        case "1xrtt":
                            apnBearerToInt = TelephonyManager.NETWORK_TYPE_1xRTT;
                            break;
                        case "gsm":
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N_MR1) {
                                apnBearerToInt = TelephonyManager.NETWORK_TYPE_GSM;
                            }
                            break;
                        case "iwlan":
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N_MR1) {
                                apnBearerToInt = TelephonyManager.NETWORK_TYPE_IWLAN;
                            }
                            break;
                        default:
                            String message = "APN bearer is not valid";
                            Log.e(TAG, message);
                            operation.setStatus(Constants.OPERATION_VALUE_ERROR);
                            operation.setOperationResponse(message);
                            resultBuilder.build(operation);
                            throw new AndroidAgentException(message);
                    }
                }

                apnProfile.setApnBearer(apnBearerToInt);

            }
            if (!apnData.isNull(ApnProfile.APN_IS_ENABLE)) {
                apnProfile.setIsEnable(apnData.getBoolean(ApnProfile.APN_IS_ENABLE));
            }
            if (!apnData.isNull(ApnProfile.APN_MVNO_TYPE)) {
                int apnMVNOTypeToInt = 0;
                String apnMVNOType = apnData.getString(ApnProfile.APN_MVNO_TYPE);
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    if (apnMVNOType != null) {
                        switch (apnMVNOType) {
                            case "spn":
                                apnMVNOTypeToInt = ApnSetting.MVNO_TYPE_SPN; //return 0
                                break;
                            case "imsi":
                                apnMVNOTypeToInt = ApnSetting.MVNO_TYPE_IMSI; //return 1
                                break;
                            case "gid":
                                apnMVNOTypeToInt = ApnSetting.MVNO_TYPE_GID;//return 2
                                break;
                            case "iccid":
                                apnMVNOTypeToInt = ApnSetting.MVNO_TYPE_ICCID;//return 3
                                break;
                            default:
                                String message = "APN Mobile virtual network operator type is not valid";
                                Log.e(TAG, message);
                                operation.setStatus(Constants.OPERATION_VALUE_ERROR);
                                operation.setOperationResponse(message);
                                resultBuilder.build(operation);
                                throw new AndroidAgentException(message);
                        }
                    }
                    apnProfile.setApnMvnoType(apnMVNOTypeToInt);
                } else {
                    Log.e(TAG, "This APN policy does only support Andoid 9 onwords");
                }
            }
        } catch (JSONException e) {
            String msg = "Error in parsing APN policy payload.";
            Log.e(TAG, msg, e);
            operation.setStatus(Constants.OPERATION_VALUE_ERROR);
            operation.setOperationResponse(msg);
            resultBuilder.build(operation);
            throw new AndroidAgentException(msg, e);
        }
        addNewApn(apnProfile);
    }

    /**
     * To add new APN
     *
     * @param apnProfile apn settings properties
     */
    private void addNewApn(ApnProfile apnProfile) {
        //This method added in API 28
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
            if (devicePolicyManager.isDeviceOwnerApp(cdmDeviceAdmin.getPackageName())) {
                ApnSetting apnSetting = new ApnSetting.Builder()
                        .setApnName(apnProfile.getApnName())
                        .setEntryName(apnProfile.getApnApn())
                        .setProxyAddress(apnProfile.getApnMMSProxyAddress())
                        .setProxyPort(apnProfile.getApnProxyPort())
                        .setUser(apnProfile.getApnUserName())
                        .setPassword(apnProfile.getApnPassword())
                        .setMmsc(apnProfile.getApnMMSC())
                        .setMmsProxyAddress(apnProfile.getApnMMSProxyAddress())
                        .setMmsProxyPort(apnProfile.getApnMMSProxyPort())
                        .setOperatorNumeric(apnProfile.getApnMCC() + apnProfile.getApnMNC())
                        .setAuthType(apnProfile.getApnType())
                        .setApnTypeBitmask(apnProfile.getApnType())
                        .setProtocol(apnProfile.getApnProtocol())
                        .setRoamingProtocol(apnProfile.getApnRoamingProtocol())
                        .setCarrierEnabled(apnProfile.getIsEnable())
                        .setMvnoType(apnProfile.getApnMvnoType())
                        .setNetworkTypeBitmask(apnProfile.getApnBearer())
                        .build();
                int apnIdNumber = devicePolicyManager.addOverrideApn(cdmDeviceAdmin, apnSetting);
                if (apnIdNumber == -1) {
                    Log.e(TAG, "Apn Setting conflicts with an existing override APN");
                } else {
                    Preference.putInt(context.getApplicationContext(), Constants.PreferenceFlag.APN_ID_NUMBER, apnIdNumber);
                    Log.i(TAG, "Apn setting success. Apn Id number:" + apnIdNumber);
                }
            } else {
                Log.e(TAG, "Need the Device Owner permissions to add the APN policy");
            }
        } else {
            Log.e(TAG, "This APN policy does only support Andoid 9 onwords");
        }
    }

    /**
     * to generate proxy address
     *
     * @param host host
     * @return proxy address
     * @throws UnknownHostException when unknown host receiving
     */
    private InetAddress generateProxyAddress(String host) throws UnknownHostException {
        byte[] proxyIp = new byte[4];
        return InetAddress.getByAddress(host, proxyIp);
    }

    /**
     * Configure device WIFI restrictions.
     *
     * @param operation - Operation object.
     */
    void configureWifiRestrictions(final Operation operation) {
        Gson operationPayload = new Gson();
        WifiProfile wifiProfile = operationPayload.fromJson(operation.getPayLoad().toString(), WifiProfile.class);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && CommonUtils.isDeviceOrProfileOwner(context)) {
            String wifiSSIDList = wifiProfile.getSsidList();
            Log.d("WiFiProfile", "Retrieved WiFi SSID List: " + wifiSSIDList);
            if (null != wifiSSIDList) {
                String[] ssidList = wifiSSIDList.split(Constants.COMMA_SYMBOL);
                if (Constants.WIFI_WHITE_LIST_POLICY.equals(wifiProfile.getSSIDPolicyType())) {
                    Set<WifiSsid> allowlistSsids = new HashSet<>();
                    for (String ssid : ssidList) {
                        allowlistSsids.add(WifiSsid.fromBytes(ssid.getBytes(StandardCharsets.UTF_8)));
                        Log.d(TAG, "Allow SSIDs: " + allowlistSsids);
                    }
                    WifiSsidPolicy allowlistPolicy = null;
                    allowlistPolicy = new WifiSsidPolicy(WifiSsidPolicy.WIFI_SSID_POLICY_TYPE_ALLOWLIST, allowlistSsids);
                    devicePolicyManager.setWifiSsidPolicy(allowlistPolicy);

                } else if (Constants.WIFI_BLACK_LIST_POLICY.equals(wifiProfile.getSSIDPolicyType())) {
                    Set<WifiSsid> denylistSsids = new HashSet<>();
                    for (String ssid : ssidList) {
                        denylistSsids.add(WifiSsid.fromBytes(ssid.getBytes(StandardCharsets.UTF_8)));
                    }
                    WifiSsidPolicy denylistPolicy = null;
                    denylistPolicy = new WifiSsidPolicy(WifiSsidPolicy.WIFI_SSID_POLICY_TYPE_DENYLIST, denylistSsids);
                    devicePolicyManager.setWifiSsidPolicy(denylistPolicy);
                }
            }
        } else {
            Log.d(TAG, "Need the Device Owner permissions");
        }
    }

    /**
     * Configure device WIFI profile.
     *
     * @param operation - Operation object.
     */
    void configureWifi(final Operation operation) throws AndroidAgentException {
        WifiProfile wifiProfile;
        final JSONObject result = new JSONObject();

        try {
            JSONObject wifiData = new JSONObject(operation.getPayLoad().toString());

            wifiProfile = new WifiProfile();

            if (!wifiData.isNull(WifiProfile.SSID)) {
                wifiProfile.setSsid(wifiData.getString(WifiProfile.SSID));
            }
            if (wifiData.getBoolean(Constants.PreferenceFlag.FORCE_CONNECT_ENABLED)) {
                String authorizedSSID = wifiData.getString(Constants.PreferenceFlag.SSID);
                Preference.putString(context.getApplicationContext(), Constants.PreferenceFlag.AUTHORIZED_SSID, authorizedSSID);
                if(wifiData.getString(Constants.PreferenceFlag.WIFI_TYPE).equals("wpa") ||
                        wifiData.getString(Constants.PreferenceFlag.WIFI_TYPE).equals("wep")){
                    Preference.putString(context.getApplicationContext(), Constants.PreferenceFlag.WIFI_PASSWORD,
                            wifiData.getString(Constants.PreferenceFlag.WIFI_PASSWORD));
                }
                Intent serviceIntent = new Intent(context, AgentForegroundService.class);
                serviceIntent.setAction(Constants.Operation.FORCE_CONNECT_TO_WIFI_REGISTER_ACTION);
                context.startService(serviceIntent);
            }
            if (!wifiData.isNull(WifiProfile.TYPE)) {
                wifiProfile.setType(WifiProfile.Type.getByValue(wifiData.getString(WifiProfile.TYPE)));
            }
            if (!wifiData.isNull(WifiProfile.PASSWORD)) {
                wifiProfile.setPassword(wifiData.getString(WifiProfile.PASSWORD));
            }
            if (!wifiData.isNull(WifiProfile.EAPMETHOD)) {
                wifiProfile.setEapMethod(WifiProfile.EAPMethod.getByValue(wifiData.getString(WifiProfile.EAPMETHOD)));
            }
            if (!wifiData.isNull(WifiProfile.PHASE2)) {
                wifiProfile.setPhase2(WifiProfile.Phase2.getByValue(wifiData.getString(WifiProfile.PHASE2)));
            }
            if (!wifiData.isNull(WifiProfile.PROVISIONING)) {
                wifiProfile.setProvisioning(wifiData.getInt(WifiProfile.PROVISIONING));
            }
            if (!wifiData.isNull(WifiProfile.IDENTITY)) {
                wifiProfile.setIdentity(wifiData.getString(WifiProfile.IDENTITY));
            }
            if (!wifiData.isNull(WifiProfile.ANONYMOUSIDENTITY)) {
                wifiProfile.setAnonymousIdentity(wifiData.getString(WifiProfile.ANONYMOUSIDENTITY));
            }
            if (!wifiData.isNull(WifiProfile.CACERT)) {
                wifiProfile.setCaCert(wifiData.getString(WifiProfile.CACERT));
            }
            if (!wifiData.isNull(WifiProfile.CACERTNAME)) {
                wifiProfile.setCaCertName(wifiData.getString(WifiProfile.CACERTNAME));
            }

        } catch (JSONException e) {
            operation.setStatus(Constants.OPERATION_VALUE_ERROR);
            operation.setOperationResponse("Error in parsing WIFI payload.");
            resultBuilder.build(operation);
            throw new AndroidAgentException("Invalid JSON format.", e);
        }

        WiFiConfig config = new WiFiConfig(context.getApplicationContext());
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.JELLY_BEAN_MR2) {
            config.setWifiConfig(wifiProfile, isSavedWifi -> {
                try {
                    String status;
                    if (isSavedWifi) {
                        status = Constants.PreferenceFlag.SHARED_PREF_DEFAULT_STATUS;
                        result.put(Constants.OPERATION_STATUS, status);
                    } else {
                        status = Constants.PreferenceFlag.SHARED_PREF_FALSE_STATUS;
                        result.put(Constants.OPERATION_STATUS, status);
                    }
                } catch (JSONException e) {
                    operation.setStatus(Constants.OPERATION_VALUE_ERROR);
                    operation.setOperationResponse("Error in parsing WIFI payload.");
                    resultBuilder.build(operation);
                    Log.e(TAG, "Invalid JSON format" + e);
                }
                if (Constants.DEBUG_MODE_ENABLED) {
                    Log.d(TAG, "Wifi configured");
                }
                operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
                operation.setPayLoad(result.toString());
                resultBuilder.build(operation);

            });
        }

        if (Constants.DEBUG_MODE_ENABLED) {
            Log.d(TAG, "configureWifi executed.");
        }
    }

    void configurePeripherals(Operation operation) {
        if (operation.getPayLoad() != null) {
            Preference.putString(context, Constants.PreferenceFlag.USER_PERIPHERALS_PAYLOAD,
                    operation.getPayLoad().toString());

            JsonParser parser = new JsonParser();
            JsonObject policyPayload = (JsonObject) parser.parse(operation.getPayLoad().toString());

            if (ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT)
                    == PackageManager.PERMISSION_DENIED) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    devicePolicyManager.setPermissionGrantState(cdmDeviceAdmin,
                            context.getPackageName(),
                            Manifest.permission.BLUETOOTH_CONNECT,
                            DevicePolicyManager.PERMISSION_GRANT_STATE_GRANTED);
                    Log.i(TAG, "Bluetooth connect permission granted");
                }
            }
                BluetoothAdapter bluetoothAdapter = BluetoothAdapter.getDefaultAdapter();
                Set<BluetoothDevice> pairedDevices = bluetoothAdapter.getBondedDevices();

                String bluetoothPeripherals = policyPayload.get(Constants.BLUETOOTH_PERIPHERALS).toString();

                if (pairedDevices.size() > 0) {
                    // There are paired devices. Get the name and address of each paired device.
                    for (BluetoothDevice bluetoothDevice : pairedDevices) {
                        Log.d("BLUETOOTH_DEVICES", bluetoothDevice.getAddress());
                        String deviceHardwareAddress = bluetoothDevice.getAddress(); // MAC address
                        if (bluetoothPeripherals.contains(Constants.WHITELIST) &&
                                !policyPayload.get(Constants.BLUETOOTH_DEVICES).toString()
                                        .contains(deviceHardwareAddress)) {
                            bluetoothDevice.removeBond();
                        } else if (bluetoothPeripherals.contains(Constants.BLACKLIST) &&
                                policyPayload.get(Constants.BLUETOOTH_DEVICES).toString()
                                        .contains(deviceHardwareAddress)) {
                            bluetoothDevice.removeBond();
                        }
                    }
                }

            Intent serviceIntent = new Intent(context, AgentForegroundService.class);
            serviceIntent.setAction(Constants.PreferenceFlag.BLUETOOTH_RECEIVER_REGISTER_ACTION);
            context.startService(serviceIntent);

            operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
            resultBuilder.build(operation);
        }
    }

    /**
     * Configure global http proxy recommendation.
     *
     * @param operation operation object which contains proxy information
     * @throws AndroidAgentException if unable to configure proxy
     */
    @RequiresApi(api = Build.VERSION_CODES.LOLLIPOP)
    public void setRecommendedGlobalProxy(Operation operation) throws AndroidAgentException {
        if (devicePolicyManager.isDeviceOwnerApp(Constants.AGENT_PACKAGE)) {
            try {
                JSONObject proxyInfoPayload = new JSONObject(operation.getPayLoad().toString());
                ProxyInfo proxyInfo = buildProxyInfo(proxyInfoPayload,
                        proxyInfoPayload.getString(Constants.PROXY_CONFIG_TYPE));
                devicePolicyManager.setRecommendedGlobalProxy(cdmDeviceAdmin, proxyInfo);
            } catch (JSONException e) {
                operation.setStatus(Constants.OPERATION_VALUE_ERROR);
                operation.setOperationResponse("Error in parsing GLOBAL_PROXY payload.");
                resultBuilder.build(operation);
                Log.e(TAG, "Invalid JSON format.", e);
            } catch (SecurityException e) {
                operation.setStatus(Constants.OPERATION_VALUE_ERROR);
                operation.setOperationResponse("Admin should be device owner to set global proxy.");
                resultBuilder.build(operation);
                Log.e(TAG, "Admin is not the device owner.", e);
            }
        } else {
            operation.setStatus(Constants.OPERATION_VALUE_ERROR);
            operation.setOperationResponse("Operation not supported.");
            resultBuilder.build(operation);
            Log.w(TAG, "Operation " + operation.getCode() + " not supported.");
        }
    }

    /**
     * Build {@link ProxyInfo} based on the given payload.
     *
     * @param proxyInfoPayload proxy config information
     * @param proxyType        proxy type either manual or auto.
     * @return {@link ProxyInfo} object
     * @throws AndroidAgentException If unable to build the {@link ProxyInfo} object
     * @throws JSONException         If unable to parse {@param proxyInfoPayload}
     */
    @RequiresApi(api = Build.VERSION_CODES.LOLLIPOP)
    private ProxyInfo buildProxyInfo(JSONObject proxyInfoPayload, String proxyType)
            throws AndroidAgentException, JSONException {
        if (Constants.PROXY_CONFIG_TYPE_AUTO.equals(proxyType)) {
            String pacFileUrl = proxyInfoPayload.getString(Constants.PROXY_PAC_FILE_URL);
            if (!TextUtils.isEmpty(pacFileUrl)) {
                Uri pacUri = Uri.parse(pacFileUrl);
                return ProxyInfo.buildPacProxy(pacUri);
            }
            throw new AndroidAgentException("Proxy type is 'auto' and the proxy pac file is " +
                    "empty.");
        } else if (Constants.PROXY_CONFIG_TYPE_MANUAL.equals(proxyType)) {
            StringBuilder proxyHost = new StringBuilder(
                    proxyInfoPayload.getString(Constants.PROXY_HOST));
            int proxyPort = proxyInfoPayload.getInt(Constants.PROXY_PORT);

            if (TextUtils.isEmpty(proxyHost.toString().trim())) {
                throw new AndroidAgentException("Proxy host is empty and cannot proceed with the " +
                        "operation");
            }

            if (!proxyInfoPayload.isNull(Constants.PROXY_EXCL_LIST)) {
                String proxyExclusionList = proxyInfoPayload.getString(Constants.PROXY_EXCL_LIST);
                if (!TextUtils.isEmpty(proxyExclusionList)) {
                    List<String> exclList = Arrays.asList(proxyExclusionList.trim()
                            .split("\\s*,\\s*"));
                    return ProxyInfo.buildDirectProxy(proxyHost.toString(), proxyPort, exclList);
                }
            }
            return ProxyInfo.buildDirectProxy(proxyHost.toString(), proxyPort);
        } else {
            throw new AndroidAgentException("Proxy type is incorrect");
        }
    }

    /**
     * Disable/Enable device camera.
     *
     * @param operation - Operation object.
     */
    void disableCamera(org.wso2.iot.agent.beans.Operation operation) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q  || CommonUtils.isDeviceOrProfileOwner(context)) {
            boolean camFunc = operation.isEnabled();
            operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
            resultBuilder.build(operation);
            devicePolicyManager.setCameraDisabled(cdmDeviceAdmin, !camFunc);
            if (Constants.DEBUG_MODE_ENABLED) {
                Log.d(TAG, "Camera enabled: " + camFunc);
            }
        }
    }

    /**
     * Disable/Enable device backup service.
     *
     * @param operation - Operation object.
     */
    @Override
    public void enableBackupService(Operation operation) {
        boolean backupFunc = operation.isEnabled();
        resultBuilder.build(operation);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                && devicePolicyManager.isDeviceOwnerApp(Constants.AGENT_PACKAGE)) {
            devicePolicyManager.setBackupServiceEnabled(cdmDeviceAdmin, backupFunc);
            operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
        } else {
            operation.setStatus(Constants.OPERATION_VALUE_ERROR);
            operation.setOperationResponse("Operation not supported.");
            getResultBuilder().build(operation);
            Log.w(TAG, "Operation " + operation.getCode() + " not supported for lower SDK versions.");
        }
        if (Constants.DEBUG_MODE_ENABLED) {
            Log.d(TAG, "backup enabled: " + backupFunc);
        }
    }

    /**
     * Enable/Disable LockTask mode of KIOSK device
     *
     * @param operation - Operation object
     */
    void changeLockTaskMode(org.wso2.iot.agent.beans.Operation operation) {
        operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
        resultBuilder.build(operation);
        if (Preference.getString(getContext(), Constants.PreferenceFlag.SHARED_PREF_REG_TYPE)
                .equals(Constants.OWNERSHIP_COSU) || Preference
                .getString(getContext(), Constants.PreferenceFlag.SHARED_PREF_REG_TYPE)
                .equals(Constants.OWNERSHIP_COPE) || Preference
                .getString(getContext(), Constants.PreferenceFlag.SHARED_PREF_REG_TYPE)
                .equals(Constants.OWNERSHIP_DEDICATED)) {
            Intent intent = new Intent(Constants.PreferenceCOSUProfile.LOCK_TASK_MODE_CHANGE);
            context.sendBroadcast(intent);
        }
    }

    public String getFileSystem() {
        File root = new File(Environment.getExternalStorageDirectory().getAbsolutePath());
        ArrayList<FileListItem> fileListItems = new ArrayList<>();
        ArrayList<FileListItem> sdCardFiles = new ArrayList<>();
        fileListItems = FileBrowserUtils.getFileAndFolders(root.getPath());
        String extStorageState = Environment.getExternalStorageState();
        if (Environment.MEDIA_MOUNTED.equals(extStorageState)) {
            File sdCard = context.getExternalFilesDir(null);
            sdCardFiles = FileBrowserUtils.getFileAndFolders(sdCard.getPath());
        }
        fileListItems.addAll(sdCardFiles);
        String json = new Gson().toJson(fileListItems);
        return json;
    }

    public ArrayList<FileListItem> getServerFiles(FTPClient ftpClient, String path) {
        ArrayList<FileListItem> serverFiles = new ArrayList<>();
        try {
            FTPFile[] ftpFiles = ftpClient.listFiles(path);
            for (FTPFile file : ftpFiles) {
                if (file.isDirectory()) {
                    ArrayList<FileListItem> filesInSubFolder = getServerFiles(ftpClient, path + "/" + file.getName());
                    serverFiles.add(new FileListItem(file.getName(), "Folder",
                            FileBrowserUtils.folderSizeConversion(folderSize(ftpClient, path + "/" + file.getName())),
                            filesInSubFolder, path + "/" + file.getName()));
                } else {
                    serverFiles.add(new FileListItem(file.getName(), "File", FileBrowserUtils.folderSizeConversion(file.getSize()),
                            path + "/" + file.getName()));
                }
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
        return serverFiles;
    }


    public String getLiveFeed() throws AndroidAgentException, JSONException {
        DeviceInfoPayload deviceInfoPayload = new DeviceInfoPayload(context);
        deviceInfoPayload.build();
        String deviceInfo = null;
        String networkInfo = null;
        String usageSummery = null;
        String replyPayload = deviceInfoPayload.getDeviceInfoPayload();

        JSONObject jsonObject = new JSONObject(replyPayload);
        JSONArray properties = jsonObject.getJSONArray("properties");
        for (int i = 0; i < properties.length(); i++) {
            if (Constants.Device.NETWORK_INFO.equals(properties.getJSONObject(i).getString("name"))) {
                networkInfo = properties.getJSONObject(i).getString("value");
            }
            if (Constants.Device.INFO.equals(properties.getJSONObject(i).getString("name"))) {
                deviceInfo = properties.getJSONObject(i).getString("value");
            }
            if (Constants.Device.DATA_USAGE_SUMMERY.equals(properties.getJSONObject(i).getString("name"))) {
                usageSummery = properties.getJSONObject(i).getString("value");
            }
        }
        DeviceState deviceState = new DeviceState(context);
        HashMap<String, String> device = new HashMap<>();
        device.put("Health", deviceState.getBatteryDetails().getHealth());
        device.put("Status", deviceState.getBatteryDetails().getStatus());
        device.put("Temp", String.valueOf(deviceState.getBatteryDetails().getTemperature()));
        device.put("NetworkDataInfo", networkInfo);
        device.put("Level", String.valueOf(deviceState.getBatteryDetails().getLevel()));
        device.put("Avg", String.valueOf(deviceState.getBatteryDetails().getCurrentAverage()));
        device.put("TotalRam", String.valueOf(deviceState.getTotalRAMMemorySize()));
        device.put("AvailableRam", String.valueOf(deviceState.getAvailableRAMMemorySize()));
        device.put("TotalInternalMemory", String.valueOf(deviceState.getTotalInternalMemorySize()));
        device.put("AvailableInternalMemory", String.valueOf(deviceState.getAvailableInternalMemorySize()));
        device.put("TotalExternalMemory", String.valueOf(deviceState.getTotalExternalMemorySize()));
        device.put("AvailableExternalMemory", String.valueOf(deviceState.getAvailableExternalMemorySize()));
        device.put("NetworkInfo", deviceInfo);
        device.put("Data", usageSummery);

        String json = new Gson().toJson(device);
        return json;
    }

    public static long folderSize(FTPClient ftpClient, String path) {
        long length = 0;
        FTPFile[] filesInFolder = new FTPFile[0];
        try {
            filesInFolder = ftpClient.listFiles(path);
            if (filesInFolder != null && filesInFolder.length != 0) {
                for (FTPFile file : filesInFolder) {
                    if (file.isFile())
                        length += file.getSize();
                    else
                        length += folderSize(ftpClient, path + "/" + file.getName());
                }
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
        return length;
    }

    /**
     * Mute the device.
     *
     * @param operation - Operation object.
     */
    void muteDevice(org.wso2.iot.agent.beans.Operation operation) {
        operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
        resultBuilder.build(operation);

        AudioManager audioManager = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
        if (audioManager != null) {
            audioManager.setStreamVolume(AudioManager.STREAM_RING, DEFAULT_VOLUME, DEFAULT_FLAG);
            if (Constants.DEBUG_MODE_ENABLED) {
                Log.d(TAG, "Device muted");
            }
        } else {
            Log.e(TAG, "Audio manage unavailable on this device.");
        }
    }

    /**
     * Create web clip (Web app shortcut on device home screen).
     *
     * @param operation - Operation object.
     */
    void manageWebClip(org.wso2.iot.agent.beans.Operation operation) throws AndroidAgentException {
        String appUrl;
        String title;
        String operationType;

        try {
            JSONObject webClipData = new JSONObject(operation.getPayLoad().toString());
            appUrl = webClipData.getString(Constants.INTENT_EXTRA_IDENTITY);
            title = webClipData.getString(Constants.INTENT_EXTRA_TITLE);
            operationType = webClipData.getString(Constants.OPERATION_TYPE);
        } catch (JSONException e) {
            operation.setStatus(Constants.OPERATION_VALUE_ERROR);
            operation.setOperationResponse("Error in parsing WebClip payload.");
            resultBuilder.build(operation);
            throw new AndroidAgentException("Invalid JSON format.", e);
        }

        operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
        resultBuilder.build(operation);

        if (appUrl != null && title != null) {
            applicationManager.manageWebAppBookmark(appUrl, title, operationType);
        }
        if (Constants.DEBUG_MODE_ENABLED) {
            Log.d(TAG, "Created webclip");
        }
    }

    /**
     * Open Google Play store application with an application given.
     *
     * @param operationId - Operation id.
     * @param packageName - Application package name.
     */
    void triggerGooglePlayApp(int operationId, String packageName) {
        if (Constants.DEBUG_MODE_ENABLED) {
            Log.d(TAG, "triggerGooglePlayApp started.");
        }

        Intent intent = new Intent(context, BackgroundActivity.class);
        intent.putExtra(Constants.APP_INSTALL_PUBLIC_PACKAGE, packageName);
        intent.putExtra(Constants.OPERATION_ID, operationId);
        CommonUtils.displayNotification(context,
                R.drawable.app_install_pending,
                context.getResources().getString(R.string.title_app_install_request),
                context.getResources().getString(R.string.msg_app_install_request),
                intent,
                Constants.APP_INSTALL_NOTIFICATION_TAG,
                operationId);
    }

    /**
     * Monitor currently enforced policy for compliance.
     *
     * @param operation - Operation object.
     */
    void
    monitorPolicy(org.wso2.iot.agent.beans.Operation operation) throws AndroidAgentException {
        if (Constants.DEBUG_MODE_ENABLED) {
            Log.d(TAG, "monitorPolicy started.");
        }
        String payload = Preference.getString(context, Constants.PreferenceFlag.APPLIED_POLICY);
        PolicyOperationsMapper operationsMapper = new PolicyOperationsMapper();
        ObjectMapper mapper = new ObjectMapper();
        mapper.configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
        mapper.configure(SerializationFeature.FAIL_ON_EMPTY_BEANS, false);

        PolicyComplianceChecker policyChecker = new PolicyComplianceChecker(context);
        ArrayList<ComplianceFeature> result = new ArrayList<>();
        int serverVersion = Preference.getInt(context, Constants.SERVER_VERSION);

        try {
            if (payload != null) {
                List<org.wso2.iot.agent.beans.Operation> operations = mapper.readValue(
                        payload,
                        mapper.getTypeFactory().constructCollectionType(List.class,
                                org.wso2.iot.agent.beans.Operation.class));
                ComplianceFeature complianceFeature;
                for (org.wso2.iot.agent.beans.Operation op : operations) {
                    op = operationsMapper.getOperation(op);
                    complianceFeature = policyChecker.checkPolicyState(op);
                    result.add(complianceFeature);
                    if (!Constants.Operation.CORRECTIVE_POLICY.equals(op.getCode()) &&
                        !Constants.Operation.POLICY_ACTIONS.equals(op.getCode()) &&
                        !Constants.Operation.GEOFENCE.equals(op.getCode())) {
                        if (serverVersion >= Constants.CORRECTIVE_POLICY_SUPPORT_SERVER_VERSION
                            && !complianceFeature.isCompliance()) {
                            if (op.getCorrectiveActionIds() != null) {
                                for (Integer correctiveActionId : op.getCorrectiveActionIds()) {
                                    String key = Constants.CORRECTIVE_POLICY_PREFIX
                                            .concat(String.valueOf(correctiveActionId));
                                    String correctivePolicy = Preference.getString(context, key);
                                    if (correctivePolicy != null) {
                                        OperationProcessor operationProcessor =
                                                new OperationProcessor(context);
                                        operationProcessor.setCorrectivePolicyBundle
                                                (correctivePolicy, correctiveActionId);
                                    } else {
                                        if (Constants.DEBUG_MODE_ENABLED) {
                                            Log.d(TAG, "No associated corrective policy for the " +
                                                    "feature " + op.getCode());
                                        }
                                    }
                                }
                            }
                        } else if (serverVersion >= Constants.CORRECTIVE_POLICY_SUPPORT_SERVER_VERSION
                                   && complianceFeature.isCompliance()) {
                            if (Preference.hasPreferenceKey(context, op.getCode())) {
                                List<Integer> correctiveActionIds = op.getCorrectiveActionIds();
                                //Set<String> idSet = Preference.getStringSet(context, op.getCode
                                // ());
                                if (correctiveActionIds != null) {
                                    for (Integer id : correctiveActionIds) {
                                        String key = Constants.APPLIED_CORRECTIVE_POLICY_PREFIX
                                                .concat(String.valueOf(id));
                                        String appliedCorrectivePolicy = Preference.getString(context, key);
                                        if (appliedCorrectivePolicy != null) {
                                            if (Constants.DEBUG_MODE_ENABLED) {
                                                Log.d(TAG, "Policy is compliant. There is an applied " +
                                                           "corrective policy bundle, hence revoking the " +
                                                           "corrective policy bundle");
                                            }
                                            CommonUtils.revokeCorrectivePolicy(context,
                                                                               appliedCorrectivePolicy, key);
                                        }
                                    }
                                }
                            }
                            if (op.getReactiveActionIds() != null) {
                                for (Integer reactiveActionId : op.getReactiveActionIds()) {
                                    String key = Constants.CORRECTIVE_POLICY_PREFIX
                                            .concat(String.valueOf(reactiveActionId));
                                    String correctivePolicy = Preference.getString(context, key);
                                    if (correctivePolicy != null) {
                                        OperationProcessor operationProcessor =
                                                new OperationProcessor(context);
                                        operationProcessor.setCorrectivePolicyBundle
                                                (correctivePolicy, reactiveActionId);
                                    } else {
                                        if (Constants.DEBUG_MODE_ENABLED) {
                                            Log.d(TAG, "No associated corrective policy for the " +
                                                       "feature "+op.getCode());
                                        }
                                    }
                                }
                            }
                        } else if (serverVersion < Constants.CORRECTIVE_POLICY_SUPPORT_SERVER_VERSION
                                   && !complianceFeature.isCompliance()) {
                            String correctivePolicy = Preference
                                    .getString(context, Constants.Operation.CORRECTIVE_POLICY);
                            if (correctivePolicy != null) {
                                if (Constants.DEBUG_MODE_ENABLED) {
                                    Log.d(TAG, "Policy is not compliant, hence applying corrective " +
                                               "policy bundle");
                                }
                                OperationProcessor operationProcessor = new OperationProcessor(context);
                                operationProcessor.setCorrectivePolicyBundle(correctivePolicy);
                            }
                        } else if (serverVersion < Constants.CORRECTIVE_POLICY_SUPPORT_SERVER_VERSION
                                   && complianceFeature.isCompliance()) {
                            String appliedCorrectivePolicy = Preference
                                    .getString(context, Constants.PreferenceFlag.APPLIED_CORRECTIVE_POLICY);
                            if (appliedCorrectivePolicy != null) {
                                if (Constants.DEBUG_MODE_ENABLED) {
                                    Log.d(TAG, "Policy is compliant. There is an applied corrective " +
                                               "policy bundle, hence revoking the corrective policy bundle");
                                }
                                CommonUtils.revokeCorrectivePolicy(context, appliedCorrectivePolicy);
                            }
                        }
                    }
                }
            }

            operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
            operation.setPayLoad(mapper.writeValueAsString(result));
            resultBuilder.build(operation);
        } catch (IOException e) {
            operation.setStatus(Constants.OPERATION_VALUE_ERROR);
            operation.setOperationResponse("Error in parsing policy monitor payload stream.");
            resultBuilder.build(operation);
            throw new AndroidAgentException("Error occurred while parsing stream.", e);
        }
        if (Constants.DEBUG_MODE_ENABLED) {
            Log.d(TAG, "monitorPolicy completed.");
        }
    }

    /**
     * Monitor applied corrective policy bundle
     * @param policy to set the compliance status
     * @return {@link ComplianceFeature} which has policy status
     * @throws AndroidAgentException is thrown when there is an error while monitoring
     * corrective policy bundle
     */
    public ComplianceFeature monitorCorrectivePolicy(ComplianceFeature policy)
            throws AndroidAgentException {
        String appliedCorrectivePolicy = Preference.getString(context,
                Constants.PreferenceFlag.APPLIED_CORRECTIVE_POLICY);
        if (appliedCorrectivePolicy != null) {
            return checkComplianceStateOfCorrectivePolicy(appliedCorrectivePolicy, policy);
        } else {
            policy.setMessage("Corrective policy has not been applied yet. " +
                    "This could be due to no policy violation yet.");
            policy.setCompliance(true);
        }
        return policy;
    }

    /**
     * Monitor applied corrective policies per each feature
     * @param policy to set the compliance status
     * @return {@link ComplianceFeature} which has policy status
     * @throws AndroidAgentException is thrown when there is an error while monitoring
     * corrective policy bundle
     */
    public ComplianceFeature monitorCorrectivePolicyList(ComplianceFeature policy)
            throws AndroidAgentException {
        Set<String> policyIds = Preference
                .getStringSet(context, Constants.APPLIED_CORRECTIVE_POLICY_IDS);
        if (policyIds != null) {
            for (String policyId : policyIds) {
                String correctivePayload = Preference.getString(context, policyId);
                if (correctivePayload != null) {
                    ComplianceFeature complianceFeature =
                            checkComplianceStateOfCorrectivePolicy(correctivePayload, policy);
                    if (!complianceFeature.isCompliance()) {
                        return complianceFeature;
                    }
                } else {
                    String msg = "Error! Cannot find corrective policy payload for " +
                                 policy.getFeatureCode();
                    Log.e(TAG, msg);
                    throw new AndroidAgentException(msg);
                }
            }
        } else {
            policy.setMessage("Corrective policy has not been applied yet. " +
                              "This could be due to no policy violation yet.");
        }
        policy.setCompliance(true);
        return policy;
    }

    private ComplianceFeature checkComplianceStateOfCorrectivePolicy(String appliedCorrectivePolicy,
                                                                     ComplianceFeature policy)
            throws AndroidAgentException {
        PolicyOperationsMapper operationsMapper = new PolicyOperationsMapper();
        ObjectMapper mapper = new ObjectMapper();
        mapper.configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
        mapper.configure(SerializationFeature.FAIL_ON_EMPTY_BEANS, false);
        PolicyComplianceChecker policyChecker = new PolicyComplianceChecker(context);
        try {
            List<Operation> correctivePolicyOperations = mapper.
                    readValue(appliedCorrectivePolicy, mapper.getTypeFactory().
                            constructCollectionType(List.class, Operation.class));
            for (Operation op : correctivePolicyOperations) {
                //corrective policy cannot have a corrective policy to monitor
                if (!Constants.Operation.CORRECTIVE_POLICY.equals(op.getCode()) ||
                    !Constants.Operation.POLICY_ACTIONS.equals(op.getCode())) {
                    op = operationsMapper.getOperation(op);
                    if (!policyChecker.checkPolicyState(op).isCompliance()) {
                        policy.setCompliance(false);
                        return policy;
                    }
                }
            }
            policy.setCompliance(true);
        } catch (IOException e) {
            String msg = "Error occurred while parsing corrective policy bundle stream to " +
                         "monitor corrective policy.";
            Log.e(TAG, msg);
            throw new AndroidAgentException(msg, e);
        }
        return policy;
    }

    /**
     * Revoke currently enforced policy.
     *
     * @param operation - Operation object.
     */
    void revokePolicy(org.wso2.iot.agent.beans.Operation operation) throws AndroidAgentException {
        if (Constants.DEBUG_MODE_ENABLED) {
            Log.d(TAG, "revokePolicy started.");
        }
        CommonUtils.revokePolicy(context);
        operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
        resultBuilder.build(operation);
        if (Constants.DEBUG_MODE_ENABLED) {
            Log.d(TAG, "revokePolicy completed.");
        }
    }

    /**
     * Blacklisting apps.
     *
     * @param operation - Operation object.
     */
    public void blacklistApps(org.wso2.iot.agent.beans.Operation operation) throws AndroidAgentException {

    }

    public void appAlternateInstall(Operation operation, Context context) throws AndroidAgentException {
        if (CommonUtils.isDeviceOrProfileOwner(context)) {
            AlternateAppInstall appInstallPayload = AlternateAppInstaller.getAppInstallPayload(operation);
            if (appInstallPayload.getOperationErrorText() != null) { // This is to handle payload errors
                operation.setStatus(Constants.OPERATION_VALUE_ERROR);
                operation.setOperationResponse(appInstallPayload.getOperationErrorText());
                getResultBuilder().build(operation);
                return;
            } else if (AlternateAppInstaller
                    .isPackageAlreadyInQueue(context, appInstallPayload.getPackageName())) {
                AlternateAppInstall queuedPackage = AlternateAppInstaller
                        .getByPackageName(context, appInstallPayload.getPackageName());
                if (queuedPackage != null && queuedPackage.getId() != operation.getId()) {
                    // User triggered an operation for an package already in queue. We can consider
                    // this as an attempt to cancel exiting command and add a new one.
                    if ((Constants.AppState.QUEUED.equals(queuedPackage.getOperationState()))
                            || (fileDownloader != null && fileDownloader.getAppInstall().getId() == queuedPackage.getId())) {

                        Operation cancelOperation = new Operation();
                        cancelOperation.setId(queuedPackage.getId());
                        cancelOperation.setCode(Constants.Operation.APP_ALTERNATE_INSTALL);
                        cancelOperation.setOperationResponse("Cancelling the Queued or already running" +
                                " install for package " + queuedPackage.getPackageName());
                        cancelOperation.setStatus(Constants.Operation.OPERATION_VALUE_ERROR);
                        AlternateAppInstaller.removeByID(context,
                                String.valueOf(queuedPackage.getId()));
                        if (fileDownloader != null && fileDownloader.getAppInstall().getId() == queuedPackage.getId()) {
                            fileDownloader.cancel(true);
                        }
                        getResultBuilder().build(cancelOperation);
                        return;
                    }
                } else if (queuedPackage != null && queuedPackage.getId() == operation.getId()) {
                    // Ignoring any repeat operations
                    return;
                }
            }

            appInstallPayload.setProgress("Adding package: " + appInstallPayload.getPackageName());
            AlternateAppInstaller.putAlternateAppInstall(appInstallPayload, context);

            if (AlternateAppInstaller.getQueueSize(context) > 1) {
                operation.setOperationResponse("Waiting for other app installation");
            } else {
                triggerAlternateDownloader(appInstallPayload);
            }
            operation.setStatus(Constants.OPERATION_VALUE_PROGRESS);
            getResultBuilder().build(operation);
        } else {
            operation.setStatus(Constants.OPERATION_VALUE_ERROR);
            operation.setOperationResponse("Alternate installer does not support this enrolment.");
            getResultBuilder().build(operation);
        }
    }

    public void triggerAlternateDownloader(AlternateAppInstall appInstallPayload) {
        appInstallPayload.setOperationState(Constants.AppState.DOWNLOAD_STARTED);
        JSONObject progressMessageJson = new JSONObject();
        try {
            progressMessageJson.put("packageName", appInstallPayload.getPackageName());
            progressMessageJson.put("downloadUrl", appInstallPayload.getUrl());
        } catch (JSONException e) {
            String msg = "Error in parsing alternate app install payload.";
            Log.e(TAG, msg, e);
        }
        String progressMessage = progressMessageJson.toString();
        appInstallPayload.setProgress(progressMessage);
        AlternateAppInstaller.updateProgress(context, appInstallPayload);
        Preference.putInt(context, Constants.PreferenceFlag
                .APP_ALTERNATE_INSTALL_OPERATION, appInstallPayload.getId());
        if (appInstallPayload.getUrl().startsWith("/")) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                File file = new File(appInstallPayload.getUrl());
                AlternateAppInstaller.triggerAlternateAppInstall(appInstallPayload.getId(), file, appInstallPayload
                        .getPackageName(), context);
            }
        } else {
            fileDownloader = new FileDownloader(context, appInstallPayload, downloadTaskCallback -> {
            });
            fileDownloader.execute();
        }
    }

    public void installAppBundle(Operation operation) throws AndroidAgentException {
        try {
            if (operation.getCode().equals(Constants.Operation.INSTALL_APPLICATION) ||
                    Constants.Operation.UPDATE_APPLICATION.equals(operation.getCode())) {
                JSONObject appData = new JSONObject(operation.getPayLoad().toString());
                installApplication(appData, operation);
            } else if (operation.getCode().equals(Constants.Operation.INSTALL_APPLICATION_BUNDLE)) {
                JSONArray apps;
                apps = new JSONArray(operation.getPayLoad().toString());
                for (int i = 0; i < apps.length(); i++) {
                    JSONObject appObj = apps.getJSONObject(i);
                    installApplication(appObj, operation);
                }
            }
            if (Constants.DEBUG_MODE_ENABLED) {
                Log.d(TAG, "Application bundle installation triggered.");
            }

        } catch (JSONException e) {
            operation.setStatus(Constants.OPERATION_VALUE_ERROR);
            operation.setOperationResponse("Error in parsing APPLICATION payload.");
            getResultBuilder().build(operation);
            throw new AndroidAgentException("Invalid JSON format.", e);
        }
    }

    /**
     * apply properties (i.e: block uninstall) for a given package
     * @param properties
     * @param packageName
     * @throws JSONException
     */
    protected void applyProperties(JSONObject properties, String packageName) throws JSONException {
        if(properties.has(Constants.PreferenceFlag.IS_BLOCK_UNINSTALL)) {
            boolean isUninstallBlocked = properties.getBoolean(Constants.PreferenceFlag.IS_BLOCK_UNINSTALL);
            applyBlockUninstallPolicy(isUninstallBlocked, packageName);
        }
    }

    /**
     * set uninstall block policy for given package
     * @param isUninstallBlocked
     * @param packageName
     */
    protected void applyBlockUninstallPolicy(boolean isUninstallBlocked, String packageName) {
        DevicePolicyManager policyManager = (DevicePolicyManager) context.getSystemService(Context.DEVICE_POLICY_SERVICE);
        if (checkIfAppInstallableWAgent(policyManager)) {
            CommonUtils.setAppRemovableStatus(context, packageName, isUninstallBlocked);
        } else {
            Log.i(TAG, "Not enough permissions to set app removable policy");
        }
    }

    /**
     * revoke block uninstall from a given package
      * @param packageName
     */
    private void revokeBlockUninstallPolicy(String packageName) {
        DevicePolicyManager policyManager = (DevicePolicyManager) context.getSystemService(Context.DEVICE_POLICY_SERVICE);
        if (checkIfAppInstallableWAgent(policyManager)) {
            CommonUtils.setAppRemovableStatus(context, packageName, false);
        } else {
            Log.i(TAG, "Not enough permissions to revoke app removable policy");
        }
    }

    /**
     * check if agent has enough permission to install the app
     * @param policyManager
     * @return
     */
    private boolean checkIfAppInstallableWAgent(DevicePolicyManager policyManager) {
        return Constants.SYSTEM_APP_ENABLED || (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP &&
                (policyManager.isDeviceOwnerApp(Constants.AGENT_PACKAGE) ||
                        CommonUtils.hasPermission(context, android.Manifest.permission.INSTALL_PACKAGES)));
    }

    /**
     * Install an Application.:
     *
     * @param operation - Operation object.
     */
    protected abstract void installApplication(JSONObject appData, Operation operation) throws AndroidAgentException;

    /**
     * Uninstall application.
     *
     * @param operation - Operation object.
     */
    void uninstallApplication(Operation operation) throws AndroidAgentException {
        String packageName;
        String type;
        String schedule = null;
        if (Constants.DEBUG_MODE_ENABLED) {
            Log.d(TAG, "uninstallApplication started. Payload - " +
                    operation.getPayLoad().toString());
        }
        try {
            JSONObject appData = new JSONObject(operation.getPayLoad().toString());
            type = appData.getString(Constants.EXTRA_TYPE);
            operation.setStatus(Constants.OPERATION_VALUE_PROGRESS);
            getResultBuilder().build(operation);
            if (Constants.WEB_APP.equalsIgnoreCase(type) || Constants.WEB_CLIP.equalsIgnoreCase(type)) {
                String appUrl = appData.getString(Constants.EXTRA_URL);
                String name = appData.getString(Constants.INTENT_EXTRA_NAME);
                String operationType = Constants.OPERATION_UNINSTALL;
                JSONObject payload = new JSONObject();
                payload.put(Constants.INTENT_EXTRA_IDENTITY, appUrl);
                payload.put(Constants.INTENT_EXTRA_TITLE, name);
                payload.put(Constants.OPERATION_TYPE, operationType);
                operation.setPayLoad(payload.toString());
                manageWebClip(operation);
            } else {
                packageName = appData.getString(Constants.APP_IDENTIFIER);
                revokeBlockUninstallPolicy(packageName);
                if (appData.has(Constants.EXTRA_SCHEDULE)) {
                    schedule = appData.getString(Constants.EXTRA_SCHEDULE);
                    operation.setOperationResponse("Scheduling to execute at " + schedule);
                }
                operation.setStatus(Constants.OPERATION_VALUE_PROGRESS);
                getResultBuilder().build(operation);
                try {
                    getApplicationManager().uninstallApplication(packageName, operation, schedule);
                } catch (AndroidAgentException e) {
                    operation.setStatus(Constants.OPERATION_VALUE_ERROR);
                    operation.setOperationResponse(e.getMessage());
                    getResultBuilder().build(operation);
                }
            }

            if (Constants.DEBUG_MODE_ENABLED) {
                Log.d(TAG, "Application started to uninstall");
            }
        } catch (JSONException e) {
            operation.setStatus(Constants.OPERATION_VALUE_ERROR);
            operation.setOperationResponse("Error in parsing APPLICATION payload.");
            getResultBuilder().build(operation);
            throw new AndroidAgentException("Invalid JSON format.", e);
        }
    }

    /**
     * Remove account.
     *
     * @param operation - Operation object.
     */
    public void accountRemove(Operation operation) throws AndroidAgentException {
        if (Constants.DEBUG_MODE_ENABLED) {
            Log.d(TAG, "removeAccount started. Payload - " +operation.getPayLoad().toString());
        }
        JSONObject appData;
        AccountManager accountManager = (AccountManager) context.getSystemService(ACCOUNT_SERVICE);
        if (accountManager != null) {
            try {
                Boolean isRemoved;
                Bundle bundle;
                appData = new JSONObject(operation.getPayLoad().toString());
                Account accountForRemove = new Account(appData.getString(Constants.DEVICE_ACCOUNT_NAME),
                        appData.getString(Constants.DEVICE_ACCOUNT_TYPE));
                //check accountForRemove is available in a device account list
                Account[] accounts = accountManager.getAccounts();
                boolean hasAccount = false;
                for (Account account : accounts) {
                    if (account.equals(accountForRemove))
                    {
                        hasAccount = true;
                        break;
                    }
                }
                if (hasAccount) {
                    //check device in device owner or profile owner type
                    if (CommonUtils.isDeviceOrProfileOwner(context)) {
                        List<Account> accountsForRemove = new ArrayList<>();
                        accountsForRemove.add(accountForRemove);
                        isRemoved = CommonUtils.removeAccounts(context, accountsForRemove);
                        //check device removed account or not
                        if (isRemoved) {
                            operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
                            operation.setOperationResponse(appData.toString());
                        } else {
                            operation.setStatus(Constants.OPERATION_VALUE_ERROR);
                            operation.setOperationResponse("Error in removing account, not removed.");
                        }
                        resultBuilder.build(operation);
                        if (Constants.DEBUG_MODE_ENABLED) {
                            Log.d(TAG, "Status of removing account : " + operation.getStatus());
                        }
                    } else {
                        operation.setStatus(Constants.OPERATION_VALUE_ERROR);
                        operation.setOperationResponse("This device ownership type not supported for remove account.");
                        resultBuilder.build(operation);
                    }
                } else {
                    operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
                    operation.setOperationResponse("Account not found in device.");
                    resultBuilder.build(operation);
                }
            } catch (JSONException e) {
                operation.setStatus(Constants.OPERATION_VALUE_ERROR);
                operation.setOperationResponse("Error in processing result payload.");
                resultBuilder.build(operation);
                throw new AndroidAgentException("Invalid JSON format.", e);
            }
        }
    }

    /**
     * Reboot the device [System app required].
     *
     * @param operation - Operation object.
     */
    public void rebootDevice(org.wso2.iot.agent.beans.Operation operation) {
        boolean isRebootPossible = Constants.SYSTEM_APP_ENABLED
                || (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && (this instanceof OperationManagerDeviceOwner
                || this instanceof OperationManagerCOSU))
                || new RootChecker(context).isDeviceHasSupportForRoot();

        if (isRebootPossible) {
            int lastRebootOperationId = Preference.getInt(context, Constants.PreferenceFlag.SHARED_PREF_REBOOT_OP_ID);
            if (lastRebootOperationId == operation.getId()) {
                Log.i(TAG, "Ignoring duplicated reboot operation");
                return; //Ignoring duplicate reboot operation
            }
            operation.setStatus(Constants.OPERATION_VALUE_PROGRESS);
            resultBuilder.build(operation);
            Preference.putInt(context, Constants.PreferenceFlag.SHARED_PREF_REBOOT_OP_ID, operation.getId());
            Preference.putString(context, Constants.PreferenceFlag.SHARED_PREF_REBOOT_STATUS,
                    Constants.OPERATION_VALUE_PENDING);
            Preference.removePreference(context, Constants.PreferenceFlag.SHARED_PREF_REBOOT_RESULT);
            if (Constants.DEBUG_MODE_ENABLED) {
                Log.d(TAG, "Reboot initiated.");
            }
        } else {
            Log.e(TAG, resources.getString(R.string.toast_message_reboot_failed));
            operation.setStatus(Constants.OPERATION_VALUE_ERROR);
            operation.setOperationResponse(resources.getString(R.string.toast_message_reboot_failed));
            resultBuilder.build(operation);
        }
    }

    /**
     * Upgrading device firmware from the configured OTA server.
     *
     * @param operation - Operation object.
     */
    public void upgradeFirmware(org.wso2.iot.agent.beans.Operation operation) throws AndroidAgentException {
        JSONObject result = new JSONObject();
        Preference.putString(context, Constants.PreferenceFlag.PREF_KEY_SCHEDULE, operation.getPayLoad().toString());
        try {
            String status = Constants.PreferenceFlag.SHARED_PREF_DEFAULT_STATUS;
            result.put(Constants.OPERATION_STATUS, status);
            operation.setPayLoad(result.toString());
            operation.setStatus(Constants.OPERATION_VALUE_PROGRESS);
            resultBuilder.build(operation);
            if (Constants.DEBUG_MODE_ENABLED) {
                Log.d(TAG, "Firmware upgrade started.");
            }
        } catch (JSONException e) {
            operation.setStatus(Constants.OPERATION_VALUE_ERROR);
            operation.setOperationResponse("Error in processing result payload.");
            resultBuilder.build(operation);
            throw new AndroidAgentException("Invalid JSON format.", e);
        }
    }

    /**
     * Execute shell commands as the super user.
     *
     * @param operation - Operation object.
     */
    public void executeShellCommand(org.wso2.iot.agent.beans.Operation operation) throws AndroidAgentException {
        JSONObject result = new JSONObject();

        try {
            String status = Constants.PreferenceFlag.SHARED_PREF_DEFAULT_STATUS;
            result.put(Constants.OPERATION_STATUS, status);
            operation.setPayLoad(result.toString());
            operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
            resultBuilder.build(operation);
            if (Constants.DEBUG_MODE_ENABLED) {
                Log.d(TAG, "Shell command received.");
            }
        } catch (JSONException e) {
            operation.setStatus(Constants.OPERATION_VALUE_ERROR);
            operation.setOperationResponse("Error in processing result payload.");
            resultBuilder.build(operation);
            throw new AndroidAgentException("Invalid JSON format.", e);
        }
    }

    /**
     * This method returns the completed operations list.
     *
     * @return operation list
     */
    List<org.wso2.iot.agent.beans.Operation> getResultPayload() {
        return resultBuilder.getResultPayload();
    }

    /**
     * Lock the device.
     *
     * @param operation - Operation object.
     */
    void lockDevice(Operation operation) throws AndroidAgentException {
        operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
        resultBuilder.build(operation);
        JSONObject inputData;
        String message = null;
        boolean isHardLockEnabled = false;
        try {
            if (operation.getPayLoad() != null) {
                inputData = new JSONObject(operation.getPayLoad().toString());
                if (inputData.has(Constants.ADMIN_MESSAGE)) {
                    message = inputData.getString(Constants.ADMIN_MESSAGE);
                }
                isHardLockEnabled = inputData.getBoolean(Constants.IS_HARD_LOCK_ENABLED);
            }
        } catch (JSONException e) {
            operation.setStatus(Constants.OPERATION_VALUE_ERROR);
            operation.setOperationResponse("Error in parsing LOCK payload.");
            resultBuilder.build(operation);
            throw new AndroidAgentException("Invalid JSON format.", e);
        }
        if (message != null && message.equals(Constants.PreferenceFlag.AGENT_RESTART_FLAG)
                && (Constants.OWNERSHIP_COSU
                .equals(Preference.getString(context, Constants.PreferenceFlag.SHARED_PREF_REG_TYPE))
                || Constants.OWNERSHIP_FULLY_MANAGED
                .equals(Preference.getString(context, Constants.PreferenceFlag.SHARED_PREF_REG_TYPE)))) {
            operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
            operation.setOperationResponse("Agent restarted successfully");
            resultBuilder.build(operation);
            long delayMillis = 10000;
            Timer timer = new Timer();
            timer.schedule(new TimerTask() {
                @Override
                public void run() {
                    restartAgentApp();
                }
            }, delayMillis);
        } else {
            if (isHardLockEnabled && Constants.SYSTEM_APP_ENABLED) {
                if (message == null || message.isEmpty()) {
                    message = resources.getString(R.string.txt_lock_activity);
                }
                Preference.putBoolean(context, Constants.IS_LOCKED, true);
                Preference.putString(context, Constants.LOCK_MESSAGE, message);
                operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
                resultBuilder.build(operation);
                enableHardLock(message, operation);
            } else if (isHardLockEnabled) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.JELLY_BEAN_MR2) {
                    if (devicePolicyManager.isDeviceOwnerApp(cdmDeviceAdmin.getPackageName())) {
                        // Setting Agent App to Lock Task mode
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                            devicePolicyManager.setLockTaskPackages(cdmDeviceAdmin, new String[]{Constants.AGENT_PACKAGE});
                        }
                        Preference.upsertStringSet(context, Constants.PreferenceFlag.DEVICE_LOCK_SET,
                                Constants.Operation.DEVICE_LOCK);
                        Preference.putBoolean(context, Constants.POLICY_PASSWORD_IS_DEVICE_LOCKED, true);
                        Intent lockIntent = new Intent(context, LockActivity.class);
                        lockIntent.putExtra(Constants.ADMIN_MESSAGE,message);
                        lockIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                        context.startActivity(lockIntent);
                    }
                }
            } else {
                operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
                resultBuilder.build(operation);
                devicePolicyManager.lockNow();
                CommonUtils.displayNotification(context,
                        R.drawable.ic_lock_white_24dp,
                        context.getString(R.string.alert_message),
                        message,
                        null,
                        Constants.LOCATION_DISABLED,
                        Constants.DEVICE_LOCK_NOTIFICATION_ID);
            }
            if (Constants.DEBUG_MODE_ENABLED) {
                Log.d(TAG, "Device locked");
            }
        }
    }

    private void restartAgentApp() {
        Intent serviceIntent = new Intent(context, AgentForegroundService.class);
        context.stopService(serviceIntent);

        Intent mStartActivity = new Intent(context, SplashActivity.class);
        int mPendingIntentId = 123456;
        PendingIntent mPendingIntent = PendingIntent.getActivity(context, mPendingIntentId,    mStartActivity, PendingIntent.FLAG_CANCEL_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        AlarmManager mgr = (AlarmManager)context.getSystemService(Context.ALARM_SERVICE);
        mgr.set(AlarmManager.RTC, System.currentTimeMillis() + 5000, mPendingIntent);
        System.exit(0);
    }

    private void enableHardLock(String message, Operation operation) {
        String payload = "false";
        if (getApplicationManager().isPackageInstalled(Constants.SYSTEM_SERVICE_PACKAGE)) {
            operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
            CommonUtils.callSystemApp(getContext(), Constants.Operation.DEVICE_LOCK, payload, message);

        } else {
            operation.setStatus(Constants.OPERATION_VALUE_ERROR);
            operation.setOperationResponse("System service is not available.");
            Log.e(TAG, "System service is not available");
        }
        resultBuilder.build(operation);
    }

    /**
     * Unlock the device.
     *
     * @param operation - Operation object.
     */
    void unlockDevice(org.wso2.iot.agent.beans.Operation operation) {
        if (getApplicationManager().isPackageInstalled(Constants.SYSTEM_SERVICE_PACKAGE)) {
            boolean isLocked = Preference.getBoolean(context, Constants.IS_LOCKED);
            if (isLocked) {
                Preference.putBoolean(context, Constants.IS_LOCKED, false);
                CommonUtils.callSystemApp(getContext(), Constants.Operation.DEVICE_UNLOCK, null, null);
            }
            if (Constants.DEBUG_MODE_ENABLED) {
                Log.d(TAG, "Device unlocked");
            }
            operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
        } else {
            operation.setStatus(Constants.OPERATION_VALUE_ERROR);
            operation.setOperationResponse("System service is not available.");
            Log.e(TAG, "System service is not available");
        }
        resultBuilder.build(operation);
    }

    /**
     * Install google play applications.
     *
     * @param operation - Operation object.
     */
    void installGooglePlayApp(Operation operation) throws AndroidAgentException {
        String packageName;
        try {
            JSONObject appData = new JSONObject(operation.getPayLoad().toString());
            packageName = (String) appData.get(Constants.INTENT_EXTRA_PACKAGE);

        } catch (JSONException e) {
            operation.setStatus(Constants.OPERATION_VALUE_ERROR);
            operation.setOperationResponse("Error in parsing APPLICATION payload.");
            getResultBuilder().build(operation);
            throw new AndroidAgentException("Invalid JSON format.", e);
        }

        if (Constants.DEBUG_MODE_ENABLED) {
            Log.d(TAG, "Started installing GoogleApp");
        }

        operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
        getResultBuilder().build(operation);

        triggerGooglePlayApp(operation.getId(), packageName);
    }

    /**
     * Configure device VPN profile.
     *
     * @param operation - Operation object.
     */
    @Override
    public void configureVPN(org.wso2.iot.agent.beans.Operation operation) throws AndroidAgentException {
        JSONObject vpnData;
        String vpnType;
        try {
            vpnData = new JSONObject(operation.getPayLoad().toString());
            vpnType = vpnData.getString(Constants.VPN_TYPE_KEY);
            if (vpnType == null) {
                operation.setStatus(Constants.OPERATION_VALUE_ERROR);
                operation.setOperationResponse("VPN type is not specified");
                resultBuilder.build(operation);
                return;
            }
        } catch (JSONException e) {
            operation.setStatus(Constants.OPERATION_VALUE_ERROR);
            operation.setOperationResponse("Error in parsing VPN payload.");
            resultBuilder.build(operation);
            return;
        }

        if ("OpenVPN".equals(vpnType)) {
            if (!CommonUtils.isAppInstalled(context, Constants.OPENVPN_APP_ID)) {
                operation.setStatus(Constants.OPERATION_VALUE_ERROR);
                operation.setOperationResponse("OpenVPN application not found");
                resultBuilder.build(operation);
                return;
            }
            try {
                String config = vpnData.getString(Constants.OPENVPN_CONFIG_KEY);
                configureOpenVPN(config);
            } catch (JSONException e) {
                operation.setStatus(Constants.OPERATION_VALUE_ERROR);
                operation.setOperationResponse("Error in parsing VPN payload.");
                resultBuilder.build(operation);
                return;
            }
        } else {
            String message = "VPN type '" + vpnType + "' not available.";
            Log.e(TAG, message);
            operation.setStatus(Constants.OPERATION_VALUE_ERROR);
            operation.setOperationResponse(message);
            resultBuilder.build(operation);
            return;
        }
        operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
        resultBuilder.build(operation);
    }

    private void configureOpenVPN(String config) {
        Intent permissionIntent = new Intent(context, OpenVPNPermissionActivity.class);
        permissionIntent.putExtra(Constants.OPENVPN_CONFIG_KEY, config);
        permissionIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        context.startActivity(permissionIntent);
    }

    /**
     * Start activity to play video.
     *
     * @param operation - Video playback operation
     */
    void playVideo(Operation operation) {
        Gson gson = new Gson();
        if (Preference.hasPreferenceKey(context,
                Constants.PreferenceFlag.VIDEO_PLAY_OPERATION)) {
            Operation videoPlayOperation = gson.fromJson(Preference.getString(context,
                    Constants.PreferenceFlag.VIDEO_PLAY_OPERATION), Operation.class);
            if (Constants.OPERATION_VALUE_PROGRESS.equals(videoPlayOperation.getStatus())) {
                videoPlayOperation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
                videoPlayOperation.setOperationResponse("New video playback request received");
                resultBuilder.build(videoPlayOperation);
            }
        }
        String payload = operation.getPayLoad().toString();
        Intent intent = new Intent(context, VideoActivity.class);
        intent.putExtra(Constants.VIDEO_PLAYBACK_PAYLOAD, payload);
        intent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
        context.startActivity(intent);
        operation.setStatus(Constants.OPERATION_VALUE_PROGRESS);
        resultBuilder.build(operation);
        Preference.putString(context, Constants.PreferenceFlag.VIDEO_PLAY_OPERATION,
                gson.toJson(operation));
    }

    /**
     * Get device logcat.
     *
     * @param operation - Operation object.
     */
    void getLogcat(org.wso2.iot.agent.beans.Operation operation) {
        String logLevel = Constants.LogPublisher.LOG_LEVEL;
        if (Constants.SYSTEM_APP_ENABLED) {
            try {
                JSONObject commandObj = new JSONObject();
                commandObj.put("operation_id", operation.getId());
                commandObj.put("log_level", logLevel);
                CommonUtils.callSystemApp(context, Constants.Operation.LOGCAT, commandObj.toString(),
                        null);
                operation.setStatus(Constants.OPERATION_VALUE_PROGRESS);
            } catch (JSONException e) {
                Log.e(TAG, "Error occurred. " + e.getMessage());
                operation.setOperationResponse(e.getMessage());
                operation.setStatus(Constants.OPERATION_VALUE_ERROR);
                resultBuilder.build(operation);
            }
        } else {
            RuntimeInfo info = new RuntimeInfo(context);
            try {
                operation.setOperationResponse(getOperationResponseFromLogcat(context, info.getLogCat(logLevel)));
                operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
            } catch (IOException e) {
                operation.setOperationResponse("Unable to get logs. " + e.getMessage());
                operation.setStatus(Constants.OPERATION_VALUE_ERROR);
            }
            resultBuilder.build(operation);
        }
    }

    public static String getOperationResponseFromLogcat(Context context, String logcat) throws IOException {
        File logcatFile = new File(logcat);
        if (logcatFile.exists() && logcatFile.canRead()) {
            EventPayload eventPayload = new EventPayload();
            eventPayload.setPayload(logcat);
            eventPayload.setType("LOGCAT");
            eventPayload.setDeviceIdentifier(CommonUtils.getDeviceId(context));

            StringBuilder logcatStringBuilder = new StringBuilder();
            int index = 0;
            String line;
            ReversedLinesFileReader reversedLinesFileReader = new ReversedLinesFileReader(logcatFile, Charset.forName("US-ASCII"));
            while ((line = reversedLinesFileReader.readLine()) != null) {
                //OPERATION_RESPONSE filed in the DM_DEVICE_OPERATION_RESPONSE is declared as a blob and hence can only hold 64Kb.
                //So we don't want to throw exceptions in the server. Limiting the response in here to limit the server traffic also.
                if (logcatStringBuilder.length() < Character.MAX_VALUE - 8192) { //Keeping 8kB for rest of the response payload.
                    logcatStringBuilder.insert(0, "\n" + line);
                }
                if (++index >= Constants.LogPublisher.NUMBER_OF_LOG_LINES) {
                    break;
                }
            }
            LogPublisherFactory publisher = new LogPublisherFactory(context);
            if (publisher.getLogPublisher() != null) {
                eventPayload.setPayload(FileUtils.readTextFile(logcatFile, 0, null));
                publisher.getLogPublisher().publish(eventPayload);
                if (Constants.DEBUG_MODE_ENABLED) {
                    Log.d(TAG, "Logcat published size: " + eventPayload.getPayload().length());
                }
            }
            eventPayload.setPayload(logcatStringBuilder.toString());
            Gson logcatResponse = new Gson();
            if (!logcatFile.delete()) {
                Log.w(TAG, "Logcat not deleted");
            }
            if (Constants.DEBUG_MODE_ENABLED) {
                Log.d(TAG, "Logcat payload size: " + eventPayload.getPayload().length());
            }
            return logcatResponse.toJson(eventPayload);
        } else {
            throw new IOException("Unable to find or read log file.");
        }
    }

    @Override
    public void passOperationToSystemApp(Operation operation) {
        if (getApplicationManager().isPackageInstalled(Constants.SYSTEM_SERVICE_PACKAGE)) {
            CommonUtils.callSystemApp(getContext(), operation.getCode(),
                    Boolean.toString(operation.isEnabled()), null);
        } else {
            if (operation.isEnabled()) {
                Log.e(TAG, "Invalid operation code received");
            }
        }
    }

    /**
     * Display notification.
     *
     * @param operation - Operation object.
     */
    public void displayNotification(org.wso2.iot.agent.beans.Operation operation) throws AndroidAgentException {
        try {
            operation.setStatus(Constants.OPERATION_VALUE_PROGRESS);
            operation.setOperationResponse(notificationService.buildResponse(Notification.Status.RECEIVED));
            getResultBuilder().build(operation);
            JSONObject inputData = new JSONObject(operation.getPayLoad().toString());
            String messageTitle = inputData.getString(Constants.INTENT_EXTRA_MESSAGE_TITLE);
            String messageText = inputData.getString(Constants.INTENT_EXTRA_MESSAGE_TEXT);

            if (messageTitle != null && !messageTitle.isEmpty() &&
                    messageText != null && !messageText.isEmpty()) {
                //adding notification to the db
                notificationService.addNotification(operation.getId(), messageTitle, messageText, Notification.Status.RECEIVED);
                notificationService.showNotification(operation.getId(), messageTitle, messageText);
            } else {
                operation.setStatus(Constants.OPERATION_VALUE_ERROR);
                String errorMessage = "Message title/text is empty. Please retry with valid inputs";
                JSONObject errorResult = new JSONObject();
                errorResult.put(STATUS, errorMessage);
                operation.setOperationResponse(errorMessage);
                getResultBuilder().build(operation);
                Log.e(TAG, errorMessage);
            }
            if (Constants.DEBUG_MODE_ENABLED) {
                Log.d(TAG, "Notification received");
            }
        } catch (JSONException | NullPointerException e) {
            operation.setStatus(Constants.OPERATION_VALUE_ERROR);
            operation.setOperationResponse("Error in parsing NOTIFICATION payload.");
            getResultBuilder().build(operation);
            throw new AndroidAgentException("Invalid JSON format.", e);
        }
    }

    public void displayUsername(org.wso2.iot.agent.beans.Operation operation) throws
            AndroidAgentException {
        try {
            String notificationTitle = Constants.CHANGED_DEVICE_NAME;
            String notificationText = Constants.NEW_DEVICE_NAME + operation.getPayLoad();

            if (operation.getPayLoad() != null && !((String)operation.getPayLoad()).isEmpty()) {
                Preference.putString(context, Constants.PreferenceFlag.SHARED_PREF_CHANGED_DEVICE_NAME,
                        (String) operation.getPayLoad());
                //adding notification to the db
                notificationService.addNotification(operation.getId(), notificationTitle,
                        notificationText, Notification.Status.RECEIVED);
                notificationService.showNotification(operation.getId(), notificationTitle,
                        notificationText);
                operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
                operation.setPayLoad(null);
                getResultBuilder().build(operation);
            } else {
                operation.setStatus(Constants.OPERATION_VALUE_ERROR);
                String errorMessage = "Username is empty. Please retry with valid inputs";
                JSONObject errorResult = new JSONObject();
                errorResult.put(STATUS, errorMessage);
                operation.setOperationResponse(errorMessage);
                getResultBuilder().build(operation);
                Log.e(TAG, errorMessage);
            }
            if (Constants.DEBUG_MODE_ENABLED) {
                Log.d(TAG, "Notification received");
            }
        } catch (JSONException e) {
            operation.setStatus(Constants.OPERATION_VALUE_ERROR);
            operation.setOperationResponse("Error in parsing NOTIFICATION payload.");
            getResultBuilder().build(operation);
            throw new AndroidAgentException("Invalid JSON format.", e);
        }
    }

    /**
     * Display Messages.
     *
     * @param operation - Operation object.
     */
    public void displayMessage(final Operation operation) throws AndroidAgentException {

        try {
            JSONObject messageData = new JSONObject(operation.getPayLoad().toString());

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                if (!messageData.isNull("lockScreenMessage")) {
                    if (devicePolicyManager.isDeviceOwnerApp(cdmDeviceAdmin.getPackageName())) {
                        devicePolicyManager.setDeviceOwnerLockScreenInfo(cdmDeviceAdmin,
                                    messageData.getString("lockScreenMessage"));
                    } else {
                        Log.e(TAG, "Unable to set the lock screen message." +
                                   "Because device owner is not enabled.");
                    }
                }
                if (!messageData.isNull("settingAppSupportMessage")) {
                    devicePolicyManager.setLongSupportMessage(cdmDeviceAdmin,
                                    messageData.getString("settingAppSupportMessage"));

                }
                if (!messageData.isNull("disabledSettingSupportMessage")) {
                    devicePolicyManager.setShortSupportMessage(cdmDeviceAdmin,
                                    messageData.getString("disabledSettingSupportMessage"));
                }
            } else {
                String msg = "Not supported in API " + Build.VERSION.SDK_INT +
                             "for display message policy";
                Log.e(TAG, msg);
                operation.setStatus(Constants.OPERATION_VALUE_ERROR);
                operation.setOperationResponse(msg);
                resultBuilder.build(operation);
            }
        } catch (JSONException e) {
            String msg = "Error in parsing display message configuration payload.";
            Log.e(TAG, msg, e);
            operation.setStatus(Constants.OPERATION_VALUE_ERROR);
            operation.setOperationResponse(msg);
            resultBuilder.build(operation);
            throw new AndroidAgentException(msg, e);
        }

        if (Constants.DEBUG_MODE_ENABLED) {
            Log.d(TAG, "displayMessage executed.");
        }
    }

    /**
     * Connect to remote session
     *
     * @param operation Operation received to start session
     * @throws AndroidAgentException Throws when error occur while connecting to session
     */
    void connectToRemoteSession(org.wso2.iot.agent.beans.Operation operation) throws AndroidAgentException {
        try {
            operation.setStatus(Constants.OPERATION_VALUE_PROGRESS);
            if (operation.getPayLoad() != null) {
                JSONObject payload = new JSONObject(operation.getPayLoad().toString());
                Object serverUrl = payload.get("serverUrl");
                Object uuidToValidateDevice = payload.get("uuidToValidateDevice");
                if (serverUrl != null) {
                    if (uuidToValidateDevice != null) {
                        // Initialize web socket session
                        WebSocketSessionHandler.getInstance(context).initializeSession(serverUrl.toString(),
                                operation.getId(), uuidToValidateDevice.toString());
                        operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
                    } else {
                        operation.setStatus(Constants.OPERATION_VALUE_ERROR);
                        operation.setOperationResponse("UUID cannot be found in the operation " +
                                "payload");
                    }
                } else {
                    operation.setStatus(Constants.OPERATION_VALUE_ERROR);
                    operation.setOperationResponse("Server url cannot be found");
                }
            } else {
                operation.setStatus(Constants.OPERATION_VALUE_ERROR);
                operation.setOperationResponse("Request operation payload cannot be found");
            }
            getResultBuilder().build(operation);
        } catch (Exception e) {
            operation.setOperationResponse("Error connecting to web socket session.");
            getResultBuilder().build(operation);
            throw new AndroidAgentException("Connection Error.", e);
        }
    }

    /**
     * Process shell command
     *
     * @param operation - Device Operation
     */
    public void processRemoteShell(org.wso2.iot.agent.beans.Operation operation) {
        new RemoteShellExecutor().executeCommand(context, operation);
    }

    /**
     * Manage screen sharing operations
     *
     * @param operation - Device Operation
     * @throws JSONException - Throws when error occurs while parsing the payload
     */
    @RequiresApi(api = Build.VERSION_CODES.LOLLIPOP)
    public void screenCapture(Operation operation) throws
            JSONException {
        String action;
        int maxHeight = Constants.DEFAULT_SCREEN_CAPTURE_IMAGE_HEIGHT;
        int maxWidth = Constants.DEFAULT_SCREEN_CAPTURE_IMAGE_WIDTH;
        if (operation.getPayLoad() != null) {
            JSONObject inputData = new JSONObject(operation.getPayLoad().toString());
            if (inputData.get("action") != null) {
                action = inputData.get("action").toString();
                switch (action) {
                    case "start":
                        try {
                            // Read screen height and weight from payload
                            if (inputData.get("height") != null) {
                                maxHeight = Integer.parseInt(inputData.get("height").toString());
                            }
                            if (inputData.get("width") != null) {
                                maxWidth = Integer.parseInt(inputData.get("width").toString());
                            }
                        } catch (NumberFormatException e) {
                            Log.e(TAG, "Cannot parse the screen capture height and width");
                        }
                        // We need to unlock device to start the screen sharing
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT_WATCH && !powerManager.isInteractive()) {
                            PowerManager.WakeLock tempWakeLock = powerManager.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK
                                    | PowerManager.ACQUIRE_CAUSES_WAKEUP, Constants.AGENT_PACKAGE + ":ScreenLock");
                            tempWakeLock.acquire(1000);
                            tempWakeLock.release();
                        }
                        if (Constants.REQUIRE_CONSENT_FOR_SCREEN_SHARE) {
                            Intent intent = new Intent(context, ScreenShareActivity.class)
                                    .putExtra(Constants.MAX_WIDTH, maxWidth)
                                    .putExtra(Constants.MAX_HEIGHT, maxHeight);
                            intent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP |
                                    Intent.FLAG_ACTIVITY_NEW_TASK);
                            context.startActivity(intent);
                        } else {
                            Intent i = new Intent(context, ScreenSharingService.class)
                                    .putExtra(ScreenSharingService.EXTRA_RESULT_CODE, -1)
                                    .putExtra(Constants.MAX_WIDTH, maxWidth)
                                    .putExtra(Constants.MAX_HEIGHT, maxHeight);
                            context.startService(i);
                        }
                        if (Constants.DEBUG_MODE_ENABLED) {
                            Log.d(TAG, "Screen capture is activated on the device");
                        }
                        break;
                    case "stop":
                        context.stopService(new Intent(context, ScreenSharingService.class));
                        break;
                    default:
                        Log.e(TAG, "Screen capture operation does not support action : " + action);
                        break;
                }
            } else {
                Log.e(TAG, "Screen capture operation does not have action value in the payload");
            }
        } else {
            Log.e(TAG, "Message payload does not contain screen capture inputs");
        }
    }

    /**
     * Process input inject operation
     *
     * @param operation - Device Operation
     * @throws TransportHandlerException - Throws when session connection has an error
     */
    @RequiresApi(api = Build.VERSION_CODES.LOLLIPOP)
    public void processInputInject(Operation operation) throws TransportHandlerException {
        if (ScreenSharingService.isScreenShared) {
            if (operation.getPayLoad() != null) {
                try {
                    JSONObject keyCodeInputs = new JSONObject(operation.getPayLoad().toString());
                    if (!keyCodeInputs.isNull("actionKeyboard") &&
                        keyCodeInputs.getBoolean("actionKeyboard")) {
                        String packageLocal = getContext().getPackageName();
                        InputMethodManager inputMethodManager = (InputMethodManager)
                                context.getSystemService(INPUT_METHOD_SERVICE);
                        List<InputMethodInfo> list = inputMethodManager.getEnabledInputMethodList();
                        Intent intent;

                        for (InputMethodInfo inputMethod : list) {
                            String packageName = inputMethod.getPackageName();
                            if (packageName.equals(packageLocal)) {
                                Preference.putBoolean(context,
                                                      Constants.SCREEN_SHARE_KEYBOARD_ENABLE,
                                                      false);
                            } else {
                                Preference.putBoolean(context,
                                                      Constants.SCREEN_SHARE_KEYBOARD_ENABLE,
                                                      true);
                            }
                        }
                        if (Preference.getBoolean(context, Constants.SCREEN_SHARE_KEYBOARD_ENABLE)) {
                            if (!Constants.OWNERSHIP_COSU.equals(Preference.
                                    getString(context,
                                              Constants.PreferenceFlag.SHARED_PREF_REG_TYPE))) {
                                intent = new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS);
                            } else {
                                intent = new Intent(context, KioskActivity.class);
                            }
                            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                            context.startActivity(intent);
                        }
                    }
                    if (!keyCodeInputs.isNull("keyCode")) {
                        int primaryCode = keyCodeInputs.getInt("keyCode");
                        int[] keyCodes = new int[]{primaryCode};

                        InputMethodEditor keyboardIME = new InputMethodEditor();
                        keyboardIME.onKey(primaryCode, keyCodes);
                    }
                } catch (JSONException e) {
                    String msg = "Error in parsing payload.";
                    Log.e(TAG, msg, e);
                    throw new TransportHandlerException(msg, e);
                }

                if (CommonUtils.hasPermission(context, Manifest.permission.INJECT_EVENTS)) {
                    injectInput(operation.getPayLoad().toString(), true);
                } else if (Constants.SYSTEM_APP_ENABLED) {
                    CommonUtils.callSystemApp(context, Constants.Operation.REMOTE_INPUT, operation.getPayLoad().toString(),
                            null);
                } else {
                    injectInput(operation.getPayLoad().toString(), false);
                }
                return;
            }

        }
        operation.setStatus("ERROR");
        operation.setOperationResponse("Remote Input does not support");
        WebSocketSessionHandler.getInstance(context).sendMessage(operation);
    }

    /**
     * Trigger global operations
     */
    public void globalBack(){
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            gestureDispatchService.getInstance().globalBack();
        }
    }

    public void globalHome(){
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            gestureDispatchService.getInstance().globalHome();
        }
    }

    public void globalRecent(){
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            gestureDispatchService.getInstance().globalRecent();
        }
    }

    /**
     * Inject input to device
     */
    private void injectInput(String command, boolean hasPermission) {
        float x, y;
        int duration = -1, motionAction = -1;
        String action = null;
        try {
            JSONObject inputData = new JSONObject(command);
            if (!inputData.has("x") || !inputData.has("y")) {
                Log.e(TAG, "Error due to not providing value for X or Y");
                return;
            }

            WindowManager wmgr = (WindowManager) context.getSystemService(WINDOW_SERVICE);
            int Measuredwidth = 0;
            int Measuredheight = 0;
            final Display display1 = wmgr.getDefaultDisplay();
            Point outPoint = new Point();
            if (Build.VERSION.SDK_INT >= 19) {
                // include navigation bar
                display1.getRealSize(outPoint);
            } else {
                // exclude navigation bar
                display1.getSize(outPoint);
            }
            if (outPoint.y > outPoint.x) {
                Measuredheight = outPoint.y;
                Measuredwidth = outPoint.x;
            } else {
                Measuredheight = outPoint.x;
                Measuredwidth = outPoint.y;
            }
            int width;
            int height;
            if (context.getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE) {
                width = Measuredheight;
                height = Measuredwidth;
            } else {
                width = Measuredwidth;
                height = Measuredheight;
            }

            x = (width * Float.parseFloat(inputData.get("x").toString()));
            y = (height * Float.parseFloat(inputData.get("y").toString()));

            if (inputData.has("duration")) {
                duration = Integer.parseInt(inputData.get("duration").toString());
            }
            if (inputData.has("action")) {
                action = inputData.get("action").toString();
            }
            if (hasPermission) {
                if (action != null) {
                    switch (action) {
                        case "move":
                            motionAction = MotionEvent.ACTION_MOVE;
                            break;
                        case "up":
                            motionAction = MotionEvent.ACTION_UP;
                            break;
                        case "down":
                            motionAction = MotionEvent.ACTION_DOWN;
                            break;
                        case "cancel":
                            motionAction = MotionEvent.ACTION_CANCEL;
                            break;
                        default:
                            Log.w(TAG, "Input manager does not support action: " + action);
                            break;
                    }
                    if (motionAction != -1) {
                        InputEventHandler.getInstance(context).injectTouchEvent(x, y, motionAction, duration);
                    }

                }
            } else {
                if (action != null) {
                    switch (action) {
                        case "move":
                        case "cancel":
                            break;
                        case "up":
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                                GestureDispatchService.swipe(xPrev, yPrev, x, y, duration);
                            }
                            break;
                        case "down":
                            xPrev = x;
                            yPrev = y;
                            break;
                        default:
                            Log.w(TAG, "Input manager does not support action: " + action);
                            break;
                    }
                }
            }
        } catch (JSONException e) {
            Log.e(TAG, "Unable to parse command string", e);
        } catch (NumberFormatException e) {
            Log.e(TAG, "Unable to parse coordinated", e);
        } catch (Exception e) {
            Log.e(TAG, "Unable to inject the event", e);
        }
    }

    /**
     * Checks camera policy on the device (camera enabled/disabled).
     *
     * @param operation - Operation object.
     * @return policy - ComplianceFeature object.
     */
    public ComplianceFeature checkCameraPolicy(Operation operation, ComplianceFeature policy) {
        boolean cameraStatus = getDevicePolicyManager().getCameraDisabled(getCdmDeviceAdmin());

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q  || CommonUtils.isDeviceOrProfileOwner(context)) {
            if ((operation.isEnabled() && !cameraStatus) || (!operation.isEnabled() && cameraStatus)) {
                policy.setCompliance(true);
            } else {
                policy.setCompliance(false);
            }
        } else {
            policy.setCompliance(true); // Policy is not possible to enforce
        }

        return policy;
    }

    /**
     * Checks Wifi SSID policy on the device (SSID Allowlist/Blocklist).
     *
     * @param operation - Operation object.
     * @return policy - ComplianceFeature object.
     */
    public ComplianceFeature checkWifiRestrictionsPolicy(Operation operation, ComplianceFeature policy) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && devicePolicyManager.isDeviceOwnerApp(Constants.AGENT_PACKAGE)) {
            WifiSsidPolicy currentPolicy = devicePolicyManager.getWifiSsidPolicy();
            if (currentPolicy != null) {
                Integer policyType = currentPolicy.getPolicyType();
                Set<WifiSsid> ssids = currentPolicy.getSsids();
                if (policyType != null && !ssids.isEmpty()) {
                    policy.setCompliance(true);
                } else {
                    policy.setCompliance(false);
                }
            } else {
                policy.setCompliance(false);
            }
        } else {
            policy.setCompliance(true);
            Log.w(TAG, "Operation " + operation.getCode() + " not supported for lower SDK versions.");
        }
        return policy;
    }

    /**
     * Checks backup policy on the device (backup enabled/disabled).
     *
     * @param operation - Operation object.
     * @return policy - ComplianceFeature object.
     */
    public ComplianceFeature checkBackupPolicy(Operation operation, ComplianceFeature policy) {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O
                && devicePolicyManager.isDeviceOwnerApp(Constants.AGENT_PACKAGE)) {
            boolean backupStatus = getDevicePolicyManager().isBackupServiceEnabled(getCdmDeviceAdmin());
            if (((!backupStatus && !operation.isEnabled()) || (backupStatus && operation.isEnabled()))) {
                policy.setCompliance(true);
            } else {
                policy.setCompliance(false);
            }
        } else {
            policy.setCompliance(true);
            Log.w(TAG, "Operation " + operation.getCode() + " not supported for lower SDK versions.");
        }
        return policy;
    }

    /**
     * Checks install app policy on the device (Particular app in the policy should be installed).
     *
     * @param operation - Operation object.
     * @return policy - ComplianceFeature object.
     */
    public ComplianceFeature checkInstallAppPolicy(Operation operation, ComplianceFeature policy) throws AndroidAgentException {
        String appIdentifier = null;
        String name = null;

        try {
            JSONObject appData = new JSONObject(operation.getPayLoad().toString());

            if (!appData.isNull(Constants.APP_IDENTIFIER)) {
                appIdentifier = appData.getString(Constants.APP_IDENTIFIER);
            }

            if (!appData.isNull(Constants.APP_IDENTIFIER)) {
                name = appData.getString(Constants.INTENT_EXTRA_NAME);
            }

            if (CommonUtils.isAppInstalled(context, appIdentifier)) {
                policy.setCompliance(true);
            } else {
                policy.setCompliance(false);
                policy.setMessage(getContextResources().getString(R.string.error_app_install_policy) + name);
            }

        } catch (JSONException e) {
            policy.setCompliance(false);
            throw new AndroidAgentException("Invalid JSON format.", e);
        }
        return policy;
    }

    /**
     * Checks uninstall app policy on the device (Particular app in the policy should be removed).
     *
     * @param operation - Operation object.
     * @return policy - ComplianceFeature object.
     */
    public ComplianceFeature checkUninstallAppPolicy(Operation operation, ComplianceFeature policy)
            throws AndroidAgentException {
        String appIdentifier = null;
        String name = null;

        try {
            JSONObject appData = new JSONObject(operation.getPayLoad().toString());

            if (!appData.isNull(Constants.APP_IDENTIFIER)) {
                appIdentifier = appData.getString(Constants.APP_IDENTIFIER);
            }

            if (!appData.isNull(Constants.APP_IDENTIFIER)) {
                name = appData.getString(Constants.INTENT_EXTRA_NAME);
            }

            if (!CommonUtils.isAppInstalled(context, appIdentifier)) {
                policy.setCompliance(true);
            } else {
                policy.setCompliance(false);
                policy.setMessage(getContextResources().getString(R.string.error_app_uninstall_policy) + name);
            }

        } catch (JSONException e) {
            policy.setCompliance(false);
            throw new AndroidAgentException("Invalid JSON format.", e);
        }
        return policy;
    }

    public ComplianceFeature checkEnrollmentAppInstallPolicy(Operation operation, ComplianceFeature policy) {
        boolean compliance = true;
        List<String> appNames = new ArrayList<>();
        JsonElement appListElement = JsonParser.parseString(operation.getPayLoad().toString());
        JsonArray appListArray = appListElement.getAsJsonObject()
                .get(Constants.EnrollmentApplicationInstallPolicy.CODE).getAsJsonArray();
        for (JsonElement appElement : appListArray) {
            if (appElement != null && !appElement.isJsonNull()) {
                String packageName = appElement.getAsJsonObject()
                        .get(Constants.EnrollmentApplicationInstallPolicy.PACKAGE_NAME).getAsString();
                if (!CommonUtils.isAppInstalled(context, packageName)
                        && !CommonUtils.isHiddenApplication(context, packageName)) {
                    appNames.add(appElement.getAsJsonObject()
                            .get(Constants.EnrollmentApplicationInstallPolicy.APP_NAME).getAsString());
                    compliance = false;
                }
            }
        }
        if (compliance) {
            policy.setCompliance(true);
        } else {
            policy.setCompliance(false);
            policy.setMessage(getContextResources().getString(R.string.error_app_install_policy) +
                    appNames.toString());
        }
        return policy;
    }

    /**
     * Checks device encrypt policy on the device (Device external storage encryption).
     *
     * @param operation - Operation object.
     * @return policy - ComplianceFeature object.
     */
    public ComplianceFeature checkEncryptPolicy(Operation operation, ComplianceFeature policy) {
        boolean encryptStatus = (getDevicePolicyManager().getStorageEncryptionStatus() != DevicePolicyManager.
                ENCRYPTION_STATUS_UNSUPPORTED && getDevicePolicyManager().
                getStorageEncryptionStatus() != DevicePolicyManager.ENCRYPTION_STATUS_INACTIVE);

        if ((operation.isEnabled() && encryptStatus) || (!operation.isEnabled() && !encryptStatus)) {
            policy.setCompliance(true);
        } else {
            policy.setCompliance(false);
            policy.setMessage(getContextResources().getString(R.string.error_encrypt_policy));
        }

        return policy;
    }

    /**
     * Checks screen lock password policy on the device.
     *
     * @return policy - ComplianceFeature object.
     */
    public ComplianceFeature checkPasswordPolicy(ComplianceFeature policy) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q  || CommonUtils.isDeviceOrProfileOwner(context)) {
            boolean isParentProfileCompliant = true;
            // If the device has a parent profile
            if (getParentDevicePolicyManager() != null) {
                if (!getParentDevicePolicyManager().isActivePasswordSufficient()) {
                    isParentProfileCompliant = false;
                }
            }

            // Child profile(work profile) or current profile
            if (getDevicePolicyManager().isActivePasswordSufficient()) {
                policy.setCompliance(true);
            } else {
                policy.setCompliance(false);
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                KeyguardManager keyguardManager = (KeyguardManager) context
                        .getSystemService(Context.KEYGUARD_SERVICE);
                if (!keyguardManager.isDeviceSecure()) {
                    policy.setCompliance(false);
                }
            }

            if (!isParentProfileCompliant) {
                policy.setCompliance(false);
            }
        } else {
            policy.setCompliance(true);
        }

        return policy;
    }

    /**
     * Checks Wifi policy on the device (Particular wifi configuration in the policy should be enforced).
     *
     * @param operation - Operation object.
     * @return policy - ComplianceFeature object.
     */
    public ComplianceFeature checkWifiPolicy(Operation operation, ComplianceFeature policy) throws AndroidAgentException {
        String ssid = null;
        try {
            JSONObject wifiData = new JSONObject(operation.getPayLoad().toString());
            if (!wifiData.isNull(Constants.INTENT_EXTRA_SSID)) {
                ssid = (String) wifiData.get(Constants.INTENT_EXTRA_SSID);
            }

            WiFiConfig config = new WiFiConfig(getContext().getApplicationContext());
            if (config.findWifiConfigurationBySsid(ssid)) {
                policy.setCompliance(true);
            } else {
                policy.setCompliance(false);
                policy.setMessage(getContextResources().getString(R.string.error_wifi_policy));
            }
        } catch (JSONException e) {
            throw new AndroidAgentException("Invalid JSON format.", e);
        }
        return policy;
    }

    /**
     * Checks APN policy on the device
     *
     * @param policy policy
     * @return ComplianceFeature object.
     */
    public ComplianceFeature checkAPNPolicy(ComplianceFeature policy) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            int apnId = Preference.getInt(context,
                    Constants.PreferenceFlag.APN_ID_NUMBER);
            Log.i(TAG, "apn id number" + apnId);
            if (findAPNByID(apnId)) {
                policy.setCompliance(true);
            } else {
                policy.setCompliance(false);
            }
        }
        return policy;
    }

    /**
     * to retrieve the active apn id number
     *
     * @param apnId apn id number from the shared preference
     * @return availability of the given APN
     */
    private boolean findAPNByID(int apnId) {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
            if (devicePolicyManager.isDeviceOwnerApp(cdmDeviceAdmin.getPackageName())) {
                List<ApnSetting> apnList = devicePolicyManager.getOverrideApns(cdmDeviceAdmin);
                for (ApnSetting apnSetting : apnList) {
                    if (apnId == apnSetting.getId()) {
                        return true;
                    }
                }
            } else {
                Log.i(TAG, "Need the Device Owner permissions");
            }
        } else {
            Log.i(TAG, "APN policy is supported Android 9 upwards only");
        }
        return false;
    }

    /**
     * Checks display message policy on the device.
     *
     * @param operation - Operation object.
     * @return policy - ComplianceFeature object.
     */
    public ComplianceFeature checkDisplayMessagePolicy(Operation operation,
                                                       ComplianceFeature policy)
            throws AndroidAgentException {

        try {
            JSONObject messageData = new JSONObject(operation.getPayLoad().toString());

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                if (!messageData.isNull("lockScreenMessage")) {
                    if (devicePolicyManager.isDeviceOwnerApp(cdmDeviceAdmin.getPackageName())) {
                        String lockScreenMessage = messageData.getString("lockScreenMessage");
                        CharSequence deviceOwnerLockScreenInfo = devicePolicyManager.
                                getDeviceOwnerLockScreenInfo();
                        if (lockScreenMessage.equals(deviceOwnerLockScreenInfo)) {
                            policy.setCompliance(true);
                        } else {
                            policy.setCompliance(false);
                        }
                    } else {
                        Log.e(TAG, "The lock screen message didn't applied. "
                                   + "Device policy manager does not have Device Owner.");
                    }
                }
                if (!messageData.isNull("settingAppSupportMessage")) {
                    String settingAppSupportMessage = messageData.
                                getString("settingAppSupportMessage");
                    CharSequence longSupportMessage = devicePolicyManager.
                                getLongSupportMessage(cdmDeviceAdmin);
                    if (settingAppSupportMessage.equals(longSupportMessage)) {
                        policy.setCompliance(true);
                    } else {
                        policy.setCompliance(false);
                    }
                }
                if (!messageData.isNull("disabledSettingSupportMessage")) {
                    String disabledSettingSupportMessage = messageData.
                                getString("disabledSettingSupportMessage");
                    CharSequence shortSupportMessage = devicePolicyManager.
                                getShortSupportMessage(cdmDeviceAdmin);
                    if (disabledSettingSupportMessage.equals(shortSupportMessage)) {
                        policy.setCompliance(true);
                    } else {
                        policy.setCompliance(false);
                    }
                }
            } else {
                String msg = "Not supported in API " + Build.VERSION.SDK_INT +
                             "for display message policy";
                Log.e(TAG, msg);
                operation.setStatus(Constants.OPERATION_VALUE_ERROR);
                operation.setOperationResponse(msg);
                resultBuilder.build(operation);
            }
        } catch (JSONException e) {
            String msg = "Error in parsing display message configuration payload.";
            Log.e(TAG, msg, e);
            operation.setStatus(Constants.OPERATION_VALUE_ERROR);
            operation.setOperationResponse(msg);
            resultBuilder.build(operation);
            throw new AndroidAgentException(msg, e);
        }
        return policy;
    }

    /**
     * Apply device theme wallpaper policy.
     *
     * @param operation - Operation object.
     */
    public void setDeviceThemeWallpaper(final Operation operation) {
        try {
            JSONObject themeData = new JSONObject(operation.getPayLoad().toString());
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                if (!themeData.isNull(Constants.DeviceThemePolicy.LOCK_SCREEN_WALLPAPER) && !StringUtils.isBlank(
                        themeData.getString(Constants.DeviceThemePolicy.LOCK_SCREEN_WALLPAPER))) {
                    processImage(WallpaperManager.FLAG_LOCK, themeData.getString(
                            Constants.DeviceThemePolicy.LOCK_SCREEN_WALLPAPER));
                }
                if (!themeData.isNull(Constants.DeviceThemePolicy.SYSTEM_WALLPAPER)
                        && !StringUtils.isBlank(themeData.getString(Constants.DeviceThemePolicy.SYSTEM_WALLPAPER))) {
                    processImage(WallpaperManager.FLAG_SYSTEM, themeData.getString(
                            Constants.DeviceThemePolicy.SYSTEM_WALLPAPER));
                }
                operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
                resultBuilder.build(operation);
            } else {
                String msg = "Not supported in API " + Build.VERSION.SDK_INT + " for device theme policy";
                Log.e(TAG, msg);
                operation.setStatus(Constants.OPERATION_VALUE_ERROR);
                operation.setOperationResponse(msg);
                resultBuilder.build(operation);
            }
        } catch (JSONException e) {
            String msg = "Error in parsing device theme configuration payload.";
            Log.e(TAG, msg, e);
            operation.setStatus(Constants.OPERATION_VALUE_ERROR);
            operation.setOperationResponse(msg);
            resultBuilder.build(operation);
        }
    }

    /**
     * Apply device theme audio policy.
     *
     * @param operation - Operation object.
     */
    public void setDeviceThemeAudio(final Operation operation) {
        try {
            JSONObject themeData = new JSONObject(operation.getPayLoad().toString());
                if (!themeData.isNull(Constants.DeviceThemePolicy.ALARM_STREAM_VOLUME)) {
                    audioManager.setStreamVolume(AudioManager.STREAM_ALARM,
                            mapVolume(themeData.getInt(Constants.DeviceThemePolicy.ALARM_STREAM_VOLUME),
                                    AudioManager.STREAM_ALARM), AudioManager.FLAG_SHOW_UI);
                }
                if (!themeData.isNull(Constants.DeviceThemePolicy.MUSIC_STREAM_VOLUME)) {
                    audioManager.setStreamVolume(AudioManager.STREAM_MUSIC,
                            mapVolume(themeData.getInt(Constants.DeviceThemePolicy.MUSIC_STREAM_VOLUME),
                                    AudioManager.STREAM_MUSIC), AudioManager.FLAG_SHOW_UI);
                }
                if (!themeData.isNull(Constants.DeviceThemePolicy.VOICE_CALL_STREAM_VOLUME)) {
                    audioManager.setStreamVolume(AudioManager.STREAM_VOICE_CALL,
                            mapVolume(themeData.getInt(Constants.DeviceThemePolicy.VOICE_CALL_STREAM_VOLUME),
                                    AudioManager.STREAM_VOICE_CALL), AudioManager.FLAG_SHOW_UI);
                }
                if (!themeData.isNull(Constants.DeviceThemePolicy.SYSTEM_STREAM_VOLUME)) {
                    int volumePercentage = themeData.getInt(Constants.DeviceThemePolicy.SYSTEM_STREAM_VOLUME);
                    audioManager.setStreamVolume(AudioManager.STREAM_SYSTEM,
                            mapVolume(volumePercentage, AudioManager.STREAM_SYSTEM), AudioManager.FLAG_SHOW_UI);
                    audioManager.setStreamVolume(AudioManager.STREAM_DTMF,
                            mapVolume(volumePercentage, AudioManager.STREAM_DTMF), AudioManager.FLAG_SHOW_UI);
                    audioManager.setStreamVolume(AudioManager.STREAM_NOTIFICATION,
                            mapVolume(volumePercentage, AudioManager.STREAM_NOTIFICATION), AudioManager.FLAG_SHOW_UI);
                    audioManager.setStreamVolume(AudioManager.STREAM_RING,
                            mapVolume(volumePercentage, AudioManager.STREAM_RING), AudioManager.FLAG_SHOW_UI);
                }
                operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
                resultBuilder.build(operation);
        } catch (JSONException e) {
            String msg = "Error in parsing device theme configuration payload.";
            Log.e(TAG, msg, e);
            operation.setStatus(Constants.OPERATION_VALUE_ERROR);
            operation.setOperationResponse(msg);
            resultBuilder.build(operation);
        }
    }

    /**
     * Prepare download directory and validate the link
     *
     * @param wallpaperType type of the wallpaper to be set
     * @param wallpaperUrl link of the bitmap to be downloaded
     */
    @RequiresApi(api = Build.VERSION_CODES.N)
    private void processImage(int wallpaperType, String wallpaperUrl) {
        String themeFolderPath = context.getFilesDir().getAbsolutePath() + File.separator +
                Constants.DEVICE_THEME_DIRECTORY;
        File themeFolder = new File(themeFolderPath);
        boolean isDirCreated = themeFolder.exists();
        if (!isDirCreated) {
            isDirCreated = themeFolder.mkdir();
            if (!isDirCreated) {
                Log.e(TAG, "device theme media directory not created");
            }
        }
        if (isDirCreated) {
            String[] extension = {".jpg", ".png", ".jpeg"};
            if (!TextUtils.isEmpty(wallpaperUrl) && Patterns.WEB_URL.matcher(wallpaperUrl).matches()) {
                for (String ext : extension) {
                    if (wallpaperUrl.endsWith(ext)) {
                        downloadWallpaper(wallpaperUrl, wallpaperType, themeFolderPath);
                        break;
                    }
                }
            }
        }
    }

    /**
     * Download the image files and set wallpaper
     *
     * @param url link of the bitmap to be downloaded
     * @param wallpaperType type of the wallpaper to be set
     * @param directory absolute path to download directory
     */
    @RequiresApi(api = Build.VERSION_CODES.N)
    private void downloadWallpaper(final String url, final int wallpaperType, final String directory) {
        String fileName = ((wallpaperType == WallpaperManager.FLAG_LOCK)
                ? Constants.DEVICE_THEME_LOCK_SCREEN_WALLPAPER
                : Constants.DEVICE_THEME_SYSTEM_WALLPAPER) + url.substring(url.lastIndexOf("."));
        final String savePath = directory + File.separator + fileName;
        if (Constants.DEBUG_MODE_ENABLED) {
            Log.d(TAG, savePath);
        }
        File imageFile = new File(savePath);
        if (imageFile.exists()) {
            imageFile.delete();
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
                            boolean disAllowedSetWallpaper = Preference
                                    .isValueInStringSet(context, Constants.PreferenceFlag.USER_RESTRICTIONS_LIST,
                                            Constants.Operation.DISALLOW_SET_WALLPAPER);
                            WallpaperManager wallpaperManager
                                    = (WallpaperManager) context.getSystemService(Context.WALLPAPER_SERVICE);
                            Bitmap bitmap = BitmapFactory.decodeFile(savePath);
                            if (disAllowedSetWallpaper) {
                                getDevicePolicyManager().clearUserRestriction(getCdmDeviceAdmin(),
                                        Constants.Operation.DISALLOW_SET_WALLPAPER);
                            }
                            wallpaperManager.setBitmap(bitmap, null, true, wallpaperType);
                            if (disAllowedSetWallpaper) {
                                getDevicePolicyManager().addUserRestriction(getCdmDeviceAdmin(),
                                        Constants.Operation.DISALLOW_SET_WALLPAPER);
                            }
                            int currentId = wallpaperManager.getWallpaperId(wallpaperType);
                            Preference.getInt(context, Constants.PreferenceFlag.SHARED_PREF_SYSTEM_WALLPAPER_ID);
                            Preference.putInt(context, wallpaperType == WallpaperManager.FLAG_SYSTEM
                                    ? Constants.PreferenceFlag.SHARED_PREF_SYSTEM_WALLPAPER_ID
                                    : Constants.PreferenceFlag.SHARED_PREF_LOCK_SCREEN_WALLPAPER_ID, currentId);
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
        volleyDownloadRequest.setRetryPolicy(
                new DefaultRetryPolicy(10000, 5, DEFAULT_BACKOFF_MULT) {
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

    /**
     * Check the device theme wallpaper policy for compliance
     *
     * @param operation - Operation object
     * @param policy    - ComplianceFeature object
     * @return - ComplianceFeature object
     * @throws AndroidAgentException - On invalid operation payload
     */
    public ComplianceFeature checkDeviceThemeWallpaperPolicy(Operation operation, ComplianceFeature policy) {
        try {
            int wallId;
            int currentId;
            JSONObject themeData = new JSONObject(operation.getPayLoad().toString());
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                if (!themeData.isNull(Constants.DeviceThemePolicy.SYSTEM_WALLPAPER)
                        && !StringUtils.isBlank(themeData.getString(Constants.DeviceThemePolicy.SYSTEM_WALLPAPER))) {
                    wallId = Preference.getInt(context, Constants.PreferenceFlag.SHARED_PREF_SYSTEM_WALLPAPER_ID);
                    if (wallId != 0) {
                        WallpaperManager wallpaperManager
                                = (WallpaperManager) context.getSystemService(Context.WALLPAPER_SERVICE);
                        currentId = wallpaperManager.getWallpaperId(WallpaperManager.FLAG_SYSTEM);
                        if (currentId != wallId) {
                            policy.setCompliance(false);
                            return policy;
                        }
                    }
                }
                if (!themeData.isNull(Constants.DeviceThemePolicy.LOCK_SCREEN_WALLPAPER) && !StringUtils.isBlank(
                        themeData.getString(Constants.DeviceThemePolicy.LOCK_SCREEN_WALLPAPER))) {
                    wallId = Preference.getInt(context, Constants.PreferenceFlag.SHARED_PREF_LOCK_SCREEN_WALLPAPER_ID);
                    if (wallId != 0) {
                        WallpaperManager wallpaperManager
                                = (WallpaperManager) context.getSystemService(Context.WALLPAPER_SERVICE);
                        currentId = wallpaperManager.getWallpaperId(WallpaperManager.FLAG_LOCK);
                        if (currentId != wallId) {
                            policy.setCompliance(false);
                            return policy;
                        }
                    }
                }
            } else {
                Log.e(TAG, "Checking wallpaper set policy  is not supported by the device");
            }
        } catch (JSONException e) {
            String msg = "Error in parsing device theme configuration payload.";
            Log.e(TAG, msg, e);
        }
        policy.setCompliance(true);
        return policy;
    }

    /**
     * Check the device theme audio policy for compliance
     *
     * @param operation - Operation object
     * @param policy    - ComplianceFeature object
     * @return - ComplianceFeature object
     * @throws AndroidAgentException - On invalid operation payload
     */
    public ComplianceFeature checkDeviceThemeAudioPolicy(Operation operation, ComplianceFeature policy) {
        try {
            JSONObject themeData = new JSONObject(operation.getPayLoad().toString());
            if (!themeData.isNull(Constants.DeviceThemePolicy.ALARM_STREAM_VOLUME)) {
                if (audioManager.getStreamVolume(AudioManager.STREAM_ALARM)
                        != mapVolume(themeData.getInt(Constants.DeviceThemePolicy.ALARM_STREAM_VOLUME),
                        AudioManager.STREAM_ALARM)) {
                    policy.setCompliance(false);
                    return policy;
                }
            }
            if (!themeData.isNull(Constants.DeviceThemePolicy.MUSIC_STREAM_VOLUME)) {
                if (audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                        != mapVolume(themeData.getInt(Constants.DeviceThemePolicy.MUSIC_STREAM_VOLUME),
                        AudioManager.STREAM_MUSIC)) {
                    policy.setCompliance(false);
                    return policy;
                }
            }
            if (!themeData.isNull(Constants.DeviceThemePolicy.VOICE_CALL_STREAM_VOLUME)) {
                if (audioManager.getStreamVolume(AudioManager.STREAM_VOICE_CALL)
                        != mapVolume(themeData.getInt(Constants.DeviceThemePolicy.VOICE_CALL_STREAM_VOLUME),
                        AudioManager.STREAM_VOICE_CALL)) {
                    policy.setCompliance(false);
                    return policy;
                }
            }
            if (!themeData.isNull(Constants.DeviceThemePolicy.SYSTEM_STREAM_VOLUME)) {
                if (audioManager.getStreamVolume(AudioManager.STREAM_SYSTEM)
                        != mapVolume(themeData.getInt(Constants.DeviceThemePolicy.SYSTEM_STREAM_VOLUME),
                        AudioManager.STREAM_SYSTEM)) {
                    policy.setCompliance(false);
                    return policy;
                }
            }
        } catch (JSONException e) {
            String msg = "Error in parsing device theme configuration payload.";
            Log.e(TAG, msg, e);
        }
        policy.setCompliance(true);
        return policy;
    }

    /**
     * Map the user provided percentage value to volume index for a particular stream.
     *
     * @param volumePercentage The percentage volume value to set
     * @param stream           The stream whose volume level should be set.
     * @return mapped volume index for a particular stream
     */
    private int mapVolume(int volumePercentage, int stream) {
        int maxVolumeIndex = audioManager.getStreamMaxVolume(stream);
        int minVolumeIndex = Constants.DEVICE_THEME_VOLUME_INDEX_MIN;
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
            minVolumeIndex = audioManager.getStreamMinVolume(stream);
        }
        return (int) Math.round((volumePercentage - Constants.DEVICE_THEME_VOLUME_IN_MIN)
                * (maxVolumeIndex - minVolumeIndex)
                / (Constants.DEVICE_THEME_VOLUME_IN_MAX - Constants.DEVICE_THEME_VOLUME_IN_MIN) + minVolumeIndex);
    }

    /**
     * Checks app usage time policy on the device.
     *
     * @return policy - ComplianceFeature object.
     */
    public ComplianceFeature checkAppUsageTimeConfigurationPolicy(ComplianceFeature policy) {
        policy.setCompliance(true);
        return policy;
    }

//    /**
//     * Checks app usage time policy on the device.
//     *
//     * @return policy - ComplianceFeature object.
//     */
//    public ComplianceFeature checkAppUsageTimeConfigurationPolicy(ComplianceFeature policy) {
//        if (Preference.hasPreferenceKey(context,Constants.PreferenceFlag.DATA_USAGE_BLOCKED_APPS)){
//            policy.setCompliance(true);
//            return policy;
//        }else {
//            String appsList = Preference.getString(context, Constants.PreferenceFlag.VIOLATE_APPS_DATA);
//            String violateDataAppsList = Preference.getString(context, Constants.PreferenceFlag.VIOLATE_DATA_USAGE_APPS);
//            boolean checkTimeChange = Preference.getBoolean(context,
//                                                            Constants.PreferenceFlag.DETECT_TIME_CHANGE);
//            String checkGlobalScreenUsageViolation = Preference.
//                    getString(context, Constants.PreferenceFlag.GLOBAL_SCREEN_USAGE_VIOLATE_LIST);
//            boolean checkGlobalNetworkUsageViolation = Preference.
//                    getBoolean(context, Constants.PreferenceFlag.GLOBAL_NETWORK_USAGE_VIOLATE);
//            if ((appsList != null || violateDataAppsList != null) || checkTimeChange ||
//                checkGlobalScreenUsageViolation != null || checkGlobalNetworkUsageViolation) {
//                policy.setCompliance(false);
//                Preference.putBoolean(context, Constants.PreferenceFlag.CHECK_POLICY_REAPPLY, true);
//            } else {
//                policy.setCompliance(true);
//                Preference.putBoolean(context, Constants.PreferenceFlag.CHECK_POLICY_REAPPLY, false);
//            }
//            return policy;
//        }
//    }


    /**
     * Checks user peripherals policy on device
     *
     * @param operation Operation object
     * @param policy ComplianceFeature object.
     * @return {@link ComplianceFeature} ComplianceFeature object
     */
    public ComplianceFeature checkUserPeripheralsPolicy(Operation operation, ComplianceFeature policy) {

        BluetoothAdapter bluetoothAdapter = BluetoothAdapter.getDefaultAdapter();
        Set<BluetoothDevice> pairedDevices = bluetoothAdapter.getBondedDevices();

        JsonParser parser = new JsonParser();
        JsonObject policyPayload = (JsonObject) parser.parse(operation.getPayLoad().toString());

        String bluetoothPeripherals = policyPayload.get(Constants.BLUETOOTH_PERIPHERALS).toString();

        if (pairedDevices.size() > 0) {
            // There are paired devices. Get the name and address of each paired device.
            for (BluetoothDevice bluetoothDevice : pairedDevices) {
                String deviceHardwareAddress = bluetoothDevice.getAddress(); // MAC address
                if (bluetoothPeripherals.contains(Constants.WHITELIST) &&
                        !policyPayload.get(Constants.BLUETOOTH_DEVICES).toString()
                                .contains(deviceHardwareAddress)) {
                    policy.setCompliance(false);
                } else if (bluetoothPeripherals.contains(Constants.BLACKLIST) &&
                        policyPayload.get(Constants.BLUETOOTH_DEVICES).toString()
                                .contains(deviceHardwareAddress)) {
                    policy.setCompliance(false);
                } else {
                    policy.setCompliance(true);
                }
            }
        }
        return policy;
    }

    public ComplianceFeature checkSpeedLimitPolicy(Operation operation, ComplianceFeature policy) {
        if (CommonUtils.isServiceNotRunning(context, OptimizedLocationService.class)) {
            Intent locationServiceIntent = new Intent(context, OptimizedLocationService.class);
            context.startService(locationServiceIntent);
        }
        return policy;
    }

    /**
     * Check the app restriction policy (black list or white list) for compliance
     *
     * @param operation - Operation object
     * @return - Compliance feature object
     * @throws AndroidAgentException - On invalid operation payload
     */
    public ComplianceFeature checkAppRestrictionPolicy(Operation operation, ComplianceFeature policy)
            throws AndroidAgentException {

        AppRestriction appRestriction =
                CommonUtils.getAppRestrictionTypeAndList(operation, null, null);
        List<String> installedAppPackages = CommonUtils.getInstalledAppPackages(getContext());

        if (Constants.AppRestriction.BLACK_LIST.equals(appRestriction.getRestrictionType())) {
            List<String> commonApps = new ArrayList<>(installedAppPackages);
            if (commonApps.retainAll(appRestriction.getRestrictedList())) {
                if (commonApps.size() > 0) {
                    policy.setCompliance(false);
                    return policy;
                }
            }
        } else if (Constants.AppRestriction.WHITE_LIST.equals(appRestriction.getRestrictionType())) {
            List<String> blockedApps = Arrays
                    .asList((Preference.getString(context, Constants.AppRestriction.DISALLOWED_APPS))
                            .split("\\s*,\\s*"));
            List<String> commonApps = new ArrayList<>(installedAppPackages);
            if (commonApps.retainAll(blockedApps)) {
                if (commonApps.size() > 0 || appRestriction.getDeviceAppList() == null) {
                    policy.setCompliance(false);
                    return policy;
                }
            }
        }
        policy.setCompliance(true);
        return policy;
    }

    /**
     * @param operation - Operation object
     * @return - Compliance feature object
     * @throws AndroidAgentException - On invalid operation payload
     */
    public ComplianceFeature checkAccountRestrictionPolicy(Operation operation, ComplianceFeature policy)
            throws AndroidAgentException {

        AccountRestriction accountRestriction =
                CommonUtils.getAccountRestrictedConditionList(context, operation, null, null);

        if (CommonUtils.isDeviceOrProfileOwner(context)) {
            Log.i(TAG, "checkAccountRestrictionPolicy --> getDisallowAccountList()");
            List<Account> a = accountRestriction.getDisallowAccountList();
            if (accountRestriction.getDisallowAccountList() != null)
                CommonUtils.removeAccounts(context, accountRestriction.getDisallowAccountList());
            operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
        } else {
            operation.setStatus(Constants.OPERATION_VALUE_ERROR);
            operation.setOperationResponse("This device ownership type not supported for remove accounts of policy.");
            resultBuilder.build(operation);
        }
        AccountManager accountManager = (AccountManager) context.getSystemService(ACCOUNT_SERVICE);
        // if accounts removed correctly device account[] equal to allowed accounts
        List<Account> afterUpdatedAccounts = Arrays.asList(accountManager.getAccounts());
        List<Account> allowAccountList = accountRestriction.getAllowAccountList();
        if (null != allowAccountList && afterUpdatedAccounts.retainAll(allowAccountList)) {
            if (afterUpdatedAccounts.size() > 0) {
                policy.setCompliance(false);
                return policy;
            }
        }
        policy.setCompliance(true);
        return policy;
    }

    /**
     * Check if enterprise factory reset protection has been applied
     * @param policy compliance feature object
     * @return compliance feature object which contains if the policy is compliant or not
     */
    public ComplianceFeature checkEnterpriseFactoryResetProtection(ComplianceFeature policy) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            if (CommonUtils.isPlayServicesAvailable(context)) {
                if (devicePolicyManager.isDeviceOwnerApp(cdmDeviceAdmin.getPackageName())) {
                    Bundle settings = getDevicePolicyManager().getApplicationRestrictions(
                            getCdmDeviceAdmin(), Constants.ANDROID_GMS_PACKAGE);
                    String[] accountIds = settings.getStringArray(Constants
                            .ENTERPRISE_FACTORY_RESET_PROTECTION_ADMIN);
                    if (accountIds == null || accountIds.length == 0) {
                        policy.setCompliance(false);
                    } else {
                        policy.setCompliance(true);
                    }
                } else {
                    Log.e(TAG, "Requires Device Owner permissions to check Enterprise " +
                            "Factory Reset Protection policy");
                }
            } else {
                Log.e(TAG, "Enterprise Factory Reset Protection policy only supported in " +
                        "Google Android devices");
            }
        } else {
            Log.e(TAG, "Enterprise Factory Reset Protection policy only support " +
                    "Android 5 and onwards");
        }
        return policy;
    }

    public void setPasswordPolicy(Operation operation) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q  || CommonUtils.isDeviceOrProfileOwner(context)) {
            int specialChars = 1;
            boolean isAlphanumeric = false, isSimple = false, isComplexCharactorsNeeded = false;

            try {
                //By default, the password will have at least numbers.
                getDevicePolicyManager()
                        .setPasswordQuality(getCdmDeviceAdmin(), DevicePolicyManager.PASSWORD_QUALITY_NUMERIC);
                JSONObject policyData = new JSONObject(operation.getPayLoad().toString());
                if (!policyData.isNull(Constants.POLICY_PASSWORD_MAX_FAILED_ATTEMPTS_FACTORY_DATA_WIPE)) {
                    if (!policyData.get(Constants.POLICY_PASSWORD_MAX_FAILED_ATTEMPTS_FACTORY_DATA_WIPE).toString().isEmpty()) {
                        getDevicePolicyManager().setMaximumFailedPasswordsForWipe(getCdmDeviceAdmin(),
                                policyData.getInt(Constants.POLICY_PASSWORD_MAX_FAILED_ATTEMPTS_FACTORY_DATA_WIPE));
                    }
                }
                if (!policyData.isNull(Constants.POLICY_PASSWORD_MAX_FAILED_ATTEMPTS_FOR_DEVICE_LOCK)) {
                    if (!policyData.get(Constants.POLICY_PASSWORD_MAX_FAILED_ATTEMPTS_FOR_DEVICE_LOCK).toString().isEmpty()) {
                        Preference.putInt(context, Constants.POLICY_PASSWORD_MAX_FAILED_ATTEMPTS_FOR_DEVICE_LOCK,
                                policyData.getInt(Constants.POLICY_PASSWORD_MAX_FAILED_ATTEMPTS_FOR_DEVICE_LOCK));
                    }
                }

                if (!policyData.isNull(Constants.POLICY_PASSWORD_MIN_LENGTH)) {
                    if (!policyData.get(Constants.POLICY_PASSWORD_MIN_LENGTH).toString().isEmpty()) {
                        getDevicePolicyManager().setPasswordMinimumLength(getCdmDeviceAdmin(),
                                policyData.getInt(Constants.POLICY_PASSWORD_MIN_LENGTH));
                    } else {
                        getDevicePolicyManager()
                                .setPasswordMinimumLength(getCdmDeviceAdmin(), getDefaultPasswordMinLength());
                    }
                }

                if (!policyData.isNull(Constants.POLICY_PASSWORD_PIN_HISTORY)) {
                    if (!policyData.get(Constants.POLICY_PASSWORD_PIN_HISTORY).toString().isEmpty()) {
                        getDevicePolicyManager().setPasswordHistoryLength(getCdmDeviceAdmin(),
                                policyData.getInt(Constants.POLICY_PASSWORD_PIN_HISTORY));
                    } else {
                        getDevicePolicyManager().setPasswordHistoryLength(getCdmDeviceAdmin(), getDefaultPasswordLength());
                    }
                }

                if (!policyData.isNull(Constants.POLICY_PASSWORD_REQUIRE_ALPHANUMERIC)) {
                    if (policyData.get(Constants.POLICY_PASSWORD_REQUIRE_ALPHANUMERIC) instanceof Boolean) {
                        isAlphanumeric = policyData.getBoolean(Constants.POLICY_PASSWORD_REQUIRE_ALPHANUMERIC);
                    }
                }

                if (!policyData.isNull(Constants.POLICY_PASSWORD_MIN_COMPLEX_CHARS)) {
                    String complexChars = policyData.get(Constants.POLICY_PASSWORD_MIN_COMPLEX_CHARS)
                            .toString();
                    if (!complexChars.isEmpty() && !complexChars.equalsIgnoreCase("None") ) {
                        specialChars = policyData.getInt(Constants.POLICY_PASSWORD_MIN_COMPLEX_CHARS);
                        isComplexCharactorsNeeded = true;
                    }
                }

                if (!policyData.isNull(Constants.POLICY_PASSWORD_ALLOW_SIMPLE)) {
                    if (policyData.get(Constants.POLICY_PASSWORD_ALLOW_SIMPLE) instanceof Boolean) {
                        isSimple = policyData.getBoolean(Constants.POLICY_PASSWORD_ALLOW_SIMPLE);
                    }
                }

                // Is complex and is not simple have similar characteristics.
                if (isComplexCharactorsNeeded || !isSimple) {
                    getDevicePolicyManager()
                            .setPasswordQuality(getCdmDeviceAdmin(), DevicePolicyManager.PASSWORD_QUALITY_COMPLEX);
                    getDevicePolicyManager().setPasswordMinimumSymbols(getCdmDeviceAdmin(), specialChars);
                    // If is complex is set as well as isSimple, Complex has higher priority but the
                    // letters are optional.
                    if (isSimple) {
                        getDevicePolicyManager().setPasswordMinimumLetters(getCdmDeviceAdmin(), 0);
                    }
                }

                if (isAlphanumeric) {
                    // isComplex has higher priority that alpha numeric.
                    getDevicePolicyManager().setPasswordMinimumLetters(getCdmDeviceAdmin(), 1);
                    if (!isComplexCharactorsNeeded) {
                        getDevicePolicyManager()
                                .setPasswordQuality(getCdmDeviceAdmin(), DevicePolicyManager.PASSWORD_QUALITY_ALPHABETIC);
                        getDevicePolicyManager().setPasswordMinimumLetters(getCdmDeviceAdmin(), 1);
                    }
                    if (!isSimple) {
                        getDevicePolicyManager()
                                .setPasswordQuality(getCdmDeviceAdmin(), DevicePolicyManager.PASSWORD_QUALITY_COMPLEX);
                    }
                } else {
                    getDevicePolicyManager().setPasswordQuality(getCdmDeviceAdmin(), DevicePolicyManager.PASSWORD_QUALITY_COMPLEX);
                    // Under any situation, if alphanumeric check is not set, passcode will have no
                    // restriction on letters.
                    getDevicePolicyManager().setPasswordMinimumLetters(getCdmDeviceAdmin(), 0);
                }

                if (!policyData.isNull(Constants.POLICY_PASSWORD_PIN_AGE_IN_DAYS)) {
                    if (!policyData.get(Constants.POLICY_PASSWORD_PIN_AGE_IN_DAYS).toString().isEmpty()) {
                        int daysOfExp = policyData.getInt(Constants.POLICY_PASSWORD_PIN_AGE_IN_DAYS);
                        getDevicePolicyManager().setPasswordExpirationTimeout(getCdmDeviceAdmin(),
                                daysOfExp * getDayMillisecondsMultiplier());
                    }
                }

                if (!policyData.isNull(Constants.POLICY_PASSWORD_MAX_TIME_TO_LOCK)
                        && !policyData.get(Constants.POLICY_PASSWORD_MAX_TIME_TO_LOCK).toString().isEmpty()) {
                    int maxTimeToLockInSecs = policyData.getInt(Constants.POLICY_PASSWORD_MAX_TIME_TO_LOCK);
                    getDevicePolicyManager().setMaximumTimeToLock(getCdmDeviceAdmin(),
                            maxTimeToLockInSecs * 1000);
                }

                if (!getDevicePolicyManager().isActivePasswordSufficient()) {
                    Intent pass_intent = new Intent(DevicePolicyManager.ACTION_SET_NEW_PASSWORD);
                    CommonUtils.displayNotification(getContext(),
                            R.drawable.ic_warning_white_24dp,
                            getContextResources().getString(R.string.policy_violation_title),
                            getContextResources().getString(R.string.policy_violation_password_tail),
                            pass_intent,
                            Constants.CHANGE_PASSCODE,
                            Constants.CHANGE_PASSCODE_NOTIFICATION_ID);
                }

                operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
                getResultBuilder().build(operation);
                if (Constants.DEBUG_MODE_ENABLED) {
                    Log.d(TAG, "Password policy set");
                }
            } catch (JSONException e) {
                operation.setStatus(Constants.OPERATION_VALUE_ERROR);
                operation.setOperationResponse("Error in parsing PASSWORD_POLICY payload.");
                getResultBuilder().build(operation);
                Log.e(TAG, e.getMessage());
            }
        }
    }

    /**
     * Change the poling interval.
     *
     * @param operation - Operation object
     * @throws AndroidAgentException - On invalid operation format.
     */
    void setNotifierFrequency(Operation operation) throws AndroidAgentException {
        try {
            if (operation.getPayLoad() != null) {
                JSONObject inputData = new JSONObject(operation.getPayLoad().toString());
                int notifierFrequencyValue = inputData.getInt(Constants.NOTIFIER_FREQUENCY_VALUE_KEY);
                Preference.putInt(context, Constants.PreferenceFlag.SHARED_PREF_FREQUENCY, notifierFrequencyValue);
                if (inputData.has(Constants.NOTIFIER_TYPE_KEY)) {
                    int type = inputData.getInt(Constants.NOTIFIER_TYPE_KEY);
                    if (Constants.NOTIFIER_TYPE_FCM == type) {
                        Preference.putString(context, Constants.PreferenceFlag.NOTIFIER_TYPE, Constants.NOTIFIER_FCM);
                    } else {
                        Preference.putString(context, Constants.PreferenceFlag.NOTIFIER_TYPE, Constants.NOTIFIER_LOCAL);
                    }
                }
                operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
                operation.setOperationResponse("Notification frequency updated successfully.");
                getResultBuilder().build(operation);
            } else {
                operation.setStatus(Constants.OPERATION_VALUE_ERROR);
                operation.setOperationResponse("invalid NOTIFICATION payload.");
                getResultBuilder().build(operation);
            }
        } catch (JSONException e) {
            operation.setStatus(Constants.OPERATION_VALUE_ERROR);
            operation.setOperationResponse("Error in parsing NOTIFICATION payload.");
            getResultBuilder().build(operation);
            throw new AndroidAgentException("Invalid JSON format.", e);
        }
    }

    /**
     * This method is being invoked when get info operation get executed.
     *
     * @param result      response result
     * @param requestCode code of the requested operation
     */
    @Override
    public void onReceiveAPIResult(Map<String, String> result, int requestCode) {
        String responseStatus;
        String response;
        if (Constants.DEBUG_MODE_ENABLED) {
            Log.d(TAG, "onReceiveAPIResult Request Code:" + requestCode);
            if (requestCode == Constants.DEVICE_INFO_REQUEST_CODE) {
                if (result != null) {
                    responseStatus = result.get(Constants.STATUS_KEY);
                    if (Constants.Status.SUCCESSFUL.equals(responseStatus)) {
                        response = result.get(Constants.RESPONSE);
                        if (response != null && !response.isEmpty()) {
                            Log.d(TAG, "onReceiveAPIResult: " + response);
                            Log.d(TAG, "Device information sent.");
                        }
                    }
                }
            }
        }
    }

    /**
     * This method will configure an always-on VPN connection through a specific application
     * for the current user. This connection is automatically granted and persisted after a reboot.
     *
     * @param operation operation object
     * @throws AndroidAgentException if vpnPackage is not installed.
     */
    void setAlwaysOnVpnPackage(Operation operation) throws AndroidAgentException {

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            try {
                JSONObject vpnData = new JSONObject(operation.getPayLoad().toString());
                String vpnPackageName = null;
                if (vpnData.has(Constants.VPN_PACKAGE_KEY)) {
                    vpnPackageName = vpnData.getString(Constants.VPN_PACKAGE_KEY);
                }
                if (vpnPackageName != null && !vpnPackageName.isEmpty()) {
                    getDevicePolicyManager().
                            setAlwaysOnVpnPackage(getCdmDeviceAdmin(), vpnPackageName, true);
                } else {
                    // this is to disable the restriction
                    getDevicePolicyManager().
                            setAlwaysOnVpnPackage(getCdmDeviceAdmin(), null, false);
                }
            } catch (PackageManager.NameNotFoundException e) {
                throw new AndroidAgentException("Provided VPN package name does not exist", e);
            } catch (JSONException e) {
                throw new AndroidAgentException("Cannot parse the JSON payload", e);
            }
        } else {
            Log.e(TAG, "setAlwaysOnVpnPackage method is not supported by the device");
        }
    }


    /**
     * Install ssl certificates for all enrollment types
     * excepts BYOD enrollments
     *
     * @param operation - Operation object
     */
    @RequiresApi(api = Build.VERSION_CODES.LOLLIPOP)
    public void installCertificate(Operation operation) {
        if (operation.getPayLoad() != null) {
            String payload = (String) operation.getPayLoad();
            ObjectMapper mapper = new ObjectMapper();
            List<SSLCertificate> certificates;
            try {
                certificates = mapper.readValue(payload, new TypeReference<List<SSLCertificate>>() {
                });
            } catch (IOException e) {
                Log.e(TAG, "Cannot parse JSON payload to Java list", e);
                return;
            }
            for (SSLCertificate sslCertificate : certificates) {
                if (Constants.DEBUG_MODE_ENABLED) {
                    Log.d(TAG, "SSL certificate content : " + sslCertificate.getCertContent());
                }
                byte[] certBuffer = sslCertificate.getCertContent().getBytes();
                if (devicePolicyManager != null && (devicePolicyManager.isProfileOwnerApp(Constants.AGENT_PACKAGE)
                        || devicePolicyManager.isDeviceOwnerApp(Constants.AGENT_PACKAGE))) {
                    if (devicePolicyManager.hasCaCertInstalled(cdmDeviceAdmin, certBuffer)) {
                        operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
                        operation.setOperationResponse("Cert already installed");
                        Log.i(TAG, "Cert already installed");
                        resultBuilder.build(operation);
                        return;
                    }

                    if (devicePolicyManager.installCaCert(cdmDeviceAdmin, certBuffer)) {
                        operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
                        resultBuilder.build(operation);
                        Log.i(TAG, "SSL cert added to the keystore successfully");
                    } else {
                        Log.i(TAG, "Couldn't install cert");
                        operation.setOperationResponse("Couldn't install cert");
                        operation.setStatus(Constants.OPERATION_VALUE_ERROR);
                        resultBuilder.build(operation);
                    }
                } else {
                    Log.w(TAG, "Incorrect device policy manager state");
                }
            }
        } else {
            Log.w(TAG, "Invalid payload");
        }
    }

    /**
     * Check availability of the pre installed ssl cert in the device
     * Works of all enrollment types other than BYOD
     *
     * @param operation operation object of the monitoring operation
     * @param policy    policy object of the regarding operation
     * @return @{@link ComplianceFeature} object which fills the compliance state of the policy
     * @throws AndroidAgentException when failed to execute
     */
    @RequiresApi(api = Build.VERSION_CODES.LOLLIPOP)
    public ComplianceFeature checkCertPolicy(Operation operation, ComplianceFeature policy)
            throws AndroidAgentException {
        if (operation.getPayLoad() != null) {
            String payload = (String) operation.getPayLoad();
            ObjectMapper mapper = new ObjectMapper();
            List<SSLCertificate> certificates;
            try {
                certificates = mapper.readValue(payload, new TypeReference<List<SSLCertificate>>() {
                });
            } catch (IOException e) {
                Log.e(TAG, "Cannot parse JSON payload to Java list", e);
                policy.setCompliance(false);
                return policy;
            }
            for (SSLCertificate sslCertificate : certificates) {
                byte[] certBuffer = sslCertificate.getCertContent().getBytes();
                if (devicePolicyManager != null) {
                    if (devicePolicyManager.hasCaCertInstalled(cdmDeviceAdmin, certBuffer)) {
                        policy.setCompliance(true);
                        return policy;
                    } else {
                        policy.setCompliance(false);
                        return policy;
                    }
                }
            }
        }
        policy.setCompliance(false);
        return policy;
    }

    @RequiresApi(api = Build.VERSION_CODES.LOLLIPOP)
    @Override
    public void handleOwnersRestriction(Operation operation) {
        boolean isEnable = operation.isEnabled();
        String key = CommonUtils.getPolicyKey(operation.getCode());
        if (key != null) {
            if (isEnable) {
                getDevicePolicyManager().addUserRestriction(getCdmDeviceAdmin(), key);
                if (Constants.DEBUG_MODE_ENABLED) {
                    Log.d(TAG, "Restriction added: " + key);
                }
                Preference.upsertStringSet(context, Constants.PreferenceFlag
                        .USER_RESTRICTIONS_LIST, operation.getCode());
            } else {
                getDevicePolicyManager().clearUserRestriction(getCdmDeviceAdmin(), key);
                if (Constants.DEBUG_MODE_ENABLED) {
                    Log.d(TAG, "Restriction cleared: " + key);
                }
                Preference.removeFromStringSet(context, Constants.PreferenceFlag
                        .USER_RESTRICTIONS_LIST, operation.getCode());
            }
            operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
            getResultBuilder().build(operation);
        } else {
            String message = "Device SDK version " + Build.VERSION.SDK_INT + " is not supporting for restriction " +
                    operation.getCode();
            operation.setStatus(Constants.OPERATION_VALUE_ERROR);
            operation.setPayLoad(message);
            getResultBuilder().build(operation);
            Log.w(TAG, message);
        }
    }

    @TargetApi(Build.VERSION_CODES.M)
    public void addSystemUpdatePolicy(Operation operation) {
        int maintenanceStart;
        int maintenanceEnd;
        String systemUpdatePolicySelection;
        ComponentName componentName = AgentDeviceAdminReceiver.getComponentName(getContext());

        if (devicePolicyManager.isDeviceOwnerApp(Constants.AGENT_PACKAGE)) {
            try {
                SystemUpdatePolicy newPolicy;
                JSONObject payload = new JSONObject(operation.getPayLoad().toString());
                systemUpdatePolicySelection = payload.getString(Constants.TYPE);
                switch (systemUpdatePolicySelection) {
                    case Constants.SystemUpdatePolicyType.AUTOMATIC:
                        newPolicy = SystemUpdatePolicy.createAutomaticInstallPolicy();
                        break;
                    case Constants.SystemUpdatePolicyType.WINDOW:
                        maintenanceStart = payload.getInt(Constants.START_TIME);
                        maintenanceEnd = payload.getInt(Constants.END_TIME);
                        newPolicy = SystemUpdatePolicy
                                .createWindowedInstallPolicy(maintenanceStart, maintenanceEnd);
                        break;
                    case Constants.SystemUpdatePolicyType.POSTPONE:
                        newPolicy = SystemUpdatePolicy.createPostponeInstallPolicy();
                        break;
                    default:
                        newPolicy = null;
                }
                getDevicePolicyManager().setSystemUpdatePolicy(componentName, newPolicy);

                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P
                        && payload.has(Constants.SystemUpdatePolicyType.FREEZE_DETAILS)) {
                    JSONObject freezeDetails = payload
                            .getJSONObject(Constants.SystemUpdatePolicyType.FREEZE_DETAILS);
                    int initialDay = freezeDetails.getInt(Constants.SystemUpdatePolicyType.INITIAL_DAY);

                    List<FreezePeriod> freezePeriods = new ArrayList<>();
                    JSONArray freezePeriodDays = freezeDetails.getJSONArray(Constants
                            .SystemUpdatePolicyType.FREEZE_PERIODS);

                    LocalDate initialDate = LocalDate.now()
                            .withYear(Constants.SystemUpdatePolicyType.REFERENCE_YEAR).withDayOfYear(initialDay);
                    LocalDate nextStart = DateUtils.clone(initialDate);
                    for (int x = 0; x < freezePeriodDays.length(); x++) {
                        JSONObject periods = freezePeriodDays.getJSONObject(x);
                        LocalDate start = DateUtils.clone(initialDate);
                        LocalDate end = DateUtils.clone(initialDate);

                        int freeze = periods.getInt(Constants.SystemUpdatePolicyType.FREEZE);
                        int unfreeze = periods.getInt(Constants.SystemUpdatePolicyType.UNFREEZE);
                        if (freezePeriodDays.length() == 1) {
                            end = end.plusDays(freeze);
                        } else {
                            if (x == 0) {
                                end = start.plusDays(freeze - 1);// Since we are calculating from
                                // start date, an additional day will include
                            } else {
                                start = DateUtils.clone(LocalDate.from(nextStart));
                                end = DateUtils.clone(LocalDate.from(nextStart)).plusDays(freeze);
                            }
                            nextStart = LocalDate.from(end.plusDays(1)).plusDays(unfreeze);
                        }
                        FreezePeriod freezePeriod = new FreezePeriod(MonthDay.from(start), MonthDay
                                .from(end));
                        freezePeriods.add(freezePeriod);
                    }

                    SystemUpdatePolicy policy = getDevicePolicyManager().getSystemUpdatePolicy();
                    policy.setFreezePeriods(freezePeriods);
                    getDevicePolicyManager().setSystemUpdatePolicy(componentName, policy);
                }
                operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
                getResultBuilder().build(operation);

            } catch (JSONException e) {
                String msg = "Error in parsing system update policy payload for operation "
                        + operation.getCode() + ", error: " + e.getMessage();
                operation.setStatus(Constants.OPERATION_VALUE_ERROR);
                operation.setOperationResponse(msg);
                getResultBuilder().build(operation);
                Log.e(TAG, msg);
            } catch (Exception ex) {
                String msg = "Error with operation: " + operation.getCode()
                        + ", " + ex.getMessage();
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    if (ex instanceof SystemUpdatePolicy.ValidationFailedException) {
                        msg = "Freeze period is invalid. " + msg;
                    }
                }
                operation.setStatus(Constants.OPERATION_VALUE_ERROR);
                operation.setOperationResponse(msg);
                getResultBuilder().build(operation);
                Log.e(TAG, msg);
            }
        } else {
            String msg = "Operation " + operation.getCode() + " not supported.";
            operation.setStatus(Constants.OPERATION_VALUE_ERROR);
            operation.setOperationResponse(msg);
            getResultBuilder().build(operation);
            Log.e(TAG, msg);
        }
    }

    public void sendSecureBrowserPolicy(Operation operation) {
        serviceConnection = new OperationManager.RemoteServiceConnection(operation.getPayLoad().toString());
        Intent i = new Intent(Constants.ENTGRA_BROWSER_INTENT_ACTION);
        i.setPackage(Constants.ENTGRA_BROWSER_PACKAGE);
        boolean browserServiceAvailable = context
                .bindService(i, serviceConnection, Context.BIND_AUTO_CREATE);

        if (browserServiceAvailable) {
            operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
        } else {
            operation.setOperationResponse("Browser service is not available");
            operation.setStatus(Constants.OPERATION_VALUE_ERROR);
            getResultBuilder().build(operation);
        }
    }

    public void revokeEvents(Operation operation) {
        try {
            if (Constants.DEBUG_MODE_ENABLED) {
                Log.d(TAG, "revoke event started.");
            }
            CommonUtils.revokeEvents(operation, context);
            operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
            resultBuilder.build(operation);
            if (Constants.DEBUG_MODE_ENABLED) {
                Log.d(TAG, "revoke event completed.");
            }
        } catch (AndroidAgentException e) {
            operation.setStatus(Constants.OPERATION_VALUE_ERROR);
            resultBuilder.build(operation);
        }
    }

    public void updateEvents(Operation operation) {
        try {
            if (Constants.DEBUG_MODE_ENABLED) {
                Log.d(TAG, "update event started.");
            }
            CommonUtils.revokeEvents(operation, context);
            operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
            resultBuilder.build(operation);
            if (Constants.DEBUG_MODE_ENABLED) {
                Log.d(TAG, "update event completed.");
            }
        } catch (AndroidAgentException e) {
            operation.setStatus(Constants.OPERATION_VALUE_ERROR);
            resultBuilder.build(operation);
        }
    }

    public void catchSpeedLimit(Operation operation) {
        try {
            if (CommonUtils.isServiceNotRunning(context, OptimizedLocationService.class)) {
                Intent locationServiceIntent = new Intent(context, OptimizedLocationService.class);
                context.startService(locationServiceIntent);
            }
            JSONObject jsonObject = new JSONObject(operation.getPayLoad().toString());
            String speedLimit = jsonObject.getString("speedLimit");
            Preference.putString(context, Constants.PreferenceFlag.SPEED_LIMIT, speedLimit);
            operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
            resultBuilder.build(operation);
        } catch (JSONException e) {
            Log.e(TAG, "Could not set speed limit to preference " + e.getMessage());
            operation.setStatus(Constants.OPERATION_VALUE_ERROR);
            resultBuilder.build(operation);
        }
    }

    class RemoteServiceConnection implements ServiceConnection {

        String message;

        public RemoteServiceConnection(String msg) {
            message = msg;
        }

        public void onServiceConnected(ComponentName name, IBinder boundService) {
            service = BrowserAidlInterface.Stub.asInterface((IBinder) boundService);
            try {
                service.setBrowserProperties(message);
                context.unbindService(serviceConnection);
            } catch (RemoteException e) {
                Log.e(TAG, "could not bind to service " + e.getMessage());
            }
        }

        public void onServiceDisconnected(ComponentName name) {
            service = null;
        }
    }

    /**
     * Configure enterprise factory reset protection.
     * Using this configuration, organizations can specify which Google Accounts can provision
     * a device that has been factory reset.
     * @param operation object which contains the payload
     * @throws AndroidAgentException if any error occurs
     */
    public void setEnterpriseFactoryResetProtection(Operation operation) throws AndroidAgentException {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            if (CommonUtils.isPlayServicesAvailable(context)) {
                if (devicePolicyManager.isDeviceOwnerApp(cdmDeviceAdmin.getPackageName())) {
                    ArrayList<String> accountIds = new ArrayList<>();
                    try {
                        JSONArray payload = new JSONObject(operation.getPayLoad().toString()).
                                getJSONArray(Constants.
                                        ENTERPRISE_FACTORY_RESET_PROTECTION_PAYLOAD_KEY);
                        JSONObject userInfo;
                        for (int i = 0; i < payload.length(); i++) {
                            userInfo = payload.getJSONObject(i);
                            accountIds.add(userInfo.getString("accountId"));
                        }
                    } catch (JSONException e) {
                        String msg = "Error in parsing Enterprise Factory Reset Protection " +
                                "policy payload.";
                        Log.e(TAG, msg, e);
                        operation.setStatus(Constants.OPERATION_VALUE_ERROR);
                        operation.setOperationResponse(msg);
                        resultBuilder.build(operation);
                        throw new AndroidAgentException(msg, e);
                    }
                    if (accountIds.isEmpty()) {
                        String msg = "Account IDs list is empty to set Enterprise Factory Reset " +
                                "Protection policy.";
                        Log.e(TAG, msg);
                        operation.setStatus(Constants.OPERATION_VALUE_ERROR);
                        operation.setOperationResponse(msg);
                        resultBuilder.build(operation);
                        throw new AndroidAgentException(msg);
                    } else {
                        Bundle settings = new Bundle();
                        settings.putStringArray(Constants.ENTERPRISE_FACTORY_RESET_PROTECTION_ADMIN,
                                accountIds.toArray(new String[0]));
                        getDevicePolicyManager().setApplicationRestrictions(getCdmDeviceAdmin(),
                                Constants.ANDROID_GMS_PACKAGE, settings);
                        Intent broadcastIntent = new Intent(
                                Constants.ANDROID_GMS_FRP_CONFIG_CHANGED_INTENT_ACTION);
                        broadcastIntent.setPackage(Constants.ANDROID_GMS_PACKAGE);
                        broadcastIntent.addFlags(Intent.FLAG_RECEIVER_FOREGROUND);
                        context.sendBroadcast(broadcastIntent);
                        operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
                        resultBuilder.build(operation);
                    }
                } else {
                    Log.e(TAG, "Requires Device Owner permissions to add Enterprise " +
                            "Factory Reset Protection policy");
                }
            } else {
                Log.e(TAG, "Enterprise Factory Reset Protection policy only supported in " +
                        "Google Android devices");
            }
        } else {
            Log.e(TAG, "Enterprise Factory Reset Protection policy only support " +
                    "Android 5 and onwards");
        }
    }

    @RequiresApi(api = Build.VERSION_CODES.LOLLIPOP)
    public void configureWorkProfile(Operation operation) throws AndroidAgentException {
        String ownershipType = Preference.getString(getContext(), Constants.DEVICE_TYPE);
        if (Constants.OWNERSHIP_BYOD.equals(ownershipType)){
            operation.setStatus(Constants.OPERATION_VALUE_ERROR);
            operation.setOperationResponse("Operation not supported in BYOD mode.");
            getResultBuilder().build(operation);
            Log.w(TAG, "Operation " + operation.getCode() + " not supported.");
        } else {
            String profileName;
            String enableSystemAppsData;
            String hideSystemAppsData;
            String unhideSystemAppsData;
            String googlePlayAppsData;
            try {
                JSONObject profileData = new JSONObject(operation.getPayLoad().toString());
                if (!profileData.isNull(Constants.INTENT_EXTRA_PROFILE_NAME)) {
                    profileName = (String) profileData.get(Constants.INTENT_EXTRA_PROFILE_NAME);
                    changeProfileName(profileName);
                }
                if (!profileData.isNull(Constants.INTENT_EXTRA_ENABLE_SYSTEM_APPS)) {
                    // generate the System app list which are configured by user and received to agent as a single String
                    // with packages separated by Commas.
                    enableSystemAppsData = (String) profileData.get(Constants.INTENT_EXTRA_ENABLE_SYSTEM_APPS);
                    String[] systemAppList = enableSystemAppsData.split(getContextResources().getString(
                            R.string.split_delimiter));
                    for (String packageName : systemAppList) {
                        enableSystemApp(packageName);
                        setApplicationHidden(packageName, false);
                    }
                }
                if (!profileData.isNull(Constants.INTENT_EXTRA_HIDE_SYSTEM_APPS)) {
                    // generate the System app list which are configured by user and received to agent as a single String
                    // with packages separated by Commas.
                    hideSystemAppsData = (String) profileData.get(Constants.INTENT_EXTRA_HIDE_SYSTEM_APPS);
                    String[] systemAppList = hideSystemAppsData.split(getContextResources().getString(
                            R.string.split_delimiter));
                    for (String packageName : systemAppList) {
                        setApplicationHidden(packageName, true);
                    }
                }
                if (!profileData.isNull(Constants.INTENT_EXTRA_UN_HIDE_APPS)) {
                    // generate the System app list which are configured by user and received to agent as a single String
                    // with packages separated by Commas.
                    unhideSystemAppsData = (String) profileData.get(Constants.INTENT_EXTRA_UN_HIDE_APPS);
                    String[] systemAppList = unhideSystemAppsData.split(getContextResources().getString(
                            R.string.split_delimiter));
                    for (String packageName : systemAppList) {
                        setApplicationHidden(packageName, false);
                    }
                }
                if (!profileData.isNull(Constants.INTENT_EXTRA_PLAY_APPS)) {
                    googlePlayAppsData = (String) profileData.get(Constants.INTENT_EXTRA_PLAY_APPS);
                    String[] systemAppList = googlePlayAppsData.split(getContextResources().getString(
                            R.string.split_delimiter));
                    for (String packageName : systemAppList) {
                        enableGooglePlayApps(packageName);
                    }
                }
            } catch (JSONException e) {
                operation.setStatus(Constants.OPERATION_VALUE_ERROR);
                operation.setOperationResponse("Error in parsing WORK_PROFILE payload.");
                getResultBuilder().build(operation);
                throw new AndroidAgentException("Invalid JSON format.", e);
            }
        }
    }

    public void allowWhiteListedApps(Operation operation) throws AndroidAgentException {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.JELLY_BEAN_MR2) {
            if (devicePolicyManager.isDeviceOwnerApp(cdmDeviceAdmin.getPackageName())) {
                boolean enabled = false ;
                try {
                    if (operation.getPayLoad() != null) {
                        JSONObject payload = new JSONObject(operation.getPayLoad().toString());
                        enabled = payload.getBoolean("enabled");
                    }
                } catch (JSONException e) {
                    throw new AndroidAgentException("Invalid JSON format.", e);
                }
                Preference.putBoolean(context, Constants.Operation.ALLOW_WHITE_LISTED_APPS_ONLY,enabled);
            }
        }
    }

    @RequiresApi(api = Build.VERSION_CODES.LOLLIPOP)
    private void changeProfileName(String name) {
        getDevicePolicyManager().setProfileName(getCdmDeviceAdmin(), name);
    }

    @RequiresApi(api = Build.VERSION_CODES.LOLLIPOP)
    private void setApplicationHidden(String packageName, boolean isHidden) {
        getDevicePolicyManager().setApplicationHidden(getCdmDeviceAdmin(), packageName, isHidden);
    }

    private void enableGooglePlayApps(String packageName) {
        triggerGooglePlayApp(0, packageName);
    }

    @RequiresApi(api = Build.VERSION_CODES.LOLLIPOP)
    private void enableSystemApp(String packageName) {
        try {
            getDevicePolicyManager().enableSystemApp(getCdmDeviceAdmin(), packageName);
        } catch (IllegalArgumentException e) {
            Log.e(TAG, "App is not available on the device to enable. " + e.toString());
        }
    }

    public void secureFolder(Operation operation) throws AndroidAgentException {
        if (operation.getPayLoad() != null) {
            try {
                JSONObject payload = new JSONObject(operation.getPayLoad().toString());
                String command = payload.getString("command");
                if (Constants.SecureFolder.COMMAND_WIPE_FOLDER.equals(command)) {
                    SecureFolderManager secureFolderManager = new SecureFolderManager(context, Constants.SecureFolder.FOLDER_NAME);
                    secureFolderManager.deleteAllFiles();
                } else if (Constants.SecureFolder.COMMAND_RESET_PIN.equals(command)) {
                    Preference.removePreference(context, Constants.PreferenceFlag.SHARED_PREF_PIN);
                } else {
                    operation.setStatus(Constants.OPERATION_VALUE_ERROR);
                    operation.setOperationResponse("Invalid command on secure folder.");
                    getResultBuilder().build(operation);
                }
                operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
                operation.setOperationResponse("Executed command: " + command);
                getResultBuilder().build(operation);
            } catch (JSONException e) {
                String msg = "Error with the payload: " + e.getMessage();
                operation.setStatus(Constants.OPERATION_VALUE_ERROR);
                operation.setOperationResponse(msg);
                getResultBuilder().build(operation);
                throw new AndroidAgentException(msg);
            } catch (KeyStoreManagerException | IOException e) {
                String msg = "Error wiping encrypted files: " + e.getMessage();
                operation.setStatus(Constants.OPERATION_VALUE_ERROR);
                operation.setOperationResponse(msg);
                getResultBuilder().build(operation);
                throw new AndroidAgentException(msg);
            }
        }
    }

    public void secureFolderConfig(Operation operation) throws AndroidAgentException {
        Log.d(TAG, "secureFolderConfig");
        if (operation.getPayLoad() != null) {
            Preference.putString(context, Constants.PreferenceFlag.SECURE_FOLDER_POLICY, operation.getPayLoad().toString());
            Intent intent = new Intent(context, FileMonitorService.class);
            intent.setAction(Constants.SecureFolder.CHANGE_FOLDER_POLICY);
            context.startService(intent);

            Intent broadcastIntent = new Intent(Constants.SecureFolder.CHANGE_FOLDER_POLICY);
            LocalBroadcastManager.getInstance(context).sendBroadcast(broadcastIntent);

            operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
            operation.setOperationResponse("Executed command: " + Constants.Operation.SECURE_FOLDER_CONFIG);
            getResultBuilder().build(operation);
        }
    }

}
