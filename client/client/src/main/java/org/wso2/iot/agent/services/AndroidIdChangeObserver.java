/*
 * Copyright (C) 2021. Entgra (Pvt) Ltd, https://entgra.io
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
package org.wso2.iot.agent.services;

import android.content.Context;
import android.database.ContentObserver;
import android.database.Cursor;
import android.net.Uri;
import android.os.Handler;
import android.util.Log;
import android.widget.Toast;

import org.wso2.iot.agent.AgentLogSender;

public class AndroidIdChangeObserver extends ContentObserver {
    Context context;
    ServiceResultCallback resultCallback;
    private static final String TAG = AndroidIdChangeObserver.class.getSimpleName();

    public AndroidIdChangeObserver(Handler handler, Context context, ServiceResultCallback resultCallback) {
        super(handler);
        this.context = context;
        this.resultCallback = resultCallback;
        Toast.makeText(context, "AndroidIdChangeObserver", Toast.LENGTH_SHORT);
        AgentLogSender.log(context, "AndroidIdChangeObserver initiated");
        Thread thread = new Thread() {

            @Override
            public void run() {
                try {
                    String id = getGsfAndroidId(context);
                    while (id == null) {
                        id = getGsfAndroidId(context);
                        Log.i(TAG, "android id: " + id);
                        if (id == null) {
                            Thread.sleep(1000);
                        }
                    }
                    resultCallback.onServiceCompletion(id);
                    AgentLogSender.log(context, "AndroidIdChangeObserver id: " + id);
                } catch (InterruptedException e) {
                    resultCallback.onServiceCompletion(null);
                    Log.e(TAG, "Thread is interrupted");
                }
            }
        };
        thread.start();

    }


    @Override
    public void onChange(boolean selfChange, Uri uri) {
        // note : it may happen that this code is called,
        // but that the android id has not been set yet.
        // So we should check if the android id is not null at this point.
        // display the android id
        String id = getGsfAndroidId(context);
        Log.i(TAG, "android id: " + id);
        if (id != null) {
            resultCallback.onServiceCompletion(id);
        }
    }

    // get the android id
    private String getGsfAndroidId(Context context) {
        Uri URI = Uri.parse("content://com.google.android.gsf.gservices");
        String ID_KEY = "android_id";
        String params[] = {ID_KEY};
        Cursor c = context.getContentResolver().query(URI, null, null,
                params, null);
        if (!c.moveToFirst() || c.getColumnCount() < 2)
            return null;
        try {
            return Long.toHexString(Long.parseLong(c.getString(1)));
        } catch (NumberFormatException e) {
            return null;
        }
    }
}