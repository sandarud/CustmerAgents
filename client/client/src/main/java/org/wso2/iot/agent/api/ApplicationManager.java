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

package org.wso2.iot.agent.api;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.DownloadManager;
import android.app.PendingIntent;
import android.app.admin.DevicePolicyManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.IntentSender;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageInstaller;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.pm.ShortcutInfo;
import android.content.pm.ShortcutManager;
import android.content.res.AssetManager;
import android.content.res.Resources;
import android.database.Cursor;
import android.graphics.drawable.Icon;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.Browser;
import android.util.Log;

import androidx.annotation.RequiresApi;

import com.android.volley.DefaultRetryPolicy;
import com.android.volley.NetworkResponse;
import com.android.volley.Request;
import com.android.volley.RequestQueue;
import com.android.volley.Response;
import com.android.volley.VolleyError;
import com.android.volley.toolbox.HttpHeaderParser;

import org.wso2.iot.agent.AndroidAgentException;
import org.wso2.iot.agent.BuildConfig;
import org.wso2.iot.agent.R;
import org.wso2.iot.agent.activities.BackgroundActivity;
import org.wso2.iot.agent.beans.AppInstallRequest;
import org.wso2.iot.agent.beans.AppUninstallRequest;
import org.wso2.iot.agent.beans.DeviceAppInfo;
import org.wso2.iot.agent.beans.Operation;
import org.wso2.iot.agent.events.listeners.ApplicationStateReceiver;
import org.wso2.iot.agent.events.listeners.ApplicationUpdatesReceiver;
import org.wso2.iot.agent.proxy.IDPTokenManagerException;
import org.wso2.iot.agent.proxy.utils.ServerUtilities;
import org.wso2.iot.agent.utils.AlarmUtils;
import org.wso2.iot.agent.utils.AppManagementRequestUtil;
import org.wso2.iot.agent.utils.CommonUtils;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;
import org.wso2.iot.agent.utils.StreamHandler;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.text.ParseException;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static com.android.volley.DefaultRetryPolicy.DEFAULT_BACKOFF_MULT;

/**
 * This class handles all the functionalities required for managing application
 * installation and un-installation.
 */
public class ApplicationManager {

    private static final String TAG = ApplicationManager.class.getName();

    private static final int SYSTEM_APPS_DISABLED_FLAG = 0;
    private static final int MAX_URL_HASH = 32;
    private static final int BUFFER_SIZE = 1024;
    private static final int READ_FAILED = -1;
    private static final int BUFFER_OFFSET = 0;

    private final Context context;
    private final Resources resources;
    private final PackageManager packageManager;
    private final DevicePolicyManager policyManager;
    private static long downloadReference = -1;
    private static InputStreamVolleyRequest volleyDownloadRequest;

    private final BroadcastReceiver downloadReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            long referenceId = intent.getLongExtra(
                    DownloadManager.EXTRA_DOWNLOAD_ID, 0);

