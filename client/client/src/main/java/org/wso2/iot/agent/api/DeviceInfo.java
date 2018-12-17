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
package org.wso2.iot.agent.api;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.pm.PackageManager;
import android.hardware.Sensor;
import android.hardware.SensorManager;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.support.v4.app.ActivityCompat;
import android.telephony.TelephonyManager;

import org.wso2.iot.agent.AndroidAgentException;
import org.wso2.iot.agent.services.AgentDeviceAdminReceiver;
import org.wso2.iot.agent.utils.CommonUtils;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;

import java.util.List;

/**
 * This class represents all the device information related APIs.
 */
@SuppressLint("HardwareIds")
public class DeviceInfo {
	private Context context;
	private TelephonyManager telephonyManager;
	private DevicePolicyManager devicePolicyManager;
	private ComponentName cdmDeviceAdmin;

	public DeviceInfo(Context context) {
		this.context = context;
		this.telephonyManager = (TelephonyManager) context.getSystemService(Context.TELEPHONY_SERVICE);
		this.devicePolicyManager = (DevicePolicyManager) context.getSystemService(Context.DEVICE_POLICY_SERVICE);
		cdmDeviceAdmin = new ComponentName(context, AgentDeviceAdminReceiver.class);
	}

	/**
	 * Returns the network operator name.
	 * @return - Network operator name.
	 */
	public String getNetworkOperatorName() {
		return telephonyManager.getSimOperatorName();
	}

	/**
	 * Returns the device model.
	 * @return - Device model.
	 */
	public String getDeviceModel() {
		return android.os.Build.MODEL;
	}

	/**
	 * Returns the device manufacturer.
	 * @return - Device manufacturer.
	 */
	public String getDeviceManufacturer() {
		return Build.MANUFACTURER;
	}

	/**
	 * Returns the device OS build date.
	 * @return - OS build date.
	 */
	public String getOSBuildDate() {
		if (Constants.SYSTEM_APP_ENABLED) {
			CommonUtils.callSystemApp(context, Constants.Operation.GET_FIRMWARE_BUILD_DATE, null, null);
			String buildDate = Preference.getString(context, Constants.PreferenceFlag.shared_pref_os_build_date);
			if (buildDate != null) {
				return buildDate;
			} else {
				return String.valueOf(Build.TIME);
			}
		} else {
			return String.valueOf(Build.TIME);
		}
	}

	/**
	 * Returns the OS version.
	 * @return - Device OS version.
	 */
	public String getOsVersion() {
		return android.os.Build.VERSION.RELEASE;
	}

	/**
	 * Returns the SDK Version number.
	 * @return - Device android SDK version number.
	 */
	public int getSdkVersion() {
		return android.os.Build.VERSION.SDK_INT;
	}

	/**
	 * Returns the device name.
	 * @return - Device name.
	 */
	public String getDeviceName() {
		return android.os.Build.DEVICE;
	}

	/**
	 * Returns the IMEI Number.
	 * @return - Device IMEI number.
	 */
	@SuppressLint("MissingPermission") // We are checking the permission with hasPermission()
	public String getIMEI() throws AndroidAgentException {
		if (telephonyManager == null) {
			throw new AndroidAgentException("TelephonyManager is not available on this device.");
		}
		String deviceId;
		if (!hasPermission(Manifest.permission.READ_PHONE_STATE)) {
			throw new AndroidAgentException(Manifest.permission.READ_PHONE_STATE + " has not granted.");
		}

		if (Build.VERSION.SDK_INT < 26) {
			deviceId = telephonyManager.getDeviceId();
		} else {
			deviceId = telephonyManager.getImei();
		}
		return deviceId;
	}

	/**
	 * Returns the IMSI Number.
	 * @return - Device IMSI number.
	 */
	@SuppressLint("MissingPermission") // We are checking the permission with hasPermission()
	public String getIMSINumber() throws AndroidAgentException {
		if (telephonyManager == null) {
			throw new AndroidAgentException("TelephonyManager is not available on this device.");
		}
		if (hasPermission(Manifest.permission.READ_PHONE_STATE)) {
			return telephonyManager.getSubscriberId();
		}
		return null;
	}

	/**
	 * Returns the device WiFi MAC.
	 * @return - Device WiFi MAC.
	 */
	public String getMACAddress() {
		WifiManager wifiManager = (WifiManager) context.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
		if (wifiManager != null) {
			WifiInfo wInfo = wifiManager.getConnectionInfo();
			return wInfo.getMacAddress();
		} else {
			return null;
		}
	}

	/**
	 * Returns true if the device is a Rooted device.
	 * @return - Device rooted status.
	 */
	public boolean isRooted() {
		return RootChecker.isDeviceRooted();
	}

	/**
	 * Returns the SIM serial number.
	 * @return - Device SIM serial number.
	 */
	@SuppressLint("MissingPermission") // We are checking the permission with hasPermission()
	public String getSimSerialNumber() throws AndroidAgentException {
		if (telephonyManager == null) {
			throw new AndroidAgentException("TelephonyManager is not available on this device.");
		}
		if (hasPermission(Manifest.permission.READ_PHONE_STATE)) {
			return telephonyManager.getSimSerialNumber();
		}
		return null;
	}

	/**
	 * Returns the phone number.
	 * @return - Device SIM serial number.
	 */
	@SuppressLint("MissingPermission") // We are checking the permission with hasPermission()
	public String getPhoneNumber() throws AndroidAgentException {
		if (telephonyManager == null) {
			throw new AndroidAgentException("TelephonyManager is not available on this device.");
		}
		if (hasPermission(Manifest.permission.READ_PHONE_STATE)) {
			return telephonyManager.getLine1Number();
		}
		return null;
	}

	/**
	 * Returns the hardware serial number.
	 * @return - Hardware serial number.
	 */
	public String getDeviceSerialNumber() {
		return Build.SERIAL;
	}

	/**
	 * Returns all the sensors available on the device as a List.
	 * @return - List of all the sensors available on the device.
	 */
	public List<Sensor> getAllSensors() {
		SensorManager sensorManager =
                              (SensorManager) context.getSystemService(Context.SENSOR_SERVICE);

		if (sensorManager != null) {
			return sensorManager.getSensorList(Sensor.TYPE_ALL);
		} else {
			return null;
		}
	}

	/**
	 * This method is used to check the status of storage encryption.
	 * @return Returns the current status.
	 */
	public boolean isEncryptionEnabled() {
		if (isDeviceAdminActive()) {
			switch (devicePolicyManager.getStorageEncryptionStatus()) {
				case DevicePolicyManager.ENCRYPTION_STATUS_ACTIVE:
					return true;
				case DevicePolicyManager.ENCRYPTION_STATUS_INACTIVE:
					return false;
				case DevicePolicyManager.ENCRYPTION_STATUS_ACTIVATING:
					return false;
				default:
					return false;
			}
		}
		return false;
	}

	/**
	 * This method is used to get the status of the current activated passcode.
	 * @return Returns true if sufficient.
	 */
	public boolean isPasscodeEnabled() {
		return isDeviceAdminActive() && devicePolicyManager.isActivePasswordSufficient();
	}

	private boolean isDeviceAdminActive() {
		return devicePolicyManager.isAdminActive(cdmDeviceAdmin);
	}

	private boolean hasPermission(String permission) {
		return ActivityCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED;
	}

}
