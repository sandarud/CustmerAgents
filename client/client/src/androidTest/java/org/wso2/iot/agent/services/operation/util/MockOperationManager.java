/*
 * Copyright (c) 2017, WSO2 Inc. (http://www.wso2.org) All Rights Reserved.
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
package org.wso2.iot.agent.services.operation.util;

import android.content.Context;

import org.json.JSONObject;
import org.wso2.iot.agent.AndroidAgentException;
import org.wso2.iot.agent.beans.ComplianceFeature;
import org.wso2.iot.agent.beans.Operation;
import org.wso2.iot.agent.services.operation.OperationManager;

/**
 * Class extending OperationManager for testing purposes since it is abstract.
 */
public class MockOperationManager extends OperationManager {

    public MockOperationManager(Context context) {
        super(context);
    }

    @Override
    public void wipeDevice(Operation operation) {

    }

    @Override
    public void displayNotification(Operation operation) {

    }

    @Override
    public void clearPassword(Operation operation) {

    }

    @Override
    public void installAppBundle(Operation operation) {

    }

    @Override
    protected void installApplication(JSONObject appData, Operation operation) throws AndroidAgentException {

    }

    @Override
    public void encryptStorage(Operation operation) {

    }

    @Override
    public void setPasswordPolicy(Operation operation) {

    }

    @Override
    public void changeLockCode(Operation operation) {

    }

    @Override
    public void enterpriseWipe(Operation operation) {

    }

    @Override
    public void disenrollDevice(Operation operation) {

    }

    @Override
    public void setSystemUpdatePolicy(Operation operation) {

    }

    @Override
    public void hideApp(Operation operation) {

    }

    @Override
    public void unhideApp(Operation operation) {

    }

    @Override
    public void blockUninstallByPackageName(Operation operation) {

    }

    @Override
    public void setProfileName(Operation operation) {

    }

    @Override
    public void handleOwnersRestriction(Operation operation) {

    }

    @Override
    public void handleDeviceOwnerRestriction(Operation operation) {

    }

    @Override
    public void configureWorkProfile(Operation operation) {

    }

    @Override
    public void restrictAccessToApplications(Operation operation) {

    }

    @Override
    public void restrictAccessToAccounts(Operation operation) {

    }

    @Override
    public void setPolicyBundle(Operation operation) {

    }

    @Override
    public void setMonitoringPolicyBundle(Operation operation) {

    }

    @Override
    public void setRuntimePermissionPolicy(Operation operation) {

    }

    @Override
    public void setStatusBarDisabled(Operation operation) {

    }

    @Override
    public void setScreenCaptureDisabled(Operation operation) {

    }

    @Override
    public void setAutoTimeRequired(Operation operation) {

    }

    @Override
    public void configureCOSUProfile(Operation operation) {

    }

    @Override
    public void setRecommendedGlobalProxy(Operation operation) {

    }

    @Override
    public void setApplicationRestriction(Operation operation) throws AndroidAgentException {

    }

    @Override
    public ComplianceFeature checkWorkProfilePolicy(Operation operation, ComplianceFeature policy) {
        return null;
    }

    @Override
    public ComplianceFeature checkRuntimePermissionPolicy(Operation operation, ComplianceFeature policy) {
        return null;
    }

    @Override
    public void disAllowConfigureLocation(Operation operation) throws AndroidAgentException {

    }

    @Override
    public void disallowAirplaneMode(Operation operation) throws AndroidAgentException {

    }

    @Override
    public void disallowMobileDataOff(Operation operation) throws AndroidAgentException {

    }
    @Override
    public void disallowDefaultSIMChange(Operation operation) throws AndroidAgentException {

    }

    @Override
    public void updateDefaultSIM(Operation operation) throws AndroidAgentException {

    }

    @Override
    public void addGoogleAccount(Operation operation) throws AndroidAgentException {

    }
    /**
     * Revokes USB data signaling enabling policy on the device
     */
    @Override
    public void setUsbDataSignalingEnabled(Operation operation) {

    }
}

