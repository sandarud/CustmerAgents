/*
 *
 *  Copyright (c) 2015, WSO2 Inc. (http://www.wso2.org) All Rights Reserved.
 *
 *  Licensed under the Apache License, Version 2.0 (the "License");
 *  you may not use this file except in compliance with the License.
 *  You may obtain a copy of the License at
 *
 *  http://www.apache.org/licenses/LICENSE-2.0
 *
 *  Unless required by applicable law or agreed to in writing, software
 *  distributed under the License is distributed on an "AS IS" BASIS,
 *  WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *  See the License for the specific language governing permissions and
 *  limitations under the License.
 *
 *
 *  Copyright (c) 2018, Entgra (Pvt) Ltd. (http://www.entgra.io) All Rights Reserved.
 *
 *  Entgra (Pvt) Ltd. licenses this file to you under the Apache License,
 *  Version 2.0 (the "License"); you may not use this file except
 *  in compliance with the License.
 *  You may obtain a copy of the License at
 *
 *    http://www.apache.org/licenses/LICENSE-2.0
 *
 *  Unless required by applicable law or agreed to in writing,
 *  software distributed under the License is distributed on an
 *  "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 *  KIND, either express or implied. See the License for the
 *  specific language governing permissions and limitations
 *  under the License.
 */

package org.wso2.iot.agent.services;

import android.util.Log;

import com.google.gson.Gson;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.wso2.iot.agent.AndroidAgentException;
import org.wso2.iot.agent.beans.GeofenceData;
import org.wso2.iot.agent.beans.Operation;
import org.wso2.iot.agent.beans.SSLCertificate;
import org.wso2.iot.agent.utils.Constants;

import java.security.Principal;
import java.util.ArrayList;
import java.util.List;

import javax.security.cert.CertificateException;
import javax.security.cert.X509Certificate;

/**
 * This class is used to create specific operation with respect to
 * received policy payload.
 */
public class PolicyOperationsMapper {

	private static final String TAG = PolicyOperationsMapper.class.getSimpleName();
	// invalid flag is used to denote operations that are built within agent
	// thus, it does not have to send to server
	private static final int INVALID_FLAG = -1;
	private static int certPolicyId = -1;

