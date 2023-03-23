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
 *  Copyright (c) 2018, Entgra (Pvt) Ltd. (http://entgra.io) All Rights Reserved.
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
import android.accounts.Account;
import android.accounts.AccountManager;
import android.annotation.SuppressLint;
import android.app.admin.DevicePolicyManager;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothPan;
import android.bluetooth.BluetoothProfile;
import android.content.ComponentName;
import android.content.Context;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.provider.Settings;
import android.telephony.TelephonyManager;
import android.text.TextUtils;
import android.util.Log;

import androidx.annotation.RequiresApi;

import com.google.gson.Gson;
import com.google.gson.JsonObject;

import org.wso2.iot.agent.AndroidAgentException;
import org.wso2.iot.agent.R;
import org.wso2.iot.agent.services.AgentDeviceAdminReceiver;
import org.wso2.iot.agent.utils.CommonUtils;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;

import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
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

	private static final String TAG = DeviceInfo.class.getSimpleName();

	private final Context context;
	private final TelephonyManager telephonyManager;
	private final DevicePolicyManager devicePolicyManager;
	private final ComponentName cdmDeviceAdmin;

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
		final String codename;
		switch (Build.VERSION.SDK_INT) {
			case Build.VERSION_CODES.LOLLIPOP:
			case Build.VERSION_CODES.LOLLIPOP_MR1:
				codename = "Lollipop";
				break;
			case Build.VERSION_CODES.M:
				codename = "Marshmallow";
				break;
			case Build.VERSION_CODES.N:
			case Build.VERSION_CODES.N_MR1:
				codename = "Nougat";
				break;
			case Build.VERSION_CODES.O:
				codename = "Oreo";
				break;
			case Build.VERSION_CODES.P:
				codename = "Pie";
				break;
			case 29:
				codename = "Q";
				break;
			default:
				codename = String.valueOf(Build.VERSION.SDK_INT);
				break;
		}
		return Build.VERSION.RELEASE + " (" + codename + ")";
	}

	/**
	 * Returns the device name.
	 * @return - Device name.
	 */
	public String getDeviceName() {
		String alterDeviceName = Preference.getString(context, Constants.PreferenceFlag
				.SHARED_PREF_DEVICE_NAME);
		if (alterDeviceName != null) {
			return alterDeviceName;
		} else {
			return android.os.Build.DEVICE;
		}
	}

	public String getChangedDeviceName() {
		String changedDeviceName = Preference.getString(context, Constants.PreferenceFlag
				.SHARED_PREF_CHANGED_DEVICE_NAME);
		if (changedDeviceName != null){
			return changedDeviceName;
		} else {
			return android.os.Build.DEVICE;
		}
	}

	/**
	 * Returns the IMEI Number.
	 * @return - Device IMEI number.
	 */
	@SuppressLint({"MissingPermission", "HardwareIds"})
	// We are checking the permission with hasPermission()
	public String getIMEI() {
		String deviceId = null;
		if (telephonyManager == null) {
			Log.e(TAG, "TelephonyManager is not available on this device.");
			return null;
		}
		if (!CommonUtils.hasPermission(context, Manifest.permission.READ_PHONE_STATE)) {
			Log.e(TAG, Manifest.permission.READ_PHONE_STATE + " has not granted.");
			return null;
		}

		if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
			deviceId = telephonyManager.getDeviceId();
		} else if ((Build.VERSION_CODES.O <= Build.VERSION.SDK_INT && Build.VERSION.SDK_INT < Build.VERSION_CODES.Q)
				|| (Build.VERSION_CODES.O <= Build.VERSION.SDK_INT && CommonUtils.isDeviceOrProfileOwner(context))) {
			deviceId = telephonyManager.getImei();
		}

		return deviceId;
	}

	/**
	 * Returns the IMSI Number.
	 * @return - Device IMSI number.
	 */
	@SuppressLint("HardwareIds")
	// We are checking the permission with hasPermission()
	public String getIMSINumber() {
		if (telephonyManager != null &&
				CommonUtils.hasPermission(context, Manifest.permission.READ_PHONE_STATE)) {
			if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q
					|| (Build.VERSION_CODES.Q <= Build.VERSION.SDK_INT && CommonUtils.isDeviceOrProfileOwner(context))) {
				return telephonyManager.getSubscriberId();
			} else {
				Log.e(TAG, "Could not fetch IMSI due to enrollment type or OS version");
			}

		} else {
			Log.e(TAG, "Could not fetch IMSI due to permission or service unavailability.");
		}
		return null;
	}

	/**
	 * Returns true if the SIM changed
	 * @return returns SIM change status
	 */
	@SuppressLint({ "MissingPermission", "HardwareIds" })
	public Boolean isSimChanged() {
		String imsiNumber = getIMSINumber();
		if (imsiNumber != null) {
			if (Preference.getString(context, Constants.Device.IMSI) == null) {
				Preference.putString(context, Constants.Device.IMSI, imsiNumber);
			}
			if (!Preference.getString(context, Constants.Device.IMSI).equals(imsiNumber)) {
				Preference.putString(context, Constants.Device.IMSI, imsiNumber);
				return true;
			}
		}
		return false;
	}

	/**
	 * Returns the device WiFi MAC.
	 * @return - Device WiFi MAC.
	 */
	@SuppressLint("HardwareIds")
	public String getMACAddress() {
		if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && devicePolicyManager
				.isDeviceOwnerApp(Constants.AGENT_PACKAGE)) {
			return devicePolicyManager.getWifiMacAddress(cdmDeviceAdmin);
		} else {
			WifiManager wifiManager = (WifiManager) context.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
			if (wifiManager != null) {
				WifiInfo wInfo = wifiManager.getConnectionInfo();
				return wInfo.getMacAddress();
			} else {
				return null;
			}
		}
	}

	/**
	 * Returns the device WiFi BSSID.
	 * @return - Device WiFi BSSID.
	 */
	@SuppressLint("HardwareIds")
	public String getBSSID() {
		WifiManager wifiManager = (WifiManager) context.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
		if (wifiManager != null) {
			WifiInfo wInfo = wifiManager.getConnectionInfo();
			return wInfo.getBSSID();
		} else {
			return null;
		}
	}

	/**
	 * Get IP Addresses of the device.
	 * @return IP Addresses
	 * @throws AndroidAgentException when retrieving network interfaces
	 */
	public String getIpAddresses() throws AndroidAgentException {
		int serverVersion = Preference.getInt(context, Constants.SERVER_VERSION);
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
							if (serverVersion < Constants.ServerVersion.IOTS_350) {
								continue; // We are not sending IPv6 Addresses to previous versions
							}
							int delimiter = ipAddress.indexOf("%");
							ipAddress = delimiter < 0 ? ipAddress : ipAddress.substring(0, delimiter);
						}
						ipAddresses.add(ipAddress);
					}
				}
			}
			if (!ipAddresses.isEmpty()) {
				// We need to ensure maximum IP address length won't exceed 100 chars to be compatible with
				// previous versions.
				if (serverVersion < Constants.ServerVersion.IOTS_350) {
					while (ipAddresses.size() > 4) {
						ipAddresses.remove(ipAddresses.size() - 1);
					}
				}
				return new Gson().toJson(ipAddresses);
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
	public boolean isRooted() {
		return new RootChecker(context).isDeviceRooted();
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
	@SuppressLint({"HardwareIds", "MissingPermission"})
	public String getDeviceSerialNumber() {
		String serialNumber = null;
		if (CommonUtils.isProfileOwner(context) && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
			return Build.UNKNOWN;
		}

		try {
			Class<?> c = Class.forName("android.os.SystemProperties");
			Method get = c.getMethod("get", String.class);

			serialNumber = (String) get.invoke(c, "gsm.sn1");
			if (serialNumber == null || serialNumber.equals("")) {
				serialNumber = (String) get.invoke(c, "ril.serialnumber");
			}
			if (serialNumber == null || serialNumber.equals("")) {
				serialNumber = (String) get.invoke(c, "ro.serialno");
			}
			if (serialNumber == null || serialNumber.equals("")) {
				serialNumber = (String) get.invoke(c, "sys.serialnumber");
			}
			if ((serialNumber == null || serialNumber.equals(""))
					&& Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
					&& CommonUtils.isDeviceOrProfileOwner(context)
					&& CommonUtils.hasPermission(context, Manifest.permission.READ_PHONE_STATE)) {
				serialNumber = Build.getSerial();
			}
			if (serialNumber == null || serialNumber.equals("")) {
				serialNumber = Build.SERIAL;
			}
		} catch (Exception e) {
			Log.e(TAG, "Error occurred while getting the serial number of the device.", e);
		}

		// If none of the methods above worked
		if (serialNumber == null || serialNumber.equals("")) {
			serialNumber = Build.UNKNOWN;
		}

		return serialNumber;
	}

	/**
	 * This method is used to check the status of storage encryption.
	 * @return Returns the current status.
	 */
	public boolean isEncryptionEnabled() {
        if (CommonUtils.isDeviceAdminActive(context)) {
            switch (devicePolicyManager.getStorageEncryptionStatus()) {
                case DevicePolicyManager.ENCRYPTION_STATUS_ACTIVE_DEFAULT_KEY:
                case DevicePolicyManager.ENCRYPTION_STATUS_ACTIVE_PER_USER:
                case DevicePolicyManager.ENCRYPTION_STATUS_ACTIVE:
                    return true;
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
        return CommonUtils.isDeviceAdminActive(context) && devicePolicyManager.isActivePasswordSufficient();
	}

    /**
     * This method is used to get the MAC address of bluetooth hardware
     *
     * @return bluetooth MAC address
     */
	@SuppressLint("HardwareIds")
	public String getBluetoothMacAddress() {
		BluetoothAdapter bluetoothAdapter = BluetoothAdapter.getDefaultAdapter();
		if (bluetoothAdapter == null) {
			return null;
		}
		if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
			try {
				return bluetoothAdapter.getAddress();
			} catch (Exception ignore){
				return null;
			}
		} else {
			return bluetoothAdapter.getAddress();
		}
	}

    /**
     * This method is used to get status of WiFi AP.
     *
     * @return true if WiFi AP enabled
     * @throws AndroidAgentException when agent is not a system app
     */
    public boolean isWiFiTetheringEnabled() throws AndroidAgentException{
        try {
            WifiManager wifiManager = (WifiManager) context.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
            if (wifiManager != null) {
                return wifiManager.isWifiApEnabled();
            } else {
                return false;
            }
        } catch (Exception e){
            throw new AndroidAgentException("Does not have system app privileges");
        }
    }

	/**
	 * This method is used to check USB tethering is enabled
	 *
	 * @return true if USB tethering enabled
	 * @throws AndroidAgentException when agent is not a system app
	 */
	public boolean isUSBTetheringEnabled() throws AndroidAgentException {
		try {
			Enumeration<NetworkInterface> enumNetworkInterface = NetworkInterface.
					getNetworkInterfaces();
			while (enumNetworkInterface.hasMoreElements()) {
				NetworkInterface intf = enumNetworkInterface.nextElement();
				if (intf.getName().contains("rndis")) {
					return true;
				}
			}
		} catch (Exception e) {
			throw new AndroidAgentException("Error when detecting USB tethering status", e);
		}
		return false;
	}

    /**
     * This method is used to get status of Bluetooth AP.
     *
     * @return true if bluetooth AP enabled
     * @throws AndroidAgentException when agent is not a system app
     */
    @RequiresApi(api = Build.VERSION_CODES.KITKAT)
	public boolean isBluetoothTetheringEnabled() throws AndroidAgentException{
        Class<?> classBluetoothPan = BluetoothPan.class;
		Class<?>[] noparams = {};
        Method mIsBTTetheringOn;
        Constructor<?> cBTPan;
        try {
            mIsBTTetheringOn = classBluetoothPan.getDeclaredMethod("isTetheringOn", noparams);
            cBTPan = classBluetoothPan.getDeclaredConstructor(Context.class, BluetoothProfile.ServiceListener.class);
        } catch (NoSuchMethodException e) {
            throw new AndroidAgentException("Unable to get bluetooth pan declared methods", e);
        }
        cBTPan.setAccessible(true);
        Object btServiceInstance;
        try {
            btServiceInstance = cBTPan.newInstance(context, new BluetoothProfile.ServiceListener(){

                @Override
                public void onServiceConnected(int profile, BluetoothProfile proxy) {
                }

                @Override
                public void onServiceDisconnected(int profile) {
                }
            });
            return (Boolean) mIsBTTetheringOn.invoke(btServiceInstance);
        } catch (InstantiationException | IllegalAccessException | InvocationTargetException e) {
            throw new AndroidAgentException("Unable detect PAN status", e);
        }
    }

	/**
	 * This method is used to get accounts in the device.
	 *
	 * @return JSON String of Accounts which contains the account name and type
	 */
    public String getAccounts() throws AndroidAgentException {
		if (!CommonUtils.hasPermission(context, Manifest.permission.READ_CONTACTS)) {
			Log.e(TAG, "READ_CONTACTS permission has not granted");
		}
		List<JsonObject> accountNames = new ArrayList<>();
		AccountManager accountManager = (AccountManager) context
				.getSystemService(Context.ACCOUNT_SERVICE);
		if (accountManager != null) {
			Account[] accounts = accountManager.getAccounts();
			JsonObject accountJson;
			for (Account account : accounts) {
				accountJson = new JsonObject();
				accountJson.addProperty("name", account.name);
				accountJson.addProperty("type", account.type);
				accountNames.add(accountJson);
			}
		}
		return new Gson().toJson(accountNames);
	}

	/**
	 * This method is used to get accounts of a given type;
	 *
	 * @return List of account names belonging to the type.
	 */
	public List<String> getAccounts(String type) throws AndroidAgentException {
		if (!CommonUtils.hasPermission(context, Manifest.permission.READ_CONTACTS)) {
			throw new AndroidAgentException(Manifest.permission.READ_CONTACTS + " has not granted.");
		}
		List<String> accountNames = new ArrayList<>();
		AccountManager accountManager = (AccountManager) context
				.getSystemService(Context.ACCOUNT_SERVICE);
		if (accountManager != null) {
			Account[] accounts = accountManager.getAccountsByType(type);
			for (Account account : accounts) {
				accountNames.add(account.name);
			}
		}
		return accountNames;
	}
}
