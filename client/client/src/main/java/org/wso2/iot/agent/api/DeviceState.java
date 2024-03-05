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
package org.wso2.iot.agent.api;

import android.app.ActivityManager;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.BatteryManager;
import android.util.Log;

import androidx.core.content.ContextCompat;

import org.wso2.iot.agent.beans.Power;
import org.wso2.iot.agent.utils.Response;
import org.wso2.iot.agent.utils.UnitConversionUtil;

import java.io.File;

/**
 * This class represents all the functionalities related to the retrieval of
 * the device state (battery, memory status etc).
 */
public class DeviceState {

    public static final String AC = "AC";
    public static final String CHARGING = "CHARGING";
    public static final String CHARGING_USB = "USB";

    private static final String TAG = DeviceState.class.getSimpleName();

    private static String GOOD_CONDITION;
    private static String DEAD;
    private static String OVER_VOLTAGE;
    private static String OVER_HEAT;
    private static String FAILURE;
    private static String UNKNOWN;
    private static String WIRELESS;
    private static String USB;
    private static String DOCK;
    private static String COLD;

    private final Context context;
    private final DeviceInfo info;
    private final File dataDirectory;
    private File[] externalStorageDirectoryList;
    private static final int DEFAULT_LEVEL = -1;
    private static final int SCALE = 2;
    private static final int MEMORY_NOT_AVAILABLE = 0;
    private static final double GB_DIVIDER = 1073741824;
    private static final String INTERNAL_STORAGE_PATH = "storage/emulated/0";

    public DeviceState(Context context) {
        this.context = context;
        this.info = new DeviceInfo(context);
        this.dataDirectory = new File(context.getFilesDir().getAbsoluteFile().toString());
        if (externalMemoryAvailable()) {
            this.externalStorageDirectoryList = ContextCompat.getExternalFilesDirs(context, null);
        }
        GOOD_CONDITION = "Good Condition";
        DEAD = "Dead";
        OVER_VOLTAGE = "Over Voltage";
        OVER_HEAT = "Over Voltage";
        FAILURE = "Failure";
        UNKNOWN = "Unknown";
        WIRELESS = "Wireless";
        DOCK = "Dock";
        USB = "USB";
        COLD = "Cold";
    }

    /**
     * Returns whether the external memory is available or not.
     *
     * @return - External memory status.
     */
    private boolean externalMemoryAvailable() {
        return android.os.Environment.getExternalStorageState()
                .equals(android.os.Environment.MEDIA_MOUNTED);
    }

    /**
     * Returns the available internal memory size.
     *
     * @return - Available internal memory size.
     */
    public double getAvailableInternalMemorySize() {
        long freeBytesInternal = dataDirectory.getFreeSpace();
        return UnitConversionUtil.formatSizeInGb(freeBytesInternal);
    }

    /**
     * Returns the total internal memory size.
     *
     * @return - Total internal memory size.
     */
    public double getTotalInternalMemorySize() {
        long totalBytesInternal = dataDirectory.getTotalSpace();
        return UnitConversionUtil.formatSizeInGb(totalBytesInternal);
    }

    /**
     * Returns the available external memory size.
     *
     * @return - Available external memory size.
     */
    public double getAvailableExternalMemorySize() {
        long freeBytesExternal = 0;
        if (externalMemoryAvailable()) {
            for (File dir : externalStorageDirectoryList) {
                if (dir != null && !dir.getAbsolutePath().contains(INTERNAL_STORAGE_PATH)) {
                    freeBytesExternal += dir.getFreeSpace();
                }
            }
            return UnitConversionUtil.formatSizeInGb(freeBytesExternal);
        } else {
            return MEMORY_NOT_AVAILABLE;
        }
    }

    /**
     * Returns the total external memory size.
     *
     * @return - Total external memory size.
     */
    public double getTotalExternalMemorySize() {
        long totalBytesExternal = 0;
        if (externalMemoryAvailable()) {
            for (File dir : externalStorageDirectoryList) {
                if (dir != null && !dir.getAbsolutePath().contains(INTERNAL_STORAGE_PATH)) {
                    totalBytesExternal += dir.getTotalSpace();
                }
            }
            return UnitConversionUtil.formatSizeInGb(totalBytesExternal);
        } else {
            return MEMORY_NOT_AVAILABLE;
        }
    }

    /**
     * Returns the available RAM memory size.
     *
     * @return - available RAM memory size.
     */
    public double getAvailableRAMMemorySize() {
        ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
        ActivityManager activityManager = (ActivityManager) context.getSystemService(Context.ACTIVITY_SERVICE);
        if (activityManager != null) {
            activityManager.getMemoryInfo(mi);
            return UnitConversionUtil.formatSizeInGb(mi.availMem);
        } else {
            Log.e(TAG, "Activity manager unavailable.");
            return -1;
        }
    }

    /**
     * Returns the total RAM memory size.
     *
     * @return - Total RAM memory size.
     */
    public double getTotalRAMMemorySize() {
        ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
        ActivityManager activityManager = (ActivityManager) context.getSystemService(Context.ACTIVITY_SERVICE);
        if (activityManager != null) {
            activityManager.getMemoryInfo(mi);
            return UnitConversionUtil.formatSizeInGb(mi.totalMem);
        } else {
            Log.e(TAG, "Activity manager unavailable.");
            return -1;
        }
    }