            if (downloadReference == referenceId) {
                verifyDownload(context);
            }
        }
    };

    private void verifyDownload(Context context) {
        downloadReference = -1;
        String downloadDirectoryPath = Environment.getExternalStoragePublicDirectory(Environment.
                DIRECTORY_DOWNLOADS).getPath();
        String fileName = Preference.getInt(context, Constants.PreferenceFlag.APP_INSTALL_OPERATION_ID) +
                Constants.APP_FILE_SUFFIX;
        if (Constants.OWNERSHIP_COSU
                .equals(Preference.getString(context, Constants.PreferenceFlag.SHARED_PREF_REG_TYPE))) {
            fileName = Preference.getString(context, Constants.COSU_APP_FILE_NAME);
        }
        File file = new File(downloadDirectoryPath, fileName);
        if (file.exists()) {
            Preference.putString(context, Constants.PreferenceFlag.APP_INSTALL_STATUS,
                    Constants.AppState.DOWNLOAD_COMPLETED);
            PackageManager pm = context.getPackageManager();
            PackageInfo info = pm.getPackageArchiveInfo(downloadDirectoryPath + File.separator + fileName,
                    PackageManager.GET_ACTIVITIES);
            if (info != null && info.packageName != null) {
                Preference.putString(context, Constants.PreferenceFlag.CURRENT_INSTALLING_APP,
                        info.packageName);
            }
            Preference.putString(context, Constants.PreferenceFlag.SHARED_PREF_INSTALLED_FILE,
                    fileName);
            try {
                triggerInstallation(Uri.fromFile(new File(downloadDirectoryPath + File.separator +
                        fileName)));
            } catch (AndroidAgentException e) {
                Preference.putString(context, Constants.PreferenceFlag.APP_INSTALL_STATUS,
                        Constants.AppState.INSTALL_FAILED);
                Preference.putString(context, Constants.PreferenceFlag.APP_INSTALL_FAILED_MESSAGE,
                        e.getMessage());
            }
        } else {
            Preference.putString(context, Constants.PreferenceFlag.APP_INSTALL_STATUS,
                    Constants.AppState.DOWNLOAD_FAILED);
            Preference.putString(context, Constants.PreferenceFlag.APP_INSTALL_FAILED_MESSAGE,
                    "App file creation failed on the device.");
        }
    }

    public ApplicationManager(Context context) {
        this.context = context;
        this.resources = context.getResources();
        this.packageManager = context.getPackageManager();
        this.policyManager = (DevicePolicyManager) context.getSystemService(Context.DEVICE_POLICY_SERVICE);
    }

    /**
     * Returns a list of all the applications installed on the device.
     *
     * @return - List of applications which installed on the device.
     */
    public Map<String, DeviceAppInfo> getInstalledApps() {
        Map<String, DeviceAppInfo> appList = new HashMap<>();
        List<PackageInfo> packages = packageManager.getInstalledPackages(SYSTEM_APPS_DISABLED_FLAG);
        DeviceAppInfo app;

        for (PackageInfo packageInfo : packages) {
            if (Constants.ALLOW_SYSTEM_APPS_IN_APPS_LIST_RESPONSE) {
                app = new DeviceAppInfo();
                app.setAppname(packageInfo.applicationInfo.
                        loadLabel(packageManager).toString());
                app.setPackagename(packageInfo.packageName);
                app.setVersionName(packageInfo.versionName);
                app.setVersionCode(packageInfo.versionCode);
                app.setIsSystemApp(isSystemPackage(packageInfo));
                app.setIsRunning(isAppRunning(packageInfo.packageName));
                appList.put(packageInfo.packageName, app);
            } else if (!isSystemPackage(packageInfo)) {
                app = new DeviceAppInfo();
                app.setAppname(packageInfo.applicationInfo.
                        loadLabel(packageManager).toString());
                app.setPackagename(packageInfo.packageName);
                app.setVersionName(packageInfo.versionName);
                app.setVersionCode(packageInfo.versionCode);
                app.setIsSystemApp(false);
                app.setIsRunning(isAppRunning(packageInfo.packageName));
                appList.put(packageInfo.packageName, app);
            }
        }

        if (!Constants.ALLOW_SYSTEM_APPS_IN_APPS_LIST_RESPONSE) {
            Intent mainIntent = new Intent(Intent.ACTION_MAIN, null);
            mainIntent.addCategory(Intent.CATEGORY_LAUNCHER);
            final List<ResolveInfo> apps = packageManager.queryIntentActivities(
                    mainIntent, 0);
            for (ResolveInfo resolveInfo : apps) {
                if (!appList.containsKey(resolveInfo.activityInfo.applicationInfo.packageName)) {
                    try {
                        PackageInfo packageInfo = packageManager.getPackageInfo(resolveInfo.activityInfo
                                .applicationInfo.packageName, 0);
                        app = new DeviceAppInfo();
                        app.setAppname(packageInfo.applicationInfo.
                                loadLabel(packageManager).toString());
                        app.setPackagename(packageInfo.packageName);
                        app.setVersionName(packageInfo.versionName);
                        app.setVersionCode(packageInfo.versionCode);
                        app.setIsSystemApp(isSystemPackage(packageInfo));
                        app.setIsRunning(isAppRunning(packageInfo.packageName));
                        appList.put(packageInfo.packageName, app);
                    } catch (PackageManager.NameNotFoundException e) {
                        Log.e(TAG, "issue with package " + resolveInfo.activityInfo
                                .applicationInfo.packageName + e.getMessage());
                    }

                }
            }
        }
        return appList;
    }

    /**
     * Get the installed applications which also has a give permission granted to it.
     *
     * @param permissionRequired Filter the apps with the provided permission
     * @return App list matching the filter
     */
    public Map<String, DeviceAppInfo> getInstalledAppsWithPermission(String permissionRequired) {
        Log.d(TAG, "Checking installed packages with " + permissionRequired + " permission.");
        Map<String, DeviceAppInfo> appList = new HashMap<>(); // Fetch all installed apps
        List<PackageInfo> packages = packageManager.getInstalledPackages(SYSTEM_APPS_DISABLED_FLAG);
        DeviceAppInfo app;

        for (PackageInfo packageInformation : packages) {
            PackageInfo packageInfo;
            try {
                // Get packages and their granted permission details
                packageInfo = packageManager.getPackageInfo(packageInformation
                        .packageName, PackageManager.GET_PERMISSIONS);
            } catch (PackageManager.NameNotFoundException e) {
                packageInfo = packageInformation;
            }
            app = new DeviceAppInfo();
            app.setAppname(packageInfo.applicationInfo.loadLabel(packageManager).toString());
            app.setPackagename(packageInfo.packageName);
            app.setVersionName(packageInfo.versionName);
            app.setVersionCode(packageInfo.versionCode);

            boolean isPermissionAvailable = false;
            if (packageInfo.requestedPermissions != null) {
                for (int i = 0; i < packageInfo.requestedPermissions.length; i++) {
                    String permission = packageInfo.requestedPermissions[i];
                    int permissionFlag = packageInfo.requestedPermissionsFlags[i];
                    if (permissionRequired.equals(permission)
                            && (permissionFlag & PackageInfo.REQUESTED_PERMISSION_GRANTED) != 0) {
                        isPermissionAvailable = true;
                        break;
                    }
                }
            }
            app.setPermissionGranted(isPermissionAvailable);
            appList.put(packageInfo.packageName, app);
        }
        Log.d(TAG, appList.size() + " packages with " + permissionRequired + " was found.");
        return appList;
    }

    private boolean isAppRunning(String packageName) {
        boolean isRunning = false;
        try {
            Process process = Runtime.getRuntime().exec("ps");
            BufferedReader in = new BufferedReader(new InputStreamReader(process.getInputStream()));
            int read;
            char[] buffer = new char[4096];
            StringBuilder output = new StringBuilder();
            while ((read = in.read(buffer)) > 0) {
                output.append(buffer, 0, read);
                if (output.toString().contains(packageName)) {
                    isRunning = true;
                }
            }
            in.close();
            if (output.toString().contains(packageName)) {
                isRunning = true;
            }
        } catch (IOException e) {
            Log.e(TAG, "Running processes shell command failed execution." + e);
        }
        return isRunning;
    }

    /**
     * Returns a list of all the applications installed on the device by user.
     *
     * @return - List of applications which installed on the device by user.
     */
    public List<String> getInstalledAppsByUser() {
        List<String> packagesInstalledByUser = new ArrayList<>();
        int flags = PackageManager.GET_META_DATA;
        List<ApplicationInfo> applications = packageManager.getInstalledApplications(flags);
        for (ApplicationInfo appInfo : applications) {
            if ((appInfo.flags & ApplicationInfo.FLAG_SYSTEM) != 1) {
                packagesInstalledByUser.add(appInfo.packageName);
            }
        }
        return packagesInstalledByUser;
    }

    public boolean isPackageInstalled(String packageName) {
        try {
            PackageInfo packageInfo = packageManager.getPackageInfo(packageName, 0);
            if (packageInfo != null) {
                return true;
            }
        } catch (PackageManager.NameNotFoundException e) {
            return false;
        }
        return false;
    }

    public void triggerInstallation(Uri fileUri) throws AndroidAgentException {
        Preference.putLong(context, Constants.PreferenceFlag.INSTALLATION_INITIATED_AT,
                Calendar.getInstance().getTimeInMillis());
        if (Constants.SYSTEM_APP_ENABLED) {
            CommonUtils.callSystemApp(context, Constants.Operation.SILENT_INSTALL_APPLICATION, "",
                    fileUri.toString());
        } else {
            startInstallerIntent(fileUri);
        }
    }

    /**
     * Installs an application to the device.
     *
     * @param fileUri - File URI should be passed in as a String.
     */
    private void startInstallerIntent(final Uri fileUri) throws AndroidAgentException {
        if (fileUri == null || fileUri.getPath() == null) {
            throw new AndroidAgentException("App installation request received with null fileUri");
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP &&
                (policyManager.isDeviceOwnerApp(Constants.AGENT_PACKAGE) ||
                        CommonUtils.hasPermission(context, android.Manifest.permission.INSTALL_PACKAGES))) {
            installPackage(fileUri);
        } else {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP && Preference.getBoolean(context,
                    Constants.PreferenceFlag.DISALLOW_UNKNOWN_SOURCES)) {
                CommonUtils.allowUnknownSourcesForProfile(context, true);
            }
            int operationId = Preference.getInt(context, Constants.PreferenceFlag.APP_INSTALL_OPERATION_ID);
            Intent intent = new Intent(context, BackgroundActivity.class);
            intent.putExtra(Constants.APP_INSTALL_URI, fileUri.getPath());
                intent.putExtra(Constants.OPERATION_ID, operationId);
            CommonUtils.displayNotification(context,
                    R.drawable.app_install_pending,
                    context.getResources().getString(R.string.title_app_install_request),
                    context.getResources().getString(R.string.msg_app_install_request),
                    intent,
                    Constants.APP_INSTALL_NOTIFICATION_TAG,
                    operationId);
        }
    }

    @RequiresApi(api = Build.VERSION_CODES.LOLLIPOP)
    private void installPackage(Uri fileUri) {
        InputStream in;
        OutputStream out;
        String packageName = Preference.getString(context, Constants.PreferenceFlag.CURRENT_INSTALLING_APP);
        boolean disallowInstall = Preference
                .isValueInStringSet(context, Constants.PreferenceFlag.USER_RESTRICTIONS_LIST,
                        Constants.Operation.DISALLOW_INSTALL_APPS);
        try {
            if (disallowInstall) {
                Log.i(TAG, "Temporarily disabling all install restrictions.");
                CommonUtils.getDevicePolicyManager(context).clearUserRestriction(CommonUtils
                        .getComponentName(context), CommonUtils.getPolicyKey(Constants
                        .Operation.DISALLOW_INSTALL_APPS));
            }

            File application = new File(fileUri.getPath());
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

            session.commit(createIntentSender(context, Constants.APPLICATION_PACKAGE_INSTALL_RESULT_ACTION,
                    sessionId, packageName));
        } catch (Exception e) {
            String msg = "Error occurred while installing application '" + packageName + "': " + e.getMessage();
            Log.e(TAG, msg, e);
            Preference.putString(context, Constants.PreferenceFlag.APP_INSTALL_STATUS, Constants.AppState.INSTALL_FAILED);
            Preference.putString(context, Constants.PreferenceFlag.APP_INSTALL_FAILED_MESSAGE, msg);
            if (disallowInstall) {
                CommonUtils.addRestrictionWithPreference(context, Constants.PreferenceFlag.USER_RESTRICTIONS_LIST,
                        Constants.Operation.DISALLOW_INSTALL_APPS);
            }
        }
    }


    @SuppressLint("WrongConstant")
    public static IntentSender createIntentSender(Context context, String action, int sessionId, String packageName) {
        Intent intent = new Intent(context, ApplicationStateReceiver.class);
        intent.setAction(action);
        intent.putExtra(Constants.OPERATION_ID, sessionId);
        intent.putExtra(Constants.EXTRA_PACKAGE_NAME, packageName);
        PendingIntent pendingIntent;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            pendingIntent = PendingIntent.getBroadcast(
                    context,
                    sessionId,
                    intent,
                    PendingIntent.FLAG_MUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        } else {
            pendingIntent = PendingIntent.getBroadcast(
                    context,
                    sessionId,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT);
        }
        return pendingIntent.getIntentSender();
    }

    /**
     * Returns whether the app is a system app.
     *
     * @param packageInfo - Package of the app which you need the status.
     * @return - App status.
     */
    private boolean isSystemPackage(PackageInfo packageInfo) {
        return ((packageInfo.applicationInfo.flags & ApplicationInfo.FLAG_SYSTEM) != 0);
    }

    /**
     * Installs an application to the device.
     *
     * @param url       - APK Url should be passed in as a String.
     * @param schedule  - If update/installation is scheduled, schedule information should be passed.
     * @param operation - App installation operation.
     */
    public void installApp(String url, String schedule, Operation operation, String packageName)
            throws AndroidAgentException {
        if (schedule != null && !schedule.trim().isEmpty() && !schedule.equals("undefined")
                && !schedule.equals("false")) {
            try {
                AlarmUtils.setOneTimeAlarm(context, schedule, Constants.Operation.INSTALL_APPLICATION,
                        operation, url, packageName);
            } catch (ParseException e) {
                String message = "Scheduling failed due to " + e.getMessage();
                Log.e(TAG, message, e);
                throw new AndroidAgentException(message, e);
            }
            return; //Will call installApp method again upon alarm.
        }

        int operationId = 0;
        String operationCode = Constants.Operation.INSTALL_APPLICATION;

        if (operation != null) {
            // Get ongoing app installation operation details. These preferences are cleared during
            // reply payload creations which followed by application installation complete or error.
            operationId = Preference.getInt(context, Constants.PreferenceFlag.APP_INSTALL_OPERATION_ID);
            operationCode = Preference.getString(context, Constants.PreferenceFlag.APP_INSTALL_CODE);

            if (operationId == operation.getId()) {
                Log.w(TAG, "Ignoring received operation " + operationId +
                        " as it has the same operation ID with ongoing operation.");
                return; //No point of putting same operation again to the pending queue. Hence ignoring.
            }

            //Check if there any ongoing operations in the state machine.
            if (operationId != 0 && operationCode != null) {
                AppInstallRequest appInstallRequest = new AppInstallRequest();
                appInstallRequest.setApplicationOperationId(operation.getId());
                appInstallRequest.setApplicationOperationCode(operation.getCode());
                appInstallRequest.setAppUrl(url);
                appInstallRequest.setPackageName(packageName);
                //Add installation operation to pending queue
                AppManagementRequestUtil.addPendingInstall(context, appInstallRequest);
                if (Constants.DEBUG_MODE_ENABLED) {
                    Log.d(TAG, "Queued operation Id " + appInstallRequest.getApplicationOperationId());
                    Log.d(TAG, "Added request to pending queue as there is another installation ongoing.");
                }
                return; //Will call installApp method again once current installation completed.
            }
            operationId = operation.getId();
            operationCode = operation.getCode();
        }
        if (packageName != null) {
            Preference.putString(context, Constants.PreferenceFlag.CURRENT_INSTALLING_APP, packageName);
            if (Constants.AGENT_PACKAGE.equals(packageName)) {
                Preference.putInt(context, Constants.PreferenceFlag.IS_AGENT_UPGRADING, BuildConfig
                        .VERSION_CODE);
            }
        } else {
            Preference.removePreference(context, Constants.PreferenceFlag.CURRENT_INSTALLING_APP);
        }
        setupAppDownload(url, operationId, operationCode);
    }

    /**
     * Cancels ongoing download if there any.
     */
    public void cancelOngoingDownload() {
        final DownloadManager downloadManager = (DownloadManager) context
                .getSystemService(Context.DOWNLOAD_SERVICE);
        if (downloadManager != null && downloadReference != -1) {
            downloadManager.remove(downloadReference);
            downloadReference = -1;
        } else if (volleyDownloadRequest != null) {
            volleyDownloadRequest.cancel();
            volleyDownloadRequest = null;
        }
    }

    /**
     * Start app download for install on device.
     *
     * @param url           - APK Url should be passed in as a String.
     * @param operationId   - Id of the operation.
     * @param operationCode - Requested operation code.
     */
    private void setupAppDownload(String url, int operationId, String operationCode) {
        Preference.putInt(context, Constants.PreferenceFlag.APP_INSTALL_OPERATION_ID, operationId);
        Preference.putString(context, Constants.PreferenceFlag.APP_INSTALL_CODE, operationCode);

        if (url.contains("localhost")) {
            url = url.replace("localhost", Preference.getString(context, Constants.PreferenceFlag.IP));
        }

        String appUrl;
        int serverVersion = Preference.getInt(context, Constants.SERVER_VERSION);
        if (serverVersion < Constants.ServerVersion.IOTS_380
                && url.contains(Constants.APP_DOWNLOAD_ENDPOINT) && Constants.APP_MANAGER_HOST != null) {
            url = url.substring(url.lastIndexOf("/"));
            appUrl = Constants.APP_MANAGER_HOST + Constants.APP_DOWNLOAD_ENDPOINT + url;
        } else {
            appUrl = url;
        }

        Preference.putLong(context, Constants.PreferenceFlag.DOWNLOAD_INITIATED_AT,
                Calendar.getInstance().getTimeInMillis());
        Preference.putString(context, Constants.PreferenceFlag.APP_INSTALL_STATUS, Constants.AppState.DOWNLOAD_STARTED);
        String fileName;
        if (Constants.OWNERSHIP_COSU
                .equals(Preference.getString(context, Constants.PreferenceFlag.SHARED_PREF_REG_TYPE))) {
            if (appUrl.lastIndexOf("/") > 0) {
                fileName = appUrl.substring(appUrl.lastIndexOf("/") + 1);
                Preference.putString(context, Constants.COSU_APP_FILE_NAME, fileName);
            } else {
                Log.e(TAG, "Unable to get file name from url: " + appUrl);
                return;
            }
        } else {
            fileName = operationId + Constants.APP_FILE_SUFFIX;
        }
        removeExistingFile(fileName);
        DownloadManager downloadManager = (DownloadManager) context.getSystemService(Context.DOWNLOAD_SERVICE);
        if (downloadManager != null) {
            if (Constants.DEBUG_MODE_ENABLED) {
                Log.d(TAG, "Using download manager to download the application");
            }
            IntentFilter filter = new IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE);
            context.registerReceiver(downloadReceiver, filter);
            downloadViaDownloadManager(appUrl, fileName);
        } else {
            if (Constants.DEBUG_MODE_ENABLED) {
                Log.d(TAG, "Using local downloader to download the application");
            }
            downloadApp(appUrl, fileName);
        }
    }

    /**
     * Removes an application from the device.
     *
     * @param packageName - Application package name should be passed in as a String.
     */
    public void uninstallApplication(String packageName, Operation operation, String schedule)
            throws AndroidAgentException {

        if (schedule != null && !schedule.trim().isEmpty() && !schedule.equals("undefined")) {
            try {
                AlarmUtils.setOneTimeAlarm(context, schedule,
                        Constants.Operation.UNINSTALL_APPLICATION, operation, null, packageName);
            } catch (ParseException e) {
                String message = "Scheduling failed due to " + e.getMessage();
                Log.e(TAG, message, e);
                throw new AndroidAgentException(message, e);
            }
            return; //Will call uninstallApplication method again upon alarm.
        }

        if (operation != null) {
            // Get ongoing app uninstallation operation details. These preferences are cleared during
            // reply payload creations which followed by application uninstallation complete or error.
            int operationId = Preference.getInt(context, Constants.PreferenceFlag.APP_UNINSTALL_OPERATION_ID);
            String operationCode = Preference.getString(context, Constants.PreferenceFlag.APP_UNINSTALL_CODE);

            if (operationId == operation.getId()) {
                Log.w(TAG, "Ignoring received operation " + operationId +
                        " as it has the same operation ID with ongoing operation.");
                return; //No point of putting same operation again to the pending queue. Hence ignoring.
            }

            //Check if there any ongoing operations in the state machine.
            if (operationId != 0 && operationCode != null) {
                AppUninstallRequest appUninstallRequest = new AppUninstallRequest();
                appUninstallRequest.setApplicationOperationId(operation.getId());
                appUninstallRequest.setApplicationOperationCode(operation.getCode());
                appUninstallRequest.setPackageName(packageName);
                //Add uninstallation operation to pending queue
                AppManagementRequestUtil.addPendingUninstall(context, appUninstallRequest);
                if (Constants.DEBUG_MODE_ENABLED) {
                    Log.d(TAG, "Queued operation Id " + appUninstallRequest.getApplicationOperationId());
                    Log.d(TAG, "Added request to pending queue as there is another uninstallation ongoing.");
                }
                return; //Will call uninstallApplication method again once current uninstallation completed.
            } else {
                operationId = operation.getId();
                operationCode = operation.getCode();
            }
            Preference.putInt(context, Constants.PreferenceFlag.APP_UNINSTALL_OPERATION_ID, operationId);
            Preference.putString(context,
                    Constants.PreferenceFlag.APP_UNINSTALL_CODE, operationCode);
            Preference.putLong(context, Constants.PreferenceFlag.UNINSTALLATION_INITIATED_AT,
                    Calendar.getInstance().getTimeInMillis());
        }

        if (!this.isPackageInstalled(packageName)) {
            String message = "Package '" + packageName + "' is not installed in the device or invalid package name";
            if (operation != null) {
                Preference.putInt(context, Constants.PreferenceFlag.APP_UNINSTALL_OPERATION_ID,
                        operation.getId());
                Preference.putString(context,
                        Constants.PreferenceFlag.APP_UNINSTALL_CODE,
                        operation.getCode());
                Preference.putString(context,
                        Constants.PreferenceFlag.APP_UNINSTALL_STATUS,
                        Constants.AppState.UNINSTALL_FAILED);
                Preference.putString(context,
                        Constants.PreferenceFlag.APP_UNINSTALL_FAILED_MESSAGE,
                        message);
            }
            throw new AndroidAgentException(message);
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP &&
                (policyManager.isDeviceOwnerApp(Constants.AGENT_PACKAGE) ||
                        CommonUtils.hasPermission(context, android.Manifest.permission.DELETE_PACKAGES))) {
            boolean disallowUninstall = Preference
                    .isValueInStringSet(context, Constants.PreferenceFlag.USER_RESTRICTIONS_LIST,
                            Constants.Operation.DISALLOW_UNINSTALL_APPS);
            boolean disallowInstall = Preference
                    .isValueInStringSet(context, Constants.PreferenceFlag.USER_RESTRICTIONS_LIST,
                            Constants.Operation.DISALLOW_INSTALL_APPS);
            boolean disallowUnknownInstall = Preference
                    .isValueInStringSet(context, Constants.PreferenceFlag.USER_RESTRICTIONS_LIST,
                            Constants.Operation.DISALLOW_INSTALL_UNKNOWN_SOURCES);
            if (disallowUninstall) {
                Log.i(TAG, "Temporarily disabling all uninstall restrictions.");
                CommonUtils.getDevicePolicyManager(context).clearUserRestriction(CommonUtils
                        .getComponentName(context), CommonUtils.getPolicyKey(Constants
                        .Operation.DISALLOW_UNINSTALL_APPS));
            }
            if (disallowInstall) {
                Log.i(TAG, "Temporarily disabling all install restrictions.");
                CommonUtils.getDevicePolicyManager(context).clearUserRestriction(CommonUtils
                        .getComponentName(context), CommonUtils.getPolicyKey(Constants
                        .Operation.DISALLOW_INSTALL_APPS));
            }
            if (disallowUnknownInstall) {
                Log.i(TAG, "Temporarily disabling all unknown location install restrictions.");
                CommonUtils.getDevicePolicyManager(context).clearUserRestriction(CommonUtils
                        .getComponentName(context), CommonUtils.getPolicyKey(Constants
                        .Operation.DISALLOW_INSTALL_UNKNOWN_SOURCES));
            }
            if (CommonUtils.isAppRemoveBlocked(context, packageName)) {
                CommonUtils.setAppRemovableStatus(context, packageName, false);
            }
            silentlyUninstallApplication(packageName);
        } else if (Constants.SYSTEM_APP_ENABLED) {
            CommonUtils.callSystemApp(context, Constants.Operation.SILENT_UNINSTALL_APPLICATION, "", packageName);
        } else {
            int operationId = 0;
            if (operation != null) {
                Preference.putString(context, Constants.PreferenceFlag.APP_UNINSTALL_STATUS,
                        Constants.AppState.UNINSTALLED);
                Preference.putString(context, Constants.PreferenceFlag.APP_UNINSTALL_FAILED_MESSAGE,
                        null);
                operationId = operation.getId();
            }
            if (packageName != null &&
                    !packageName.contains(Constants.APPLICATION_PACKAGE_PREFIX)) {
                packageName = Constants.APPLICATION_PACKAGE_PREFIX + packageName;
            }
            Intent intent = new Intent(context, BackgroundActivity.class);
            intent.putExtra(Constants.APP_UNINSTALL_PACKAGE, packageName);
            intent.putExtra(Constants.OPERATION_ID, operationId);
            CommonUtils.displayNotification(context,
                    R.drawable.app_install_pending,
                    context.getResources().getString(R.string.title_app_uninstall_request),
                    context.getResources().getString(R.string.msg_app_uninstall_request),
                    intent,
                    Constants.APP_UNINSTALL_NOTIFICATION_TAG,
                    operationId);
        }
    }

    /**
     * Silently removes an application from the device (agent must be device owner).
     *
     * @param packageName - Application package name should be passed in as a String.
     */
    @RequiresApi(api = Build.VERSION_CODES.LOLLIPOP)
    public void silentlyUninstallApplication(String packageName) {
        PackageInstaller.SessionParams params = new PackageInstaller.SessionParams(
                PackageInstaller.SessionParams.MODE_FULL_INSTALL);
        params.setAppPackageName(packageName);
        int sessionId;
        try {
            sessionId = packageManager.getPackageInstaller().createSession(params);
            packageManager.getPackageInstaller().uninstall(packageName, createIntentSender(context,
                    Constants.APPLICATION_PACKAGE_UNINSTALL_RESULT_ACTION, sessionId, packageName));
        } catch (IOException e) {
            Log.e(TAG, "App uninstalling failed");
            Preference.putString(context, Constants.PreferenceFlag.APP_UNINSTALL_STATUS,
                    Constants.AppState.UNINSTALL_FAILED);
            Preference.putString(context, Constants.PreferenceFlag.APP_UNINSTALL_FAILED_MESSAGE, e.getMessage());
        }
    }

    /**
     * Creates a webclip on the device home screen.
     *
     * @param url   - URL should be passed in as a String.
     * @param title - Title(Web app title) should be passed in as a String.
     */
    public void manageWebAppBookmark(String url, String title, String operationType)
            throws AndroidAgentException {
        final Intent bookmarkIntent = new Intent();
        final Intent actionIntent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
        long urlHash = url.hashCode();
        long uniqueId = (urlHash << MAX_URL_HASH) | actionIntent.hashCode();

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            actionIntent.putExtra(Browser.EXTRA_APPLICATION_ID, Long.toString(uniqueId));
            actionIntent.setAction(Intent.ACTION_VIEW);
            bookmarkIntent.putExtra(Intent.EXTRA_SHORTCUT_INTENT, actionIntent);
            bookmarkIntent.putExtra(Intent.EXTRA_SHORTCUT_NAME, title);
            bookmarkIntent.putExtra(Intent.EXTRA_SHORTCUT_ICON_RESOURCE,
                    Intent.ShortcutIconResource.fromContext(context, R.drawable.ic_bookmark));
            if (operationType != null) {
                if (Constants.OPERATION_INSTALL.equalsIgnoreCase(operationType)) {
                    bookmarkIntent.setAction(Constants.APPLICATION_PACKAGE_LAUNCHER_INSTALL_ACTION);
                } else if (Constants.OPERATION_UNINSTALL.equalsIgnoreCase(operationType)) {
                    bookmarkIntent.setAction(Constants.APPLICATION_PACKAGE_LAUNCHER_UNINSTALL_ACTION);
                } else {
                    throw new AndroidAgentException("Cannot create webclip due" +
                            " to invalid operation type.");
                }
            } else {
                bookmarkIntent.
                        setAction(Constants.APPLICATION_PACKAGE_LAUNCHER_INSTALL_ACTION);
            }
            context.sendBroadcastAsUser(bookmarkIntent, android.os.Process.myUserHandle());
        } else {
            if (operationType != null) {
                if (Constants.OPERATION_INSTALL.equalsIgnoreCase(operationType)) {
                    ShortcutManager shortcutManager = context
                            .getSystemService(ShortcutManager.class);
                    if (shortcutManager.isRequestPinShortcutSupported()) {
                        ShortcutInfo shortcut = new ShortcutInfo.Builder(context, String.valueOf(uniqueId))
                                .setShortLabel(title)
                                .setLongLabel(title)
                                .setIcon(Icon.createWithResource(context, R.drawable.ic_bookmark))
                                .setIntent(new Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                .build();
                        shortcutManager.requestPinShortcut(shortcut, null);
                    }
                } else if (Constants.OPERATION_UNINSTALL.equalsIgnoreCase(operationType)) {
                    Log.e(TAG, "web clip uninstall is not supported in Android O and upwards");
                }
            }
        }
    }

    public List<ApplicationInfo> getInstalledApplications() {
        return packageManager.getInstalledApplications(PackageManager.GET_META_DATA);
    }

    public Operation getApplicationStatus(Operation operation, String status, String message) {
        String packageName = " " + Preference.getString(context, Constants.PreferenceFlag
                .CURRENT_INSTALLING_APP);
        switch (status) {
            case Constants.AppState.DOWNLOAD_STARTED:
                operation.setStatus(Constants.OPERATION_VALUE_PROGRESS);
                operation.setOperationResponse(Preference.getString(context,
                        Constants.PreferenceFlag.APP_DOWNLOAD_PROGRESS) + packageName);
                break;
            case Constants.AppState.DOWNLOAD_RETRY:
                operation.setStatus(Constants.OPERATION_VALUE_PROGRESS);
                operation.setOperationResponse(message + packageName);
                break;
            case Constants.AppState.DOWNLOAD_COMPLETED:
                operation.setStatus(Constants.OPERATION_VALUE_PROGRESS);
                operation.setOperationResponse("Application download completed" + packageName);
                break;
            case Constants.AppState.INSTALLED:
                operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
                operation.setOperationResponse("Application installation completed" + packageName);
                break;
            case Constants.AppState.UNINSTALLED:
                operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
                operation.setOperationResponse("Application uninstallation completed");
                break;
            default:
                operation.setStatus(Constants.OPERATION_VALUE_ERROR);
                operation.setOperationResponse(message);
        }
        return operation;
    }

    private void removeExistingFile(String fileName) {
        String directory = Environment.getExternalStorageDirectory().getPath() +
                Constants.APPLICATION_MGR_DOWNLOAD_LOCATION;
        File file = new File(directory);
        if (file.mkdirs()) {
            Log.i(TAG, "Created directory path for download apks");
        }
        File outputFile = new File(file, fileName);
        if (outputFile.exists()) {
            //noinspection ResultOfMethodCallIgnored
            outputFile.delete();
        }
    }

    /**
     * Initiate downloading via DownloadManager API.
     *
     * @param url     - File URL.
     * @param appName - Name of the application to be downloaded.
     */
    private void downloadViaDownloadManager(String url, @SuppressWarnings("SameParameterValue") String appName) {
        File downloadDirectory = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
        deleteHiddenFiles(downloadDirectory);
        final DownloadManager downloadManager = (DownloadManager) context.getSystemService(Context.DOWNLOAD_SERVICE);
        Uri downloadUri = Uri.parse(url);
        DownloadManager.Request request = new DownloadManager.Request(downloadUri);

        // Allow to download over metered network.
        request.setAllowedOverMetered(true);
        // Set whether this download may proceed over a roaming connection.
        request.setAllowedOverRoaming(true);
        // Set the title of this download, to be displayed in notifications (if enabled).
        request.setTitle(resources.getString(R.string.downloader_message_title));
        request.setVisibleInDownloadsUi(false);
        request.setNotificationVisibility(DownloadManager.Request.VISIBILITY_HIDDEN);
        // Set the local destination for the downloaded file to a path
        // within the application's external files directory
        request.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, appName);
        // Enqueue a new download and same the referenceId
        if (downloadManager != null) {
            downloadReference = downloadManager.enqueue(request);
            Preference.putLong(context, Constants.PreferenceFlag.DOWNLOAD_REFERENCE, downloadReference);
        } else {
            Log.e(TAG, "Download manager unavailable");
            return;
        }

        if (Constants.DEBUG_MODE_ENABLED) {
            Log.d(TAG, "Downloading app: " + appName);
            Log.d(TAG, "Downloading app from: " + url);
        }

        Preference.putString(context,
                Constants.PreferenceFlag.APP_DOWNLOAD_PROGRESS, "Application download started");

        new Thread(() -> {
            boolean downloading = true;
            while (downloading && downloadReference != -1) {
                DownloadManager.Query query = new DownloadManager.Query();
                query.setFilterById(downloadReference);
                Cursor cursor = downloadManager.query(query);
                if (cursor!= null && cursor.moveToFirst()) {
                    int bytesDownloaded = cursor.getInt(cursor.getColumnIndex(DownloadManager.
                            COLUMN_BYTES_DOWNLOADED_SO_FAR));
                    int bytesTotal = cursor.getInt(cursor.getColumnIndex(DownloadManager.COLUMN_TOTAL_SIZE_BYTES));
                    if (cursor.getInt(cursor.getColumnIndex(DownloadManager.COLUMN_STATUS)) == DownloadManager.
                            STATUS_SUCCESSFUL) {
                        downloading = false;
                    }
                    if (cursor.getInt(cursor.getColumnIndex(DownloadManager.COLUMN_STATUS)) == DownloadManager.
                            STATUS_FAILED) {
                        Preference.putString(context, Constants.PreferenceFlag.APP_INSTALL_STATUS,
                                Constants.AppState.DOWNLOAD_FAILED);
                        Preference.putString(context, Constants.PreferenceFlag.APP_INSTALL_FAILED_MESSAGE,
                                "App download failed due to a connection issue.");
                        downloadReference = -1;
                        return;
                    }
                    int downloadProgress = 0;
                    if (bytesTotal > 0) {
                        downloadProgress = (int) ((bytesDownloaded * 100L) / bytesTotal);
                    }
                    if (Constants.DEBUG_MODE_ENABLED) {
                        Log.d(TAG, "Downloaded: " + bytesDownloaded + " bytes");
                        Log.d(TAG, "Downloading progress: " + downloadProgress + " %");
                    }

                    Preference.putString(context,
                            Constants.PreferenceFlag.APP_DOWNLOAD_PROGRESS,
                            downloadProgress + "% downloaded");
                    cursor.close();
                    try {
                        Thread.sleep(1000);
                    } catch (InterruptedException e) {
                        Log.e(TAG, "Download manager monitoring interrupted.", e);
                    }
                } else if (cursor == null) {
                    Preference.putString(context, Constants.PreferenceFlag.APP_INSTALL_STATUS,
                                Constants.AppState.DOWNLOAD_FAILED);
                    Preference.putString(context, Constants.PreferenceFlag.APP_INSTALL_FAILED_MESSAGE,
                                "App download reference lost by download manager.");
                    downloadReference = -1;
                    return;
                } else {
                    Log.w(TAG, "Download reference no longer exists. " +
                            "This could be due to failed download or completed one.");
                    // Checking file is downloaded. If so proceed with the installation. Otherwise we can say FNF
                    verifyDownload(context);
                    return;
                }
            }
            Preference.putString(context,
                    Constants.PreferenceFlag.APP_DOWNLOAD_PROGRESS, "100% downloaded");
            if (Constants.AppState.DOWNLOAD_STARTED.equals(Preference.getString(
                    context, Constants.PreferenceFlag.APP_INSTALL_STATUS))) {
                Preference.putString(context, Constants.PreferenceFlag.APP_INSTALL_STATUS,
                        Constants.AppState.DOWNLOAD_COMPLETED);
            }
        }).start();
    }

    public static void deleteHiddenFiles(File directory) {
        if (directory.isDirectory()) {
            File[] files = directory.listFiles();
            if (files != null) {
                for (File file : files) {
                    if (file.isHidden()) {
                        Log.i(TAG,"Hidden files deleted in download directory");
                        file.delete();
                    }
                }
            }
        }
    }

    /**
     * Installs or updates an application to the device.
     *
     * @param url - APK Url should be passed in as a String.
     */
    private void downloadApp(final String url, final String fileName) {
        RequestQueue queue = null;
        try {
            queue = ServerUtilities.getCertifiedHttpClient(url);
        } catch (IDPTokenManagerException e) {
            Log.e(TAG, "Failed to retrieve HTTP client", e);
        }
        Preference.putString(context, Constants.PreferenceFlag.APP_DOWNLOAD_PROGRESS,
                "Application download started without using download manager");

        volleyDownloadRequest = new InputStreamVolleyRequest(Request.Method.GET, url,
                response -> {
                    if (response != null) {
                        FileOutputStream outStream = null;
                        InputStream inStream = null;
                        try {
                            String directory = Environment.getExternalStorageDirectory().getPath() +
                                    Constants.APPLICATION_MGR_DOWNLOAD_LOCATION;
                            File outputDirectory = new File(directory);
                            File outputFile = new File(outputDirectory, fileName);
                            outStream = new FileOutputStream(outputFile);
                            inStream = new ByteArrayInputStream(response);

                            byte[] buffer = new byte[BUFFER_SIZE];
                            int lengthFile;

                            while ((lengthFile = inStream.read(buffer)) != READ_FAILED) {
                                outStream.write(buffer, BUFFER_OFFSET, lengthFile);
                            }
                            String filePath = directory + fileName;
                            Preference.putString(context, Constants.PreferenceFlag.APP_INSTALL_STATUS,
                                    Constants.AppState.DOWNLOAD_COMPLETED);
                            triggerInstallation(Uri.fromFile(new File(filePath)));
                        } catch (IOException e) {
                            String error = "File download/save failure in App download.";
                            Log.e(TAG, error, e);
                            Preference.putString(context, Constants.PreferenceFlag.APP_INSTALL_STATUS,
                                    Constants.AppState.DOWNLOAD_FAILED);
                            Preference.putString(context, Constants.PreferenceFlag.APP_INSTALL_FAILED_MESSAGE, error);
                        } catch (IllegalArgumentException e) {
                            String error = "Error occurred while sending 'Get' request due to empty host name";
                            Log.e(TAG, error);
                            Preference.putString(context, Constants.PreferenceFlag.APP_INSTALL_STATUS,
                                    Constants.AppState.DOWNLOAD_FAILED);
                            Preference.putString(context, Constants.PreferenceFlag.APP_INSTALL_FAILED_MESSAGE, error);
                        } catch (AndroidAgentException e) {
                            Preference.putString(context, Constants.PreferenceFlag.APP_INSTALL_STATUS,
                                    Constants.AppState.INSTALL_FAILED);
                            Preference.putString(context, Constants.PreferenceFlag.APP_INSTALL_FAILED_MESSAGE,
                                    e.getMessage());
                        } finally {
                            StreamHandler.closeOutputStream(outStream, TAG);
                            StreamHandler.closeInputStream(inStream, TAG);
                        }
                    } else {
                        Preference.putString(context, Constants.PreferenceFlag.APP_INSTALL_STATUS,
                                Constants.AppState.DOWNLOAD_FAILED);
                        Preference.putString(context, Constants.PreferenceFlag.APP_INSTALL_FAILED_MESSAGE,
                                "File download failed.");
                    }
                    volleyDownloadRequest = null;
                },
                error -> {
                    Log.e(TAG, error.toString());
                    Preference.putString(context, Constants.PreferenceFlag.APP_INSTALL_STATUS,
                            Constants.AppState.DOWNLOAD_FAILED);
                    Preference.putString(context, Constants.PreferenceFlag.APP_INSTALL_FAILED_MESSAGE,
                            error.toString());
                    volleyDownloadRequest = null;
                }, null) {
            @Override
            public Map<String, String> getHeaders() {
                Map<String, String> headers = new HashMap<>();
                headers.put("Content-Type", "application/json");
                headers.put("Accept", "*/*");
                headers.put("User-Agent", "Mozilla/5.0 ( compatible ), Android");
                return headers;
            }

            @Override
            protected Response<byte[]> parseNetworkResponse(NetworkResponse response) {
                //Initialise local responseHeaders map with response headers received
                responseHeaders = response.headers;
                //Pass the response data here
                if (response.statusCode == 200) {
                    return Response.success(response.data, HttpHeaderParser.parseCacheHeaders(response));
                } else {
                    VolleyError error = new VolleyError("Invalid application file URL.");
                    return Response.error(error);
                }
            }
        };

        volleyDownloadRequest.setRetryPolicy(new DefaultRetryPolicy(10000, 5,
                DEFAULT_BACKOFF_MULT) {
            public void retry(VolleyError error) throws VolleyError {
                String message = "Download failed due to '" + error.toString() +
                        "'. Retrying to download again. Attempt: " + getCurrentRetryCount();
                Log.w(TAG, message);
                Preference.putString(context, Constants.PreferenceFlag.APP_INSTALL_STATUS,
                        Constants.AppState.DOWNLOAD_RETRY);
                Preference.putString(context, Constants.PreferenceFlag.APP_INSTALL_FAILED_MESSAGE, message);
                super.retry(error);
            }
        });

        if (queue != null) {
            queue.add(volleyDownloadRequest);
        } else {
            Log.e(TAG, "Volley queue unavailable");
            Preference.putString(context, Constants.PreferenceFlag.APP_INSTALL_STATUS,
                    Constants.AppState.DOWNLOAD_FAILED);
            Preference.putString(context, Constants.PreferenceFlag.APP_INSTALL_FAILED_MESSAGE,
                    "Unable to connect with downloading queue.");
        }
    }

    public void installAppFromAsset() {
        AssetManager assetManager = context.getAssets();
        InputStream in;
        OutputStream out;
        final String APK_FILE_NAME = "firewall.apk";
        try {
            in = assetManager.open(APK_FILE_NAME);

            String filePath;
            if (CommonUtils.hasPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE)) {
                filePath = Environment.getExternalStorageDirectory().getAbsolutePath();
            } else {
                filePath = context.getApplicationInfo().dataDir;
            }
            filePath += File.separator + APK_FILE_NAME;

            out = new FileOutputStream(filePath);
            byte[] buffer = new byte[1024];
            int read;
            while ((read = in.read(buffer)) != -1) {
                out.write(buffer, 0, read);
            }
            in.close();
            out.flush();
            out.close();

            Uri file = Uri.fromFile(new File(filePath));
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                preEnrollmentInstallation(file, Constants.FIREWALL.FIREWALL_PACKAGE);
            }
        } catch (IOException e) {
            Log.e(TAG, e.getMessage());
        }
    }

    @RequiresApi(api = Build.VERSION_CODES.LOLLIPOP)
    private void preEnrollmentInstallation(Uri fileUri, String packageName) {
        InputStream in;
        OutputStream out;
        try {
            File application = new File(fileUri.getPath());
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

            session.commit(createIntentSender(context, Constants.VPN_PACKAGE_INSTALL_RESULT_ACTION,
                    sessionId, packageName));
        } catch (IOException e) {
            Log.e(TAG, "Error when installing " + packageName + " due to " + e.getMessage());
        }
    }

}
