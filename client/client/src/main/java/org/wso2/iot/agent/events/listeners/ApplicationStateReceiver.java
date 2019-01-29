/*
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

package org.wso2.iot.agent.events.listeners;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

import org.wso2.iot.agent.services.ApplicationStateListenerService;

/**
 * Listening to application state changes such as an app getting installed, uninstalled,
 * upgraded and data cleared.
 */
public class ApplicationStateReceiver extends BroadcastReceiver {

    private static final String TAG = ApplicationStateReceiver.class.getName();

    @Override
    public void onReceive(Context context, final Intent intent) {
        if (intent == null || intent.getAction() == null || intent.getData() == null) {
            Log.w(TAG, "Invalid app state intent");
            return;
        }
        Intent applicationStatusIntent = new Intent(context, ApplicationStateListenerService.class);
        applicationStatusIntent.setData(intent.getData());
        applicationStatusIntent.setAction(intent.getAction());
        context.startService(applicationStatusIntent);
    }

}
