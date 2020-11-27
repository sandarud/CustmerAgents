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

    private static final int SCALE = 2;

    public static final int BYTES_IN_A_MB = 1048576;
    public static final int BYTES_IN_A_GB = 1073741824;

    /**
     * Returns the string formatted value for  the bytes in GB.
     *
     * @param byteValue - Memory in bytes.
     * @return - Memory formatted into GB.
     */
    public static double formatSizeInGb(double byteValue) {
        double gbValue = (byteValue / BYTES_IN_A_GB);
        BigDecimal roundedValue = new BigDecimal(gbValue).setScale(SCALE, RoundingMode.HALF_EVEN);
        gbValue = roundedValue.doubleValue();

        return gbValue;
    }

    /**
     * Returns the string formatted value for the bytes in MB.
     *
     * @param byteValue - Memory in bytes.
     * @return - Memory formatted into GB.
     */
    public static double formatSizeInMb(double byteValue) {
        double gbValue = (byteValue / BYTES_IN_A_MB);
        BigDecimal roundedValue = new BigDecimal(gbValue).setScale(SCALE, RoundingMode.HALF_EVEN);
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
