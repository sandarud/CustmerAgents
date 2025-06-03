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
import android.app.admin.DevicePolicyManager;
import android.app.admin.SystemUpdateInfo;
import android.app.usage.UsageStats;
import android.app.usage.UsageStatsManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.location.Location;
import android.net.ConnectivityManager;
import android.os.Build;
import android.os.CpuUsageInfo;
import android.os.SystemClock;
import android.telephony.TelephonyManager;
import android.util.Log;
import android.os.HardwarePropertiesManager;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.firebase.crashlytics.FirebaseCrashlytics;

import org.apache.commons.lang3.RandomStringUtils;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.wso2.iot.agent.AndroidAgentException;
import org.wso2.iot.agent.BuildConfig;
import org.wso2.iot.agent.api.CustomDeviceInfo;
import org.wso2.iot.agent.api.DeviceInfo;
import org.wso2.iot.agent.api.DeviceState;
import org.wso2.iot.agent.api.RootChecker;
import org.wso2.iot.agent.api.RuntimeInfo;
import org.wso2.iot.agent.beans.DataUsage;
import org.wso2.iot.agent.beans.Device;
import org.wso2.iot.agent.beans.Power;
import org.wso2.iot.agent.utils.CommonUtils;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.DateUtils;
import org.wso2.iot.agent.utils.Preference;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.UUID;

/**
 * This class handles building of the device information payload to be sent to the server.
 */
public class DeviceInfoPayload {

    private static final String TAG = DeviceInfoPayload.class.getName();

    private DeviceInfo deviceInfo;
    private CustomDeviceInfo customDeviceInfo;
    private Device device;
    private final Context context;
    private final ObjectMapper mapper;
    private final DeviceState phoneState;
    private final String registrationId;
    private static double preLatitude;
    private static double preLongitude;

    public DeviceInfoPayload(Context context) {
        this.context = context.getApplicationContext();
        deviceInfo = new DeviceInfo(context);
        customDeviceInfo = new CustomDeviceInfo();
        mapper = new ObjectMapper();
        registrationId = Preference.getString(context, Constants.FCM_REG_ID);
        phoneState = new DeviceState(context);
    }

    /**
     * Builds device information payload.
     *
     * @param type  - Device ownership type.
     * @param owner - Current user name.
     */
    public void build(String type, String owner) throws AndroidAgentException {
        device = new Device();
        Device.EnrolmentInfo info = new Device.EnrolmentInfo();
        //setting up basic details of the device
        info.setOwner(owner);
        info.setStatus(Device.EnrolmentInfo.Status.ACTIVE);
        info.setOwnership(Constants.OWNERSHIP_BYOD.equals(type) ? Device.EnrolmentInfo.OwnerShip.BYOD
                : Device.EnrolmentInfo.OwnerShip.COPE);
        device.setEnrolmentInfo(info);
        getInfo(true);
    }

    /**
     * This method builds the payload including device current state.
     *
     * @throws AndroidAgentException on error
     */
    public void build() throws AndroidAgentException {
        device = new Device();
        getInfo(false);
    }

    /**
     * Fetch all device runtime information.
     *
     * @throws AndroidAgentException on error
     */
    @SuppressLint("HardwareIds")
    private void getInfo(boolean includeDeviceName) throws AndroidAgentException {

        DevicePolicyManager devicePolicyManager = CommonUtils.getDevicePolicyManager(context);
        ComponentName componentName = CommonUtils.getComponentName(context);
        Long firstAvailable = null;
        String updateType = null;
        HardwarePropertiesManager hardwarePropertiesManager;

        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            if (devicePolicyManager.isProfileOwnerApp(Constants.AGENT_PACKAGE)
                    || devicePolicyManager.isDeviceOwnerApp(Constants.AGENT_PACKAGE)) {
                SystemUpdateInfo updateInfo = devicePolicyManager.getPendingSystemUpdate(componentName);
                if (updateInfo != null) {
                    switch (updateInfo.getSecurityPatchState()) {
                        case SystemUpdateInfo.SECURITY_PATCH_STATE_FALSE:
                            updateType = Constants.Device.UPDATE_TYPE_OS;
                            break;
                        case SystemUpdateInfo.SECURITY_PATCH_STATE_TRUE:
                            updateType = Constants.Device.UPDATE_TYPE_PATCH;
                            break;
                        case SystemUpdateInfo.SECURITY_PATCH_STATE_UNKNOWN:
                            updateType = Constants.Device.UPDATE_TYPE_UNKNOWN;
                            break;
                    }
                    firstAvailable = updateInfo.getReceivedTime();
                }
            }
        }

