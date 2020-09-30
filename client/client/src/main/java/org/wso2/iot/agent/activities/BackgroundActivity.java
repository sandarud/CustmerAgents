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
import android.app.admin.DevicePolicyManager;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.location.LocationManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.security.KeyChain;
import android.util.Base64;
import android.util.Log;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.FileProvider;

import org.wso2.iot.agent.AndroidAgentException;
import org.wso2.iot.agent.beans.CertList;
import org.wso2.iot.agent.beans.GeofenceData;
import org.wso2.iot.agent.beans.GeofenceList;
import org.wso2.iot.agent.beans.SSLCertificate;
import org.wso2.iot.agent.services.AgentDeviceAdminReceiver;
import org.wso2.iot.agent.services.geofencing.GeofenceRequestManager;
import org.wso2.iot.agent.utils.CommonUtils;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;

import java.io.File;
import java.io.Serializable;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class BackgroundActivity extends Activity {

    private static final String TAG = BackgroundActivity.class.getSimpleName();

    private int operationId;
    private String appUri;
    private List<SSLCertificate> certList;
    private int certListNextItemIndex = 0;
    private boolean isCertInstallOperation;
    private boolean isUnlockRequest;
    private String packageName = "";
    private byte[] token;
    private List<GeofenceData> fenceList;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        operationId = getIntent().getIntExtra(Constants.OPERATION_ID, 0);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            if (Constants.OWNERSHIP_COSU
                    .equals(Preference.getString(this, Constants.PreferenceFlag.SHARED_PREF_REG_TYPE))) {
                //Set lock task mode enabled before toggle it
                Preference.putBoolean(this, Constants.PreferenceCOSUProfile.LOCK_TASK_REMOVED, false);
                Intent intent = new Intent(Constants.PreferenceCOSUProfile.LOCK_TASK_MODE_CHANGE);
                sendBroadcast(intent);
            }
        }
        if (getIntent().hasExtra(Constants.APP_INSTALL_PUBLIC_PACKAGE)) {
            installFromGooglePlay(getIntent().getStringExtra(Constants.APP_INSTALL_PUBLIC_PACKAGE));
        } else if (getIntent().hasExtra(Constants.APP_INSTALL_URI)) {
            appUri = getIntent().getStringExtra(Constants.APP_INSTALL_URI);
            installEnterpriseApp();
        } else if (getIntent().hasExtra(Intent.EXTRA_INTENT)) {
            packageName = getIntent().getStringExtra(Constants.EXTRA_PACKAGE_NAME);
            Intent userActionIntent = getIntent().getParcelableExtra(Intent.EXTRA_INTENT);
            userActionIntent.putExtra(Intent.EXTRA_RETURN_RESULT, true);
            startActivityForResult(userActionIntent, operationId);
        } else if (getIntent().hasExtra(Constants.APP_UNINSTALL_PACKAGE)) {
            Uri packageURI = Uri.parse(getIntent().getStringExtra(Constants.APP_UNINSTALL_PACKAGE));
            Intent uninstallIntent = new Intent(Intent.ACTION_DELETE, packageURI);
            uninstallIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            uninstallIntent.putExtra(Intent.EXTRA_RETURN_RESULT, true);
            startActivityForResult(uninstallIntent, operationId);
        } else if (getIntent().hasExtra(Constants.Operation.CERT_LIST)) {
            this.isCertInstallOperation = true;
            Serializable serializableExtra = getIntent().getSerializableExtra(Constants.Operation.CERT_LIST);
            if (serializableExtra instanceof CertList) {
                certList = ((CertList) serializableExtra).getCertList();
                if (!certList.isEmpty()) {
                    try {
                        installCertFromList();
                    } catch (AndroidAgentException e) {
                        Log.e(TAG, e.getMessage(), e);
                    }
                } else {
                    finish();
                }
            }
        } else if (getIntent().hasExtra(Constants.GeoFence.GEOFENCE_LIST)) {
            Serializable serializableExtra = getIntent().getSerializableExtra(Constants.GeoFence.GEOFENCE_LIST);
            if (serializableExtra instanceof GeofenceList) {
                GeofenceList geoFenceWrapper = (GeofenceList) serializableExtra;
                fenceList = geoFenceWrapper.getFenceList();
                if (!fenceList.isEmpty()) {
                    LocationManager locationManager =
                            (LocationManager) this.getSystemService(Context.LOCATION_SERVICE);
                    if (!locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                        enableLocationServices(geoFenceWrapper);
                    } else {
                        createGeoFence();
                        this.finish();
                    }
                } else {
                    finish();
                }
            }
        } else if (getIntent().hasExtra(Constants.CONFIRM_INTENT)) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                DevicePolicyManager dpm =
                        (DevicePolicyManager) getSystemService(Context.DEVICE_POLICY_SERVICE);
                ComponentName admin = AgentDeviceAdminReceiver.getComponentName(this);
                try {
                    token = SecureRandom.getInstance("SHA1PRNG").generateSeed(32);
                    boolean isTokenRegistered = dpm.setResetPasswordToken(admin, token);
                    if (isTokenRegistered) {
                        Intent promptPwdIntent = getIntent()
                                .getParcelableExtra(Constants.CONFIRM_INTENT);
                        if (promptPwdIntent != null) {
                            isUnlockRequest = true;
                            Log.i(TAG, "Device is password protected and prompting " +
                                       "password for token activation");
                            startActivityForResult(promptPwdIntent, 0);
                        } else {
                            Log.i(TAG, "Device is not password protected, token " +
                                       "activated successfully!");
                            String tokenString = Base64.encodeToString(token, Base64.DEFAULT);
                            Preference.putString(this, Constants.LOCK_TOKEN, tokenString);
                            finish();
                        }
                    }
                } catch (NoSuchAlgorithmException e) {
                    String msg = "Error while generating secured token";
                    Log.e(TAG, msg, e);
                }
            }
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
            if (Constants.APPLICATION_PACKAGE_UNINSTALL_RESULT_ACTION
                    .equals(getIntent().getStringExtra(Constants.EXTRA_ACTION))) {
                if (resultCode == 0) {
                    Log.i(TAG, "Package Uninstalling Success");
                    Preference.putString(this, Constants.PreferenceFlag.APP_UNINSTALL_STATUS,
                            Constants.AppState.UNINSTALLED);
                } else {
                    String message = "Error in Package Uninstalling";
                    Log.e(TAG, message);
                    Preference.putString(this, Constants.PreferenceFlag.APP_UNINSTALL_STATUS,
                            Constants.AppState.UNINSTALL_FAILED);
                    Preference.putString(this, Constants.PreferenceFlag.APP_UNINSTALL_FAILED_MESSAGE, message);
                    updateAppDrawer(packageName);
                }
            } else if (Constants.APPLICATION_PACKAGE_INSTALL_RESULT_ACTION
                    .equals(getIntent().getStringExtra(Constants.EXTRA_ACTION))) {
                CommonUtils.addRestrictionWithPreference(BackgroundActivity.this, Constants.PreferenceFlag.USER_RESTRICTIONS_LIST,
                        Constants.Operation.DISALLOW_INSTALL_APPS);
                if (resultCode == 0) {
                    Log.i(TAG, "Package Installation Success");
                    Preference.putString(this, Constants.PreferenceFlag.APP_INSTALL_STATUS,
                            Constants.AppState.INSTALLED);
                } else {
                    String message = "Error in Package Installation";
                    Log.e(TAG, message);
                    Preference.putString(this, Constants.PreferenceFlag.APP_INSTALL_STATUS,
                            Constants.AppState.INSTALL_FAILED);
                    Preference.putString(this, Constants.PreferenceFlag.APP_INSTALL_FAILED_MESSAGE, message);
                    updateAppDrawer(packageName);
                }
            } else if (getIntent().hasExtra(Constants.APP_UNINSTALL_PACKAGE)) {
                if (resultCode == RESULT_OK) {
                    Log.i(TAG, "Package Uninstalling Success");
                    Preference.putString(this, Constants.PreferenceFlag.APP_UNINSTALL_STATUS,
                            Constants.AppState.UNINSTALLED);
                } else if (resultCode == RESULT_FIRST_USER || resultCode == RESULT_CANCELED) {
                    String message = "Package Uninstalling Cancelled by User";
                    Log.w(TAG, message);
                    Preference.putString(this, Constants.PreferenceFlag.APP_UNINSTALL_STATUS,
                            Constants.AppState.UNINSTALL_FAILED);
                    Preference.putString(this, Constants.PreferenceFlag.APP_UNINSTALL_FAILED_MESSAGE, message);
                } else {
                    String message = "Error in Package Uninstalling";
                    Log.e(TAG, message);
                    Preference.putString(this, Constants.PreferenceFlag.APP_UNINSTALL_STATUS,
                            Constants.AppState.UNINSTALL_FAILED);
                    Preference.putString(this, Constants.PreferenceFlag.APP_UNINSTALL_FAILED_MESSAGE, message);
                }
            } else {
                if (resultCode == RESULT_OK) {
                    Log.i(TAG, "Package Installation Success");
                    Preference.putString(this, Constants.PreferenceFlag.APP_INSTALL_STATUS,
                            Constants.AppState.INSTALLED);
                } else if (resultCode == RESULT_FIRST_USER || resultCode == RESULT_CANCELED) {
                    String message = "Package Installation Cancelled by User";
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
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP && Preference.getBoolean(this,
                        Constants.PreferenceFlag.DISALLOW_UNKNOWN_SOURCES)) {
                    CommonUtils.allowUnknownSourcesForProfile(this, false);
                }
                if (appUri != null) {
                    File outputFile = new File(appUri);
                    if (outputFile.exists()) {
                        //noinspection ResultOfMethodCallIgnored
                        outputFile.delete();
                    }
                }
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                if (Constants.OWNERSHIP_COSU
                        .equals(Preference.getString(this, Constants.PreferenceFlag.SHARED_PREF_REG_TYPE))) {
                    //Set lock task mode disabled before toggle it
                    Preference.putBoolean(this, Constants.PreferenceCOSUProfile.LOCK_TASK_REMOVED, true);
                    Intent intent = new Intent(Constants.PreferenceCOSUProfile.LOCK_TASK_MODE_CHANGE);
                    sendBroadcast(intent);
                }
            }
            finish();
        }

        if (this.isUnlockRequest) {
            if (resultCode == AppCompatActivity.RESULT_OK) {
                String tokenStr = Base64.encodeToString(this.token, Base64.DEFAULT);
                Preference.putString(this, Constants.LOCK_TOKEN, tokenStr);
                token = null;
                this.isUnlockRequest = false;
                Log.i(TAG, "Token activated");
                finish();
            }
        }

        if (this.isCertInstallOperation) {
            if (resultCode == RESULT_OK) {
                Log.i(TAG, "Certificate Installation Success");
                if (certList.size() > certListNextItemIndex) {
                    try {
                        installCertFromList();
                    } catch (AndroidAgentException e) {
                        Log.e(TAG, e.getMessage(), e);
                    }
                } else {
                    this.isCertInstallOperation = false;
                    finish();
                }
            } else {
                Log.e(TAG, "Certificate Installation Failed");
                finish();
            }
        }
    }

    private void updateAppDrawer(String packageName) {
        if (Constants.OWNERSHIP_COSU
                .equals(Preference.getString(this, Constants.PreferenceFlag.SHARED_PREF_REG_TYPE))) {
            Set<String> updatedItems = new HashSet<>(Collections.singletonList(Constants.AGENT_PACKAGE));
            Set<String> existingItems = Preference.getStringSet(this, Constants.KIOSK_ITEMS);
            if (existingItems == null) {
                existingItems = new HashSet<>();
            }
            if (Constants.APPLICATION_PACKAGE_INSTALL_RESULT_ACTION
                    .equals(getIntent().getStringExtra(Constants.EXTRA_ACTION))) {
                existingItems.remove(packageName);
            } else if (Constants.APPLICATION_PACKAGE_UNINSTALL_RESULT_ACTION
                    .equals(getIntent().getStringExtra(Constants.EXTRA_ACTION))) {
                existingItems.add(packageName);
            }
            updatedItems.addAll(existingItems);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                DevicePolicyManager devicePolicyManager =
                        (DevicePolicyManager) getSystemService(Context.DEVICE_POLICY_SERVICE);
                ComponentName cdmDeviceAdmin = new ComponentName(this, AgentDeviceAdminReceiver.class);
                devicePolicyManager.setLockTaskPackages(cdmDeviceAdmin, updatedItems.toArray(new String[0]));
            }
            updatedItems.remove(Constants.AGENT_PACKAGE);
            Preference.putStringSet(this, Constants.KIOSK_ITEMS, updatedItems);
        }
    }

    private void installCertFromList() throws AndroidAgentException {
        SSLCertificate sslCertificate = certList.get(certListNextItemIndex++);
        if (sslCertificate != null && sslCertificate.getCertContent() != null) {
            byte[] certBuffer = sslCertificate.getCertContent().getBytes();
            Intent installIntent = KeyChain.createInstallIntent();
            installIntent.putExtra(KeyChain.EXTRA_CERTIFICATE, certBuffer);
            String certName;
            if (sslCertificate.getCertName() == null
                    || sslCertificate.getCertName().equals(Constants.EMPTY_STRING)) {
                certName = Constants.Operation.DEFAULT_CERT_NAME;
            } else {
                certName = sslCertificate.getCertName();
            }
            installIntent.putExtra(KeyChain.EXTRA_NAME, certName);
            startActivityForResult(installIntent, 0);
        } else {
            Log.w(TAG, "Cert or cert content not found");
            throw new AndroidAgentException("Cert or cert content not found");
        }
    }

    private void enableLocationServices(GeofenceList geoFenceWrapper) {
        Intent intent = new Intent(getApplicationContext(), LocationRequestActivity.class);
        intent.putExtra(Constants.GeoFence.GEOFENCE_LIST, geoFenceWrapper);
        startActivityForResult(intent, Constants.GEOFENCE_OPERATION);//TODO handle
    }

    private void createGeoFence() {
        GeofenceRequestManager geofenceRequestManager =
                new GeofenceRequestManager(getApplicationContext());
        geofenceRequestManager.createGeoFences(fenceList);
    }

}