    /**
     * Returns true if the device is compatible to run the agent.
     *
     * @return - Device compatibility status.
     */
    public Response evaluateCompatibility() {
        if (org.wso2.iot.agent.utils.Constants.ALLOW_ROOTED) {
            return Response.COMPATIBLE;
        }
        boolean isRooted = info.isRooted();
        if (isRooted) {
            return Response.INCOMPATIBLE_ROOT;
        }
        return Response.COMPATIBLE;
    }

    /**
     * Returns true if the device is compatible to Android For Work (Managed Profile Feature).
     *
     * @return - Device AndroidForWork-Compatibility status
     */
    public Response evaluateAndroidForWorkCompatibility() {
        return Response.ANDROID_FOR_WORK_COMPATIBLE;
    }

    /**
     * Returns the device battery information.
     *
     * @return Battery object representing battery data.
     */
    public Power getBatteryDetails() {
        Power power = new Power();
        Intent batteryIntent = context.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        int level = 0;
        int scale = 0;
        int plugState = 0;
        int healthState = 0;
        int temperature = 0;
        int voltage = 0;
        int status = 0;

        if (batteryIntent != null) {
            level = batteryIntent.getIntExtra(BatteryManager.EXTRA_LEVEL, DEFAULT_LEVEL);
            scale = batteryIntent.getIntExtra(BatteryManager.EXTRA_SCALE, DEFAULT_LEVEL);
            plugState = batteryIntent.getIntExtra(BatteryManager.EXTRA_PLUGGED, DEFAULT_LEVEL);
            healthState = batteryIntent.getIntExtra(BatteryManager.EXTRA_HEALTH, DEFAULT_LEVEL);
            status = batteryIntent.getIntExtra(BatteryManager.EXTRA_STATUS, DEFAULT_LEVEL);
            voltage = batteryIntent.getIntExtra(BatteryManager.EXTRA_VOLTAGE, DEFAULT_LEVEL);
            temperature = batteryIntent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, DEFAULT_LEVEL);
        }

        power.setLevel(level);
        power.setScale(scale);
        power.setPlugged(getPlugType(status, plugState));
        power.setHealth(getHealth(healthState));
        power.setVoltage(voltage);
        power.setStatus(getStatus(status));
        power.setTemperature(temperature/10);
        power.setCurrentAverage(5);
        return power;
    }

    /**
     * Conversion from plugged type int to String can be done through this method.
     *
     * @param status Battery charging status
     * @param plugged integer representing the plugged type.
     * @return String representing the plugged type.
     */
    private String getPlugType(int status, int plugged) {
        String plugType = UNKNOWN;
        if (status == BatteryManager.BATTERY_STATUS_DISCHARGING) {
            return "Not Plugged";
        }
        switch (plugged) {
            case BatteryManager.BATTERY_PLUGGED_AC:
                plugType = AC;
                break;
            case BatteryManager.BATTERY_PLUGGED_USB:
                plugType = USB;
                break;
            case BatteryManager.BATTERY_PLUGGED_WIRELESS:
                plugType = WIRELESS;
                break;
            case BatteryManager.BATTERY_PLUGGED_DOCK:
                plugType = DOCK;
                break;
        }
        return plugType;
    }

    /**
     * Conversion from health condition int to String can be done through this method.
     *
     * @param health integer representing the health condition.
     * @return String representing the health condition.
     */
    private String getHealth(int health) {
        String healthString = UNKNOWN;
        switch (health) {
            case BatteryManager.BATTERY_HEALTH_COLD:
                healthString = COLD;
                break;
            case BatteryManager.BATTERY_HEALTH_DEAD:
                healthString = DEAD;
                break;
            case BatteryManager.BATTERY_HEALTH_GOOD:
                healthString = GOOD_CONDITION;
                break;
            case BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE:
                healthString = OVER_VOLTAGE;
                break;
            case BatteryManager.BATTERY_HEALTH_OVERHEAT:
                healthString = OVER_HEAT;
                break;
            case BatteryManager.BATTERY_HEALTH_UNSPECIFIED_FAILURE:
                healthString = FAILURE;
                break;
        }
        return healthString;
    }

    private String getStatus(int health) {
        String batteryStatus = "Not Found";
        switch (health) {
            case BatteryManager.BATTERY_STATUS_UNKNOWN:
                batteryStatus = UNKNOWN;
                break;
            case BatteryManager.BATTERY_STATUS_CHARGING:
                batteryStatus = "Charging";
                break;
            case BatteryManager.BATTERY_STATUS_DISCHARGING:
                batteryStatus = "Discharging";
                break;
            case BatteryManager.BATTERY_STATUS_NOT_CHARGING:
                batteryStatus = "Not Charging";
                break;
            case BatteryManager.BATTERY_STATUS_FULL:
                batteryStatus = "Full";
                break;
        }
        return batteryStatus;
    }
}
