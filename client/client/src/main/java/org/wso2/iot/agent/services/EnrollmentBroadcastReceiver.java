/*
 * Copyright (c) 2019, Entgra (Pvt) Ltd. (http://www.entgra.io) All Rights Reserved.
 *
 * Entgra (Pvt) Ltd. licenses this file to you under the Apache License,
 * Version 2.0 (the "License"); you may not use this file except
 * in compliance with the License.
 * You may obtain a copy of the License at
 *
 *    http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied. See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */
package org.wso2.iot.agent.services;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;

/**
 * Broadcast receiver for enrollment service
 */
public class EnrollmentBroadcastReceiver extends BroadcastReceiver {

    private static final String TAG = EnrollmentBroadcastReceiver.class.getSimpleName();

    @Override
    public void onReceive(Context context, Intent intent) {
        if (Constants.AGENT_ENROLLMENT_SUCCESS_ACTION.equals(intent.getAction())) {
            Preference.putBoolean(context, Constants.PreferenceFlag.ENROLLMENT_FAILED, false);
            Log.i(TAG, "Enrollment success intent action received");
        } else if (Constants.AGENT_ENROLLMENT_FAILURE_ACTION.equals(intent.getAction())) {
            Preference.putBoolean(context, Constants.PreferenceFlag.ENROLLMENT_FAILED, true);
            Log.i(TAG, "Enrollment failure intent action received");
        } else {
            Log.e(TAG, "Invalid intent action");
        }
    }
}
