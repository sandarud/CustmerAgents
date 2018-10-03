package org.wso2.iot.agent.beans;
/**
 * This class hold the data consumption values on
 * mobile data and wifi
 * and also date time spent on mobile data and wifi
 */
public class NetworkStateInfo {

    private String date;
    private long wifiConsumption;
    private long mobileDataConsumption;
    private long totalDataConsumption;
    private String timeSpentOnWifi;
    private String timeSpentOnMobileData;

    public NetworkStateInfo() {
    }

    public NetworkStateInfo(String date, long wifiConsumption, long mobileDataConsumption, long totalDataConsumption, String timeSpentOnWifi, String timeSpentOnMobileData) {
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
