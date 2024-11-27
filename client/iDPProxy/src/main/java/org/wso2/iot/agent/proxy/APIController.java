/*
 * Copyright (c) 2014, WSO2 Inc. (http://www.wso2.org) All Rights Reserved.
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
package org.wso2.iot.agent.proxy;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import com.android.volley.DefaultRetryPolicy;
import com.android.volley.NetworkResponse;
import com.android.volley.Request;
import com.android.volley.RequestQueue;
import com.android.volley.Response;
import com.android.volley.VolleyError;
import com.android.volley.toolbox.StringRequest;

import org.json.JSONObject;
import org.wso2.iot.agent.proxy.beans.EndPointInfo;
import org.wso2.iot.agent.proxy.beans.Token;
import org.wso2.iot.agent.proxy.interfaces.APIResultCallBack;
import org.wso2.iot.agent.proxy.interfaces.TokenCallBack;
import org.wso2.iot.agent.proxy.utils.Constants;
import org.wso2.iot.agent.proxy.utils.Constants.HTTP_METHODS;
import org.wso2.iot.agent.proxy.utils.ServerUtilities;

import java.util.Base64;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

/**
 * This class includes the functionality related to invoking APIs and
 * return API results to the client.
 */
public class APIController implements TokenCallBack {
	private static final String TAG = APIController.class.getSimpleName();
	private Token token;
	private String clientKey, clientSecret;
	private APIResultCallBack apiResultCallback;
	private EndPointInfo apiEndPointInfo;
	private int requestMethod;
	private int requestCode;
	private boolean refreshTokenRequest = false;

	public APIController(String clientKey, String clientSecret){
		this.clientKey = clientKey;
		this.clientSecret = clientSecret;
		if (Constants.DEBUG_ENABLED) {
			Log.d(TAG, "APIController created.");
		}
	}

	public String getSavedToken(Context context) {
		SharedPreferences mainPref = context.getSharedPreferences(Constants.APPLICATION_PACKAGE,
				Context.MODE_PRIVATE);
		return mainPref.getString(Constants.ACCESS_TOKEN, null);
	}

	public void getToken(Context context, APIResultCallBack apiResultCallBack) {
		refreshTokenRequest = true;
		if (IdentityProxy.getInstance().getContext() == null) {
			IdentityProxy.getInstance().setContext(context);
		}
		this.apiResultCallback = apiResultCallBack;
		IdentityProxy.getInstance().requestToken(IdentityProxy.getInstance().getContext(), this,
				this.clientKey,
				this.clientSecret);
	}

	public APIController() {
	}

	/**
	 * Invoking an API using retrieved token.
	 *
	 * @param apiEndPointInfo      - Server and API end point information.
	 * @param apiResultCallBack - API result callback data.
	 * @param requestCode       - Request code to avoid response complications.
	 * @param context           - Application context.
	 */
	public void invokeAPI(EndPointInfo apiEndPointInfo, APIResultCallBack apiResultCallBack,
	                      int requestCode, Context context) {
		if (Constants.DEBUG_ENABLED) {
			Log.d(TAG, "invokeAPI called");
		}

		this.apiResultCallback = apiResultCallBack;
		this.apiEndPointInfo = apiEndPointInfo;
		this.requestCode = requestCode;

		if (IdentityProxy.getInstance().getContext() == null) {
			IdentityProxy.getInstance().setContext(context);
		}

		IdentityProxy.getInstance().requestToken(IdentityProxy.getInstance().getContext(), this,
		                                         this.clientKey,
		                                         this.clientSecret);
	}

	@Override
	public void onReceiveTokenResult(Token token, String status, String message) {
		if (refreshTokenRequest) {
			Map<String, String> responseParams = new HashMap<>();
			responseParams.put(Constants.SERVER_RESPONSE_STATUS, status);
			responseParams.put(Constants.SERVER_RESPONSE_BODY, message);
			apiResultCallback.onReceiveAPIResult(responseParams, requestCode);
		} else {
			if (Constants.REQUEST_SUCCESSFUL.equals(status)) {
				this.token = token;
				setRequestMethod(apiEndPointInfo.getHttpMethod());
				sendRequest(apiResultCallback, apiEndPointInfo, false);
			} else if (Constants.ACCESS_FAILURE.equals(status)) {
				Log.w(TAG, "Bad request: " + message);
				Map<String, String> responseParams = new HashMap<>();
				responseParams.put(Constants.SERVER_RESPONSE_STATUS, status);
				responseParams.put(Constants.SERVER_RESPONSE_BODY, message);
				apiResultCallback.onReceiveAPIResult(responseParams, requestCode);
			}
		}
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

	/**
	 * Secured network call to contact server and access the API with retrieved token.
	 */
	public void securedNetworkCall(final APIResultCallBack callBack, int requestCode,
	                               final EndPointInfo apiUtilities, Context context) {
		if (IdentityProxy.getInstance().getContext() == null) {
			IdentityProxy.getInstance().setContext(context);
		}
		setRequestMethod(apiUtilities.getHttpMethod());
		this.requestCode = requestCode;
		sendRequest(callBack, apiUtilities, true);
	}

	private void sendRequest(final APIResultCallBack callBack, final EndPointInfo endPointInfo,
							 final boolean isSecured) {
		RequestQueue queue;
		try {
			queue = ServerUtilities.getCertifiedHttpClient(endPointInfo.getEndPoint());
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
		                                          })

		{
			@Override
			protected Response<String> parseNetworkResponse(NetworkResponse response) {
				String result = new String(response.data);
				if(Constants.DEBUG_ENABLED) {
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
				if(!isSecured) {
					String accessToken = getToken().getAccessToken();
					headers.put("Authorization", "Bearer " + accessToken);
				}
				if (org.wso2.iot.agent.proxy.utils.Constants.Authenticator.AUTHENTICATOR_IN_USE.
						equals(org.wso2.iot.agent.proxy.utils.Constants.Authenticator.
								BASIC_AUTH_AUTHENTICATOR)) {
					SharedPreferences mainPref = IdentityProxy.getInstance().getContext().
							getSharedPreferences(Constants.APPLICATION_PACKAGE, Context.MODE_PRIVATE);
					String basicAuthValue =  mainPref.getString(Constants.PREF_KEY_BASIC_AUTH_CRED, null);
					headers.put("Authorization", basicAuthValue);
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

	private Token getToken(){
		if (token == null){
			SharedPreferences mainPref = IdentityProxy.getInstance()
					.getContext()
					.getSharedPreferences(Constants.APPLICATION_PACKAGE, Context.MODE_PRIVATE);
			String refreshToken = mainPref.getString(Constants.REFRESH_TOKEN, null);
			String accessToken = mainPref.getString(Constants.ACCESS_TOKEN, null);
			long expiresOn = mainPref.getLong(Constants.EXPIRE_TIME, 0);
			token = new Token();
			token.setExpiresOn(new Date(expiresOn));
			token.setRefreshToken(refreshToken);
			token.setAccessToken(accessToken);
			if (Constants.DEBUG_ENABLED) {
				Log.d(TAG, "Token loaded from prefs");
			}
		}
		if (Constants.DEBUG_ENABLED) {
			Log.d(TAG, "Retrieved token expires on:" + token.getExpiresOn().toString());
		}
		return token;
	}

}
