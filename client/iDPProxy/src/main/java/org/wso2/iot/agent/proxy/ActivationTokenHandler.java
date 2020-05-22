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
package org.wso2.iot.agent.proxy;

import android.util.Log;

import com.android.volley.DefaultRetryPolicy;
import com.android.volley.NetworkResponse;
import com.android.volley.Request;
import com.android.volley.RequestQueue;
import com.android.volley.Response;
import com.android.volley.VolleyError;
import com.android.volley.toolbox.StringRequest;

import org.wso2.iot.agent.proxy.beans.EndPointInfo;
import org.wso2.iot.agent.proxy.interfaces.APIResultCallBack;
import org.wso2.iot.agent.proxy.interfaces.ValidatorCallback;
import org.wso2.iot.agent.proxy.utils.Constants;
import org.wso2.iot.agent.proxy.utils.ServerUtilities;

import java.util.HashMap;
import java.util.Map;

public class ActivationTokenHandler {

    private static final String TAG = ActivationTokenHandler.class.getSimpleName();

    private final APIResultCallBack apiResultCallBack;

    public ActivationTokenHandler(APIResultCallBack apiResultCallBack) {
        this.apiResultCallBack = apiResultCallBack;
    }

    public void activate(final EndPointInfo endPointInfo) {
        RequestQueue queue;
        if(Constants.DEBUG_ENABLED) {
            Log.d(TAG, "Activating the device");
        }
        try {
            queue = ServerUtilities.getCertifiedHttpClient(endPointInfo.getEndPoint());
        } catch (IDPTokenManagerException e) {
            Log.e(TAG, "Failed to retrieve HTTP client", e);
            return;
        }

        StringRequest request = new StringRequest(Request.Method.POST, endPointInfo.getEndPoint(),
                new Response.Listener<String>() {
                    @Override
                    public void onResponse(String response) {
                        if(Constants.DEBUG_ENABLED) {
                            Log.d(TAG, "User credential validation Response: " + response);
                        }
                    }
                },
                new Response.ErrorListener() {
                    @Override
                    public void onErrorResponse(VolleyError error) {
                        String statusCode = "500";
                        String errorMsg = "Error during user credential validation. ";
                        Log.e(TAG, errorMsg + error.toString());
                        if (error.networkResponse != null) {
                            statusCode = String.valueOf(error.networkResponse.statusCode);
                            if (Constants.ACCESS_FAILURE.equals(statusCode)) {
                                errorMsg += "Incorrect login credentials.";
                            }
                        }
                        if (!Constants.ACCESS_FAILURE.equals(statusCode)) {
                            if (error.getMessage() != null) {
                                errorMsg += error.getMessage();
                            }
                        }
                        //apiResultCallBack.onReceiveAPIResult(errorMsg + " Status code: "
                               // + statusCode, Constants.VALIDATE_USER_CODE);
                    }
                })

        {
            @Override
            protected Response<String> parseNetworkResponse(NetworkResponse response) {
                if(Constants.DEBUG_ENABLED) {
                    Log.d(TAG, "Response status: "+ response.statusCode);
                    Log.d(TAG, "Response content: "+ new String(response.data));
                }
                //apiResultCallBack.onReceiveAPIResult(new String(response.data),
                        //Constants.VALIDATE_USER_CODE);
                return super.parseNetworkResponse(response);
            }

            @Override
            public byte[] getBody() {
                return endPointInfo.getRequestParams().getBytes();
            }

            @Override
            public Map<String, String> getHeaders() {
                Map<String, String> headers = new HashMap<>();
                headers.put(Constants.CONTENT_TYPE_HEADER, Constants.CONTENT_TYPE_APPLICATION_JSON);
                return headers;
            }
        };
        request.setRetryPolicy(new DefaultRetryPolicy(
                Constants.HttpClient.DEFAULT_TOKEN_TIME_OUT,
                Constants.HttpClient.DEFAULT_TOKEN_RETRY_COUNT,
                DefaultRetryPolicy.DEFAULT_BACKOFF_MULT));
        queue.add(request);
    }
}
