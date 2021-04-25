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

package org.wso2.iot.agent.services.authentication;

import android.annotation.Nullable;
import android.app.Service;
import android.content.Intent;
import android.os.IBinder;
import android.os.RemoteException;
import android.util.Log;

import com.google.android.gms.common.internal.service.Common;

import org.wso2.iot.agent.proxy.APIController;
import org.wso2.iot.agent.proxy.interfaces.APIResultCallBack;
import org.wso2.iot.agent.utils.CommonUtils;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;

import java.util.Map;

import io.entgra.iot.agent.api.IResultCallback;
import io.entgra.iot.agent.api.ITokenService;

public class RemoteTokenService extends Service implements APIResultCallBack {

    IResultCallback iResultCallback;
    private static final String TAG = RemoteTokenService.class.getSimpleName();

    private final ITokenService.Stub iTokenServiceBinder = new ITokenService.Stub() {

        @Override
        public void getToken(IResultCallback callback) throws RemoteException {
            iResultCallback = callback;
            fetchToken();
        }

        @Override
        public String getServerUrl() throws RemoteException {
            return CommonUtils.getServerURL(getApplicationContext());
        }

        @Override
        public String getDeviceId() throws RemoteException {
            return CommonUtils.getDeviceId(getApplicationContext());
        }

        @Override
        public String getUsername() throws RemoteException {
            return Preference.getString(getApplicationContext(), Constants.USERNAME);
        }


    };

    private void fetchToken() {
        String clientKey = Preference.getString(getApplicationContext(), Constants.CLIENT_ID);
        String clientSecret = Preference.getString(getApplicationContext(), Constants.CLIENT_SECRET);
        if (clientKey != null && !clientKey.isEmpty() && !clientSecret.isEmpty()) {
            APIController apiController = new APIController(clientKey, clientSecret);
            apiController.getToken(getApplicationContext(), this);
        }
    }

    @Override
    public void onReceiveAPIResult(Map<String, String> result, int requestCode) {
        APIController apiController = new APIController();
        try {
            if (result == null || !result.containsKey(Constants.STATUS)) {
                iResultCallback.onFail(null);
            } else {
                if (Constants.Code.SUCCESS.equals(result.get(Constants.STATUS))) {
                    iResultCallback.onSuccess(apiController.getSavedToken(getApplicationContext()));
                } else {
                    iResultCallback.onFail(null);
                }
            }
        } catch (RemoteException e) {
            Log.e(TAG, "Could not get token refreshed ", e);
        }
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return iTokenServiceBinder;
    }

}
