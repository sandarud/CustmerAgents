/*
 * Copyright (c) 2016, WSO2 Inc. (http://www.wso2.org) All Rights Reserved.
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

package org.wso2.iot.agent.events;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.AsyncTask;
import android.util.Log;

import org.wso2.iot.agent.events.listeners.RuntimeStateListener;
import org.wso2.iot.agent.utils.Constants;

import java.lang.ref.WeakReference;

/**
 * This class is a broadcast receiver which triggers events. This is like a callback of a
 * scheduled task.
 */
public class EventAlarmReceiver extends BroadcastReceiver {

    private static final String TAG = EventAlarmReceiver.class.getName();

    @Override
    public void onReceive(final Context context, Intent intent) {
        if (Constants.DEBUG_MODE_ENABLED) {
            Log.d(TAG, "Recurring alarm; Event listener");
        }
        if (intent.getExtras() != null) {
            final int requestCode = intent.getExtras().getInt(Constants.EventListeners.REQUEST_CODE);
            // If the default listener is used, all event initialisation can be done in the bellow if
            // block.
            new RuntimeListenerTask(context, requestCode).execute();
        }
    }

    private static class RuntimeListenerTask extends AsyncTask<Void, Void, Integer> {

        private final WeakReference<Context> contextReference;
        private final int requestCode;

        // only retain a weak reference to the activity
        RuntimeListenerTask(Context context, int requestCode) {
            this.contextReference = new WeakReference<>(context);
            this.requestCode = requestCode;
        }

        @Override
        protected Integer doInBackground(Void... params) {
            if (requestCode == Constants.EventListeners.DEFAULT_LISTENER_CODE) {
                RuntimeStateListener runtimeStateListener = new RuntimeStateListener(contextReference.get());
                runtimeStateListener.startListening();
            }
            return requestCode;
        }

        @Override
        protected void onPostExecute(Integer reqCode) {
        }
    }

}