        TelephonyManager telephonyManager = (TelephonyManager) context.getSystemService(Context.TELEPHONY_SERVICE);
        if (CommonUtils.isServiceNotRunning(context, NetworkInfoService.class)) {
            Intent serviceIntent = new Intent(context, NetworkInfoService.class);
            context.startService(serviceIntent);
        }
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(new Date().getTime());
        c.add(Calendar.DATE, -30);// get Past 30 Day

        Location deviceLocation = CommonUtils.getLocation(context);
        if (device == null) {
            device = new Device();
        }
        deviceInfo = new DeviceInfo(context);
        device.setDeviceIdentifier(CommonUtils.getDeviceId(context));
        device.setDescription(deviceInfo.getDeviceName());
        if (includeDeviceName) {
            device.setName(deviceInfo.getDeviceName());
        }

        List<Device.Property> properties = new ArrayList<>();
        Device.Property property = new Device.Property();
        if (!(CommonUtils.isProfileOwner(context) && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q)) {
            long mobileDataUsage = getDataUsageHistory(telephonyManager, c.getTime().getTime(),//Past 30 days
                    new Date().getTime());// Current Date);
            long wifiDataUsage = getWiFiUsageHistory(c.getTime().getTime(), new Date().getTime());

            //Mobile Data Usage
            if (mobileDataUsage != -1) {
                property.setName(Constants.Device.MOBILE_DATA_USAGE);
                property.setValue(String.valueOf(mobileDataUsage));
                properties.add(property);
            }

            //WIFI Data Usage
            property = new Device.Property();
            property.setName(Constants.Device.WIFI_DATA_USAGE);
            property.setValue(String.valueOf(wifiDataUsage));
            properties.add(property);

            //Mobile Data Usage
            property = new Device.Property();
            property.setName(Constants.Device.DATA_USAGE_SUMMERY);
            property.setValue(buildDataUsagePayload(telephonyManager));
            properties.add(property);

            String imeiString = deviceInfo.getIMEI();
            if (imeiString != null) {
                property = new Device.Property();
                property.setName(Constants.Device.IMEI);
                property.setValue(imeiString);
                properties.add(property);
            }

            String imsiString = deviceInfo.getIMSINumber();
            if (imsiString != null) {
                property = new Device.Property();
                property.setName(Constants.Device.IMSI);
                property.setValue(imsiString);
                properties.add(property);
            }
        }

        RootChecker rootChecker = new RootChecker(context);
        property = new Device.Property();
        property.setName(Constants.Device.IS_ROOTED);
        property.setValue(String.valueOf(rootChecker.isDeviceRooted()));
        properties.add(property);

        property = new Device.Property();
        property.setName(Constants.Device.SERIAL);
        property.setValue(deviceInfo.getDeviceSerialNumber());
        properties.add(property);

        if (Preference.hasPreferenceKey(context, Constants.Device.SIM_CHANGE_HISTORY) &&
                Preference.getStringSet(context, Constants.Device.SIM_CHANGE_HISTORY) != null) {
            property = new Device.Property();
            property.setName(Constants.Device.SIM_CHANGE_DATA);
            property.setValue(Preference.getStringSet(context, Constants.Device.SIM_CHANGE_HISTORY).toString());
            properties.add(property);
            Preference.removePreference(context, Constants.Device.SIM_CHANGE_HISTORY);
        }



        property = new Device.Property();
        property.setName(Constants.Device.MAC);
        property.setValue(deviceInfo.getMACAddress());
        properties.add(property);

        String bssid = deviceInfo.getBSSID();
        if (bssid != null) {
            property = new Device.Property();
            property.setName(Constants.Device.WIFI_BSSID);
            property.setValue(bssid);
            properties.add(property);
        }

        String bluetoothMAC = deviceInfo.getBluetoothMacAddress();
        if (bluetoothMAC != null) {
            property = new Device.Property();
            property.setName(Constants.Device.BLUETOOTH_MAC);
            property.setValue(bluetoothMAC);
            properties.add(property);
        }

        try {
            property = new Device.Property();
            property.setName(Constants.Device.WIFI_TETHERING_ENABLED);
            property.setValue(String.valueOf(deviceInfo.isWiFiTetheringEnabled()));
            properties.add(property);
        } catch (AndroidAgentException e) {
            Log.w(TAG, e.getMessage(), e);
        }

