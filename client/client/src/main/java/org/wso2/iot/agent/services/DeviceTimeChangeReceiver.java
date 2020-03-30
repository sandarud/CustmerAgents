/*
 * Copyright (C) 2020. Entgra (Pvt) Ltd, https://entgra.io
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

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import org.wso2.iot.agent.proxy.interfaces.APIResultCallBack;
import org.wso2.iot.agent.utils.CommonUtils;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;

import java.util.Map;

public class DeviceTimeChangeReceiver extends BroadcastReceiver implements APIResultCallBack {

    Context context;

    public DeviceTimeChangeReceiver(Context context) {
        this.context = context;
    }

    @Override
    public void onReceive(Context context, Intent intent) {

        String action = intent.getAction();
        if (action.equals(Intent.ACTION_TIME_CHANGED) ||
            action.equals(Intent.ACTION_TIMEZONE_CHANGED) || action.equals("timeChangeReceiver")) {
            CommonUtils.callSecuredAPI(context, CommonUtils.getServerURL(context) +
                                                Constants.SERVER_TIME_ENDPOINT,
                                       org.wso2.iot.agent.proxy.utils.Constants.HTTP_METHODS.GET,
                                       null,
                                       DeviceTimeChangeReceiver.this,
                                       Constants.SERVER_TIME_REQUEST_CODE);
        }
    }

    @Override
    public void onReceiveAPIResult(Map<String, String> result, int requestCode) {
        String responseStatus;
        String response;
        if (requestCode == Constants.SERVER_TIME_REQUEST_CODE) {
            if (result != null) {
                responseStatus = result.get(Constants.STATUS_KEY);
                if (Constants.Status.SUCCESSFUL.equals(responseStatus)) {
                    response = result.get(Constants.RESPONSE);
                    if (response != null && !response.isEmpty()) {
                        long realTime = Long.parseLong(response);
                        long timeDifference = System.currentTimeMillis() - realTime;
                        if ((-1000 * 300) < timeDifference && timeDifference < 1000 * 300) {
                            Preference.putBoolean(context,
                                                  Constants.PreferenceFlag.DETECT_TIME_CHANGE,
                                                  false);
                        } else {
                            Preference.putBoolean(context,
                                                  Constants.PreferenceFlag.DETECT_TIME_CHANGE,
                                                  true);
                        }
                    }
                }
            }
        }
    }

}
