/*
 * Copyright (c) 2014, WSO2 Inc. (http://www.wso2.org) All Rights Reserved.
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
 *
 *
 *  Copyright (c) 2018, Entgra (Pvt) Ltd. (http://www.wso2.org) All Rights Reserved.
 *
 *  Entgra (Pvt) Ltd licenses this file to you under the Apache License,
 *  Version 2.0 (the "License"); you may not use this file except
 *  in compliance with the License.
 *  You may obtain a copy of the License at
 *
 *  http://www.apache.org/licenses/LICENSE-2.0
 *
 *  Unless required by applicable law or agreed to in writing,
 *  software distributed under the License is distributed on an
 *  "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 *  KIND, either express or implied. See the License for the
 *  specific language governing permissions and limitations
 *  under the License.
 */
package org.wso2.iot.agent.api;

import android.app.ActivityManager;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.res.Resources;
import android.os.BatteryManager;
import android.support.v4.content.ContextCompat;
import android.util.Log;

import org.wso2.iot.agent.R;
import org.wso2.iot.agent.beans.Power;
import org.wso2.iot.agent.proxy.utils.Constants;
import org.wso2.iot.agent.utils.Preference;
import org.wso2.iot.agent.utils.Response;

import java.io.File;
import java.math.BigDecimal;
import java.math.RoundingMode;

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
    private static String COLD;

    private Context context;
    private DeviceInfo info;
    private File dataDirectory;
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
        GOOD_CONDITION = context.getString(R.string.device_status_good_condition);
        DEAD = context.getString(R.string.device_status_dead);
        OVER_VOLTAGE = context.getString(R.string.device_status_over_voltage);
        OVER_HEAT = context.getString(R.string.device_status_over_voltage);
        FAILURE = context.getString(R.string.device_status_failure);
        UNKNOWN = context.getString(R.string.device_status_unknown);
        WIRELESS = context.getString(R.string.device_status_wireless);
        USB = context.getString(R.string.device_status_usb);
        COLD = context.getString(R.string.device_status_cold);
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
        return formatSizeInGb(freeBytesInternal);
    }

    /**
     * Returns the total internal memory size.
     *
     * @return - Total internal memory size.
     */
    public double getTotalInternalMemorySize() {
        long totalBytesInternal = dataDirectory.getTotalSpace();
        return formatSizeInGb(totalBytesInternal);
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
            return formatSizeInGb(freeBytesExternal);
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
            return formatSizeInGb(totalBytesExternal);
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
            return formatSizeInGb(mi.availMem);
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
            return formatSizeInGb(mi.totalMem);
        } else {
            Log.e(TAG, "Activity manager unavailable.");
            return -1;
        }
    }


    /**
     * Returns the string formatted value for the size.
     *
     * @param byteValue - Memory in bytes.
     * @return - Memory formatted into GB.
     */
    public double formatSizeInGb(double byteValue) {
        double gbValue = (byteValue / GB_DIVIDER);
        BigDecimal roundedValue = new BigDecimal(gbValue).setScale(SCALE, RoundingMode.HALF_EVEN);
        gbValue = roundedValue.doubleValue();

        return gbValue;
    }

    /**
     * Returns true if the device is compatible to run the agent.
     *
     * @return - Device compatibility status.
     */
    public Response evaluateCompatibility() {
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
        if (batteryIntent != null) {
            level = batteryIntent.getIntExtra(BatteryManager.EXTRA_LEVEL, DEFAULT_LEVEL);
            scale = batteryIntent.getIntExtra(BatteryManager.EXTRA_SCALE, DEFAULT_LEVEL);
            plugState = batteryIntent.getIntExtra(BatteryManager.EXTRA_PLUGGED, DEFAULT_LEVEL);
            healthState = batteryIntent.getIntExtra(BatteryManager.EXTRA_HEALTH, DEFAULT_LEVEL);
        }

        power.setLevel(level);
        power.setScale(scale);
        power.setPlugged(getPlugType(plugState));
        power.setHealth(getHealth(healthState));
        return power;
    }

    /**
     * Conversion from plugged type int to String can be done through this method.
     *
     * @param plugged integer representing the plugged type.
     * @return String representing the plugged type.
     */
    private String getPlugType(int plugged) {
        String plugType = UNKNOWN;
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
}
