/*
 *  Copyright (c) 2019 Entgra (pvt) Ltd. (http://entgra.io) All Rights Reserved.
 *
 *  Entgra (pvt) Ltd. licenses this file to you under the Apache License,
 *  Version 2.0 (the "License"); you may not use this file except
 *  in compliance with the License.
 *  You may obtain a copy of the License at
 *
 *        http://www.apache.org/licenses/LICENSE-2.0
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
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.support.v4.content.FileProvider;
import android.util.Log;

import org.wso2.iot.agent.R;
import org.wso2.iot.agent.utils.CommonUtils;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;

import java.io.File;

public class BackgroundActivity extends Activity {

    private static final String TAG = BackgroundActivity.class.getSimpleName();

    private int operationId;
    private String appUri;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        operationId = getIntent().getIntExtra(Constants.OPERATION_ID, 0);

        if (getIntent().hasExtra(Constants.APP_INSTALL_PUBLIC_PACKAGE)) {
            installFromGooglePlay(getIntent().getStringExtra(Constants.APP_INSTALL_PUBLIC_PACKAGE));
        } else if (getIntent().hasExtra(Constants.APP_INSTALL_URI)) {
            appUri = getIntent().getStringExtra(Constants.APP_INSTALL_URI);
            installEnterpriseApp();
        } else if (getIntent().hasExtra(Constants.APP_UNINSTALL_PACKAGE)) {
            Uri packageURI = Uri.parse(getIntent().getStringExtra(Constants.APP_UNINSTALL_PACKAGE));
            Intent uninstallIntent = new Intent(Intent.ACTION_DELETE, packageURI);
            uninstallIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(uninstallIntent);
            finish();
        }
    }

    private void installEnterpriseApp() {
        Uri apkURI;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            apkURI = FileProvider.getUriForFile(this,
                    Constants.AGENT_PACKAGE + ".provider", new File(appUri));
        } else {
            apkURI = Uri.parse("file://" + appUri);
        }
        Intent installIntent = new Intent(Intent.ACTION_INSTALL_PACKAGE);
        installIntent.setDataAndType(apkURI, Constants.APPLICATION_MGR_MIME);
        installIntent.putExtra(Intent.EXTRA_NOT_UNKNOWN_SOURCE, true);
        installIntent.putExtra(Intent.EXTRA_RETURN_RESULT, true);
        installIntent.setFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        startActivityForResult(installIntent, operationId);
    }

    private void installFromGooglePlay(String packageName) {
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            intent.setData(Uri.parse(Constants.GOOGLE_PLAY_APP_URI + packageName));
            startActivity(intent);
            if (Constants.DEBUG_MODE_ENABLED) {
                Log.d(TAG, "triggerGooglePlayApp called app store.");
            }
            Preference.putString(this, Constants.PreferenceFlag.APP_INSTALL_STATUS,
                    Constants.AppState.INSTALLED);
        } catch (ActivityNotFoundException e) {
            String error = "App store is not installed. Cannot install the app";
            // Handling the exception when the market place is missing in the device
            Log.e(TAG, error, e);
            Preference.putString(this, Constants.PreferenceFlag.APP_INSTALL_STATUS,
                    Constants.AppState.DOWNLOAD_FAILED);
            Preference.putString(this, Constants.PreferenceFlag.APP_INSTALL_FAILED_MESSAGE, error);
        }
        finish();
    }

    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        if (requestCode == operationId) {
            if (resultCode == RESULT_OK) {
                Log.i(TAG, "Package Installation Success");
                Preference.putString(this, Constants.PreferenceFlag.APP_INSTALL_STATUS,
                        Constants.AppState.INSTALLED);
            } else if (resultCode == RESULT_FIRST_USER) {
                String message = "Package Installation Cancelled by USER";
                Log.w(TAG, message);
                Preference.putString(this, Constants.PreferenceFlag.APP_INSTALL_STATUS,
                        Constants.AppState.INSTALL_FAILED);
                Preference.putString(this, Constants.PreferenceFlag.APP_INSTALL_FAILED_MESSAGE, message);
            } else {
                String message = "Error in Package Installation";
                Log.e(TAG, message);
                Preference.putString(this, Constants.PreferenceFlag.APP_INSTALL_STATUS,
                        Constants.AppState.INSTALL_FAILED);
                Preference.putString(this, Constants.PreferenceFlag.APP_INSTALL_FAILED_MESSAGE, message);
            }
            if (Preference.getBoolean(this,
                    Constants.PreferenceFlag.DISALLOW_UNKNOWN_SOURCES)) {
                CommonUtils.allowUnknownSourcesForProfile(this, false);
            }
            File outputFile = new File(appUri);
            if (outputFile.exists()) {
                //noinspection ResultOfMethodCallIgnored
                outputFile.delete();
            }
            finish();
        }
    }
}
