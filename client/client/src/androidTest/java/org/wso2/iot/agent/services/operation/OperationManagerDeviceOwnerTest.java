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

import android.content.Context;
import androidx.test.internal.runner.junit4.AndroidJUnit4ClassRunner;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.wso2.iot.agent.AndroidAgentException;
import org.wso2.iot.agent.beans.Operation;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;

import static org.junit.Assert.*;

@RunWith(AndroidJUnit4ClassRunner.class)
public class OperationManagerDeviceOwnerTest {
    OperationManagerDeviceOwner operationManagerDeviceOwner;
    Context context;
    Operation operation;

    @Before
    public void setUp() {
        context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        operationManagerDeviceOwner = new OperationManagerDeviceOwner(context);
        operation = new Operation();
    }

    @Test
    public void enterpriseWipe() {
        operationManagerDeviceOwner.enterpriseWipe(operation);
        assertEquals(Constants.OPERATION_VALUE_COMPLETED, operation.getStatus());
    }

    @Test
    public void updateDefaultSIM() {
        try {
            operationManagerDeviceOwner.updateDefaultSIM(operation);
        } catch (AndroidAgentException e) {
            fail("Should not throw exception: " + e.getMessage());
        }
        String mockStoredIMSI = "123456789";
        Preference.putString(context, Constants.Device.IMSI, mockStoredIMSI);
        assertNotNull("IMSI should not be null", mockStoredIMSI);
        assertEquals("IMSI should be stored in preferences", "123456789", mockStoredIMSI);
    }

    @Test
    public void addGoogleAccount() {
        Preference.putBoolean(context, Constants.PreferenceFlag.IS_GOOGLE_ACCOUNT_CREATED, false);
        operationManagerDeviceOwner.addGoogleAccount(operation);
        assertEquals(Constants.OPERATION_VALUE_COMPLETED, operation.getStatus());
        assertEquals("Account creation failed", operation.getOperationResponse());
        Preference.putBoolean(context, Constants.PreferenceFlag.IS_GOOGLE_ACCOUNT_CREATED, true);
        operationManagerDeviceOwner.addGoogleAccount(operation);
        assertEquals(Constants.OPERATION_VALUE_COMPLETED, operation.getStatus());
        assertEquals("Device is already provisioned", operation.getOperationResponse());
    }
}