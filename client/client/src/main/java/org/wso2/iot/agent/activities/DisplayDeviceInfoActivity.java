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
 *
 *
 *  Copyright (c) 2018, Entgra (Pvt) Ltd. (http://www.wso2.org) All Rights Reserved.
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
package org.wso2.iot.agent.activities;

import android.Manifest;
import android.annotation.SuppressLint;
import android.annotation.TargetApi;
import android.app.Activity;
import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.net.ConnectivityManager;
import android.os.Build;
import android.os.Bundle;
import android.support.annotation.NonNull;
import android.support.v4.app.ActivityCompat;
import android.support.v7.widget.DividerItemDecoration;
import android.support.v7.widget.LinearLayoutCompat;
import android.support.v7.widget.LinearLayoutManager;
import android.support.v7.widget.RecyclerView;
import android.telephony.TelephonyManager;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.RelativeLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.github.lzyzsd.circleprogress.ArcProgress;
import com.github.lzyzsd.circleprogress.CircleProgress;

import org.wso2.iot.agent.AndroidAgentException;
import org.wso2.iot.agent.R;
import org.wso2.iot.agent.adapters.DeviceInfoRecycleViewAdapter;
import org.wso2.iot.agent.api.DeviceInfo;
import org.wso2.iot.agent.api.DeviceState;
import org.wso2.iot.agent.beans.DeviceInfoHolder;
import org.wso2.iot.agent.utils.CommonUtils;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Activity which displays device information.
 */
public class DisplayDeviceInfoActivity extends Activity {

    private static String TAG = DisplayDeviceInfoActivity.class.getName();
    private List<DeviceInfoHolder> itemList;
    private DeviceState deviceState;
    private String subscriberId;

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
        ScrollView scrollView = findViewById(R.id.deviceInfoScrollView);
        scrollView.setFocusableInTouchMode(true);
        scrollView.setDescendantFocusability(ViewGroup.FOCUS_BEFORE_DESCENDANTS);
        initializeItems();
        initializeComponents();
        initializeNetworkStateInfoComponents();
    }

    /**
     * Initialize all the components relative to device network usage
     */
    @SuppressLint({"HardwareIds", "SetTextI18n"})
    private void initializeNetworkStateInfoComponents() {
        TextView currentDate = findViewById(R.id.currentDateTextView);
        TextView currentTotalDataUsage = findViewById(R.id.totalCurrentUsageTextView);
        TextView currentMobileDataUsage = findViewById(R.id.currentMobileDataUsageTextView);
        TextView currentWifiDataUsage = findViewById(R.id.currentWifiUsageTextView);
        TextView notSupportMessage = findViewById(R.id.usageNotSupportMessageTextView);
        TextView usage30Days = findViewById(R.id.usage30DaysTextView);
        TextView mobileDataText = findViewById(R.id.mobileDataTextView);
        TextView wifiText = findViewById(R.id.wifiTextView);
        TextView currentCycleText = findViewById(R.id.currentCycleTextView);
        LinearLayout usageNotSupportMessageLayout = findViewById(R.id.usageNotSupportMessageLayout);
        currentDate.setText(getCurrentDate());
        LinearLayout usageTitle = findViewById(R.id.usageTitle);
        LinearLayout usageData = findViewById(R.id.usageValues);
        usageNotSupportMessageLayout.setVisibility(View.GONE);

        TelephonyManager telephonyManager = (TelephonyManager) getSystemService(Context.TELEPHONY_SERVICE);
        if (telephonyManager == null) {
            String message = "Telephony Manager is not available";
            Log.w(TAG, message);
            Toast.makeText(this, message, Toast.LENGTH_LONG).show();
            return;
        }
        if (ActivityCompat.checkSelfPermission(this,
                Manifest.permission.READ_PHONE_STATE) != PackageManager.PERMISSION_GRANTED) {
            Log.w(TAG, Manifest.permission.READ_PHONE_STATE + " is not granted. Requesting permission.");
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.READ_PHONE_STATE},
                    110);
            return;
        }
        if (android.os.Build.VERSION.SDK_INT < Build.VERSION_CODES.M) {
            notSupportMessage.setText(getString(R.string.message_api_level_not_support));
            usageNotSupportMessageLayout.setVisibility(View.VISIBLE);
            usageTitle.setVisibility(View.GONE);
            usageData.setVisibility(View.GONE);
            currentDate.setTextColor(getResources().getColor(R.color.disable_gray));
            currentTotalDataUsage.setTextColor(getResources().getColor(R.color.disable_gray));
            currentMobileDataUsage.setTextColor(getResources().getColor(R.color.disable_gray));
            currentWifiDataUsage.setTextColor(getResources().getColor(R.color.disable_gray));
            usage30Days.setTextColor(getResources().getColor(R.color.disable_gray));
            mobileDataText.setTextColor(getResources().getColor(R.color.disable_gray));
            wifiText.setTextColor(getResources().getColor(R.color.disable_gray));
            currentCycleText.setTextColor(getResources().getColor(R.color.disable_gray));
        }
        else{
            subscriberId = telephonyManager.getSubscriberId();
            currentTotalDataUsage.setText(String.valueOf
                    (deviceState.formatSizeInGb(getNetworkStateInfo(Type.TOTAL))) + " GB");
            currentWifiDataUsage.setText(String.valueOf
                    (deviceState.formatSizeInGb(getNetworkStateInfo(Type.WIFI))) + " GB");
            currentMobileDataUsage.setText(String.valueOf
                    (deviceState.formatSizeInGb(getNetworkStateInfo(Type.MOBILE))) + " GB");}
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        if (requestCode == 110) {
            List<String> missingPermissions = new ArrayList<>();
            for (int i = 0; i < permissions.length; i++) {
                if (grantResults[i] == PackageManager.PERMISSION_DENIED) {
                    missingPermissions.add(permissions[i]);
                }
            }
            if (missingPermissions.isEmpty()) {
                initializeNetworkStateInfoComponents();
            } else {
                Log.w(TAG, "Permissions not granted: " + missingPermissions.toString());
            }
        }
    }

    /**
     * Calculate the Mobile and WIFI usages (Current)
     *
     * @param type - type enum
     * @return - Send the byte values of the usages
     */
    @TargetApi(Build.VERSION_CODES.M)
    private long getNetworkStateInfo(Type type) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(new Date().getTime());
        c.add(Calendar.DATE, -30);// get Past 30 Day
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
                long wifiDataUsage;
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
        DeviceInfo deviceInfo = new DeviceInfo(this.getApplicationContext());
        deviceState = new DeviceState(this.getApplicationContext());

        String imeiString = null;
        try{
            imeiString = deviceInfo.getIMEI();
        } catch (AndroidAgentException e) {
            Log.e(TAG, "Unable to get IMEI", e);
        }

        if (imeiString == null) {
            imeiString = "N/A";
        }

        itemList.add(new DeviceInfoHolder(R.drawable.circuit_icon, "IMEI", imeiString));
        itemList.add(new DeviceInfoHolder(R.drawable.device_icon, "Device", deviceInfo.getDeviceName()));
        itemList.add(new DeviceInfoHolder(R.drawable.network_card_100, "MAC Address", deviceInfo.getMACAddress()));
        itemList.add(new DeviceInfoHolder(R.drawable.module_icon_96, "Model", deviceInfo.getDeviceModel()));

        String operators;
        if (deviceInfo.getNetworkOperatorName() != null) {
            operators = deviceInfo.getNetworkOperatorName();
        } else {
            operators = getResources().getString(R.string.info_label_no_sim);
        }
        itemList.add(new DeviceInfoHolder(R.drawable.engineering_jcon_96, "Operator", operators));

        String imsiString = null;
        try{
            imsiString = deviceInfo.getIMSINumber();
        } catch (AndroidAgentException e) {
            Log.e(TAG, "Unable to get IMSI", e);
        }
        if (imsiString != null) {
            itemList.add(new DeviceInfoHolder(R.drawable.imsi_icon, "IMSI", imsiString));
        }

        String mPhoneNumber = null;
        try {
            mPhoneNumber = deviceInfo.getPhoneNumber();
        } catch (AndroidAgentException e) {
            Log.e(TAG, "Unable to get Phone Number", e);
        }
        if (mPhoneNumber != null) {
            itemList.add(new DeviceInfoHolder(R.drawable.device_icon, "Phone Number", mPhoneNumber));
        }

        itemList.add(new DeviceInfoHolder(R.drawable.versions_icon_100, "OS", deviceInfo.getOsVersion()));
        itemList.add(new DeviceInfoHolder(R.drawable.access_icon_96, "Root", deviceInfo.isRooted() ? getResources().getString(R.string.rooted) : getResources().getString(R.string.not_rooted)));
        itemList.add(new DeviceInfoHolder(R.drawable.data_encryption_96, "Encryption Enable",
                deviceInfo.isEncryptionEnabled() ? getResources().getString(R.string.yes) : getResources().getString(R.string.no)));
    }

    /**
     * initialize all the components on the layout
     **/
    @SuppressLint("SetTextI18n")
    private void initializeComponents() {
        RecyclerView recyclerView = findViewById(R.id.deviceInfoRecycleView);
        DeviceInfoRecycleViewAdapter deviceInfoRecycleViewAdapter = new DeviceInfoRecycleViewAdapter(this, itemList);
        LinearLayoutManager linearLayoutManager = new LinearLayoutManager(this);
        linearLayoutManager.setOrientation(LinearLayoutManager.VERTICAL);
        recyclerView.setNestedScrollingEnabled(false);
        recyclerView.setLayoutManager(linearLayoutManager);
        recyclerView.setAdapter(deviceInfoRecycleViewAdapter);
        DividerItemDecoration dividerItemDecoration = new DividerItemDecoration(recyclerView.getContext(),
                linearLayoutManager.getOrientation());
        recyclerView.addItemDecoration(dividerItemDecoration);


        //battery section initialize
        TextView batteryHealth = findViewById(R.id.batteryHealthText);
        TextView batteryStatus = findViewById(R.id.batteryStatusText);
        ProgressBar batteryProgressBar=findViewById(R.id.progressbar_horizontal);
        TextView textProgressbar = findViewById(R.id.text_progress_horizontal);

        batteryHealth.setText(deviceState.getBatteryDetails().getHealth());
        batteryStatus.setText(deviceState.getBatteryDetails().getPlugged());
        batteryProgressBar.setProgress(deviceState.getBatteryDetails().getLevel());
        textProgressbar.setText(deviceState.getBatteryDetails().getLevel() + "%");

        //device memory section
        ArcProgress ramProgress = findViewById(R.id.ramPercentage);
        TextView ramTotal = findViewById(R.id.ramTotalText);
        TextView ramAvailable = findViewById(R.id.ramAvailableText);

        ramAvailable.setText(String.valueOf(deviceState.getAvailableRAMMemorySize()) + " GB");
        ramTotal.setText(String.valueOf(deviceState.getTotalRAMMemorySize()) + " GB");
        //calculate ram percentage %
        Double ramPercentageValue = (deviceState.getAvailableRAMMemorySize() / deviceState.getTotalRAMMemorySize()) * 100;
        ramProgress.setProgress(ramPercentageValue.intValue());

        ArcProgress internalProgress = findViewById(R.id.internalMemoryPercentage);
        TextView internalTotal = findViewById(R.id.internalMemoryTotalText);
        TextView internalAvailable = findViewById(R.id.internalAvailableSizeText);

        internalAvailable.setText(String.valueOf(deviceState.getAvailableInternalMemorySize()) + " GB");
        internalTotal.setText(String.valueOf(deviceState.getTotalInternalMemorySize() + " GB"));
        //calculate ram percentage %
        Double internalPercentageValue = (deviceState.getAvailableInternalMemorySize() / deviceState.getTotalInternalMemorySize()) * 100;
        internalProgress.setProgress(internalPercentageValue.intValue());

        ArcProgress externalProgress = findViewById(R.id.externalMemoryPercentage);
        TextView externalTotal = findViewById(R.id.externalTotalMemorySizeText);
        TextView externalAvailable = findViewById(R.id.externalAvailableMemorySizeText);

        externalAvailable.setText(String.valueOf(deviceState.getAvailableExternalMemorySize()) + " GB");
        externalTotal.setText(String.valueOf(deviceState.getTotalExternalMemorySize() + " GB"));
        //calculate ram percentage %
        Double externalPercentageValue = deviceState.getAvailableExternalMemorySize() / deviceState.getTotalExternalMemorySize() * 100;
        externalProgress.setProgress(externalPercentageValue.intValue());
    }

    /**
     * Get the Current Date.
     *
     * @return - Send the Date yyyy MMM  dd format.
     */
    private String getCurrentDate() {
        Calendar calendar = Calendar.getInstance();
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy MMM  dd", Locale.getDefault()); //Date and time
        return sdf.format(calendar.getTime());
    }

}
