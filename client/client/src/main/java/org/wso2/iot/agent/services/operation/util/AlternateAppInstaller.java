/*
 * Copyright (C) 2022. Entgra (Pvt) Ltd, https://entgra.io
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
package org.wso2.iot.agent.services.operation.util;

import android.content.Context;
import android.content.pm.PackageInstaller;
import android.os.Build;
import android.util.Log;

import androidx.annotation.RequiresApi;

import com.google.gson.Gson;

import org.json.JSONException;
import org.json.JSONObject;
import org.wso2.iot.agent.api.ApplicationManager;
import org.wso2.iot.agent.beans.AlternateAppInstall;
import org.wso2.iot.agent.beans.Operation;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class AlternateAppInstaller {
    private static final String TAG = AlternateAppInstaller.class.getSimpleName();

    public static boolean isPackageAlreadyInQueue(Context context, String packageName) {
        if (Preference.hasPreferenceKey(context, Constants.PreferenceFlag.APP_ALTERNATE_INSTALL_QUEUE)) {
            Map<String, String> stringSet = Preference.getStringMap(context, Constants
                    .PreferenceFlag.APP_ALTERNATE_INSTALL_QUEUE);
            for (Map.Entry<String, String> entry : stringSet.entrySet()) {
                Gson gson = new Gson();
                AlternateAppInstall alternateAppInstall = gson.fromJson(entry.getValue()
                        , AlternateAppInstall.class);
                if (alternateAppInstall.getPackageName().equals(packageName)) {
                    return true;
                }
            }
        }
        return false;
    }

    public static boolean isIdAlreadyInQueue(Context context, String id) {
        if (Preference.hasPreferenceKey(context, Constants.PreferenceFlag.APP_ALTERNATE_INSTALL_QUEUE)) {
            Map<String, String> stringSet = Preference.getStringMap(context, Constants.PreferenceFlag.APP_ALTERNATE_INSTALL_QUEUE);
            for (Map.Entry<String, String> entry : stringSet.entrySet()) {
                if (id.equals(entry.getKey())) {
                    return true;
                }
            }
        }
        return false;
    }

    public static AlternateAppInstall getByID(Context context, String id) {
        if (Preference.hasPreferenceKey(context, Constants.PreferenceFlag.APP_ALTERNATE_INSTALL_QUEUE)) {
            Map<String, String> stringSet = Preference.getStringMap(context, Constants.PreferenceFlag.APP_ALTERNATE_INSTALL_QUEUE);
            for (Map.Entry<String, String> entry : stringSet.entrySet()) {
                if (id.equals(entry.getKey())) {
                    Gson gson = new Gson();
                    return gson.fromJson(entry.getValue()
                            , AlternateAppInstall.class);
                }
            }
        }
        return null;
    }

    public static boolean removeByID(Context context, String id) {
        String idMatch = null;
        if (Preference.hasPreferenceKey(context, Constants.PreferenceFlag.APP_ALTERNATE_INSTALL_QUEUE)) {
            Map<String, String> stringMap = Preference.getStringMap(context, Constants.PreferenceFlag.APP_ALTERNATE_INSTALL_QUEUE);
            for (Map.Entry<String, String> entry : stringMap.entrySet()) {
                if (id.equals(entry.getKey())) {
                    idMatch = id;
                }
            }

            if (idMatch != null) {
                stringMap.remove(idMatch);
                Preference.putStringMap(context, Constants.PreferenceFlag.APP_ALTERNATE_INSTALL_QUEUE, stringMap);
                return true;
            }
        }
        return false;
    }

    public static List<AlternateAppInstall> getAllApps(Context context, String id) {
        List<AlternateAppInstall> alternateAppInstalls = new ArrayList<>();
        if (Preference.hasPreferenceKey(context, Constants.PreferenceFlag.APP_ALTERNATE_INSTALL_QUEUE)) {
            Map<String, String> stringSet = Preference.getStringMap(context, Constants.PreferenceFlag.APP_ALTERNATE_INSTALL_QUEUE);
            for (Map.Entry<String, String> entry : stringSet.entrySet()) {
                if (id.equals(entry.getKey())) {
                    Gson gson = new Gson();
                    AlternateAppInstall alternateAppInstall = gson.fromJson(entry.getValue()
                            , AlternateAppInstall.class);
                    alternateAppInstalls.add(alternateAppInstall);
                }
            }
        }
        return alternateAppInstalls;
    }


    public static boolean updateProgress(Context context, AlternateAppInstall alternateAppInstall) {
        if (Preference.hasPreferenceKey(context, Constants.PreferenceFlag.APP_ALTERNATE_INSTALL_QUEUE)) {
            String jsonToStore = null;
            Map<String, String> stringMap = Preference.getStringMap(context, Constants.PreferenceFlag.APP_ALTERNATE_INSTALL_QUEUE);
            for (Map.Entry<String, String> entry : stringMap.entrySet()) {
                if (String.valueOf(alternateAppInstall.getId()).equals(entry.getKey())) {
                    Gson gson = new Gson();
                    jsonToStore = gson.toJson(alternateAppInstall);
                }
            }

            if (jsonToStore != null) {
                stringMap.remove(String.valueOf(alternateAppInstall.getId()));
                stringMap.put(String.valueOf(alternateAppInstall.getId()), jsonToStore);
                Preference.putStringMap(context, Constants.PreferenceFlag.APP_ALTERNATE_INSTALL_QUEUE, stringMap);
                return true;
            }
        }
        return false;
    }

    public static boolean putAlternateAppInstall(AlternateAppInstall alternateAppInstall, Context context) {
        if (isIdAlreadyInQueue(context, String.valueOf(alternateAppInstall.getId()))) {
            return false;
        }
        Gson gson = new Gson();
        String jsonToStore = gson.toJson(alternateAppInstall);
        Map<String, String> stringMap;
        if (Preference.hasPreferenceKey(context, Constants.PreferenceFlag.APP_ALTERNATE_INSTALL_QUEUE)) {
            stringMap = Preference.getStringMap(context, Constants.PreferenceFlag.APP_ALTERNATE_INSTALL_QUEUE);
        } else {
            stringMap = new HashMap<>();
        }

        stringMap.put(String.valueOf(alternateAppInstall.getId()), jsonToStore);
        Preference.putStringMap(context, Constants.PreferenceFlag.APP_ALTERNATE_INSTALL_QUEUE, stringMap);
        return true;
    }

    public static AlternateAppInstall getAppInstallPayload(Operation operation) {
        AlternateAppInstall alternateAppInstall = new AlternateAppInstall();
        try {
            alternateAppInstall.setId(operation.getId());
            JSONObject data = new JSONObject(operation.getPayLoad().toString());
            String appUrl = data.getString(Constants.EXTRA_URL);
            String packageName = data.getString(Constants.APP_IDENTIFIER);
            alternateAppInstall.setPackageName(packageName);
            alternateAppInstall.setUrl(appUrl);
        } catch (JSONException e) {
            alternateAppInstall.setOperationErrorText("Error in parsing APP_ALTERNATE_INSTALL payload");
        }
        return alternateAppInstall;
    }

//    public static AlternateAppInstall getAppInstallPayload(Operation operation) {
//        AlternateAppInstall alternateAppInstall = new AlternateAppInstall();
//        try {
//            alternateAppInstall.setId(operation.getId());
//            JSONObject data = new JSONObject(operation.getPayLoad().toString());
//            if (!data.isNull(Constants.EXTRA_TYPE)) {
//                String type = data.getString(Constants.EXTRA_TYPE);
//                JSONObject properties = data.getJSONObject("properties");
//                alternateAppInstall.setProperties(properties);
//                if (type.equalsIgnoreCase(Constants.INTENT_EXTRA_ENTERPRISE)) {
//                    String appUrl = data.getString(Constants.EXTRA_URL);
//                    alternateAppInstall.setUrl(appUrl);
//                    if (data.has(Constants.APP_IDENTIFIER)) {
//                        String packageName = data.getString(Constants.APP_IDENTIFIER);
//                        alternateAppInstall.setPackageName(packageName);
//                    } else {
//                        alternateAppInstall.setOperationErrorText("APP_ALTERNATE_INSTALL invalid package name");
//                    }
//                } else {
//                    alternateAppInstall.setOperationErrorText("APP_ALTERNATE_INSTALL only supports apk" +
//                            "(Enterprise app installs)");
//                }
//            } else {
//                alternateAppInstall.setOperationErrorText("APP_ALTERNATE_INSTALL data is unavailable");
//            }
//        } catch (JSONException e) {
//            alternateAppInstall.setOperationErrorText("Error in parsing APP_ALTERNATE_INSTALL payload");
//        }
//        return alternateAppInstall;
//    }

    @RequiresApi(api = Build.VERSION_CODES.LOLLIPOP)
    public static void triggerAlternateAppInstall(int id, File application, String packageName, Context context) {
        InputStream in;
        OutputStream out;
        try {
            in = new FileInputStream(application);
            PackageInstaller packageInstaller = context.getPackageManager().getPackageInstaller();
            PackageInstaller.SessionParams params = new PackageInstaller.SessionParams(
                    PackageInstaller.SessionParams.MODE_FULL_INSTALL);
            params.setAppPackageName(packageName);
            // set params
            int sessionId = packageInstaller.createSession(params);
            PackageInstaller.Session session = packageInstaller.openSession(sessionId);
            out = session.openWrite(Constants.AGENT_PACKAGE, 0, -1);
            byte[] buffer = new byte[65536];
            int c;
            while ((c = in.read(buffer)) != -1) {
                out.write(buffer, 0, c);
            }
            session.fsync(out);
            in.close();
            out.close();

            AlternateAppInstaller.updateProgress(context, id, Constants
                    .AppState.INSTALLATION_TRIGGERED, Constants.AppState.DOWNLOAD_COMPLETED);
            session.commit(ApplicationManager.createIntentSender(context, Constants.ALTERNATE_APP_INSTALL_RESULT_ACTION,
                    sessionId, packageName));
        } catch (IOException e) {
            Log.e(TAG, "Error when installing " + packageName + " due to " + e.getMessage());
        }
    }

    public static void updateProgress(Context context, int id, String progress, String state) {
        AlternateAppInstall appInstallPayload = AlternateAppInstaller.getByID(context, String.valueOf(id));
        appInstallPayload.setOperationState(state);
        String addedProgress = "State: " + state + ", " + progress;
        if (appInstallPayload.getProgress() != null) {
            addedProgress = appInstallPayload.getProgress() + Constants.APP_LIST_SEPARATOR
                    + "State: " + state + ", " + progress;
        }
        appInstallPayload.setProgress(addedProgress);
        AlternateAppInstaller.updateProgress(context, appInstallPayload);
    }
}
