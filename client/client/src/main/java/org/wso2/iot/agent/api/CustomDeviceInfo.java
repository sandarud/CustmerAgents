package org.wso2.iot.agent.api;

import android.content.Context;
import android.os.Build;
import android.os.vibrator.StepSegment;
import android.util.Log;

import org.wso2.iot.agent.utils.CommonUtils;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;

import java.util.Comparator;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * This class used to get firmware version from custom avn device
 */
public class CustomDeviceInfo {
    private static final String TAG = DeviceInfo.class.getSimpleName();
    static String contents = CommonUtils.readTextFile("/etc/softwareVersion.txt");


    public static String getFirmwareVersion(Context context) {
        String buildId = Build.ID.toUpperCase();
        String fwAppVersion;
        String fwSystemVersion;
        String fwCombinedVersion;

        try {
            fwSystemVersion = getFirmwareVersionFromStringPattern(buildId);
            fwAppVersion = getFirmwareVersionFromStringPattern(contents);
            fwCombinedVersion = fwSystemVersion + fwAppVersion;
            Log.d(TAG, fwCombinedVersion);
            return fwCombinedVersion;

        } catch (Exception e) {
            Log.e(TAG, "Error wile getting " + e);
            return "Not Available";
        }
    }

    private static String getFirmwareVersionFromStringPattern(String inputString) throws Exception {
        final Pattern pattern = Pattern.compile("(\\d+\\.\\d+\\.\\d+)_[A-Z0-9]{4,}_\\d{6}");
        final Matcher matcher = pattern.matcher(inputString);

        if (matcher.find() && matcher.groupCount() == 1) {
            return (matcher.group(1).replaceAll("\\.", ""));
        }
        Log.e(TAG, "InputString does not match required pattern: " + inputString);
        return null;
    }

    public static String getFirmwareAppVersion() {
        return contents.replace("\n", "");
    }

    public static String getFirmwareSystemVersion() {
        return Build.ID.toUpperCase();
    }

}
