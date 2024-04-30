/*
 * Copyright (C) 2024. Entgra (Pvt) Ltd, https://entgra.io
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

public class ScreenUsagePolicyApp {
    String packageName;
    int allowedTime;
    String allowedTimeType;
    int periodTimeType;

    public String getPackageName() {
        return packageName;
    }

    public void setPackageName(String packageName) {
        this.packageName = packageName;
    }

    public int getAllowedTime() {
        return allowedTime;
    }

    public void setAllowedTime(int allowedTime) {
        this.allowedTime = allowedTime;
    }

    public String getAllowedTimeType() {
        return allowedTimeType;
    }

    public void setAllowedTimeType(String allowedTimeType) {
        this.allowedTimeType = allowedTimeType;
    }

    public int getPeriodTimeType() {
        return periodTimeType;
    }

    public void setPeriodTimeType(int periodTimeType) {
        this.periodTimeType = periodTimeType;
    }

}
