 /*
 *  Copyright (c) 2020, Entgra (Pvt) Ltd. (http://entgra.io) All Rights Reserved.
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
package org.wso2.iot.agent.beans;

public class DataUsage {
    long hourlyMobileData;
    long hourlyWifiData;
    long dailyMobileData;
    long dailyWifiData;

    public long getHourlyMobileData() {
        return hourlyMobileData;
    }

    public void setHourlyMobileData(long hourlyMobileData) {
        this.hourlyMobileData = hourlyMobileData;
    }

    public long getHourlyWifiData() {
        return hourlyWifiData;
    }

    public void setHourlyWifiData(long hourlyWifiData) {
        this.hourlyWifiData = hourlyWifiData;
    }

    public long getDailyMobileData() {
        return dailyMobileData;
    }

    public void setDailyMobileData(long dailyMobileData) {
        this.dailyMobileData = dailyMobileData;
    }

    public long getDailyWifiData() {
        return dailyWifiData;
    }

    public void setDailyWifiData(long dailyWifiData) {
        this.dailyWifiData = dailyWifiData;
    }

}
