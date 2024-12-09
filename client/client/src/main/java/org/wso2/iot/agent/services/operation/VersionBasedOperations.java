/*
 * Copyright (c) 2016, WSO2 Inc. (http://www.wso2.org) All Rights Reserved.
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
package org.wso2.iot.agent.services.operation;

import org.wso2.iot.agent.AndroidAgentException;
import org.wso2.iot.agent.beans.ComplianceFeature;
import org.wso2.iot.agent.beans.Operation;

/**
 * This interface represents all the Operations that can be done through EMM Agent
 */
public interface VersionBasedOperations {

    /**
     * Upload file to the server
     *
     * @param operation -Operation object.
     */
    void uploadFile(Operation operation);

    /**
     * Wipe the device.
     *
     * @param operation - Operation object.
     */
    void wipeDevice(Operation operation) throws AndroidAgentException;

    /**
     * Display notification.
     *
     * @param operation - Operation object.
     */
    void displayNotification(org.wso2.iot.agent.beans.Operation operation) throws AndroidAgentException;

    /**
     * Display-message policy for show the messages on the specific areas in the devices.
     *
     * @param operation - Operation object.
     */
    void displayMessage(final Operation operation) throws AndroidAgentException;

    /**
     * Ring the device.
     *
     * @param operation - Operation object.
     */
    void ringDevice(org.wso2.iot.agent.beans.Operation operation);

    /**
     * Clear device password.
     *
     * @param operation - Operation object.
     */
    void clearPassword(Operation operation);

    /**
     * Remove device account.
     *
     * @param operation - Operation object.
     */
    void accountRemove(Operation operation) throws AndroidAgentException;

    /**
     * Install application/bundle.
     *
     * @param operation - Operation object.
     */
    void installAppBundle(Operation operation) throws AndroidAgentException;

    /**
     * Encrypt/Decrypt device storage.
     *
     * @param operation - Operation object.
     */
    void encryptStorage(Operation operation) throws AndroidAgentException;

    /**
     * Set device password policy.
     *
     * @param operation - Operation object.
     */
    void setPasswordPolicy(Operation operation);

    /**
     * Change device lock code.
     *
     * @param operation - Operation object.
     */
    void changeLockCode(Operation operation) throws AndroidAgentException;

    /**
     * Enterprise wipe the device.
     *
     * @param operation - Operation object.
     */
    void enterpriseWipe(Operation operation);

    /**
     * Blacklisting apps.
     *
     * @param operation - Operation object.
     */
    void blacklistApps(Operation operation) throws AndroidAgentException;

    /**
     * Disenroll the device from EMM.
     */
    void disenrollDevice(Operation operation);

    /**
     * Upgrading device firmware from the configured OTA server.
     *
     * @param operation - Operation object.
     */
    void upgradeFirmware(Operation operation) throws AndroidAgentException;

    /**
     * Reboot the device [System app required].
     *
     * @param operation - Operation object.
     */
    void rebootDevice(Operation operation) throws AndroidAgentException;

    /**
     * Execute shell commands as the super user.
     *
     * @param operation - Operation object.
     */
    void executeShellCommand(Operation operation) throws AndroidAgentException;

    /**
     * Setting system update policy.
     *
     * @param operation - Operation object.
     */
    void setSystemUpdatePolicy(Operation operation) throws AndroidAgentException;

    /**
     * Hide apps by package name
     *
     * @param operation - Operation object
     */
    void hideApp(Operation operation) throws AndroidAgentException;

    /**
     * Unhide apps by package name
     *
     * @param operation - Operation object
     */
    void unhideApp(Operation operation) throws AndroidAgentException;

    /**
     * Block uninstall by package name
     *
     * @param operation - Operation object
     */
    void blockUninstallByPackageName(Operation operation) throws AndroidAgentException;

    /**
     * Set Profile Name (User name will be changed if agent is the device owner).
     *
     * @param operation - Operation object
     */
    void setProfileName(Operation operation) throws AndroidAgentException;

    /**
     * Handle User Restriction related to Profile Owner.
     *
     * @param operation - Operation object
     */
    void handleOwnersRestriction(Operation operation);

    /**
     * Handle User Restriction related to Device Owner.
     *
     * @param operation - Operation object
     */
    void handleDeviceOwnerRestriction(Operation operation);

    /**
     * Configure work-profile
     *
     * @param operation - Operation object
     */
    void configureWorkProfile(Operation operation) throws AndroidAgentException;

    /**
     * Pass Operation to System Service Package
     *
     * @param operation - Operation object
     */
    void passOperationToSystemApp(org.wso2.iot.agent.beans.Operation operation);

