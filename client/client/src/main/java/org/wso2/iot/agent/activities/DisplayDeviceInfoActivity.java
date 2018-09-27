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
 */
package org.wso2.iot.agent.activities;

import android.Manifest;
import android.annotation.SuppressLint;
import android.annotation.TargetApi;
import android.app.Activity;
import android.app.DatePickerDialog;
import android.content.Context;
import android.content.pm.PackageManager;
import android.net.ConnectivityManager;
import android.net.TrafficStats;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.support.v4.app.ActivityCompat;
import android.support.v7.widget.LinearLayoutManager;
import android.support.v7.widget.RecyclerView;
import android.telephony.TelephonyManager;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.widget.DatePicker;
import android.widget.EditText;
import android.widget.ScrollView;
import android.widget.TextView;

import com.github.lzyzsd.circleprogress.ArcProgress;
import com.github.lzyzsd.circleprogress.CircleProgress;
import com.google.gson.Gson;


import org.wso2.iot.agent.R;
import org.wso2.iot.agent.adapters.DeviceInfoRecycleViewAdapter;
import org.wso2.iot.agent.api.DeviceInfo;
import org.wso2.iot.agent.api.DeviceState;
import org.wso2.iot.agent.beans.DeviceInfoHolder;
import org.wso2.iot.agent.beans.NetworkStateInfo;
import org.wso2.iot.agent.utils.CommonUtils;
import org.wso2.iot.agent.utils.Preference;

import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Timer;
import java.util.TimerTask;

/**
 * Activity which displays device information.
 */
public class DisplayDeviceInfoActivity extends Activity {

    private static String TAG = DisplayDeviceInfoActivity.class.getName();
    private RecyclerView recyclerView;
    private List<DeviceInfoHolder> itemList;
    private DeviceInfoRecycleViewAdapter deviceInfoRecycleViewAdapter;
    private TextView currentDate;
    private TextView currentTotalDataUsage;
    private TextView currentWifiDataUsage;
    private TextView currentMobileDatausage;
    private DeviceInfo deviceInfo;
    private DeviceState deviceState;
    private static int DELAY = 1000;//1 sec
    private static int PERIOD = 1000;//1 sec
    private static final int REQUEST_READ_PHONE_STATE = 112;

