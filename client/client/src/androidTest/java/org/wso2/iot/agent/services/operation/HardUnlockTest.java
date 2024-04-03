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
import android.content.Intent;
import androidx.test.internal.runner.junit4.AndroidJUnit4ClassRunner;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.wso2.iot.agent.beans.Operation;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;

import static org.junit.Assert.assertEquals;

@RunWith(AndroidJUnit4ClassRunner.class)
public class HardUnlockTest {
    private final OperationManager operationManager;
    Context context;
    Operation operation;

    public HardUnlockTest() {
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
        operation.setStatus(Constants.OPERATION_VALUE_PENDING);
        Preference.putString(context, Constants.PreferenceFlag.SHARED_PREF_REG_TYPE, Constants.OWNERSHIP_COPE);
    }

    @Test
    public void hardUnlock() {
        operationManager.changeLockTaskMode(operation);
        assertEquals(Constants.OPERATION_VALUE_COMPLETED, operation.getStatus());
        Intent broadcastIntent = new Intent(Constants.PreferenceCOSUProfile.LOCK_TASK_MODE_CHANGE);
        assertEquals(broadcastIntent.getAction(), Constants.PreferenceCOSUProfile.LOCK_TASK_MODE_CHANGE);
    }
}
