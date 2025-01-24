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
import android.content.pm.PackageManager;
import android.content.pm.PackageInfo;
import android.os.Build;
import android.util.Log;

import androidx.annotation.RequiresApi;

import com.google.gson.Gson;

import org.json.JSONException;
import org.json.JSONObject;
import org.wso2.iot.agent.api.ApplicationManager;
import org.wso2.iot.agent.beans.AlternateAppInstall;
import org.wso2.iot.agent.beans.Operation;
import org.wso2.iot.agent.services.operation.OperationManager;
import org.wso2.iot.agent.services.operation.OperationManagerFactory;
import org.wso2.iot.agent.utils.CommonUtils;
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

    public static AlternateAppInstall getByPackageName(Context context, String packageName) {
        if (Preference.hasPreferenceKey(context, Constants.PreferenceFlag.APP_ALTERNATE_INSTALL_QUEUE)) {
            Map<String, String> stringSet = Preference.getStringMap(context, Constants
                    .PreferenceFlag.APP_ALTERNATE_INSTALL_QUEUE);
            for (Map.Entry<String, String> entry : stringSet.entrySet()) {
                Gson gson = new Gson();
                AlternateAppInstall alternateAppInstall = gson.fromJson(entry.getValue()
                        , AlternateAppInstall.class);
                if (alternateAppInstall.getPackageName().equals(packageName)) {
                    return alternateAppInstall;
                }
            }
        }
        return null;
    }

    public static int getQueueSize(Context context) {
        int size = 0;
        if (Preference.hasPreferenceKey(context, Constants.PreferenceFlag.APP_ALTERNATE_INSTALL_QUEUE)) {
            Map<String, String> stringSet = Preference
                    .getStringMap(context, Constants.PreferenceFlag.APP_ALTERNATE_INSTALL_QUEUE);
            return stringSet.size();
        }
        return size;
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

    public static List<AlternateAppInstall> getAllApps(Context context) {
        List<AlternateAppInstall> alternateAppInstalls = new ArrayList<>();
        if (Preference.hasPreferenceKey(context, Constants.PreferenceFlag.APP_ALTERNATE_INSTALL_QUEUE)) {
            Map<String, String> stringSet = Preference.getStringMap(context, Constants.PreferenceFlag.APP_ALTERNATE_INSTALL_QUEUE);
            for (Map.Entry<String, String> entry : stringSet.entrySet()) {
                Gson gson = new Gson();
                AlternateAppInstall alternateAppInstall = gson.fromJson(entry.getValue()
                        , AlternateAppInstall.class);
                alternateAppInstalls.add(alternateAppInstall);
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
            alternateAppInstall.setOperationState(Constants
                    .AppState.QUEUED);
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
            PackageManager pm = context.getPackageManager();
            PackageInfo packageInfo = pm.getPackageArchiveInfo(application.getAbsolutePath(), 0);
            if (packageInfo != null) {
                // packageInfo represents a dynamically loaded application or APK (not pre-installed or managed by the system),
                // the sourceDir and publicSourceDir need to point to the actual location of the APK file.
                packageInfo.applicationInfo.sourceDir = application.getAbsolutePath();
                packageInfo.applicationInfo.publicSourceDir = application.getAbsolutePath();
                String appName = (String) pm.getApplicationLabel(packageInfo.applicationInfo);
                String downloadedPackageName = packageInfo.packageName;
                String versionName = packageInfo.versionName;
                if (!downloadedPackageName.equals(packageName)) {
                    Log.e(TAG, "Package name mismatch! Expected: " + packageName + ", Found: " + downloadedPackageName);
                    AlternateAppInstaller.updateProgress(context, id,
                            Constants.PreferenceFlag.APP_ALTERNATE_INSTALL_PACKAGE_MISMATCH,
                            Constants.AppState.INSTALL_FAILED);
                    return;
                }
                AlternateAppInstaller.updateProgress(context, id,
                        "App Name: " + appName + ", App Version: " + versionName,
                        Constants.AppState.DOWNLOAD_COMPLETED);
            } else {
                Log.e(TAG, "Unable to retrieve APK details for file: " + application.getAbsolutePath());
                AlternateAppInstaller.updateProgress(context, id,
                        Constants.PreferenceFlag.APP_ALTERNATE_INSTALL_INVALID_APK,
                        Constants.AppState.INSTALL_FAILED);
                return;
            }
            CommonUtils.removeAppInstallBlock(context);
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
            AlternateAppInstaller.updateProgress(context, id,
                    "Failure: " + e.getMessage(),
                    Constants.AppState.INSTALL_FAILED);
            CommonUtils.addRestrictionWithPreference(context, Constants.PreferenceFlag.USER_RESTRICTIONS_LIST,
                    Constants.Operation.DISALLOW_INSTALL_APPS);
        } catch (Exception e) {
            // Catching all exceptions due to the fact that any runtime exceptions can cause the app
            // installer to continuously retry and causing a complete device sync fail
            Log.e(TAG, "Unexpected Error when installing " + packageName + " due to " + e.getMessage());
            AlternateAppInstaller.updateProgress(context, id,
                    "Unexpected Failure: " + e.getMessage(),
                    Constants.AppState.INSTALL_FAILED);
            CommonUtils.addRestrictionWithPreference(context, Constants.PreferenceFlag.USER_RESTRICTIONS_LIST,
                    Constants.Operation.DISALLOW_INSTALL_APPS);
        }
    }

    public static void updateProgress(Context context, int id, String progress, String state) {
        AlternateAppInstall appInstallPayload = AlternateAppInstaller.getByID(context, String.valueOf(id));
        if (appInstallPayload != null) {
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

    public static void updateQueueOnAgentRestart(Context context) {
        List<AlternateAppInstall> allAppsInQueue = AlternateAppInstaller.getAllApps(context);
        if (allAppsInQueue != null && allAppsInQueue.size() > 0) {
            for (AlternateAppInstall appInstall : allAppsInQueue) {
                if (!Constants.AppState.INSTALLED.equals(appInstall.getOperationState())
                        && !Constants.AppState.DOWNLOAD_FAILED.equals(appInstall.getOperationState())
                        && !Constants.AppState.INSTALL_FAILED.equals(appInstall.getOperationState())
                        && !Constants.AppState.CANCELLED.equals(appInstall.getOperationState())) {
                    appInstall.setOperationState(Constants.AppState.QUEUED);
                    AlternateAppInstaller.updateProgress(context, appInstall);
                }
            }
        }
    }

    public static void restartQueue(Context context) {
        List<AlternateAppInstall> allAppsInQueue = AlternateAppInstaller.getAllApps(context);
        if (allAppsInQueue != null && allAppsInQueue.size() > 0) {
            int operationId = Preference
                    .getInt(context, Constants.PreferenceFlag.APP_ALTERNATE_INSTALL_OPERATION);
            // Make sure the queue is started only if there is no app currently being downloaded/installed
            if (operationId <= 0) {
                for (AlternateAppInstall appInstall : allAppsInQueue) {
                    if (Constants.AppState.QUEUED.equals(appInstall.getOperationState())) {
                        OperationManagerFactory operationManagerFactory = new OperationManagerFactory(context);
                        OperationManager operationManager = operationManagerFactory.getOperationManager();
                        operationManager.triggerAlternateDownloader(appInstall);
                        break;
                    }
                }

            }
        }
    }
}
