/*
 * Copyright (C) 2024. Entgra (Pvt) Ltd, https://entgra.io
 * All Rights Reserved.
 *
 * Unauthorized copying/redistribution of this file, via any medium
 * is strictly prohibited.
 * Proprietary and confidential.
 *
 * Licensed under the Entgra Commercial License,
 * Version 1.0 (the "License");
 * you may not use this file except in compliance with the License.
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied.  See the License for the
 * specific language governing permissions and limitations
 * under the License.
 *
 * You may obtain a copy of the License at
 * https://entgra.io/licenses/entgra-commercial/1.0
 */

package org.wso2.iot.agent.services.operation;

import android.app.admin.DevicePolicyManager;
import android.content.Context;
import android.os.Build;
import android.util.Log;
import androidx.test.internal.runner.junit4.AndroidJUnit4ClassRunner;
import androidx.test.platform.app.InstrumentationRegistry;
import org.json.simple.JSONObject;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.wso2.iot.agent.AndroidAgentException;
import org.wso2.iot.agent.api.ApplicationManager;
import org.wso2.iot.agent.beans.DeviceAppInfo;
import org.wso2.iot.agent.beans.Operation;
import org.wso2.iot.agent.services.operation.util.MockOperationManager;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;

import java.util.Map;

import static junit.framework.TestCase.assertEquals;
import static org.junit.Assert.*;
import static org.wso2.iot.agent.utils.Constants.TAG;

@RunWith(AndroidJUnit4ClassRunner.class)
public class OperationManagerTest {
    Context context;
    MockOperationManager mockOperationManager;
    Operation operation;
    DevicePolicyManager devicePolicyManager;
    ApplicationManager applicationManager;

    @Before
    public void setUp() {
        context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        mockOperationManager = new MockOperationManager(context);
        operation = new Operation();
        applicationManager = new ApplicationManager(context);
    }

    @Test
    public void changeLockCode() throws AndroidAgentException {
        JSONObject payload = new JSONObject();
        payload.put(Constants.LOCK_CODE, "1234");
        payload.put(Constants.LOCK_TOKEN, "mockLockToken");
        operation.setPayLoad(payload);
        try {
            mockOperationManager.changeLockCode(operation);
            assertNotNull(operation.getPayLoad());
            operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
        } catch (Exception e) {
            operation.setStatus(Constants.OPERATION_VALUE_ERROR);
            throw new AndroidAgentException("Error in parsing CHANGE_LOCK_CODE payload.", e);
        }
        assertEquals(Constants.OPERATION_VALUE_COMPLETED, operation.getStatus());
    }

    @Test
    public void clearPassword() throws AndroidAgentException {
        JSONObject payload = new JSONObject();
        payload.put(Constants.LOCK_TOKEN, "mockLockToken");
        operation.setPayLoad(payload);
        try {
            mockOperationManager.clearPassword(operation);
            assertNotNull(operation.getPayLoad());
            operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
        } catch (Exception e) {
            operation.setStatus(Constants.OPERATION_VALUE_ERROR);
            throw new AndroidAgentException("Error in parsing CLEAR_PASSWORD payload.", e);
        }
        assertEquals(Constants.OPERATION_VALUE_COMPLETED, operation.getStatus());
    }

    @Test
    public void ringDevice() {
        devicePolicyManager = (DevicePolicyManager) context.getSystemService(Context.DEVICE_POLICY_SERVICE);
        assertTrue(Build.VERSION.SDK_INT >= Build.VERSION_CODES.O);
        mockOperationManager.ringDevice(operation);
        assertEquals(Constants.OPERATION_VALUE_COMPLETED, operation.getStatus());
    }

    @Test
    public void upgradeFirmware() throws AndroidAgentException {
        JSONObject payload = new JSONObject();
        payload.put("key", "value");
        operation.setPayLoad(payload);
        mockOperationManager.upgradeFirmware(operation);
        String schedule = Preference.getString(context, Constants.PreferenceFlag.PREF_KEY_SCHEDULE);
        assert payload.toString().equals(schedule);
        assert operation.getStatus().equals(Constants.OPERATION_VALUE_PROGRESS);
        if (Constants.DEBUG_MODE_ENABLED) {
            Log.d(TAG, "Firmware upgrade started.");
        }
    }

    @Test
    public void displayMessage() {
        JSONObject payload = new JSONObject();
        payload.put("lockScreenMessage", "Test Lock Screen Message");
        payload.put("settingAppSupportMessage", "Test Setting App Support Message");
        payload.put("disabledSettingSupportMessage", "Test Disabled Setting Support Message");
        operation.setPayLoad(payload.toString());
        try {
            mockOperationManager.displayMessage(operation);
            assertNotEquals(Constants.OPERATION_VALUE_ERROR, operation.getStatus());
        } catch (AndroidAgentException e) {
            fail("displayMessage threw an unexpected exception: " + e.getMessage());
        }
    }

    @Test
    public void getApplicationList() {
        Map<String, DeviceAppInfo> appList = applicationManager.getInstalledApps();
        assertNotNull(appList);
        assertFalse(appList.isEmpty());
        assertTrue(appList.size() >= 1);
    }

}