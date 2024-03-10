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

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;

import static junit.framework.TestCase.assertEquals;

@RunWith(AndroidJUnit4ClassRunner.class)
public class OperationManagerBYODTest {
    OperationManagerBYOD operationManagerBYOD;
    Context context;
    Operation operation;

    @Before
    public void setUp() {
        context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        operationManagerBYOD = new OperationManagerBYOD(context);
        operation = new Operation();
    }

    @Test
    public void updateDefaultSIM() throws AndroidAgentException {
        operationManagerBYOD.updateDefaultSIM(operation);
        assertEquals(Constants.OPERATION_VALUE_ERROR, operation.getStatus());
        assertEquals("updateDefaultSIM restriction not supported for BYOD", operation.getOperationResponse());
    }

    @Test
    public void clearPassword() {
        operationManagerBYOD.clearPassword(operation);
        assertEquals(Constants.OPERATION_VALUE_ERROR, operation.getStatus());
        assertEquals("Operation not supported.", operation.getOperationResponse());
    }

    @Test
    public void changeLockCode() {
        operationManagerBYOD.changeLockCode(operation);
        assertEquals(Constants.OPERATION_VALUE_ERROR, operation.getStatus());
        assertEquals("Operation not supported.", operation.getOperationResponse());
    }

    @Test
    public void enterpriseWipe() {
        operationManagerBYOD.enterpriseWipe(operation);
        assertEquals(Constants.OPERATION_VALUE_COMPLETED, operation.getStatus());
    }

    @Test
    public void appConfigurationsTest() {
        operationManagerBYOD.setApplicationRestriction(operation);
        assertEquals(Constants.OPERATION_VALUE_COMPLETED, operation.getStatus());
        assertEquals("App restrictions not supported for BYOD",operation.getOperationResponse());
    }
}