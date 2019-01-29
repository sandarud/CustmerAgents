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
 * KIND, either express or implied.  See the License for the
 * specific language governing permissions and limitations
 * under the License.
 *
 *
 *  Copyright (c) 2018, Entgra (Pvt) Ltd. (http://www.wso2.org) All Rights Reserved.
 *
 *  Entgra (Pvt) Ltd licenses this file to you under the Apache License,
 *  Version 2.0 (the "License"); you may not use this file except
 *  in compliance with the License.
 *  You may obtain a copy of the License at
 *
 *  http://www.apache.org/licenses/LICENSE-2.0
 *
 *  Unless required by applicable law or agreed to in writing,
 *  software distributed under the License is distributed on an
 *  "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 *  KIND, either express or implied. See the License for the
 *  specific language governing permissions and limitations
 *  under the License.
 */

package org.wso2.iot.agent.services.shell;

import android.content.Context;

import org.wso2.iot.agent.beans.Operation;

/**
 * Class for manage remote shell tasks
 */
public class RemoteShellExecutor {

    private static final String TAG = RemoteShellExecutor.class.getSimpleName();

    private static final Object instance_lock = new Object();
    private RemoteShellTask remoteShellTask;

    /**
     * Execute remote shell command
     * @param operation remote shell operation
     */
    public void executeCommand(Context context, Operation operation) {
        synchronized (instance_lock) {
            if (remoteShellTask != null && remoteShellTask.isAlive()) {
                remoteShellTask.close();
            }
            remoteShellTask = new RemoteShellTask(context, operation);
            remoteShellTask.start();
        }
    }
}

