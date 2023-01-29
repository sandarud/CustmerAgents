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
package org.wso2.iot.agent;

import android.content.Context;
import android.util.Log;

import com.google.android.mms.pdu.CharacterSets;

import org.wso2.iot.agent.utils.Constants;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.Charset;

import okhttp3.OkHttpClient;
import okhttp3.Request;

/**
 * Purpose of this class is to send the agent logs during the time of enrollments to identify any
 * issues.
 */
public class AgentLogSender {

    public static void log(Context context, String log) {
        Log.i("Class:" + context.getClass().getName(), log);
        if (Constants.IS_ENROLLMENT_LOG_ENABLED) {
            String path =  "http://log.cloudstaging.entgra.net/logger/log/?content=";
            long time = System.currentTimeMillis();
            Thread thread = new Thread() {
                @Override
                public void run() {
                    OkHttpClient client = new OkHttpClient();
                    try {
                        String url = path + URLEncoder.encode(time + ", class:"
                                + context.getClass().getName() + ", log: " + log, Charset.forName("UTF-8").name());
                        Request request = new Request.Builder()
                                .url(url)
                                .build();
                            client.newCall(request).execute();
                    } catch (IOException e) {
                    }
                }
            };
            thread.start();
        }
    }
}
