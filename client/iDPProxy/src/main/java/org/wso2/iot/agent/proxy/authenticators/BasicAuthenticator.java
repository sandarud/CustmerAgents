/*
 * Copyright (c) 2024, Entgra (Pvt) Ltd. (http://www.entgra.io) All Rights Reserved.
 *
 * Entgra (Pvt) Ltd. licenses this file to you under the Apache License,
 * Version 2.0 (the "License"); you may not use this file except
 * in compliance with the License.
 * You may obtain a copy of the License at
 *
 *    http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied. See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */

package org.wso2.iot.agent.proxy.authenticators;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import org.wso2.iot.agent.proxy.beans.AuthenticatorConfig;
import org.wso2.iot.agent.proxy.utils.Constants;

import java.io.IOException;
import java.security.KeyStore;
import java.util.Map;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.Credentials;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

public class BasicAuthenticator implements ClientAuthenticator {
    private final AuthenticatorConfig config;
    private static final String TAG = BasicAuthenticator.class.getSimpleName();

    public BasicAuthenticator(AuthenticatorConfig config) {
        this.config = config;
    }

    @Override
    public void doAuthenticate() {
        Thread thread = new Thread() {
            @Override
            public void run() {
                String username = config.getUsername();
                String password = config.getPassword();
                String tenant = config.getTenant();

                if (tenant != null && !tenant.isEmpty()) {
                    username = username + "@" + tenant;
                }
                String credentials = Credentials.basic(username, password);

                OkHttpClient client = new OkHttpClient.Builder()
                        .authenticator((route, response) -> {
                            if (response.request().header(Constants.AUTHORIZATION_HEADER) != null) {
                                // If we already attempted to authenticate, give up
                                return null;
                            }
                            return response.request().newBuilder()
                                    .header(Constants.AUTHORIZATION_HEADER, credentials)
                                    .build();
                        })
                        .addInterceptor(chain -> {
                            Response response = chain.proceed(chain.request());
                            int responseCode = response.code();
                            if (responseCode >= 300 && responseCode < 600) {
                                Log.e(TAG, "Server returned error response: "
                                        + responseCode + " " + response.message());
                            }
                            return response;
                        })
                        .build();

                // TODO: fix API path
                Request request = new Request.Builder()
                        .url(config.getUrl())
                        .header("Content-Type", "application/json")
                        .header("Accept", "application/json")
                        .build();
                client.newCall(request).enqueue(new Callback() {
                    @Override
                    public void onFailure(Call call, IOException e) {
                        String msg = "Error calling basic auth";
                        Log.e(TAG, msg, e);
                        config.getCallback().onError(msg, config.getRequestCode());
                    }

                    @Override
                    public void onResponse(Call call, Response response) {
                        if (response.code() == 200) {
                            SharedPreferences mainPref = config.getContext()
                                    .getSharedPreferences(Constants.APPLICATION_PACKAGE, Context.MODE_PRIVATE);
                            SharedPreferences.Editor editor = mainPref.edit();
                            editor.putString(Constants.PREF_KEY_BASIC_AUTH_CRED, credentials);
                            editor.apply();
                            config.getCallback().onAuthenticated(true, config.getRequestCode());
                        } else if (response.code() == 401) {
                            config.getCallback().onAuthenticated(false, config.getRequestCode());
                        } else {
                            config.getCallback().onError(response.message(), config.getRequestCode());
                        }
                    }
                });
            }
        };
        thread.start();
    }

    @Override
    public KeyStore getCredentialCertificate() {
        return null;
    }

    @Override
    public Map<String, String> getCredentialKey() {
        return null;
    }
}