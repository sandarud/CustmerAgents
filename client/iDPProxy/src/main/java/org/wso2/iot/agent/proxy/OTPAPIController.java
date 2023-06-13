/*
 * Copyright (C) 2023. Entgra (Pvt) Ltd, https://entgra.io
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

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Base64;
import android.util.Log;

import com.android.volley.DefaultRetryPolicy;
import com.android.volley.NetworkResponse;
import com.android.volley.Request;
import com.android.volley.RequestQueue;
import com.android.volley.Response;
import com.android.volley.VolleyError;
import com.android.volley.toolbox.StringRequest;

import org.json.JSONObject;
import org.wso2.iot.agent.proxy.beans.CredentialTypeWrapper;
import org.wso2.iot.agent.proxy.beans.EndPointInfo;
import org.wso2.iot.agent.proxy.beans.Token;
import org.wso2.iot.agent.proxy.interfaces.APIResultCallBack;
import org.wso2.iot.agent.proxy.interfaces.TokenCallBack;
import org.wso2.iot.agent.proxy.utils.Constants;
import org.wso2.iot.agent.proxy.utils.Constants.HTTP_METHODS;
import org.wso2.iot.agent.proxy.utils.ServerUtilities;

import java.nio.charset.Charset;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

/**
 * This class includes the functionality related to invoking APIs and
 * return API results to the client.
 */
public class OTPAPIController implements TokenCallBack {
    private static final String TAG = OTPAPIController.class.getSimpleName();
    private CredentialTypeWrapper credentialTypeWrapper;
    private int requestMethod;
    private int requestCode;

    public OTPAPIController(CredentialTypeWrapper credentialTypeWrapper) {
        this.credentialTypeWrapper = credentialTypeWrapper;
    }


    /**
     * Invoking an API using retrieved token.
     *
     * @param apiEndPointInfo   - Server and API end point information.
     * @param apiResultCallBack - API result callback data.
     * @param requestCode       - Request code to avoid response complications.
     * @param context           - Application context.
     */
    public void invokeAPI(EndPointInfo apiEndPointInfo, APIResultCallBack apiResultCallBack,
                          int requestCode, Context context) {
        if (Constants.DEBUG_ENABLED) {
            Log.d(TAG, "invokeAPI called for Certificate");
        }

        this.requestCode = requestCode;

        if (IdentityProxy.getInstance().getContext() == null) {
            IdentityProxy.getInstance().setContext(context);
        }
        setRequestMethod(apiEndPointInfo.getHttpMethod());
        sendRequest(apiResultCallBack, apiEndPointInfo);
    }

    private void setRequestMethod(HTTP_METHODS httpMethod) {
        switch (httpMethod) {
            case GET:
                requestMethod = Request.Method.GET;
                break;
            case POST:
                requestMethod = Request.Method.POST;
                break;
            case DELETE:
                requestMethod = Request.Method.DELETE;
                break;
            case PUT:
                requestMethod = Request.Method.PUT;
                break;
        }
    }


    private void sendRequest(final APIResultCallBack callBack, final EndPointInfo endPointInfo) {
        RequestQueue queue;
        try {
            queue = ServerUtilities.getOtpHttpClient(endPointInfo.getEndPoint());
        } catch (IDPTokenManagerException e) {
            Log.e(TAG, "Failed to retrieve HTTP client", e);
            return;
        }

        StringRequest request = new StringRequest(requestMethod, endPointInfo.getEndPoint(),
                new Response.Listener<String>() {
                    @Override
                    public void onResponse(String response) {
                        Log.d(TAG, response);
                    }
                },
                new Response.ErrorListener() {
                    @Override
                    public void onErrorResponse(VolleyError error) {
                        String responseBody = error.toString();
                        String status = "-1";
                        if (error.networkResponse != null) {
                            status = String.valueOf(error.networkResponse.statusCode);
                            responseBody = new String(error.networkResponse.data);
                        }
                        Map<String, String> responseParams = new HashMap<>();
                        responseParams.put(Constants.SERVER_RESPONSE_BODY, responseBody);
                        responseParams.put(Constants.SERVER_RESPONSE_STATUS, status);
                        callBack.onReceiveAPIResult(responseParams, requestCode);
                    }
                }) {
            @Override
            protected Response<String> parseNetworkResponse(NetworkResponse response) {
                String result = new String(response.data);
                if (Constants.DEBUG_ENABLED) {
                    Log.d(TAG, "Result :" + result);
                }
                Map<String, String> responseParams = new HashMap<>();
                responseParams.put(Constants.SERVER_RESPONSE_BODY, result);
                responseParams.put(Constants.SERVER_RESPONSE_STATUS, String.valueOf(response.statusCode));
                callBack.onReceiveAPIResult(responseParams, requestCode);
                return super.parseNetworkResponse(response);
            }

            @Override
            public byte[] getBody() {
                Map<String, String> params = endPointInfo.getRequestParamsMap();
                if (endPointInfo.getRequestParams() != null) {
                    return endPointInfo.getRequestParams().getBytes();
                } else if (params != null && params.size() > 0) {
                    return new JSONObject(params).toString().getBytes();
                } else {
                    return null;
                }
            }

            @Override
            public Map<String, String> getHeaders() {
                Map<String, String> headers = new HashMap<>();
                headers.put("Content-Type", "application/json");
                headers.put("Accept", "*/*");
                headers.put("User-Agent", "Mozilla/5.0 ( compatible ), Android");
                if (credentialTypeWrapper.getTokenType().equals(CredentialTypeWrapper.TokenType.BASIC)) {
                    String username = credentialTypeWrapper.getUsername();
                    if (credentialTypeWrapper.getTenantDomain() != null
                            && !credentialTypeWrapper.getTenantDomain().isEmpty()) {
                        username += "@" + credentialTypeWrapper.getTenantDomain();
                    }

                    String encoded = Base64.encodeToString((username + ":" + credentialTypeWrapper
                            .getPassword()).getBytes(Charset.forName("UTF-8")), Base64.DEFAULT);
                    headers.put(Constants.AUTHORIZATION_HEADER, Constants.AUTHORIZATION_MODE + encoded);
                } else if (credentialTypeWrapper.getTokenType().equals(CredentialTypeWrapper.TokenType.OTP)) {
                    headers.put(Constants.ONE_TIME_TOKEN_HEADER, credentialTypeWrapper.getAdminAccessToken());
                }
                ServerUtilities.addHeaders(headers);
                return headers;
            }
        };
        request.setRetryPolicy(new DefaultRetryPolicy(
                Constants.HttpClient.DEFAULT_TIME_OUT,
                DefaultRetryPolicy.DEFAULT_MAX_RETRIES,
                DefaultRetryPolicy.DEFAULT_BACKOFF_MULT));
        queue.add(request);
    }

    @Override
    public void onReceiveTokenResult(Token token, String status, String message) {

    }
}
