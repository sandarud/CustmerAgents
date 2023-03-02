/*
 * Copyright (c) 2014, WSO2 Inc. (http://www.wso2.org) All Rights Reserved.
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
 *
 *
 *  Copyright (c) 2018, Entgra (Pvt) Ltd. (http://entgra.io) All Rights Reserved.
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
package org.wso2.iot.agent.services;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.util.Log;

import org.wso2.iot.agent.AgentLogSender;
import org.wso2.iot.agent.AndroidAgentException;
import org.wso2.iot.agent.api.ApplicationManager;
import org.wso2.iot.agent.beans.Operation;
import org.wso2.iot.agent.utils.Constants;

/**
 * This class is a broadcast receiver which triggers on local notification timeouts.
 */
public class AlarmReceiver extends BroadcastReceiver {

	private static final String TAG = AlarmReceiver.class.getName();

	@Override
	public void onReceive(Context context, Intent intent) {
		if (Constants.DEBUG_MODE_ENABLED) {
			Log.d(TAG, "Recurring alarm; requesting alarm service.");
		}
		AgentLogSender.log(context, "on received");

		if (intent.hasExtra(Constants.EXTRA_SCHEDULED_OPERATION)) {
			String operationCode = intent.getStringExtra(Constants.EXTRA_SCHEDULED_OPERATION);
			ApplicationManager applicationManager = new ApplicationManager(context
					.getApplicationContext());
			if (Constants.DEBUG_MODE_ENABLED) {
				Log.d(TAG, "Triggering scheduled operation: " + operationCode);
			}
			if(operationCode != null && Constants.Operation.INSTALL_APPLICATION.equals(operationCode.trim())) {
				String appUrl = intent.getStringExtra(Constants.EXTRA_URL);
				Operation operation = null;
                if (intent.hasExtra(Constants.EXTRA_SCHEDULED_OPERATION_PAYLOAD)) {
                    Bundle bundle = intent.getBundleExtra(Constants.EXTRA_SCHEDULED_OPERATION_PAYLOAD);
                    operation = (Operation) bundle.getSerializable(Constants.EXTRA_SCHEDULED_OPERATION_PAYLOAD);
                }
				try {
					applicationManager.installApp(appUrl, null, operation, 
							intent.getStringExtra(Constants.EXTRA_URL));
				} catch (AndroidAgentException e) {
					Log.e(TAG, "This is very unlikely to happen since schedule is null");
				}
			} else if(operationCode != null && Constants.Operation.UNINSTALL_APPLICATION.equals(operationCode.trim())) {
				String packageUri = intent.getStringExtra(Constants.EXTRA_PACKAGE_NAME);
                Operation operation = null;
                if (intent.hasExtra(Constants.EXTRA_SCHEDULED_OPERATION_PAYLOAD)) {
                    operation = (Operation) intent.getSerializableExtra(Constants.EXTRA_SCHEDULED_OPERATION_PAYLOAD);
                }
                try {
                    applicationManager.uninstallApplication(packageUri, operation, null);
                } catch (AndroidAgentException e) {
					Log.e(TAG, "App uninstallation failed." + e);
				}
			}

		}

	}
}
