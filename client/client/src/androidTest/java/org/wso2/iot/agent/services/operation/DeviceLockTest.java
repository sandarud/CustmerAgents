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
import org.json.simple.JSONObject;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.wso2.iot.agent.AndroidAgentException;
import org.wso2.iot.agent.beans.Operation;
import org.wso2.iot.agent.utils.Constants;

import static junit.framework.TestCase.assertEquals;

@RunWith(AndroidJUnit4ClassRunner.class)
public class DeviceLockTest {

    private final OperationManager operationManager;
    Context context;
    Operation operation;

    public DeviceLockTest() {
        context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        OperationManagerFactory operationManagerFactory = new OperationManagerFactory(context);
        operationManager = operationManagerFactory.getOperationManager();
    }

    public OperationManager getOperationManager() {
        return operationManager;
    }

    @Before
    public void setUp() {
        context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        operation = new Operation();
    }

    @Test
    public void deviceLock() throws AndroidAgentException {
        JSONObject payload = new JSONObject();
        payload.put(Constants.ADMIN_MESSAGE, "Lock device now");
        payload.put(Constants.IS_HARD_LOCK_ENABLED, true);
        operation.setPayLoad(payload);
        operationManager.lockDevice(operation);
        assertEquals(Constants.SYSTEM_APP_ENABLED, operation.isEnabled());
        assertEquals(Constants.OPERATION_VALUE_COMPLETED, operation.getStatus());
    }
}
