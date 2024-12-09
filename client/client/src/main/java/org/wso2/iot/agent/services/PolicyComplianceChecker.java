/*
 *
 *  Copyright (c) 2016, WSO2 Inc. (http://www.wso2.org) All Rights Reserved.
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

import android.content.Context;
import android.os.Build;
import android.util.Log;

import org.wso2.iot.agent.AndroidAgentException;
import org.wso2.iot.agent.api.ApplicationManager;
import org.wso2.iot.agent.beans.ComplianceFeature;
import org.wso2.iot.agent.beans.Operation;
import org.wso2.iot.agent.services.operation.OperationManager;
import org.wso2.iot.agent.services.operation.OperationManagerFactory;
import org.wso2.iot.agent.services.operation.OperationProcessor;
import org.wso2.iot.agent.utils.CommonUtils;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;

/**
 * This class is used to check device policy compliance by checking each policy
 * with current device status.
 */
public class PolicyComplianceChecker {

    private final Context context;
    private final ApplicationManager applicationManager;
    private final OperationManager operationManager;
    private static final String TAG = PolicyComplianceChecker.class.getSimpleName();


    public PolicyComplianceChecker(Context context) {
        this.context = context;
        this.applicationManager = new ApplicationManager(context.getApplicationContext());
        OperationManagerFactory operationManagerFactory = new OperationManagerFactory(context);
        operationManager = operationManagerFactory.getOperationManager();
    }

    /**
     * Checks EMM policy on the device.
     *
     * @param operation - Operation object.
     * @return policy - ComplianceFeature object.
     */
    public ComplianceFeature checkPolicyState(Operation operation)
            throws AndroidAgentException {

        ComplianceFeature policy = new ComplianceFeature();
        policy.setFeatureCode(operation.getCode());
        policy.setCorrectiveActionIds(operation.getCorrectiveActionIds());

        switch (operation.getCode()) {

            case Constants.Operation.CAMERA:
                return operationManager.checkCameraPolicy(operation, policy);
            case Constants.Operation.BACKUP_SERVICE:
                return operationManager.checkBackupPolicy(operation, policy);
            case Constants.Operation.INSTALL_APPLICATION:
                return operationManager.checkInstallAppPolicy(operation, policy);
            case Constants.Operation.UNINSTALL_APPLICATION:
                return operationManager.checkUninstallAppPolicy(operation, policy);
            case Constants.Operation.ENCRYPT_STORAGE:
                return operationManager.checkEncryptPolicy(operation, policy);
            case Constants.Operation.PASSCODE_POLICY:
                return operationManager.checkPasswordPolicy(policy);
            case Constants.Operation.WIFI:
                return operationManager.checkWifiPolicy(operation, policy);
            case Constants.Operation.WIFI_RESTRICTIONS:
                return operationManager.checkWifiRestrictionsPolicy(operation, policy);
            case Constants.Operation.APN:
                return operationManager.checkAPNPolicy(policy);
            case Constants.Operation.WORK_PROFILE:
                return operationManager.checkWorkProfilePolicy(operation, policy);
            case Constants.Operation.RUNTIME_PERMISSION_POLICY:
                return operationManager.checkRuntimePermissionPolicy(operation, policy);
            case Constants.Operation.ENROLLMENT_APP_INSTALL:
                return operationManager.checkEnrollmentAppInstallPolicy(operation, policy);
            case Constants.Operation.DISPLAY_MESSAGE_CONFIGURATION:
                return operationManager.checkDisplayMessagePolicy(operation, policy);
            case Constants.Operation.APP_USAGE:
                return operationManager.checkAppUsageTimeConfigurationPolicy(policy);
            case Constants.Operation.USER_PERIPHERALS:
                return operationManager.checkUserPeripheralsPolicy(operation, policy);
            case Constants.Operation.SPEED_LIMIT_CHECK:
                return operationManager.checkSpeedLimitPolicy(operation, policy);
            case Constants.Operation.VPN:
                policy.setCompliance("CONNECTED".equals(
                        Preference.getString(context, Constants.PreferenceFlag.VPN_STATUS)));
                return policy;
            case Constants.Operation.COSU_PROFILE_POLICY:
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
            case Constants.Operation.SYSTEM_UPDATE_POLICY:
            case Constants.Operation.DISALLOW_DISABLE_MOBILE_DATA:
            case Constants.Operation.DISALLOW_CHANGE_DEFAULT_SIM:
            case Constants.Operation.ALLOW_WHITE_LISTED_APPS_ONLY:
            case Constants.Operation.SET_USB_DATA_SIGNALING_ENABLED:
            case Constants.Operation.GLOBAL_PROXY:


            if(applicationManager.isPackageInstalled(Constants.SYSTEM_SERVICE_PACKAGE)) {
                    CommonUtils.callSystemApp(context, operation.getCode(),
                            Boolean.toString(operation.isEnabled()), null);
                }
                // Since without rooting the device a policy set by the device owner cannot
                // be violated or overridden, no compliance check is necessary.
                //TODO: implement a mechanism in the system app to call the agent back and report
                //policy status to agent.
                policy.setCompliance(true);
                return policy;
            case Constants.Operation.APP_RESTRICTION:
                return operationManager.checkAppRestrictionPolicy(operation, policy);
            case Constants.Operation.ACCOUNT_RESTRICTION:
                return operationManager.checkAccountRestrictionPolicy(operation, policy);
            case Constants.Operation.INSTALL_CERT:
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                    return operationManager.checkCertPolicy(operation, policy);
                }
            case Constants.Operation.CORRECTIVE_POLICY:
                return operationManager.monitorCorrectivePolicy(policy);
            case Constants.Operation.SECURE_BROWSER:
            case Constants.Operation.GEOFENCE:
            case Constants.Operation.SECURE_FOLDER_CONFIG:
                policy.setCompliance(true);
                return policy;
            case Constants.Operation.ENTERPRISE_FACTORY_RESET_PROTECTION:
                return operationManager.checkEnterpriseFactoryResetProtection(policy);
            case Constants.Operation.POLICY_ACTIONS:
                return operationManager.monitorCorrectivePolicyList(policy);
            case Constants.Operation.DEVICE_THEME_WALLPAPER:
                return operationManager.checkDeviceThemeWallpaperPolicy(operation, policy);
            case Constants.Operation.DEVICE_THEME_AUDIO:
                return operationManager.checkDeviceThemeAudioPolicy(operation, policy);
            case Constants.Operation.INPUT_METHODS:
                return operationManager.checkInputMethods(operation, policy);
            default:
                Log.e(TAG,"Invalid operation code received");
                policy.setCompliance(true);
                return policy;
        }
    }
}

