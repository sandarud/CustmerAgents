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
package org.wso2.iot.agent.proxy.utils;

import android.util.Log;

import com.android.volley.RequestQueue;

import org.wso2.iot.agent.proxy.IDPTokenManagerException;
import org.wso2.iot.agent.proxy.clients.CommunicationClient;
import org.wso2.iot.agent.proxy.clients.CommunicationClientFactory;
import org.wso2.iot.agent.proxy.clients.OAuthSSLClient;

import java.util.Date;
import java.util.Map;

/**
 * This class represents all the utilities used for network communication between SDK 
 * and authorization server.
 */
public class ServerUtilities {
	private final static String TAG = "ServerUtilities";

	private static CommunicationClient communicationClient;
	private static RequestQueue httpRequestQueue;
	private static RequestQueue httpsRequestQueue;

	/**
	 * Validate the token expiration date.
	 *
	 * @param expirationDate - Token expiration date.
	 * @return - Token status.
	 */
	public static boolean isExpired(Date expirationDate) {
		Date currentDate = new Date();
		return currentDate.after(expirationDate);
	}

	public static void addHeaders(Map<String, String> headers) {
		if (communicationClient == null) {
			CommunicationClientFactory communicationClientFactory = new CommunicationClientFactory();
			communicationClient = communicationClientFactory.
					getClient(Constants.HttpClient.HTTP_CLIENT_IN_USE);
		}
		if (communicationClient != null) {
			communicationClient.addAdditionalHeader(headers);
		}
	}

	/**
	 * Get HTTP client object according to the calling protocol type.
	 */
	public static RequestQueue getCertifiedHttpClient(String url) throws IDPTokenManagerException {
		if (communicationClient == null) {
			CommunicationClientFactory communicationClientFactory = new CommunicationClientFactory();
			communicationClient = communicationClientFactory.
					getClient(Constants.HttpClient.HTTP_CLIENT_IN_USE);
		}
		String protocol;
		if (url.contains(Constants.PROTOCOL_HTTPS)) {
			protocol = Constants.PROTOCOL_HTTPS;
			if (httpsRequestQueue == null) {
				Log.i(TAG, "Getting https request queue.");
				httpsRequestQueue = communicationClient.getHttpClient(protocol);
			}
			return httpsRequestQueue;
		} else {
			protocol = Constants.PROTOCOL_HTTP;
			if (httpRequestQueue == null) {
				Log.i(TAG, "Getting http request queue.");
				httpRequestQueue = communicationClient.getHttpClient(protocol);
			}
			return httpRequestQueue;
		}
	}

	public static RequestQueue getOtpHttpClient(String url) throws IDPTokenManagerException {
		CommunicationClient communicationClient = new OAuthSSLClient();

		String protocol;
		if (url.contains(Constants.PROTOCOL_HTTPS)) {
			protocol = Constants.PROTOCOL_HTTPS;
			Log.i(TAG, "Getting https request queue.");
			return communicationClient.getHttpClient(protocol);
		} else {
			protocol = Constants.PROTOCOL_HTTP;
			Log.i(TAG, "Getting http request queue.");
			return communicationClient.getHttpClient(protocol);
		}
	}

}
