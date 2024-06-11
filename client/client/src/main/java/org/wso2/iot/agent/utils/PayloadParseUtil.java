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
package org.wso2.iot.agent.utils;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.reflect.TypeToken;

import org.json.JSONArray;
import org.json.JSONException;
import org.wso2.iot.agent.beans.DataUsagePolicyApp;
import org.wso2.iot.agent.beans.ScreenUsagePolicyApp;

import java.lang.reflect.Array;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.List;

/**
 * This util is for common payload parsing tasks. Including parsing payloads that are stored in
 * SharedPrefs
 */
public class PayloadParseUtil {

    public static ArrayList<DataUsagePolicyApp> getAppUsagePolicyAppList(String payload) {
        Gson gson = new Gson();
        Type userListType = new TypeToken<ArrayList<DataUsagePolicyApp>>(){}.getType();
        return gson.fromJson(payload, userListType);
    }

    public static ArrayList<ScreenUsagePolicyApp> getScreenUsagePolicyAppList(String payload) {
        Gson gson = new Gson();
        Type userListType = new TypeToken<ArrayList<ScreenUsagePolicyApp>>(){}.getType();
        return gson.fromJson(payload, userListType);
    }

    public static String[] toStringArray(JSONArray jArray) throws JSONException {
        String[] strArray = null;
        if (jArray != null && jArray.length() > 0) {
            strArray = new String[jArray.length()];
            for (int i = 0; i < jArray.length(); i++) {
                strArray[i] = jArray.getString(i);
            }
        }

        return strArray;
    }
}
