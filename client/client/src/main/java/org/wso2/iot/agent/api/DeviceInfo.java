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
 *  Copyright (c) 2018, Entgra (Pvt) Ltd. (http://www.entgra.io) All Rights Reserved.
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
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.telephony.TelephonyManager;
import android.text.TextUtils;

import com.google.gson.Gson;

import org.wso2.iot.agent.AndroidAgentException;
import org.wso2.iot.agent.R;
import org.wso2.iot.agent.services.AgentDeviceAdminReceiver;
import org.wso2.iot.agent.utils.CommonUtils;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;

import java.lang.reflect.Field;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.SocketException;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;

/**
 * This class represents all the device information related APIs.
 */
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
		if (telephonyManager.getSimState() != TelephonyManager.SIM_STATE_ABSENT) {
			return telephonyManager.getSimOperatorName();
		} else {
			return context.getResources().getString(R.string.message_sim_card_not_detected);
		}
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
            String buildDate = Preference.getString(context, Constants.PreferenceFlag.SHARED_PREF_OS_BUILD_DATE);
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
		Field[] fields = Build.VERSION_CODES.class.getFields();
		return Build.VERSION.RELEASE + " ( " + fields[Build.VERSION.SDK_INT + 1].getName() + " ) ";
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
	@SuppressLint({"MissingPermission", "HardwareIds"}) // We are checking the permission with hasPermission()
	public String getIMEI() throws AndroidAgentException {
		if (telephonyManager == null) {
			throw new AndroidAgentException("TelephonyManager is not available on this device.");
		}
		String deviceId;
	 	if (!CommonUtils.hasPermission(context, Manifest.permission.READ_PHONE_STATE)) {
			throw new AndroidAgentException(Manifest.permission.READ_PHONE_STATE + " has not granted.");
		}

		if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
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
	@SuppressLint({"MissingPermission", "HardwareIds"}) // We are checking the permission with hasPermission()
	public String getIMSINumber() throws AndroidAgentException {
		if (telephonyManager == null) {
			throw new AndroidAgentException("TelephonyManager is not available on this device.");
		}
		if (CommonUtils.hasPermission(context, Manifest.permission.READ_PHONE_STATE)) {
			return telephonyManager.getSubscriberId();
		}
		return null;
	}

	/**
	 * Returns the device WiFi MAC.
	 * @return - Device WiFi MAC.
	 */
	@SuppressLint("HardwareIds")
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
	 * Get IP Addresses of the device.
	 * @return IP Addresses
	 * @throws AndroidAgentException
	 */
	public String getIpAddresses() throws AndroidAgentException {
		try {
			List<String> ipAddresses = new ArrayList<>();
			Enumeration<NetworkInterface> enumNetworkInterface = NetworkInterface.
					getNetworkInterfaces();
			while (enumNetworkInterface.hasMoreElements()) {
				Enumeration<InetAddress> enumInetAddress = enumNetworkInterface.nextElement().
						getInetAddresses();
				while (enumInetAddress.hasMoreElements()) {
					InetAddress inetAddress = enumInetAddress.nextElement();
					if (!inetAddress.isLoopbackAddress()) {
						String ipAddress = inetAddress.getHostAddress();
						if (inetAddress instanceof Inet6Address) {
							int delimiter = ipAddress.indexOf(Constants.AT);
							ipAddress = delimiter < 0 ? ipAddress : ipAddress
									.substring(0, delimiter);
						}
						ipAddresses.add(ipAddress);
					}
				}
				if (!ipAddresses.isEmpty()) {
					return new Gson().toJson(ipAddresses);
				}
			}
			return null;
		} catch (SocketException e) {
			throw new AndroidAgentException("Error when retrieving network interfaces");
		}
	}

	/**
	 * Returns true if the device is a Rooted device.
	 * @return - Device rooted status.
	 */
	public boolean isRooted() { return RootChecker.isDeviceRooted();
	}

	/**
	 * Returns the phone number.
	 * @return - Device SIM serial number.
	 */
	@SuppressLint({"MissingPermission", "HardwareIds"})
	// We are checking the permission with hasPermission()
	public String getPhoneNumber() throws AndroidAgentException {
		if (telephonyManager == null) {
			throw new AndroidAgentException("TelephonyManager is not available on this device.");
		}

		if (CommonUtils.hasPermission(context, Manifest.permission.READ_PHONE_STATE)) {
			if (telephonyManager.getSimState() != TelephonyManager.SIM_STATE_ABSENT) {
				if (TextUtils.isEmpty(telephonyManager.getLine1Number())) {
					return context.getResources().getString(R.string.message_phone_number_not_provided);
				} else {
					return telephonyManager.getLine1Number();
				}
			} else {
				return context.getResources().getString(R.string.message_sim_card_not_detected);
			}
		}
		return null;
	}

	/**
	 * Returns the hardware serial number.
	 * @return - Hardware serial number.
	 */
	@SuppressLint("HardwareIds")
	public String getDeviceSerialNumber() {
		return Build.SERIAL;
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

}
