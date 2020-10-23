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

public class DataUsageHistory {
    int id;
    String packageName;
    long lastUpdated;
    long mobileLastTotal;
    long wifiLastTotal;
    long mobileDailyTotal;
    long mobileWeeklyTotal;
    long mobileMonthlyTotal;
    long mobileCustomRangeTotal;
    long wifiDailyTotal;
    long wifiWeeklyTotal;
    long wifiMonthlyTotal;
    long wifiCustomRangeTotal;

    long calculatedTotalMobile; // This is to hold runtime calculations and not for DB
    long calculatedTotalWifi; // This is to hold runtime calculations and not for DB

    public long getCalculatedTotalMobile() {
        return calculatedTotalMobile;
    }

    public void setCalculatedTotalMobile(long calculatedTotalMobile) {
        this.calculatedTotalMobile = calculatedTotalMobile;
    }

    public long getCalculatedTotalWifi() {
        return calculatedTotalWifi;
    }

    public void setCalculatedTotalWifi(long calculatedTotalWifi) {
        this.calculatedTotalWifi = calculatedTotalWifi;
    }

    public long getMobileCustomRangeTotal() {
        return mobileCustomRangeTotal;
    }

    public void setMobileCustomRangeTotal(long mobileCustomRangeTotal) {
        this.mobileCustomRangeTotal = mobileCustomRangeTotal;
    }

    public long getWifiCustomRangeTotal() {
        return wifiCustomRangeTotal;
    }

    public void setWifiCustomRangeTotal(long wifiCustomRangeTotal) {
        this.wifiCustomRangeTotal = wifiCustomRangeTotal;
    }


    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public String getPackageName() {
        return packageName;
    }

    public void setPackageName(String packageName) {
        this.packageName = packageName;
    }

    public long getLastUpdated() {
        return lastUpdated;
    }

    public void setLastUpdated(long lastUpdated) {
        this.lastUpdated = lastUpdated;
    }

    public long getMobileLastTotal() {
        return mobileLastTotal;
    }

    public void setMobileLastTotal(long mobileLastTotal) {
        this.mobileLastTotal = mobileLastTotal;
    }

    public long getWifiLastTotal() {
        return wifiLastTotal;
    }

    public void setWifiLastTotal(long wifiLastTotal) {
        this.wifiLastTotal = wifiLastTotal;
    }

    public long getMobileDailyTotal() {
        return mobileDailyTotal;
    }

    public void setMobileDailyTotal(long mobileDailyTotal) {
        this.mobileDailyTotal = mobileDailyTotal;
    }

    public long getMobileWeeklyTotal() {
        return mobileWeeklyTotal;
    }

    public void setMobileWeeklyTotal(long mobileWeeklyTotal) {
        this.mobileWeeklyTotal = mobileWeeklyTotal;
    }

    public long getMobileMonthlyTotal() {
        return mobileMonthlyTotal;
    }

    public void setMobileMonthlyTotal(long mobileMonthlyTotal) {
        this.mobileMonthlyTotal = mobileMonthlyTotal;
    }

    public long getWifiDailyTotal() {
        return wifiDailyTotal;
    }

    public void setWifiDailyTotal(long wifiDailyTotal) {
        this.wifiDailyTotal = wifiDailyTotal;
    }

    public long getWifiWeeklyTotal() {
        return wifiWeeklyTotal;
    }

    public void setWifiWeeklyTotal(long wifiWeeklyTotal) {
        this.wifiWeeklyTotal = wifiWeeklyTotal;
    }

    public long getWifiMonthlyTotal() {
        return wifiMonthlyTotal;
    }

    public void setWifiMonthlyTotal(long wifiMonthlyTotal) {
        this.wifiMonthlyTotal = wifiMonthlyTotal;
    }

    @Override
    public String toString() {
        return "DataUsageHistory{" +
                "id=" + id +
                ", packageName='" + packageName + '\'' +
                ", lastUpdated=" + lastUpdated +
                ", mobileLastTotal=" + mobileLastTotal +
                ", wifiLastTotal=" + wifiLastTotal +
                ", mobileDailyTotal=" + mobileDailyTotal +
                ", mobileWeeklyTotal=" + mobileWeeklyTotal +
                ", mobileMonthlyTotal=" + mobileMonthlyTotal +
                ", mobileCustomRangeTotal=" + mobileCustomRangeTotal +
                ", wifiDailyTotal=" + wifiDailyTotal +
                ", wifiWeeklyTotal=" + wifiWeeklyTotal +
                ", wifiMonthlyTotal=" + wifiMonthlyTotal +
                ", wifiCustomRangeTotal=" + wifiCustomRangeTotal +
                '}';
    }

    public boolean isDataUseAboveThreshold(long threshold) {
        if (mobileDailyTotal > threshold || mobileWeeklyTotal > threshold ||
                mobileMonthlyTotal > threshold || mobileCustomRangeTotal > threshold ||
                wifiDailyTotal > threshold || wifiWeeklyTotal > threshold ||
                wifiMonthlyTotal > threshold || wifiCustomRangeTotal > threshold) {
            return true;
        }
        return false;

    }

    public long getCalculatedHighestOverallTotal() {
        return (mobileMonthlyTotal + mobileCustomRangeTotal + wifiMonthlyTotal
                + wifiCustomRangeTotal);
    }
}