        try {
            property = new Device.Property();
            property.setName(Constants.Device.USB_TETHERING_ENABLED);
            property.setValue(String.valueOf(deviceInfo.isUSBTetheringEnabled()));
            properties.add(property);
        } catch (AndroidAgentException e) {
            Log.w(TAG, e.getMessage(), e);
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT) {
            try {
                property = new Device.Property();
                property.setName(Constants.Device.BT_TETHERING_ENABLED);
                property.setValue(String.valueOf(deviceInfo.isBluetoothTetheringEnabled()));
                properties.add(property);
            } catch (AndroidAgentException e) {
                Log.w(TAG, e.getMessage(), e);
            }
        }

        property = new Device.Property();
        property.setName(Constants.Device.IP_ADDRESSES);
        property.setValue(deviceInfo.getIpAddresses());
        properties.add(property);

        try {
            property = new Device.Property();
            property.setName(Constants.Device.ACCOUNTS);
            property.setValue(deviceInfo.getAccounts());
            properties.add(property);
        } catch (AndroidAgentException e) {
            Log.e(TAG, "Unable to get accounts details.", e);
        }

        property = new Device.Property();
        property.setName(Constants.Device.MODEL);
        property.setValue(deviceInfo.getDeviceModel());
        properties.add(property);

        property = new Device.Property();
        property.setName(Constants.Device.VENDOR);
        property.setValue(deviceInfo.getDeviceManufacturer());
        properties.add(property);

        property = new Device.Property();
        property.setName(Constants.Device.OS);
        property.setValue(deviceInfo.getOsVersion());
        properties.add(property);


        property = new Device.Property();
        property.setName(Constants.Device.OS_BUILD_DATE);
        property.setValue(deviceInfo.getOSBuildDate());
        properties.add(property);

        if (firstAvailable != null && updateType != null) {
            Log.i(TAG, "Update first available: " + new Date(firstAvailable));
            Log.i(TAG, "Update type: " + updateType);
            property = new Device.Property();
            property.setName(Constants.Device.OS_UPDATE_FIRST_AVAILABILITY);
            property.setValue(String.valueOf(firstAvailable));
            properties.add(property);

            property = new Device.Property();
            property.setName(Constants.Device.OS_UPDATE_TYPE);
            property.setValue(updateType);
            properties.add(property);
        }

        if (includeDeviceName) {
            property = new Device.Property();
            property.setName(Constants.Device.NAME);
            property.setValue(deviceInfo.getDeviceName());
            properties.add(property);
        }

        if (deviceLocation != null) {

            float[] results = new float[2];
            double distance;

            double currLatitude;
            double currLongitude;
            if (preLatitude == 0 && preLongitude == 0) {
                preLatitude = deviceLocation.getLatitude();
                preLongitude = deviceLocation.getLongitude();
                currLatitude = deviceLocation.getLatitude();
                currLongitude = deviceLocation.getLongitude();
                distance = deviceLocation.distanceTo(deviceLocation);
            } else {
                currLatitude = deviceLocation.getLatitude();
                currLongitude = deviceLocation.getLongitude();
                Location.distanceBetween(preLatitude, preLongitude, currLatitude, currLongitude, results);
                distance = results[0];
                preLatitude = currLatitude;
                preLongitude = currLongitude;
            }

            float speed = deviceLocation.getSpeed();
            float bearing = deviceLocation.getBearing();
            double altitude = deviceLocation.getAltitude();

            if (currLatitude != 0 && currLongitude != 0) {
                property = new Device.Property();
                property.setName(Constants.Device.MOBILE_DEVICE_LATITUDE);
                property.setValue(String.valueOf(currLatitude));
                properties.add(property);

                property = new Device.Property();
                property.setName(Constants.Device.MOBILE_DEVICE_LONGITUDE);
                property.setValue(String.valueOf(currLongitude));
                properties.add(property);

                property = new Device.Property();
                property.setName(Constants.Device.MOBILE_DEVICE_SPEED);
                property.setValue(String.valueOf(speed));
                properties.add(property);

                property = new Device.Property();
                property.setName(Constants.Device.MOBILE_DEVICE_BEARING);
                property.setValue(String.valueOf(bearing));
                properties.add(property);

                property = new Device.Property();
                property.setName(Constants.Device.MOBILE_DEVICE_ALTITUDE);
                property.setValue(String.valueOf(altitude));
                properties.add(property);

                property = new Device.Property();
                property.setName(Constants.Device.MOBILE_DEVICE_DISTANCE);
                property.setValue(String.valueOf(distance));
                properties.add(property);
            }
        }

