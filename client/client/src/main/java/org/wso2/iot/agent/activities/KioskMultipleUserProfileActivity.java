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
package org.wso2.iot.agent.activities;

import android.app.Activity;
import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.text.TextUtils;
import android.util.Log;
import android.view.View;
import android.view.WindowManager;
import android.widget.AdapterView;
import android.widget.Button;
import android.widget.GridView;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.RequiresApi;

import org.json.JSONException;
import org.json.JSONObject;
import org.wso2.iot.agent.AndroidAgentException;
import org.wso2.iot.agent.R;
import org.wso2.iot.agent.adapters.AppDrawerAdapter;
import org.wso2.iot.agent.api.ApplicationManager;
import org.wso2.iot.agent.beans.BrowserProperties;
import org.wso2.iot.agent.beans.KioskProfile;
import org.wso2.iot.agent.services.AgentDeviceAdminReceiver;
import org.wso2.iot.agent.utils.CommonUtils;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;

import java.io.File;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;

/**
 * Activity is started once kiosk multi user authentication is successful
 */
public class KioskMultipleUserProfileActivity extends Activity {

    private final String TAG = KioskMultipleUserProfileActivity.class.getSimpleName();
    private Context context;
    private DevicePolicyManager devicePolicyManager;
    private ComponentName adminComponent;
    private GridView gridViewKioskMultipleUserProfile;
    private AppDrawerAdapter appDrawerAdapter;
    private TextView textViewKioskMultipleUserNoApps;
    private ProgressBar kioskMultiUserProgressBar;
    private KioskProfile kioskProfile;
    private ArrayList<String> visibleAppList;
    private Set<String> appSet;
    private Set<String> appUrlSet;
    private Set<String> defaultAppSet;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_kiosk_multiple_user_profile);
        context = this;
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        Intent intent = getIntent();
        visibleAppList = intent.getStringArrayListExtra(
                Constants.COSUProfilePolicy.KIOSK_VISIBLE_APP_LIST);
        kioskProfile = (KioskProfile) intent.getSerializableExtra(
                Constants.COSUProfilePolicy.KIOSK_PROFILE);
        devicePolicyManager = (DevicePolicyManager) context.getSystemService(
                Context.DEVICE_POLICY_SERVICE);
        adminComponent = new ComponentName(context, AgentDeviceAdminReceiver.class);
        gridViewKioskMultipleUserProfile = findViewById(R.id.gridViewKioskMultipleUserProfile);
        textViewKioskMultipleUserNoApps = findViewById(R.id.textViewKioskMultipleUserNoApps);
        kioskMultiUserProgressBar = findViewById(R.id.kioskMultiUserProgressBar);
        Button btnKioskMultiUserSignOut = findViewById(R.id.btnKioskMultiUserSignOut);
        btnKioskMultiUserSignOut.setOnClickListener(onClickSignOut);
        appDrawerAdapter = new AppDrawerAdapter(context);
        gridViewKioskMultipleUserProfile.setAdapter(appDrawerAdapter);
        gridViewKioskMultipleUserProfile.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            public void onItemClick(AdapterView<?> parent, View v, int position, long id) {
                launchKioskApp((String) appDrawerAdapter.getItem(position));
            }
        });
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            startLockTask();
        }
        provisionApps();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            setLockTaskPackages(appSet);
        }
        displayKioskUserApps();
    }

    private void provisionApps() {
        kioskMultiUserProgressBar.setVisibility(View.VISIBLE);
        if (visibleAppList != null && !visibleAppList.isEmpty()) {
            appSet = new HashSet<>();
            appUrlSet = new HashSet<>();
            defaultAppSet = new HashSet<>();
            for (String app : visibleAppList) {
                if (CommonUtils.isValidJson(app)) {
                    appSet.add(app);
                } else {
                    int separatorIndex = app.lastIndexOf(Constants.COLON);
                    if (separatorIndex == -1) {
                        if (CommonUtils.isAppInstalled(context, app)) {
                            appSet.add(app);
                            defaultAppSet.add(app);
                        }
                    } else {
                        String packageName = app.substring(0, separatorIndex);
                        if (CommonUtils.isAppInstalled(context, packageName)) {
                            appSet.add(packageName);
                            appUrlSet.add(app.substring(separatorIndex + 1));
                        }
                    }
                }
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            reInstallApps();
        }
    }

    private final View.OnClickListener onClickSignOut = new View.OnClickListener() {
        @Override
        public void onClick(View v) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                reInstallApps();
                setLockTaskPackages(Preference.getStringSet(context, Constants.KIOSK_ITEMS));
            }
            Preference.putString(context, Constants.ACCESS_TOKEN, Preference.getString(context,
                    Constants.PreferenceCOSUProfile.KIOSK_PRIMARY_USER_ACCESS_TOKEN));
            Preference.putString(context, Constants.REFRESH_TOKEN, Preference.getString(context,
                    Constants.PreferenceCOSUProfile.KIOSK_PRIMARY_USER_REFRESH_TOKEN));
            Preference.putLong(context, Constants.EXPIRE_TIME, Preference.getLong(context,
                    Constants.PreferenceCOSUProfile.KIOSK_PRIMARY_USER_EXPIRE_TIME));
            finish();
            Intent intent = new Intent(context, KioskActivity.class);
            startActivity(intent);
        }
    };

    private void refreshAppDrawer() {
        kioskMultiUserProgressBar.setVisibility(View.GONE);
        if (visibleAppList == null || visibleAppList.isEmpty()) {
            textViewKioskMultipleUserNoApps.setVisibility(View.VISIBLE);
        } else {
            Set<String> visibleAppSet = new HashSet<>(appSet);
            if (visibleAppSet.isEmpty()) {
                textViewKioskMultipleUserNoApps.setText(getResources().
                        getString(R.string.error_kiosk_multi_user_apps_not_installed));
                textViewKioskMultipleUserNoApps.setVisibility(View.VISIBLE);
            } else {
                visibleAppSet.remove(Constants.AGENT_PACKAGE);
                appDrawerAdapter.setAppList(visibleAppSet);
                appDrawerAdapter.notifyDataSetChanged();
                gridViewKioskMultipleUserProfile.setVisibility(View.VISIBLE);
            }
        }
    }

    @RequiresApi(api = Build.VERSION_CODES.LOLLIPOP)
    private void setLockTaskPackages(Set<String> lockTaskPackages) {
        if (lockTaskPackages != null && !lockTaskPackages.isEmpty()) {
            lockTaskPackages.add(Constants.AGENT_PACKAGE);
            devicePolicyManager.setLockTaskPackages(adminComponent,
                    lockTaskPackages.toArray(new String[0]));
        }
    }

    @RequiresApi(api = Build.VERSION_CODES.LOLLIPOP)
    private void reInstallApps() {
        ApplicationManager applicationManager = new ApplicationManager(context);
        Set<String> appsToUninstall = new HashSet<>(appSet);
        if (!appsToUninstall.isEmpty()) {
            appsToUninstall.remove(Constants.AGENT_PACKAGE);
            appsToUninstall.removeAll(defaultAppSet);
            for (String packageName : appsToUninstall) {
                if (CommonUtils.isAppInstalled(context, packageName)) {
                    applicationManager.silentlyUninstallApplication(packageName);
                }
            }
        }
        if (appUrlSet != null && !appUrlSet.isEmpty()) {
            for (String appUrl : appUrlSet) {
                try {
                    String apkFilePath = Environment.getExternalStorageDirectory().getPath() +
                            Constants.APPLICATION_MGR_DOWNLOAD_LOCATION + appUrl;
                    File apkFile = new File(apkFilePath);
                    if (!apkFile.exists()) {
                        apkFilePath = Environment.getExternalStoragePublicDirectory(Environment.
                                DIRECTORY_DOWNLOADS).getPath() + File.separator + appUrl;
                        apkFile = new File(apkFilePath);
                    }
                    applicationManager.triggerInstallation(Uri.fromFile(apkFile));
                } catch (AndroidAgentException e) {
                    Log.e(TAG, "Error while installing application " +
                            "in Kiosk Multi User Mode.");
                }
            }
        }
    }

    private void launchKioskApp(String packageName) {
        String appUrl = null;
        if (!TextUtils.isEmpty(packageName)) {
            try {
                JSONObject webClipData = new JSONObject(packageName);
                appUrl = webClipData.getString(Constants.COSUProfilePolicy.IDENTITY);
            } catch (JSONException e) {
                Log.i(TAG, "Package: " + packageName + " is not a web clip");
            }
            if (appUrl != null) {
                BrowserProperties browserProperties = null;
                if (kioskProfile != null) {
                    browserProperties = kioskProfile.getEffectiveBrowserProperties(appUrl);
                }
                if (browserProperties == null) {
                    browserProperties = BrowserProperties.getDefaultBrowserProperties();
                }
                if ((browserProperties.isLockedToBrowser())) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                        stopLockTask();
                    }
                    finish();
                }
                browserProperties.setPrimaryURL(appUrl);
                Intent intent = new Intent(this, SecureBrowserActivity.class);
                intent.putExtra(Constants.KIOSK.KIOSK_BROWSER_DATA, browserProperties);
                startActivity(intent);
            } else {
                Intent launchIntent = getApplicationContext().getPackageManager()
                        .getLaunchIntentForPackage(packageName);
                if (launchIntent != null) {
                    launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    getApplicationContext().startActivity(launchIntent);
                } else {
                    Log.e(TAG, "Launch intent is null");
                }
            }
        }
    }

    private void displayKioskUserApps() {
        Thread thread = new Thread() {
            @Override
            public void run() {
                try {
                    while (!isInterrupted()) {
                        Thread.sleep(15000);
                        runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                refreshAppDrawer();
                            }
                        });
                    }
                } catch (InterruptedException e) {
                    Log.e(TAG, "Thread is interrupted");
                }
            }
        };
        thread.start();
    }

    @Override
    public void onBackPressed() {

    }

}