	public Operation getOperation(org.wso2.iot.agent.beans.Operation operation) throws AndroidAgentException {
		switch (operation.getCode()) {
			case Constants.Operation.CAMERA:
				return buildCameraOperation(operation);
			case Constants.Operation.BACKUP_SERVICE:
				return buildBackupOperation(operation);
			case Constants.Operation.INSTALL_APPLICATION:
				return buildInstallAppOperation(operation);
			case Constants.Operation.UNINSTALL_APPLICATION:
				return buildUninstallAppOperation(operation);
			case Constants.Operation.ENCRYPT_STORAGE:
				return buildEncryptOperation(operation);
			case Constants.Operation.PASSCODE_POLICY:
				return buildPasswordPolicyOperation(operation);
			case Constants.Operation.WIFI:
				return buildWifiOperation(operation);
			case Constants.Operation.APN:
				return buildAPNOperation(operation);
            case Constants.Operation.GLOBAL_PROXY:
                return buildGlobalProxyOperation(operation);
			case Constants.Operation.APP_RESTRICTION:
				return buildApplicationRestrictionOpearation(operation);
			case Constants.Operation.WORK_PROFILE:
				return buildWorkProfileOperation(operation);
			case Constants.Operation.COSU_PROFILE_POLICY:
				return buildCOSUProfileConfigurationOperation(operation);
			case Constants.Operation.DISALLOW_ADJUST_VOLUME:
			case Constants.Operation.DISALLOW_CONFIG_BLUETOOTH:
			case Constants.Operation.DISALLOW_CONFIG_CELL_BROADCASTS:
			case Constants.Operation.DISALLOW_CONFIG_CREDENTIALS:
			case Constants.Operation.DISALLOW_CONFIG_MOBILE_NETWORKS:
			case Constants.Operation.DISALLOW_CONFIG_TETHERING:
			case Constants.Operation.DISALLOW_CONFIG_VPN:
			case Constants.Operation.DISALLOW_CONFIG_APN:
			case Constants.Operation.DISALLOW_CONFIG_WIFI:
			case Constants.Operation.DISALLOW_APPS_CONTROL:
			case Constants.Operation.DISALLOW_CREATE_WINDOWS:
			case Constants.Operation.DISALLOW_CROSS_PROFILE_COPY_PASTE:
			case Constants.Operation.DISALLOW_DEBUGGING_FEATURES:
			case Constants.Operation.DISALLOW_FACTORY_RESET:
			case Constants.Operation.DISALLOW_ADD_USER:
			case Constants.Operation.DISALLOW_INSTALL_APPS:
			case Constants.Operation.DISALLOW_INSTALL_UNKNOWN_SOURCES:
			case Constants.Operation.DISALLOW_MODIFY_ACCOUNTS:
			case Constants.Operation.DISALLOW_MOUNT_PHYSICAL_MEDIA:
			case Constants.Operation.DISALLOW_NETWORK_RESET:
			case Constants.Operation.DISALLOW_OUTGOING_BEAM:
			case Constants.Operation.DISALLOW_OUTGOING_CALLS:
			case Constants.Operation.DISALLOW_REMOVE_USER:
			case Constants.Operation.DISALLOW_SAFE_BOOT:
			case Constants.Operation.DISALLOW_SHARE_LOCATION:
			case Constants.Operation.DISALLOW_SMS:
			case Constants.Operation.DISALLOW_UNINSTALL_APPS:
			case Constants.Operation.DISALLOW_UNMUTE_MICROPHONE:
			case Constants.Operation.DISALLOW_USB_FILE_TRANSFER:
            case Constants.Operation.DISALLOW_SET_WALLPAPER:
            case Constants.Operation.DISALLOW_SET_USER_ICON:
            case Constants.Operation.DISALLOW_REMOVE_MANAGEMENT_PROFILE:
            case Constants.Operation.DISALLOW_AUTOFILL:
            case Constants.Operation.DISALLOW_BLUETOOTH:
            case Constants.Operation.DISALLOW_BLUETOOTH_SHARING:
            case Constants.Operation.DISALLOW_DATA_ROAMING:
			case Constants.Operation.ALLOW_PARENT_PROFILE_APP_LINKING:
			case Constants.Operation.ENSURE_VERIFY_APPS:
			case Constants.Operation.AUTO_TIME:
			case Constants.Operation.ENABLE_ADMIN:
			case Constants.Operation.SET_SCREEN_CAPTURE_DISABLED:
			case Constants.Operation.SET_STATUS_BAR_DISABLED:
			case Constants.Operation.DISALLOW_AIRPLANE_MODE:
			case Constants.Operation.DISALLOW_CONFIG_LOCATION:
			case Constants.Operation.DISALLOW_DISABLE_MOBILE_DATA:
				return buildRestrictionOperation(operation);
			case Constants.Operation.SYSTEM_UPDATE_POLICY:
				return buildKioskOperation(operation);
			case Constants.Operation.RUNTIME_PERMISSION_POLICY:
				return buildRunTimePermissionPolicyOperation(operation);
			case Constants.Operation.VPN:
			case Constants.Operation.ENROLLMENT_APP_INSTALL:
			case Constants.Operation.CORRECTIVE_POLICY:
			case Constants.Operation.POLICY_ACTIONS:
				return operation;
			case Constants.Operation.DISPLAY_MESSAGE_CONFIGURATION:
				return buildDisplayMessageOperation(operation);
			case Constants.Operation.APPLICATION_LIST:
				return buildApplicationUsageTimeConfiguration(operation);
            case Constants.Operation.INSTALL_CERT:
                return buildCertAddOperation(operation);
			case Constants.Operation.SECURE_BROWSER:
				return buildSecureBrowserOperation(operation);
			case Constants.Operation.USER_PERIPHERALS:
				return buildUserPeripherals(operation);
			case Constants.Operation.ENTERPRISE_FACTORY_RESET_PROTECTION:
				return buildEnterpriseFactoryResetProtectionOperation(operation);
			case Constants.Operation.GEOFENCE :
				return buildGeoFenceOperation(operation);
			default:
				String msg = "Operation '" + operation.getCode() + "' is not supported";
				operation.setId(INVALID_FLAG);
				operation.setStatus(Constants.Operation.OPERATION_VALUE_ERROR);
				operation.setOperationResponse(msg);
				Log.w(TAG, msg);
				return operation;
		}
	}

