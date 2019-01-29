/*
 * Copyright (c) 2018, Entgra (pvt) Ltd. (http://entgra.io)
 *
 * All Rights Reserved.
 *
 * Entgra (pvt) Ltd. licenses this file to you under the Apache License,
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
 */

package org.wso2.iot.agent.beans;

/**
 * This class hold the data consumption values on
 * mobile data and wifi
 * and also date time spent on mobile data and wifi
 */
@SuppressWarnings("unused")
public class NetworkStateInfo {

    private String date;
    private long wifiConsumption;
    private long mobileDataConsumption;
    private long totalDataConsumption;
    private String timeSpentOnWifi;
    private String timeSpentOnMobileData;

    public NetworkStateInfo(String date, long wifiConsumption, long mobileDataConsumption,
                            long totalDataConsumption, String timeSpentOnWifi,
                            String timeSpentOnMobileData) {
        this.date = date;
        this.wifiConsumption = wifiConsumption;
        this.mobileDataConsumption = mobileDataConsumption;
        this.totalDataConsumption = totalDataConsumption;
        this.timeSpentOnWifi = timeSpentOnWifi;
        this.timeSpentOnMobileData = timeSpentOnMobileData;
    }

    public long getTotalDataConsumption() {
        return totalDataConsumption;
    }

    public void setTotalDataConsumption(long totalDataConsumption) {
        this.totalDataConsumption = totalDataConsumption;
    }

    public String getDate() {
        return date;
    }

    public void setDate(String date) {
        this.date = date;
    }

    public long getWifiConsumption() {
        return wifiConsumption;
    }

    public void setWifiConsumption(long wifiConsumption) {
        this.wifiConsumption = wifiConsumption;
    }

    public long getMobileDataConsumption() {
        return mobileDataConsumption;
    }

    public void setMobileDataConsumption(long mobileDataConsumption) {
        this.mobileDataConsumption = mobileDataConsumption;
    }

    public String getTimeSpentOnWifi() {
        return timeSpentOnWifi;
    }

    public void setTimeSpentOnWifi(String timeSpentOnWifi) {
        this.timeSpentOnWifi = timeSpentOnWifi;
    }

    public String getTimeSpentOnMobileData() {
        return timeSpentOnMobileData;
    }

    public void setTimeSpentOnMobileData(String timeSpentOnMobileData) {
        this.timeSpentOnMobileData = timeSpentOnMobileData;
    }
}
