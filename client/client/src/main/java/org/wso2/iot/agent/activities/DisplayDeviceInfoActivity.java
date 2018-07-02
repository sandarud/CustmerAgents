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

import android.app.Activity;
import android.app.DatePickerDialog;
import android.net.TrafficStats;
import android.os.Bundle;
import android.os.Handler;
import android.support.v7.widget.LinearLayoutManager;
import android.support.v7.widget.RecyclerView;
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

	private static String TAG=DisplayDeviceInfoActivity.class.getName();
	private RecyclerView recyclerView;
	private List<DeviceInfoHolder> itemList;
	private DeviceInfoRecycleViewAdapter deviceInfoRecycleViewAdapter;
	private TextView currentDate;
	private TextView currentTotalDataUsage;
	private TextView currentWifiDataUsage;
	private TextView currentMobileDatausage;
	private EditText datePicker;
	private TextView sdTotalDataUsage;
	private TextView sdWifiDataUsage;
	private TextView sdMobileDataUsage;
	private TextView sdWifiTime;
	private TextView sdMobileDataTime;
	private Calendar myCalendar;
	private DeviceInfo deviceInfo;
	private DeviceState deviceState;
	private static int DELAY=1000;//1 sec
	private static int PERIOD=1000;//1 sec

	/**
	 * Enum for Usage type
	 * */
	private enum Type{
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
		startCurrentDataUsageUpdater();
	}

	/**
	 * Initialize all the components relative to device network usage
	 * */
	private void initializeNetworkStateInfoComponents() {
		myCalendar=Calendar.getInstance();
		currentDate=(TextView)findViewById(R.id.currentDateTextView);
		currentTotalDataUsage=(TextView)findViewById(R.id.totalCurrentUsageTextView);
		currentMobileDatausage=(TextView)findViewById(R.id.currentMobileDataUsageTextView);
		currentWifiDataUsage=(TextView)findViewById(R.id.currentWifiUsageTextView);
		datePicker=(EditText)findViewById(R.id.datePickerEditText);
		sdTotalDataUsage=(TextView)findViewById(R.id.sdTotalUsageTextView);
		sdMobileDataUsage=(TextView)findViewById(R.id.sdMobileDataUsageTextView);
		sdWifiDataUsage=(TextView)findViewById(R.id.sdWifiUsageTextView);
		sdMobileDataTime=(TextView)findViewById(R.id.sdMobileDataTime);
		sdWifiTime=(TextView)findViewById(R.id.sdWifiTime);

		currentDate.setText(getCurrentDate());
		currentTotalDataUsage.setText(String.valueOf(deviceState.formatSizeInGb(getNetworkStateInfo(Type.TOTAL)))+" GB");
		currentWifiDataUsage.setText(String.valueOf(deviceState.formatSizeInGb(getNetworkStateInfo(Type.WIFI)))+" GB");
		currentMobileDatausage.setText(String.valueOf(deviceState.formatSizeInGb(getNetworkStateInfo(Type.MOBILE)))+" GB");
		final DatePickerDialog.OnDateSetListener date = new DatePickerDialog.OnDateSetListener() {

			@Override
			public void onDateSet(DatePicker view, int year, int monthOfYear,
								  int dayOfMonth) {
				// TODO Auto-generated method stub
				myCalendar.set(Calendar.YEAR, year);
				myCalendar.set(Calendar.MONTH, monthOfYear);
				myCalendar.set(Calendar.DAY_OF_MONTH, dayOfMonth);
				updateSDUsages();
			}

		};

		datePicker.setOnClickListener(new View.OnClickListener() {

			@Override
			public void onClick(View v) {
				// TODO Auto-generated method stub
				new DatePickerDialog(DisplayDeviceInfoActivity.this, date, myCalendar
						.get(Calendar.YEAR), myCalendar.get(Calendar.MONTH),
						myCalendar.get(Calendar.DAY_OF_MONTH)).show();
			}
		});

	}

	/**
	 * Calculate the Mobile and WIFI usages (Current)
	 * @return - Send the byte values of the usages
	 * @param type - type enum
	 * */
	private long getNetworkStateInfo(Type type){
		TrafficStats trafficStats=new TrafficStats();
		switch (type){
			case WIFI:
				return (trafficStats.getTotalRxBytes()-trafficStats.getMobileRxBytes())
						+(trafficStats.getTotalTxBytes()-trafficStats.getMobileTxBytes());
			case MOBILE:
				return trafficStats.getMobileRxBytes()+trafficStats.getMobileTxBytes();
			case TOTAL:
				return trafficStats.getTotalRxBytes()+trafficStats.getTotalTxBytes();
			default:
				return 0;
		}
	}

	/**
	 * initialize device general information to fetch on the recycle view
	 * */
	private void initializeItems(){
		itemList=new ArrayList<>();
		deviceInfo = new DeviceInfo(this.getApplicationContext());
		deviceState=new DeviceState(this.getApplicationContext());

		itemList.add(new DeviceInfoHolder(
				R.drawable.circuit_icon
				,"IMEI"
				,deviceInfo.getDeviceId()

		));

		itemList.add(new DeviceInfoHolder(
				R.drawable.device_icon
				,"Device"
				,deviceInfo.getDeviceName()

		));

		itemList.add(new DeviceInfoHolder(
				R.drawable.network_card_100
				,"MAC Address"
				,deviceInfo.getMACAddress()

		));

		itemList.add(new DeviceInfoHolder(
				R.drawable.module_icon_96
				,"Model"
				,deviceInfo.getDeviceModel()
		));

		String operators;

		if (deviceInfo.getNetworkOperatorName() != null) {
			operators = deviceInfo.getNetworkOperatorName();
		}else{
			operators = getResources().getString(R.string.info_label_no_sim);
		}
		itemList.add(new DeviceInfoHolder(
				R.drawable.engineering_jcon_96
				,"Operator"
				,operators
		));

        if (deviceInfo.getIMSINumber() != null) {
            itemList.add(new DeviceInfoHolder(
                    R.drawable.imsi_icon
                    ,"IMSI"
                    ,deviceInfo.getIMSINumber()

            ));
		} else {
            itemList.add(new DeviceInfoHolder(
                    R.drawable.imsi_icon
                    ,"IMSI"
                    ,operators

            ));
		}


		itemList.add(new DeviceInfoHolder(
			R.drawable.versions_icon_100
			,"OS"
			,deviceInfo.getOsVersion()
		));

		itemList.add(new DeviceInfoHolder(
				R.drawable.access_icon_96
				,"Root"
				,""+(deviceInfo.isRooted() ? getResources().getString(R.string.yes) : getResources().getString(R.string.no))
		));

		itemList.add(new DeviceInfoHolder(
				R.drawable.data_encryption_96
				,"Encryption Enable"
				,""+(deviceInfo.isEncryptionEnabled() ? getResources().getString(R.string.yes) : getResources().getString(R.string.no))
		));
	}

	/**
	 * initialize all the components on the layout
	 * **/
	private void initializeComponents() {
		recyclerView=(RecyclerView) findViewById(R.id.deviceInfoRecycleView);
		deviceInfoRecycleViewAdapter=new DeviceInfoRecycleViewAdapter(this,itemList);
		LinearLayoutManager linearLayoutManager = new LinearLayoutManager(this);
		linearLayoutManager.setOrientation(LinearLayoutManager.VERTICAL);
		recyclerView.setNestedScrollingEnabled(false);
		recyclerView.setLayoutManager(linearLayoutManager);
		recyclerView.setAdapter(deviceInfoRecycleViewAdapter);

		//battery section initialize
		CircleProgress batteryProgress=(CircleProgress) findViewById(R.id.batteryProgress);
		TextView batteryHealth=(TextView)findViewById(R.id.batteryHealthText);
		TextView batteryStatus=(TextView)findViewById(R.id.batteryStatusText);

		batteryProgress.setProgress(deviceState.getBatteryDetails().getLevel());
		batteryHealth.setText(deviceState.getBatteryDetails().getHealth());
		batteryStatus.setText(deviceState.getBatteryDetails().getPlugged());

		//device memory section
		ArcProgress ramProgress=(ArcProgress)findViewById(R.id.ramPercentage);
		TextView ramTotal=(TextView)findViewById(R.id.ramTotalText);
		TextView ramAvailable=(TextView)findViewById(R.id.ramAvailableText);

		ramAvailable.setText(String.valueOf(deviceState.getAvailableRAMMemorySize())+" GB");
		ramTotal.setText(String.valueOf(deviceState.getTotalRAMMemorySize())+" GB");
		//calculate ram percentage %
		double ramPercentageValue=(deviceState.getAvailableRAMMemorySize()/deviceState.getTotalRAMMemorySize())*100;
		String ramPercentage = String.format("%.0f", ramPercentageValue);
		ramProgress.setProgress(Integer.parseInt(ramPercentage));

		ArcProgress internalProgress=(ArcProgress)findViewById(R.id.internalMemoryPercentage);
		TextView internalTotal=(TextView)findViewById(R.id.internalMemoryTotalText);
		TextView internalAvailable=(TextView)findViewById(R.id.internalAvailableSizeText);

		internalAvailable.setText(String.valueOf(deviceState.getAvailableInternalMemorySize())+" GB");
		internalTotal.setText(""+deviceState.getTotalInternalMemorySize()+" GB");
		//calculate ram percentage %
		double inernalPercentageValue=(deviceState.getAvailableInternalMemorySize()/deviceState.getTotalInternalMemorySize())*100;
		String inernalPercentage = String.format("%.0f", inernalPercentageValue);
		internalProgress.setProgress(Integer.parseInt(inernalPercentage));

		ArcProgress externalProgress=(ArcProgress)findViewById(R.id.externalMemoryPercentage);
		TextView externalTotal=(TextView)findViewById(R.id.externalTotalMemorySizeText);
		TextView externalAvailable=(TextView)findViewById(R.id.externalAvailableMemorySizeText);

		externalAvailable.setText(String.valueOf(deviceState.getAvailableExternalMemorySize())+" GB");
		externalTotal.setText(""+deviceState.getTotalExternalMemorySize()+" GB");
		//calculate ram percentage %
		double externalPercentageValue=deviceState.getAvailableExternalMemorySize()/deviceState.getTotalExternalMemorySize()*100;
		String externalPercentage = String.format("%.0f", externalPercentageValue);
		externalProgress.setProgress(Integer.parseInt(externalPercentage));
	}

	/**
	 * Get the Current Date.
	 * @return - Send the Date yyyy MMM  dd format.
	 */
	private String getCurrentDate() {
		Calendar calendar=Calendar.getInstance();
		SimpleDateFormat sdf = new SimpleDateFormat("yyyy MMM  dd"); //Date and time
		String currentDate = sdf.format(calendar.getTime());
		return currentDate;
	}

	/**
	 *	When the date is select by user then
	 *  get the date and format (yyyy/MM/dd) and find on the preferences.
	 */
	private void updateSDUsages() {
		SimpleDateFormat sdf = new SimpleDateFormat("yyyy MMM  dd"); //Date and time
		datePicker.setText(sdf.format(myCalendar.getTime()));
		DateFormat dateFormat = new SimpleDateFormat("yyyy/MM/dd");
		Date date = new Date();
//		Log.i(TAG,dateFormat.format(myCalendar.getTime()));
		String sdNetworkInfo = Preference.getString(this.getApplicationContext(), dateFormat.format(myCalendar.getTime()));
//		Log.i(TAG,sdNetworkInfo);
		if(sdNetworkInfo!=null) {
			Gson gson = new Gson();
			NetworkStateInfo networkStateInfo = gson.fromJson(sdNetworkInfo, NetworkStateInfo.class);
			sdTotalDataUsage.setText(String.valueOf(deviceState.formatSizeInGb(networkStateInfo.getTotalDataConsumption())) + " GB");
			sdMobileDataUsage.setText(String.valueOf(deviceState.formatSizeInGb(networkStateInfo.getMobileDataConsumption())) + " GB");
			sdWifiDataUsage.setText(String.valueOf(deviceState.formatSizeInGb(networkStateInfo.getWifiConsumption())) + " GB");
			sdTotalDataUsage.setText(String.valueOf(deviceState.formatSizeInGb(networkStateInfo.getTotalDataConsumption())) + " GB");
			sdMobileDataTime.setText(String.valueOf(networkStateInfo.getTimeSpentOnMobileData()));
			sdWifiTime.setText(String.valueOf(networkStateInfo.getTimeSpentOnWifi()));
		}else{
			sdTotalDataUsage.setText( "0.00 GB");
			sdMobileDataUsage.setText("0.00 GB");
			sdWifiDataUsage.setText( "0.00 GB");
			sdTotalDataUsage.setText( "0.00 GB");
			sdMobileDataTime.setText("0:0:0");
			sdWifiTime.setText("0:0:0");
		}

	}

	/**
	 * Calculate the data usage for every 5 min repeat
	 */
	private void startCurrentDataUsageUpdater() {
		final Handler handler = new Handler();
		Timer timer = new Timer(false);
		TimerTask timerTask = new TimerTask() {
			@Override
			public void run() {
				handler.post(new Runnable() {
					@Override
					public void run() {
						currentTotalDataUsage.setText(String.valueOf(deviceState.formatSizeInGb(getNetworkStateInfo(Type.TOTAL)))+" GB");
						currentWifiDataUsage.setText(String.valueOf(deviceState.formatSizeInGb(getNetworkStateInfo(Type.WIFI)))+" GB");
						currentMobileDatausage.setText(String.valueOf(deviceState.formatSizeInGb(getNetworkStateInfo(Type.MOBILE)))+" GB");
					}
				});
			}
		};
		timer.scheduleAtFixedRate(timerTask, DELAY, PERIOD);  // 1000 = 1 second.
	}



}