    /**
     * Extracts the payload from policy bundle and create an operation object for
     * certificate install operation
     *
     * @param operation operation object that has the policy payload
     * @return @{@link Operation} object
     * @throws AndroidAgentException if any issues arise while the payload parsing or, x509 cert creation
     */
    private Operation buildCertAddOperation(Operation operation) throws AndroidAgentException {
        JSONObject payload = null;
        operation.setId(--certPolicyId);
        String content = null;
        List<SSLCertificate> certificates = new ArrayList<>();
        try {
            payload = new JSONObject(operation.getPayLoad().toString());
            if (Constants.DEBUG_MODE_ENABLED) {
                Log.d(TAG, "SSL Cert Payload : " + payload.toString());
            }
            JSONArray certList = payload.getJSONArray(Constants.Operation.CERT_LIST);
            if (certList != null && certList.length() > 0) {
                for (int i = 0; i < certList.length(); i++) {
                    JSONObject certObj = certList.getJSONObject(i);
                    content = certObj.getString(Constants.Operation.CERT_CONTENT);
                    X509Certificate instance = X509Certificate.getInstance(content.getBytes());
                    Principal subjectDN = instance.getSubjectDN();
                    if (Constants.DEBUG_MODE_ENABLED) {
                        Log.d(TAG, "Subject DN of the cert : " + subjectDN.getName());
                    }
                    SSLCertificate sslCertificate = new SSLCertificate();
                    sslCertificate.setCertContent(content);
                    sslCertificate.setSubjectDn(subjectDN.getName());
                    sslCertificate.setCertName(certObj.getString(Constants.Operation.CERT_NAME));
                    certificates.add(sslCertificate);
                }
                operation.setPayLoad(new Gson().toJson(certificates));
                return operation;
            } else {
                Log.w(TAG, "Certificate list is empty or null");
                throw new AndroidAgentException("Certificate list is empty or null");
            }
        } catch (JSONException e) {
            Log.e(TAG, "Cert operation payload parse failed " + payload, e);
            throw new AndroidAgentException("Error occurred while parsing cert payload.", e);
        } catch (CertificateException e) {
            Log.e(TAG, "Certificate parsing failed for cert content" + content, e);
            throw new AndroidAgentException("Certificate parsing failed.", e);
        }
    }

	private Operation buildRestrictionOperation(Operation operation) throws AndroidAgentException {
		operation.setId(INVALID_FLAG);
		try {
			JSONObject payload = new JSONObject(operation.getPayLoad().toString());
			boolean enabled = payload.getBoolean("enabled");
			operation.setEnabled(enabled);
			return operation;
		} catch (JSONException e) {
			throw new AndroidAgentException("Error occurred while parsing payload.", e);
		}
	}

	private Operation buildCameraOperation(Operation operation) throws AndroidAgentException {
		operation.setId(INVALID_FLAG);
		try {
			JSONObject payload = new JSONObject(operation.getPayLoad().toString());
			boolean enabled = payload.getBoolean("enabled");
			operation.setEnabled(enabled);
			return operation;
		} catch (JSONException e) {
			throw new AndroidAgentException("Error occurred while parsing payload.", e);
		}
	}

	private Operation buildBackupOperation(Operation operation) throws AndroidAgentException {
		operation.setId(INVALID_FLAG);
		try {
			JSONObject payload = new JSONObject(operation.getPayLoad().toString());
			boolean enabled = payload.getBoolean("enabled");
			operation.setEnabled(enabled);
			return operation;
		} catch (JSONException e) {
			throw new AndroidAgentException("Error occurred while parsing payload.", e);
		}
	}

	private Operation buildWorkProfileOperation(Operation operation) {
		operation.setId(INVALID_FLAG);
		return operation;
	}
	private Operation buildInstallAppOperation(Operation operation) {
		operation.setId(INVALID_FLAG);
		return operation;
	}

	private Operation buildUninstallAppOperation(Operation operation) {
		operation.setId(INVALID_FLAG);
		return operation;
	}

	private Operation buildEncryptOperation(Operation operation) throws AndroidAgentException {
		operation.setId(INVALID_FLAG);
		try {
			JSONObject payload = new JSONObject(operation.getPayLoad().toString());
			boolean encrypt = payload.getBoolean("encrypted");
			operation.setEnabled(encrypt);
			return operation;
		} catch (JSONException e) {
			throw new AndroidAgentException("Error occurred while parsing payload.", e);
		}
	}

	private Operation buildPasswordPolicyOperation(Operation operation) {
		operation.setId(INVALID_FLAG);
		return operation;
	}

	private Operation buildWifiOperation(Operation operation) {
		operation.setId(INVALID_FLAG);
		return operation;
	}

