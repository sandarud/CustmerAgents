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

package org.wso2.iot.agent.utils;

import java.math.BigDecimal;
import java.math.RoundingMode;

public class UnitConversionUtil {

    private static final int SCALE_TWO = 2;
    private static final int SCALE_ONE = 1;

    public static final int BYTES_IN_A_MB = 1048576;
    public static final int BYTES_IN_A_GB = 1073741824;
    public static final int BYTES_IN_A_KB = 1000;
    public static final int MS_IN_A_SEC = 1000;

    /**
     * Returns the string formatted value for  the bytes in GB.
     *
     * @param byteValue - Memory in bytes.
     * @return - Memory formatted into GB.
     */
    public static double formatSizeInGb(double byteValue) {
        double gbValue = (byteValue / BYTES_IN_A_GB);
        BigDecimal roundedValue = new BigDecimal(gbValue).setScale(SCALE_TWO, RoundingMode.HALF_EVEN);
        gbValue = roundedValue.doubleValue();

        return gbValue;
    }

    public static double toTwoDecimal(double val) {
        BigDecimal roundedValue = new BigDecimal(val).setScale(SCALE_TWO, RoundingMode.HALF_EVEN);
        return roundedValue.doubleValue();
    }

    public static double msToSeconds(long val) {
        long secs = val / MS_IN_A_SEC;
        return toTwoDecimal(secs);
    }

    public static double toOneDecimal(double val) {
        BigDecimal roundedValue = new BigDecimal(val).setScale(SCALE_ONE, RoundingMode.HALF_EVEN);
        return roundedValue.doubleValue();
    }

    /**
     * Returns the string formatted value for the bytes in MB.
     *
     * @param byteValue - Memory in bytes.
     * @return - Memory formatted into GB.
     */
    public static double formatSizeInMb(double byteValue) {
        double gbValue = (byteValue / BYTES_IN_A_MB);
        BigDecimal roundedValue = new BigDecimal(gbValue).setScale(SCALE_TWO, RoundingMode.HALF_EVEN);
        gbValue = roundedValue.doubleValue();

        return gbValue;
    }

    public static String formatSizeInMbOrGB(double byteValue) {
        String bytes;
        if (BYTES_IN_A_GB <= byteValue) {
            bytes = formatSizeInGb(byteValue) + "GB";
        } else {
            bytes = formatSizeInMb(byteValue) + "MB";
        }
        return bytes;
    }

    public static String convertBytesToOther(double byteValue) {
        String bytes = "";
        if (BYTES_IN_A_GB <= byteValue) {
            bytes = toTwoDecimal(byteValue / BYTES_IN_A_GB) + "GB";
        } else if (BYTES_IN_A_MB <= byteValue) {
            bytes = toTwoDecimal(byteValue / BYTES_IN_A_MB) + "MB";
        } else if (BYTES_IN_A_KB <= byteValue) {
            bytes = toTwoDecimal(byteValue / BYTES_IN_A_KB) + "KB";
        } else {
            bytes+= "B";
        }
        return bytes;
    }

    /**
     * Convert Bytes to Megabytes
     *
     * @param byteValue - Memory in bytes.
     * @return - Memory formatted into MB.
     */
    public static long bytesToMB(long byteValue) {
        return byteValue * BYTES_IN_A_MB;
    }

    /**
     * Convert Bytes to Megabytes
     *
     * @param byteValue - Memory in bytes.
     * @return - Memory formatted into GB.
     */
    public static long bytesToGB(long byteValue) {
        return byteValue * BYTES_IN_A_GB;
    }
}
