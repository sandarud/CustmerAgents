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
import androidx.test.internal.runner.junit4.AndroidJUnit4ClassRunner;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.wso2.iot.agent.AndroidAgentException;
import org.wso2.iot.agent.beans.Operation;
import org.wso2.iot.agent.utils.Constants;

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
    public void updateDefaultSIM() throws AndroidAgentException {
        operationManagerCOSU.updateDefaultSIM(new Operation());
        assertEquals("updateDefaultSIM restriction not supported for COSU\n", outContent.toString());
    }

    @Test
    public void enterpriseWipe() {
        operationManagerCOSU.enterpriseWipe(operation);
        assertEquals(Constants.OPERATION_VALUE_COMPLETED, operation.getStatus());

    }
}