	private Operation buildAPNOperation(Operation operation) {
		operation.setId(INVALID_FLAG);
		return operation;
	}

	private Operation buildGlobalProxyOperation(Operation operation) {
		operation.setId(INVALID_FLAG);
		return operation;
	}

	private Operation buildApplicationRestrictionOpearation(Operation operation) {
		operation.setId(INVALID_FLAG);
		return operation;
	}

	private Operation buildKioskOperation(Operation operation) {
		operation.setId(INVALID_FLAG);
		return operation;
	}

	private Operation buildRunTimePermissionPolicyOperation(Operation operation) {
		operation.setId(INVALID_FLAG);
		return operation;
	}

	private Operation buildCOSUProfileConfigurationOperation(Operation operation) {
		operation.setId(INVALID_FLAG);
		return operation;
	}

	private Operation buildDisplayMessageOperation(Operation operation) {
		operation.setId(INVALID_FLAG);
		return operation;
	}

	private Operation buildApplicationUsageTimeConfiguration(Operation operation) {
		operation.setId(INVALID_FLAG);
		return operation;
	}

	private Operation buildSecureBrowserOperation(Operation operation) {
		operation.setId(INVALID_FLAG);
		return operation;
	}

	private Operation buildUserPeripherals(Operation operation) {
		operation.setId(INVALID_FLAG);
		return operation;
	}

	private Operation buildEnterpriseFactoryResetProtectionOperation(Operation operation) {
		operation.setId(INVALID_FLAG);
		return operation;
	}

	/**
	 * Extracts the payload from policy bundle and create an operation object for
	 * create geo fences on the device
	 *
	 * @param operation operation object that has the policy payload
	 * @return @{@link Operation} object
	 * @throws AndroidAgentException if any issues arise while the payload parsing
	 */
	private Operation buildGeoFenceOperation(Operation operation) throws AndroidAgentException {
		List<GeofenceData> geoFenceDataList = new ArrayList<>();
		JSONObject payload = null;
		//todo change extraction method with the changed payload
		try {
			if (operation.getPayLoad() != null) {
				payload = new JSONObject(operation.getPayLoad().toString());
				if (Constants.DEBUG_MODE_ENABLED) {
					Log.d(TAG, "Geo Fence Payload : " + payload.toString());
				}
				JSONArray fenceList = payload.getJSONArray(Constants.GeoFence.GEOFENCE_LIST);
				if (fenceList != null && fenceList.length() > 0) {
					for (int i = 0; i < fenceList.length(); i++) {
						JSONObject geoFence = fenceList.getJSONObject(i);
						GeofenceData geofenceData = new GeofenceData();
						geofenceData.setFenceId(geoFence.getInt(Constants.GeoFence.FENCE_ID));
						geofenceData.setRadius(geoFence.getInt(Constants.GeoFence.RADIUS));
						geofenceData.setLatitude(geoFence.getDouble(Constants.GeoFence.LATITUDE));
						geofenceData.setLongitude(geoFence.getDouble(Constants.GeoFence.LONGITUDE));
						geofenceData.setFenceName(geoFence.getString(Constants.GeoFence.FENCE_NAME));
						geofenceData.setExpirationInMillis(-1); //TODO discuss
						geofenceData.setCompliancePolicyId(geoFence.getInt
								(Constants.GeoFence.COMPLIANCE_POLICY_ID));
						geofenceData.setCorrectivePolicyId(geoFence.getInt
								(Constants.GeoFence.CORRECTIVE_POLICY_ID));
						geoFenceDataList.add(geofenceData);
					}
					operation.setPayLoad(new Gson().toJson(geoFenceDataList));
					return operation;
				} else {
					String msg = "Geo fence data is empty or null";
					Log.d(TAG, msg);
					operation.setStatus(Constants.OPERATION_VALUE_ERROR);
					throw new AndroidAgentException(msg);
				}
			} else {
				String msg = "Geo fence payload is null";
				Log.d(TAG, msg);
				operation.setStatus(Constants.OPERATION_VALUE_ERROR);
				throw new AndroidAgentException(msg);
			}
		} catch (JSONException e) {
			Log.e(TAG, "Geo Fence operation payload parse failed " + payload, e);
			operation.setStatus(Constants.OPERATION_VALUE_ERROR);
			throw new AndroidAgentException("Error occurred while parsing geo fence payload.", e);
		}
	}
}