        if (registrationId != null) {
            property = new Device.Property();
            property.setName(Constants.Device.FCM_TOKEN);
            property.setValue(registrationId);
            properties.add(property);
        }

        List<Device.Property> deviceInfoProperties = new ArrayList<>();

        property = new Device.Property();
        property.setName(Constants.Device.ENCRYPTION_STATUS);
        property.setValue(String.valueOf(deviceInfo.isEncryptionEnabled()));
        deviceInfoProperties.add(property);

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q || CommonUtils.isDeviceOrProfileOwner(context)) {
            property = new Device.Property();
            property.setName(Constants.Device.PASSCODE_STATUS);
            property.setValue(String.valueOf(deviceInfo.isPasscodeEnabled()));
            deviceInfoProperties.add(property);
        }

        property = new Device.Property();
        property.setName(Constants.Device.MEMORY_INFO_INTERNAL_TOTAL);
        property.setValue(String.valueOf(phoneState.getTotalInternalMemorySize()));
        deviceInfoProperties.add(property);

        property = new Device.Property();
        property.setName(Constants.Device.MEMORY_INFO_INTERNAL_AVAILABLE);
        property.setValue(String.valueOf(phoneState.getAvailableInternalMemorySize()));
        deviceInfoProperties.add(property);

        property = new Device.Property();
        property.setName(Constants.Device.MEMORY_INFO_EXTERNAL_TOTAL);
        property.setValue(String.valueOf(phoneState.getTotalExternalMemorySize()));
        deviceInfoProperties.add(property);

        property = new Device.Property();
        property.setName(Constants.Device.MEMORY_INFO_EXTERNAL_AVAILABLE);
        property.setValue(String.valueOf(phoneState.getAvailableExternalMemorySize()));
        deviceInfoProperties.add(property);

        property = new Device.Property();
        property.setName(Constants.Device.NETWORK_OPERATOR);
        property.setValue(String.valueOf(deviceInfo.getNetworkOperatorName()));
        deviceInfoProperties.add(property);

        String mPhoneNumber = null;
        try {
            mPhoneNumber = deviceInfo.getPhoneNumber();
        } catch (AndroidAgentException e) {
            Log.e(TAG, "Unable to get Phone Number", e);
        }
        if (mPhoneNumber != null) {
            property = new Device.Property();
            property.setName(Constants.Device.PHONE_NUMBER);
            property.setValue(mPhoneNumber);
            deviceInfoProperties.add(property);
        }

        try {
            String network = NetworkInfoService.getNetworkStatus();
            if (network != null) {
                property = new Device.Property();
                property.setName(Constants.Device.NETWORK_INFO);
                property.setValue(network);
                properties.add(property);
            }
            if (Constants.WIFI_SCANNING_ENABLED) {
                // adding wifi scan results..
                property = new Device.Property();
                property.setName(Constants.Device.WIFI_SCAN_RESULT);
                property.setValue(NetworkInfoService.getWifiScanResult());
                properties.add(property);
            }
        } catch (AndroidAgentException e) {
            Log.e(TAG, "Error retrieving network status. " + e.getMessage());
        }

        RuntimeInfo runtimeInfo = new RuntimeInfo(context);
        String cpuInfoPayload;
        try {
            cpuInfoPayload = mapper.writeValueAsString(runtimeInfo.getCPUInfo());
        } catch (JsonProcessingException e) {
            String errorMsg = "Error occurred while parsing property CPU info object to json.";
            Log.e(TAG, errorMsg, e);
            throw new AndroidAgentException(errorMsg, e);
        }

        property = new Device.Property();
        property.setName(Constants.Device.CPU_INFO);
        property.setValue(cpuInfoPayload);
        properties.add(property);

        String ramInfoPayload;
        try {
            ramInfoPayload = mapper.writeValueAsString(runtimeInfo.getRAMInfo());
        } catch (JsonProcessingException e) {
            String errorMsg = "Error occurred while parsing property RAM info object to json.";
            Log.e(TAG, errorMsg, e);
            throw new AndroidAgentException(errorMsg, e);
        }

        property = new Device.Property();
        property.setName(Constants.Device.RAM_INFO);
        property.setValue(ramInfoPayload);
        properties.add(property);

        Power power = phoneState.getBatteryDetails();

        property = new Device.Property();
        property.setName(Constants.Device.BATTERY_LEVEL);
        int batteryLevel = Math.round(power.getLevel());
        property.setValue(String.valueOf(batteryLevel));
        deviceInfoProperties.add(property);

        List<Device.Property> batteryProperties = new ArrayList<>();
        property = new Device.Property();
        property.setName(Constants.Device.BATTERY_LEVEL);
        property.setValue(String.valueOf(power.getLevel()));
        batteryProperties.add(property);

        property = new Device.Property();
        property.setName(Constants.Device.SCALE);
        property.setValue(String.valueOf(power.getScale()));
        batteryProperties.add(property);

        property = new Device.Property();
        property.setName(Constants.Device.BATTERY_VOLTAGE);
        property.setValue(String.valueOf(power.getVoltage()));
        batteryProperties.add(property);

        property = new Device.Property();
        property.setName(Constants.Device.HEALTH);
        property.setValue(String.valueOf(power.getHealth()));
        batteryProperties.add(property);

        property = new Device.Property();
        property.setName(Constants.Device.STATUS);
        property.setValue(String.valueOf(power.getStatus()));
        batteryProperties.add(property);

        property = new Device.Property();
        property.setName(Constants.Device.PLUGGED);
        property.setValue(String.valueOf(power.getPlugged()));
        batteryProperties.add(property);

        String batteryInfoPayload;
        try {
            batteryInfoPayload = mapper.writeValueAsString(batteryProperties);
        } catch (JsonProcessingException e) {
            String errorMsg = "Error occurred while parsing property battery info object to json.";
            Log.e(TAG, errorMsg, e);
            throw new AndroidAgentException(errorMsg, e);
        }

        property = new Device.Property();
        property.setName(Constants.Device.BATTERY_INFO);
        property.setValue(batteryInfoPayload);
        properties.add(property);

        // building device info json payload
        String deviceInfoPayload;
        try {
            deviceInfoPayload = mapper.writeValueAsString(deviceInfoProperties);
        } catch (JsonProcessingException e) {
            String errorMsg = "Error occurred while parsing property object to json.";
            Log.e(TAG, errorMsg, e);
            throw new AndroidAgentException(errorMsg, e);
        }
        property = new Device.Property();
        property.setName(Constants.Device.INFO);
        property.setValue(deviceInfoPayload);
        properties.add(property);

        String afwAndroidId = Preference.getString(context, Constants
                .PreferenceFlag.GOOGLE_AFW_EMM_ANDROID_ID);
        String afwDeviceId = Preference.getString(context, Constants
                .PreferenceFlag.GOOGLE_AFW_DEVICE_ID);
        String googleManagedEmail = Preference.getString(context, Constants
                .PreferenceFlag.GOOGLE_MANAGED_EMAIL);

        if (afwAndroidId != null && afwDeviceId != null) {
            property = new Device.Property();
            property.setName(Constants.PreferenceFlag.GOOGLE_AFW_EMM_ANDROID_ID);
            property.setValue(afwAndroidId);
            properties.add(property);

            property = new Device.Property();
            property.setName(Constants.PreferenceFlag.GOOGLE_AFW_DEVICE_ID);
            property.setValue(afwDeviceId);
            properties.add(property);
        }

        if (googleManagedEmail != null) {
            property = new Device.Property();
            property.setName(Constants.PreferenceFlag.GOOGLE_MANAGED_EMAIL);
            property.setValue(googleManagedEmail);
            properties.add(property);
        }

        String crashUserId = Preference.getString(context, Constants
                .PreferenceFlag.CRASHLYTICS_USER_ID);
        if (crashUserId == null) {
            crashUserId = UUID.randomUUID().toString();
            Preference.putString(context, Constants
                    .PreferenceFlag.CRASHLYTICS_USER_ID, crashUserId);
            FirebaseCrashlytics.getInstance().setUserId(crashUserId);
        }
        property = new Device.Property();
        property.setName(Constants.PreferenceFlag.CRASHLYTICS_USER_ID);
        property.setValue(crashUserId);
        properties.add(property);

        property = new Device.Property();
        property.setName(Constants.Device.AGENT_VERSION);
        property.setValue(BuildConfig.VERSION_NAME);
        properties.add(property);

        String lockToken;
        if (Preference.hasPreferenceKey(this.context, Constants.LOCK_TOKEN)) {
            lockToken = Preference.getString(this.context, Constants.LOCK_TOKEN);
        } else {
            lockToken = CommonUtils.generateLockToken(context);
            Log.e(TAG, "no lock token regenerated");
        }
        if (lockToken != null) {
            property = new Device.Property();
            property.setName(Constants.Device.LOCK_TOKEN);
            property.setValue(lockToken);
            properties.add(property);
            //Preference.removePreference(this.context, Constants.LOCK_TOKEN);
        }

        if (Preference.hasPreferenceKey(this.context, Constants.PreferenceFlag.OWNERSHIP_TYPE)) {
            String ownershipType = Preference.getString(this.context, Constants.PreferenceFlag.OWNERSHIP_TYPE);
            if (ownershipType != null) {
                property = new Device.Property();
                property.setName(Constants.PreferenceFlag.OWNERSHIP_TYPE);
                property.setValue(ownershipType);
                properties.add(property);
            }
        }
        if (Preference.hasPreferenceKey(this.context, Constants.SCREEN_USAGE_TRACK_ENABLE)) {
            getUsage(context);
            int date;
            Calendar calendar = Calendar.getInstance();
            date = calendar.get(Calendar.DATE);
            if (Preference.hasPreferenceKey(context, Constants.CURRENT_DATE)
                    && Preference.getInt(context, Constants.CURRENT_DATE) != date) {
                property = new Device.Property();
                property.setName(Constants.PreferenceFlag.APP_SCREEN_USAGE);
                property.setValue(Preference.getString(context, Constants.APP_USAGE_DATA));
                properties.add(property);
                Preference.removePreference(context, Constants.CURRENT_DATE);
            }
        }

        if (Preference.hasPreferenceKey(context, Constants.PreferenceCOSUProfile.OFFLINE_KIOSK_EXIT_USED) &&
                Preference.getBoolean(context, Constants.PreferenceCOSUProfile.OFFLINE_KIOSK_EXIT_USED)) {
            String randomKey = RandomStringUtils.randomAlphanumeric(8);
            Preference.putString(context, Constants.OFFLINE_UNREGISTER_KEY, randomKey);
            property = new Device.Property();
            property.setName(Constants.OFFLINE_UNREGISTER_KEY);
            property.setValue(randomKey);
            properties.add(property);
            Preference.putBoolean(context, Constants.PreferenceCOSUProfile.OFFLINE_KIOSK_EXIT_USED, false);
        } else if (!Preference.hasPreferenceKey(context, Constants.OFFLINE_UNREGISTER_KEY)) {
            String randomKey = RandomStringUtils.randomAlphanumeric(8);
            Preference.putString(context, Constants.OFFLINE_UNREGISTER_KEY, randomKey);
            property = new Device.Property();
            property.setName(Constants.OFFLINE_UNREGISTER_KEY);
            property.setValue(randomKey);
            properties.add(property);
        } else {
            property = new Device.Property();
            property.setName(Constants.OFFLINE_UNREGISTER_KEY);
            property.setValue(Preference.getString(context, Constants.OFFLINE_UNREGISTER_KEY));
            properties.add(property);
        }

        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.N &&
                CommonUtils.isDeviceOrProfileOwner(context)) {
            hardwarePropertiesManager = context.getApplicationContext().getSystemService(HardwarePropertiesManager.class);

            try {
                float[] batteryTemp = hardwarePropertiesManager.getDeviceTemperatures(HardwarePropertiesManager.DEVICE_TEMPERATURE_BATTERY,
                        HardwarePropertiesManager.TEMPERATURE_CURRENT);
                if (batteryTemp.length != 0) {
                    property = new Device.Property();
                    property.setName(Constants.HardwareProperties.DEVICE_TEMPERATURE_BATTERY);
                    property.setValue(String.valueOf(batteryTemp[0]));
                    properties.add(property);
                }
            } catch (SecurityException e) {
                Log.w(TAG, e.getMessage(), e);
            }

            try {
                float[] cpuTemp = hardwarePropertiesManager.getDeviceTemperatures(HardwarePropertiesManager.DEVICE_TEMPERATURE_CPU,
                        HardwarePropertiesManager.TEMPERATURE_CURRENT);
                if (cpuTemp.length != 0) {
                    property = new Device.Property();
                    property.setName(Constants.HardwareProperties.DEVICE_TEMPERATURE_CPU);
                    property.setValue(String.valueOf(cpuTemp[0]));
                    properties.add(property);
                }
            } catch (SecurityException e) {
                Log.w(TAG, e.getMessage(), e);
            }

            try {
                float[] gpuTemp = hardwarePropertiesManager.getDeviceTemperatures(HardwarePropertiesManager.DEVICE_TEMPERATURE_GPU,
                        HardwarePropertiesManager.TEMPERATURE_CURRENT);
                if (gpuTemp.length != 0) {
                    property = new Device.Property();
                    property.setName(Constants.HardwareProperties.DEVICE_TEMPERATURE_GPU);
                    property.setValue(String.valueOf(gpuTemp[0]));
                    properties.add(property);
                }
            } catch (SecurityException e) {
                Log.w(TAG, e.getMessage(), e);
            }

            try {
                float[] skinTemp = hardwarePropertiesManager.getDeviceTemperatures(HardwarePropertiesManager.DEVICE_TEMPERATURE_SKIN,
                        HardwarePropertiesManager.TEMPERATURE_CURRENT);
                if (skinTemp.length != 0) {
                    property = new Device.Property();
                    property.setName(Constants.HardwareProperties.DEVICE_TEMPERATURE_SKIN);
                    property.setValue(String.valueOf(skinTemp[0]));
                    properties.add(property);
                }
            } catch (SecurityException e) {
                Log.w(TAG, e.getMessage(), e);
            }

            try {
                float[] fanSpeed = hardwarePropertiesManager.getFanSpeeds();
                if (fanSpeed.length != 0) {
                    property = new Device.Property();
                    property.setName(Constants.HardwareProperties.DEVICE_FAN_SPEED);
                    property.setValue(String.valueOf(fanSpeed[0]));
                    properties.add(property);
                }
            } catch (SecurityException e) {
                Log.w(TAG, e.getMessage(), e);
            }

            try {
                CpuUsageInfo[] cpuUsage = hardwarePropertiesManager.getCpuUsages();
                long timeTot = 0, timeAvg;
                if (cpuUsage.length != 0) {
                    for (CpuUsageInfo cpuUsageInfo : cpuUsage) {
                        timeTot = timeTot + cpuUsageInfo.getTotal();
                    }
                    timeAvg = timeTot / cpuUsage.length;
                    property = new Device.Property();
                    property.setName(Constants.HardwareProperties.DEVICE_AVERAGE_CPU_USAGE);
                    // Average CPU active time in milliseconds since the system last booted.
                    property.setValue(String.valueOf(timeAvg));
                    properties.add(property);
                }
            } catch (SecurityException e) {
                Log.w(TAG, e.getMessage(), e);
            }

            try {
                property = new Device.Property();
                property.setName(Constants.Device.TIME_SINCE_LAST_REBOOT);
                property.setValue(String.valueOf(SystemClock.elapsedRealtime()));
                properties.add(property);
            } catch (SecurityException e) {
                Log.w(TAG, e.getMessage(), e);
            }

            try {
                long time = System.currentTimeMillis() - SystemClock.elapsedRealtime();
                property = new Device.Property();
                property.setName(Constants.Device.TIME_LAST_REBOOT);
                property.setValue(String.valueOf(time));
                properties.add(property);
            } catch (SecurityException e) {
                Log.w(TAG, e.getMessage(), e);
            }
            try {
                property = new Device.Property();
                property.setName(Constants.Device.CUSTOM_FIRMWARE_KEY);
                property.setValue(customDeviceInfo.getFirmwareVersion(context));
                properties.add(property);
            } catch (SecurityException e) {
                Log.w(TAG, e.getMessage(), e);
            }
            try {
                property = new Device.Property();
                property.setName(Constants.Device.CUSTOM_FIRMWARE_SYSTEM_KEY);
                property.setValue(customDeviceInfo.getFirmwareSystemVersion());
                properties.add(property);
            } catch (SecurityException e) {
                Log.w(TAG, e.getMessage(), e);
            }
            try {
                property = new Device.Property();
                property.setName(Constants.Device.CUSTOM_FIRMWARE_APP_KEY);
                property.setValue(customDeviceInfo.getFirmwareAppVersion());
                properties.add(property);
            } catch (SecurityException e) {
                Log.w(TAG, e.getMessage(), e);
            }
        }

        device.setProperties(properties);
    }

    /**
     * Returns the final payload.
     *
     * @return - Device info payload as a string.
     */
    public String getDeviceInfoPayload() {
        try {
            if (Constants.DEBUG_MODE_ENABLED) {
                Log.d(TAG, "device info " + device.toJSON());
            }
            return device.toJSON();
        } catch (AndroidAgentException e) {
            Log.e(TAG, "Error occurred while building device info payload.", e);
        }
        return null;
    }

    private String buildDataUsagePayload(TelephonyManager telephonyManager) throws AndroidAgentException {
        long lastHourStart = DateUtils.getLastHourMinute(0, 0);
        long lastHourEnd = DateUtils.getLastHourMinute(59, 59);
        long lastDayStart = DateUtils.getMinuteOfADay(-1, 0, 0, 0);
        long lastDayEnd = DateUtils.getMinuteOfADay(-1, 23, 59, 59);
        long lastHourMobileUse = getDataUsageHistory(telephonyManager, lastHourStart, lastHourEnd);
        long lastDayMobileUse = getDataUsageHistory(telephonyManager, lastDayStart, lastDayEnd);
        long lastHourWiFiUse = getWiFiUsageHistory(lastHourStart, lastHourEnd);
        long lastDayWiFiUse = getWiFiUsageHistory(lastDayStart, lastDayEnd);

        DataUsage dataUsage = new DataUsage();
        dataUsage.setDailyWifiData(lastDayWiFiUse);
        dataUsage.setHourlyWifiData(lastHourWiFiUse);
        if (lastDayMobileUse != -1) {
            dataUsage.setDailyMobileData(lastDayMobileUse);
        }
        if (lastHourMobileUse != -1) {
            dataUsage.setHourlyMobileData(lastHourMobileUse);
        }
        return CommonUtils.toJSON(dataUsage);

    }

    @SuppressLint("HardwareIds")
    private long getDataUsageHistory(TelephonyManager telephonyManager, long start, long end) {
        long mobileDataUsage = 0;
        String subscriberId = deviceInfo.getIMSINumber();
        if (subscriberId != null) {
            mobileDataUsage = CommonUtils.getDataUsageSummery(
                    context,
                    ConnectivityManager.TYPE_MOBILE,
                    subscriberId,
                    start,
                    end
            );
        } else {
            mobileDataUsage = -1;
        }

        return mobileDataUsage;
    }

    private long getWiFiUsageHistory(long start, long end) {
        return CommonUtils.getDataUsageSummery(
                context,
                ConnectivityManager.TYPE_WIFI,
                "",
                start,
                end
        );
    }

    private void getUsage(Context context) {

        long time; //current time
        long dayStartTime; //00.01 AM
        long timeInForeground; //Application foreground time
        time = System.currentTimeMillis();
        long timestamp = System.currentTimeMillis();

        Calendar date = Calendar.getInstance();
        date.setTimeInMillis(time);
        int today = date.get(Calendar.DATE);
        if (!Preference.hasPreferenceKey(context, Constants.CURRENT_DATE)) {
            Preference.putInt(context, Constants.CURRENT_DATE, today);
        }

        // creating start time of the day 00.01 am
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        dayStartTime = cal.getTimeInMillis();

        JSONObject appDataSet = new JSONObject();
        JSONArray appsDataArray = new JSONArray();

        String requiredPackageNames = Preference.getString(context, Constants.SCREEN_USAGE_TRACKED_PACKAGES);
        List<String> appList = Arrays.asList(requiredPackageNames.split(Constants.COMMA_SYMBOL));

        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.LOLLIPOP) {
            UsageStatsManager usageStatsManager = (UsageStatsManager) context
                    .getSystemService(Context.USAGE_STATS_SERVICE);
            List<UsageStats> stats = usageStatsManager.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, dayStartTime, time);
            if (stats != null) {
                try {
                    for (UsageStats usageStats : stats) {
                        String packageName = usageStats.getPackageName();
                        for (int i = 0; i < appList.size(); i++) {
                            if (packageName.equals(appList.get(i))) {
                                timeInForeground = usageStats.getTotalTimeInForeground();
                                JSONObject appData = new JSONObject();
                                try {
                                    appData.put(Constants.APP_USAGE_APP_ID, packageName);
                                    appData.put(Constants.APP_USAGE_DATA_USAGE, timeInForeground);
                                    appData.put(Constants.APP_USAGE_APP_NAME, CommonUtils.getAppNameFromPackage(packageName, context));
                                    appsDataArray.put(appData);
                                } catch (JSONException e) {
                                    Log.e(TAG, "Error occurred while building app usage payload");
                                }
                            }
                        }
                    }
                    appDataSet.put(String.valueOf(timestamp), appsDataArray);
                } catch (JSONException e) {
                    Log.e(TAG, "Error occurred while building app usage payload");
                }
            }
        }
        if (Preference.getInt(context, Constants.CURRENT_DATE) == today) {
            Preference.putString(context, Constants.APP_USAGE_DATA, appDataSet.toString());
        }
    }
}
