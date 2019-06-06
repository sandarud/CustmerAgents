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
 */
package org.wso2.iot.agent.events.publisher;

import android.content.Context;
import android.util.Log;

import com.splunk.mint.Mint;
import com.splunk.mint.MintLogLevel;

import org.wso2.iot.agent.events.beans.EventPayload;
import org.wso2.iot.agent.utils.CommonUtils;
import org.wso2.iot.agent.utils.Constants;

import java.util.HashMap;

/**
 * This class handles publishing of device logs to Splunk.
 */
public class SplunkLogPublisher implements DataPublisher {
    private static final String TAG = SplunkLogPublisher.class.getName();
    private final Context context;

    public SplunkLogPublisher(Context context) {
        this.context = context;
    }

    @Override
    public void publish(EventPayload eventPayload) {
        HashMap<String, Object> payload = new HashMap<>();
        payload.put("deviceId", CommonUtils.getAndroidId(context));
        payload.put("log", eventPayload.getPayload());
        Mint.logEvent("EMM Logs", MintLogLevel.Info, payload);
        if (Constants.DEBUG_MODE_ENABLED) {
            Log.d(TAG, "Event published");
        }
    }
}