    /**
     * Enum for Usage type
     */
    private enum Type {
        MOBILE,
        WIFI,
        TOTAL
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_display_device_info);
        //set focus scrollbar to up on Create
        ScrollView scrollView = (ScrollView) findViewById(R.id.deviceInfoScrollView);
        scrollView.setFocusableInTouchMode(true);
        scrollView.setDescendantFocusability(ViewGroup.FOCUS_BEFORE_DESCENDANTS);
        initializeItems();
        initializeComponents();
        initializeNetworkStateInfoComponents();
    }

    /**
     * Initialize all the components relative to device network usage
     */
    private void initializeNetworkStateInfoComponents() {
        currentDate = (TextView) findViewById(R.id.currentDateTextView);
        currentTotalDataUsage = (TextView) findViewById(R.id.totalCurrentUsageTextView);
        currentMobileDatausage = (TextView) findViewById(R.id.currentMobileDataUsageTextView);
        currentWifiDataUsage = (TextView) findViewById(R.id.currentWifiUsageTextView);

        currentDate.setText(getCurrentDate());
        currentTotalDataUsage.setText(String.valueOf(deviceState.formatSizeInGb(getNetworkStateInfo(Type.TOTAL))) + " GB");
        currentWifiDataUsage.setText(String.valueOf(deviceState.formatSizeInGb(getNetworkStateInfo(Type.WIFI))) + " GB");
        currentMobileDatausage.setText(String.valueOf(deviceState.formatSizeInGb(getNetworkStateInfo(Type.MOBILE))) + " GB");
    }

    /**
     * Calculate the Mobile and WIFI usages (Current)
     *
     * @param type - type enum
     * @return - Send the byte values of the usages
     */
    @TargetApi(Build.VERSION_CODES.M)
    private long getNetworkStateInfo(Type type) {
        TrafficStats trafficStats = new TrafficStats();
        TelephonyManager telephonyManager = (TelephonyManager) getSystemService(Context.TELEPHONY_SERVICE);
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(new Date().getTime());
        c.add(Calendar.DATE, -30);// get Past 30 Day
        @SuppressLint("MissingPermission") String subscriberId = telephonyManager.getSubscriberId();
        switch (type) {
            case WIFI:
                return CommonUtils.getDataUsageSummery(
                        DisplayDeviceInfoActivity.this,
                        ConnectivityManager.TYPE_WIFI,
                        "",
                        c.getTime().getTime(),//Past 30 days
                        new Date().getTime()// Current Date
                );
            case MOBILE:
                if (subscriberId != null) {
                    return CommonUtils.getDataUsageSummery(
                            DisplayDeviceInfoActivity.this,
                            ConnectivityManager.TYPE_MOBILE,
                            subscriberId,
                            c.getTime().getTime(),//Past 30 days
                            new Date().getTime()// Current Date
                    );
                } else {
                    return 0;
                }
            case TOTAL:
                long mobileDataUsage = 0;
                long wifiDataUsage = 0;
                if (subscriberId != null) {
                    mobileDataUsage = CommonUtils.getDataUsageSummery(
                            DisplayDeviceInfoActivity.this,
                            ConnectivityManager.TYPE_MOBILE,
                            subscriberId,
                            c.getTime().getTime(),//Past 30 days
                            new Date().getTime()// Current Date
                    );

                    wifiDataUsage = CommonUtils.getDataUsageSummery(
                            DisplayDeviceInfoActivity.this,
                            ConnectivityManager.TYPE_WIFI,
                            "",
                            c.getTime().getTime(),//Past 30 days
                            new Date().getTime()// Current Date
                    );
                } else {
                    wifiDataUsage = CommonUtils.getDataUsageSummery(
                            DisplayDeviceInfoActivity.this,
                            ConnectivityManager.TYPE_WIFI,
                            "",
                            c.getTime().getTime(),//Past 30 days
                            new Date().getTime()// Current Date
                    );
                }
                return mobileDataUsage + wifiDataUsage;
            default:
                return 0;
        }
    }

    /**
     * initialize device general information to fetch on the recycle view
     */
    private void initializeItems() {
        itemList = new ArrayList<>();
        deviceInfo = new DeviceInfo(this.getApplicationContext());
        deviceState = new DeviceState(this.getApplicationContext());

        itemList.add(new DeviceInfoHolder(
                R.drawable.circuit_icon
                , "IMEI"
                , deviceInfo.getDeviceId()

        ));

        itemList.add(new DeviceInfoHolder(
                R.drawable.device_icon
                , "Device"
                , deviceInfo.getDeviceName()

        ));

        itemList.add(new DeviceInfoHolder(
                R.drawable.network_card_100
                , "MAC Address"
                , deviceInfo.getMACAddress()

        ));

        itemList.add(new DeviceInfoHolder(
                R.drawable.module_icon_96
                , "Model"
                , deviceInfo.getDeviceModel()
        ));

        String operators;

        if (deviceInfo.getNetworkOperatorName() != null) {
            operators = deviceInfo.getNetworkOperatorName();
        } else {
            operators = getResources().getString(R.string.info_label_no_sim);
        }
        itemList.add(new DeviceInfoHolder(
                R.drawable.engineering_jcon_96
                , "Operator"
                , operators
        ));

        if (deviceInfo.getIMSINumber() != null) {
            itemList.add(new DeviceInfoHolder(
                    R.drawable.imsi_icon
                    , "IMSI"
                    , deviceInfo.getIMSINumber()

            ));
        } else {
            itemList.add(new DeviceInfoHolder(
                    R.drawable.imsi_icon
                    , "IMSI"
                    , operators

            ));
        }


        itemList.add(new DeviceInfoHolder(
                R.drawable.versions_icon_100
                , "OS"
                , deviceInfo.getOsVersion()
        ));

        itemList.add(new DeviceInfoHolder(
                R.drawable.access_icon_96
                , "Root"
                , "" + (deviceInfo.isRooted() ? getResources().getString(R.string.yes) : getResources().getString(R.string.no))
        ));

        itemList.add(new DeviceInfoHolder(
                R.drawable.data_encryption_96
                , "Encryption Enable"
                , "" + (deviceInfo.isEncryptionEnabled() ? getResources().getString(R.string.yes) : getResources().getString(R.string.no))
        ));
    }

    /**
     * initialize all the components on the layout
     **/
    private void initializeComponents() {
        recyclerView = (RecyclerView) findViewById(R.id.deviceInfoRecycleView);
        deviceInfoRecycleViewAdapter = new DeviceInfoRecycleViewAdapter(this, itemList);
        LinearLayoutManager linearLayoutManager = new LinearLayoutManager(this);
        linearLayoutManager.setOrientation(LinearLayoutManager.VERTICAL);
        recyclerView.setNestedScrollingEnabled(false);
        recyclerView.setLayoutManager(linearLayoutManager);
        recyclerView.setAdapter(deviceInfoRecycleViewAdapter);

        //battery section initialize
        CircleProgress batteryProgress = (CircleProgress) findViewById(R.id.batteryProgress);
        TextView batteryHealth = (TextView) findViewById(R.id.batteryHealthText);
        TextView batteryStatus = (TextView) findViewById(R.id.batteryStatusText);

        batteryProgress.setProgress(deviceState.getBatteryDetails().getLevel());
        batteryHealth.setText(deviceState.getBatteryDetails().getHealth());
        batteryStatus.setText(deviceState.getBatteryDetails().getPlugged());

        //device memory section
        ArcProgress ramProgress = (ArcProgress) findViewById(R.id.ramPercentage);
        TextView ramTotal = (TextView) findViewById(R.id.ramTotalText);
        TextView ramAvailable = (TextView) findViewById(R.id.ramAvailableText);

        ramAvailable.setText(String.valueOf(deviceState.getAvailableRAMMemorySize()) + " GB");
        ramTotal.setText(String.valueOf(deviceState.getTotalRAMMemorySize()) + " GB");
        //calculate ram percentage %
        double ramPercentageValue = (deviceState.getAvailableRAMMemorySize() / deviceState.getTotalRAMMemorySize()) * 100;
        String ramPercentage = String.format("%.0f", ramPercentageValue);
        ramProgress.setProgress(Integer.parseInt(ramPercentage));

        ArcProgress internalProgress = (ArcProgress) findViewById(R.id.internalMemoryPercentage);
        TextView internalTotal = (TextView) findViewById(R.id.internalMemoryTotalText);
        TextView internalAvailable = (TextView) findViewById(R.id.internalAvailableSizeText);

        internalAvailable.setText(String.valueOf(deviceState.getAvailableInternalMemorySize()) + " GB");
        internalTotal.setText("" + deviceState.getTotalInternalMemorySize() + " GB");
        //calculate ram percentage %
        double inernalPercentageValue = (deviceState.getAvailableInternalMemorySize() / deviceState.getTotalInternalMemorySize()) * 100;
        String inernalPercentage = String.format("%.0f", inernalPercentageValue);
        internalProgress.setProgress(Integer.parseInt(inernalPercentage));

        ArcProgress externalProgress = (ArcProgress) findViewById(R.id.externalMemoryPercentage);
        TextView externalTotal = (TextView) findViewById(R.id.externalTotalMemorySizeText);
        TextView externalAvailable = (TextView) findViewById(R.id.externalAvailableMemorySizeText);

        externalAvailable.setText(String.valueOf(deviceState.getAvailableExternalMemorySize()) + " GB");
        externalTotal.setText("" + deviceState.getTotalExternalMemorySize() + " GB");
        //calculate ram percentage %
        double externalPercentageValue = deviceState.getAvailableExternalMemorySize() / deviceState.getTotalExternalMemorySize() * 100;
        String externalPercentage = String.format("%.0f", externalPercentageValue);
        externalProgress.setProgress(Integer.parseInt(externalPercentage));
    }

    /**
     * Get the Current Date.
     *
     * @return - Send the Date yyyy MMM  dd format.
     */
    private String getCurrentDate() {
        Calendar calendar = Calendar.getInstance();
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy MMM  dd"); //Date and time
        String currentDate = sdf.format(calendar.getTime());
        return currentDate;
    }

}
