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

package io.entgra.appcatalog.utils;

import android.content.Context;

import com.android.volley.Response;
import com.android.volley.VolleyError;
import com.android.volley.toolbox.JsonObjectRequest;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import io.entgra.appcatalog.exceptions.AppCatalogException;

public class CommonUtils {

    public static void makeAPIRequest(
            Context context,
            int requestMethod,
            String url,
            final String token,
            final Map<String, String> payload,
            final VolleyResponseListener listener) throws AppCatalogException {
        JsonObjectRequest request = new JsonObjectRequest
                (requestMethod, url, null, new Response.Listener<JSONObject>() {
                    @Override
                    public void onResponse(JSONObject response) {
                        listener.onResponse(response);
                    }
                }, new Response.ErrorListener() {
                    @Override
                    public void onErrorResponse(VolleyError error) {
                        listener.onError(error.toString());
                    }
                }) {
            @Override
            public Map<String, String> getHeaders() {
                Map<String, String> params = new HashMap<String, String>();
                params.put("Content-Type", "application/json");
                params.put("Authorization", "Bearer " + token);
                params.put("Accept", "*/*");
                params.put("User-Agent", "Mozilla/5.0 ( compatible ), Android");
                return params;
            }

            @Override
            public byte[] getBody() {
                return new JSONObject(payload).toString().getBytes();
            }
        };
        // Access the RequestQueue through singleton class.
        VolleySingleton.getInstance(context).addJsonObjectRequestToQueue(request);
    }


    public static void makeAPIRequest(
            Context context,
            int requestMethod,
            String url,
            final String token,
            final List<Map<String, String>> payload,
            final VolleyResponseListener listener) throws AppCatalogException {
        JsonObjectRequest request = new JsonObjectRequest
                (requestMethod, url, null, new Response.Listener<JSONObject>() {
                    @Override
                    public void onResponse(JSONObject response) {
                        listener.onResponse(response);
                    }
                }, new Response.ErrorListener() {
                    @Override
                    public void onErrorResponse(VolleyError error) {
                        listener.onError(error.toString());
                    }
                }) {
            @Override
            public Map<String, String> getHeaders() {
                Map<String, String> params = new HashMap<String, String>();
                params.put("Content-Type", "application/json");
                params.put("Authorization", "Bearer " + token);
                params.put("Accept", "*/*");
                params.put("User-Agent", "Mozilla/5.0 ( compatible ), Android");
                return params;
            }

            @Override
            public byte[] getBody() {
                return new JSONArray(payload).toString().getBytes();
            }
        };

        // Access the RequestQueue through singleton class.
        VolleySingleton.getInstance(context).addJsonObjectRequestToQueue(request);
    }
}
