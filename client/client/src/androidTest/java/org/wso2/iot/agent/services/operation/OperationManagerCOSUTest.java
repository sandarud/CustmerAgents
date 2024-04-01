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
import android.os.Bundle;
import androidx.test.internal.runner.junit4.AndroidJUnit4ClassRunner;
import androidx.test.platform.app.InstrumentationRegistry;
import com.google.gson.JsonObject;
import org.json.JSONException;
import org.json.JSONObject;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.wso2.iot.agent.AndroidAgentException;
import org.wso2.iot.agent.beans.Operation;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;

import static junit.framework.TestCase.assertEquals;
import static org.junit.Assert.assertTrue;

@RunWith(AndroidJUnit4ClassRunner.class)
public class OperationManagerCOSUTest {
    private final ByteArrayOutputStream outContent = new ByteArrayOutputStream();
    OperationManagerCOSU operationManagerCOSU;
    Context context;
    DevicePolicyManager devicePolicyManager;
    Operation operation;

    @Before
    public void setUp() {
        context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        operationManagerCOSU = new OperationManagerCOSU(context);
        System.setOut(new PrintStream(outContent));
        operation = new Operation();
    }

    @Test
    public void ringDevice() {
        devicePolicyManager = (DevicePolicyManager) context.getSystemService(Context.DEVICE_POLICY_SERVICE);
        assertTrue(Build.VERSION.SDK_INT >= Build.VERSION_CODES.O);
        operationManagerCOSU.ringDevice(operation);
        assertEquals(Constants.OPERATION_VALUE_COMPLETED, operation.getStatus());
    }

    @Test
    public void enterpriseWipe() {
        operationManagerCOSU.enterpriseWipe(operation);
        assertEquals(Constants.OPERATION_VALUE_COMPLETED, operation.getStatus());
    }

    @Test
    public void appConfigurationsTest() throws JSONException {
        JSONObject payload = new JSONObject();
        payload.put(Constants.AppRestriction.APP_IDENTIFIER, "com.example.app");
        JSONObject restrictions = new JSONObject();
        restrictions.put("key1", "value1");
        restrictions.put("key2", "value2");
        payload.put(Constants.AppRestriction.RESTRICTION_PAYLOAD, restrictions.toString());
        operation.setPayLoad(payload.toString());
        devicePolicyManager = (DevicePolicyManager) context.getSystemService(Context.DEVICE_POLICY_SERVICE);
        Bundle expectedBundle = new Bundle();
        expectedBundle.putString("key1", "value1");
        expectedBundle.putString("key2", "value2");
        try {
            operationManagerCOSU.setApplicationRestriction(operation);
        } catch (AndroidAgentException e) {
            e.printStackTrace();
        }
        assertEquals(Constants.OPERATION_VALUE_COMPLETED, operation.getStatus());
    }

    @Test
    public void addGoogleAccount() throws AndroidAgentException {
        Preference.putBoolean(context, Constants.PreferenceFlag.IS_GOOGLE_ACCOUNT_CREATED, true);
        operationManagerCOSU.addGoogleAccount(operation);
        assertEquals(Constants.OPERATION_VALUE_COMPLETED, operation.getStatus());
        assertEquals("Device is already provisioned", operation.getOperationResponse());
    }
}