    /**
     * Restrict access to applications
     *
     * @param operation  - Operation object
     * @throws AndroidAgentException
     */
    void restrictAccessToApplications(org.wso2.iot.agent.beans.Operation operation) throws AndroidAgentException;

    /**
     * Restrict access to accounts
     *
     * @param operation  - Operation object
     * @throws AndroidAgentException
     */
    void restrictAccessToAccounts(org.wso2.iot.agent.beans.Operation operation) throws AndroidAgentException;

    /**
     * Set policy bundle.
     *
     * @param operation - Operation object.
     */
    void setPolicyBundle(Operation operation);

    /**
     * Set monitoring policy bundle.
     *
     * @param operation - Operation object.
     */
    void setMonitoringPolicyBundle(Operation operation);

    /**
     * Restrict response to runtime permission requests by apps.
     * @param operation
     * @throws AndroidAgentException
     */
    void setRuntimePermissionPolicy(org.wso2.iot.agent.beans.Operation operation) throws AndroidAgentException;

    /**
     * Disable StatusBar.
     *
     * @param operation - Operation object.
     */
    void setStatusBarDisabled(Operation operation);

    /**
     * Disable ScreenCapturing.
     *
     * @param operation - Operation object.
     */
    void setScreenCaptureDisabled(Operation operation);

    /**
     * Configure AutoTime requirement.
     *
     * @param operation - Operation object.
     */
    void setAutoTimeRequired(Operation operation);

    /**
     * Configure COSU profile requirement.
     *
     * @param operation - Operation object.
     */
    void configureCOSUProfile(Operation operation) throws AndroidAgentException;

    /**
     * Configure global http proxy recommendation.
     *
     * @param operation operation object which contains proxy information
     * @throws AndroidAgentException if unable to configure proxy
     */
    void setRecommendedGlobalProxy(Operation operation) throws AndroidAgentException;

    /**
     * Configure application restriction to a given app identifier
     *
     * @param operation operation object.
     * @throws AndroidAgentException
     */
    void setApplicationRestriction(Operation operation) throws AndroidAgentException;

    /**
     * Checks Work-Profile policy on the device (Particular work-profile configuration in the policy
     * should be enforced).
     * @param operation - Operation object.
     * @return policy - ComplianceFeature object.
     */
    ComplianceFeature checkWorkProfilePolicy(Operation operation, ComplianceFeature policy)
            throws AndroidAgentException;

    /**
     * Checks Runtime Permission policy on the device (Particular runtime permission type in the policy should be enforced).
     *
     * @param operation - Operation object.
     * @return policy - ComplianceFeature object.
     */
    ComplianceFeature checkRuntimePermissionPolicy(Operation operation, ComplianceFeature policy)
            throws AndroidAgentException;

    /**
     * Configure VPN
     * @param operation
     * @throws AndroidAgentException
     */
    void configureVPN(org.wso2.iot.agent.beans.Operation operation) throws AndroidAgentException;

    /**
     * Configure backup service
     * @param operation
     * @throws AndroidAgentException
     */
    void enableBackupService(org.wso2.iot.agent.beans.Operation operation) throws AndroidAgentException;

    /**
     * Configure disallow location config restriction
     * @param operation
     * @throws AndroidAgentException
     */
    void disAllowConfigureLocation(Operation operation) throws AndroidAgentException;

    /**
     * Configure disallow airplane mode restriction
     * @param operation
     * @throws AndroidAgentException
     */
    void disallowAirplaneMode(Operation operation) throws AndroidAgentException;

    /**
     * Configure disallow mobile data off restriction
     * @param operation
     * @throws AndroidAgentException
     */
    void disallowMobileDataOff(Operation operation) throws AndroidAgentException;

    /**
     * Configure disallow default SIM change restriction
     * @param operation
     * @throws AndroidAgentException
     */
    void disallowDefaultSIMChange(Operation operation) throws AndroidAgentException;

    /**
     * Register current SIM as the default SIM
     * @param operation
     * @throws AndroidAgentException
     */
    void updateDefaultSIM(Operation operation) throws AndroidAgentException;

    /**
     * Add a new Google account
     * @param operation
     * @throws AndroidAgentException
     */
    void addGoogleAccount(Operation operation) throws AndroidAgentException;

    /**
     * operations to run on secure folder of the device.
     *
     * @param operation - Operation object.
     */
    void secureFolder(Operation operation) throws AndroidAgentException;
    void secureFolderConfig(Operation operation) throws AndroidAgentException;

    /**
     * Restriction to usb signaling
     * @param operation
     * @throws AndroidAgentException
     */
    void setUsbDataSignalingEnabled(Operation operation) throws AndroidAgentException;

}
