/*
 *  Copyright (c) 2019, Entgra (Pvt) Ltd. (http://www.entgra.io) All Rights Reserved.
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
import org.wso2.iot.agent.proxy.interfaces.ValidatorCallback;
import org.wso2.iot.agent.proxy.utils.Constants;
import org.wso2.iot.agent.proxy.utils.ServerUtilities;

import java.util.HashMap;
import java.util.Map;

public class UserCredentialHandler {

    private static final String TAG = UserCredentialHandler.class.getSimpleName();

    private final ValidatorCallback validatorCallback;


    public UserCredentialHandler(ValidatorCallback validatorCallback) {
        if (Constants.DEBUG_ENABLED) {
            Log.d(TAG, "UserCredentialHandler constructor called.");
        }
        this.validatorCallback = validatorCallback;
    }

    public void validateUser(final EndPointInfo endPointInfo) {
        RequestQueue queue;
        if(Constants.DEBUG_ENABLED) {
            Log.d(TAG, "Validating the user credentials.");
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
                        validatorCallback.onReceiveValidationError(errorMsg + " Status code: "
                                + statusCode, Constants.VALIDATE_USER_CODE);
                    }
                })

        {
            @Override
            protected Response<String> parseNetworkResponse(NetworkResponse response) {
                if(Constants.DEBUG_ENABLED) {
                    Log.d(TAG, "Response status: "+ response.statusCode);
                    Log.d(TAG, "Response content: "+ new String(response.data));
                }
                validatorCallback.onReceiveValidationResult(new String(response.data),
                        Constants.VALIDATE_USER_CODE);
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
