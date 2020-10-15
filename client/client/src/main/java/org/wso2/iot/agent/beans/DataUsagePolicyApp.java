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

package org.wso2.iot.agent.beans;

public class DataUsagePolicyApp {
    String packageName;
    int allowedData;
    String allowedDataType;
    String networkType;
    int periodTimeType;
    int periodTime;
    boolean allowBlock;

    public boolean isAllowBlock() {
        return allowBlock;
    }

    public void setAllowBlock(boolean allowBlock) {
        this.allowBlock = allowBlock;
    }

    public String getPackageName() {
        return packageName;
    }

    public void setPackageName(String packageName) {
        this.packageName = packageName;
    }

    public int getAllowedData() {
        return allowedData;
    }

    public void setAllowedData(int allowedData) {
        this.allowedData = allowedData;
    }

    public String getAllowedDataType() {
        return allowedDataType;
    }

    public void setAllowedDataType(String allowedDataType) {
        this.allowedDataType = allowedDataType;
    }

    public String getNetworkType() {
        return networkType;
    }

    public void setNetworkType(String networkType) {
        this.networkType = networkType;
    }

    public int getPeriodTimeType() {
        return periodTimeType;
    }

    public void setPeriodTimeType(int periodTimeType) {
        this.periodTimeType = periodTimeType;
    }

    public int getPeriodTime() {
        return periodTime;
    }

    public void setPeriodTime(int periodTime) {
        this.periodTime = periodTime;
    }

}
