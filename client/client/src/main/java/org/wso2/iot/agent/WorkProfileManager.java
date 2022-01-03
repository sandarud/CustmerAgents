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
package org.wso2.iot.agent;

import android.app.Activity;
import android.app.admin.DevicePolicyManager;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.os.PersistableBundle;
import android.util.Log;
import android.widget.Toast;

import androidx.annotation.RequiresApi;

import org.wso2.iot.agent.api.ApplicationManager;
import org.wso2.iot.agent.utils.CommonUtils;
import org.wso2.iot.agent.utils.Constants;

import static android.app.admin.DevicePolicyManager.EXTRA_PROVISIONING_DEVICE_ADMIN_COMPONENT_NAME;
import static android.app.admin.DevicePolicyManager.EXTRA_PROVISIONING_DEVICE_ADMIN_PACKAGE_NAME;

public class WorkProfileManager extends Activity {

    private static final int REQUEST_PROVISION_MANAGED_PROFILE = 1;
    private static final String TAG = WorkProfileManager.class.getSimpleName();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            provisionManagedProfile();
        }
    }

    @RequiresApi(api = Build.VERSION_CODES.LOLLIPOP)
    private void provisionManagedProfile() {
        Activity activity = this;
        Intent intent =
                new Intent(android.app.admin.DevicePolicyManager.ACTION_PROVISION_MANAGED_PROFILE);
        if (android.os.Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            intent.putExtra(EXTRA_PROVISIONING_DEVICE_ADMIN_COMPONENT_NAME,
                    CommonUtils.getComponentName(this));
        } else {
            intent.putExtra(EXTRA_PROVISIONING_DEVICE_ADMIN_PACKAGE_NAME,
                    Constants.AGENT_PACKAGE);
        }

        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.LOLLIPOP) {
            Bundle extras = getIntent().getExtras();
            if (extras != null) {
                if (extras.getBoolean(Constants.WorkProfile.IS_WORKPROFILE_ENABLED_QR)) {
                    PersistableBundle bundle = new PersistableBundle();
                    bundle.putString(Constants.PROVISIONING_TOKEN, extras.getString(Constants.PROVISIONING_TOKEN));
                    bundle.putString(Constants.PROVISIONING_DEFAULT_OWNERSHIP,
                            extras.getString(Constants.PROVISIONING_DEFAULT_OWNERSHIP));
                    bundle.putString(Constants.PROVISIONING_SERVER_IP,
                            extras.getString(Constants.PROVISIONING_SERVER_IP));
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP_MR1) {
                        bundle.putBoolean(Constants.WorkProfile.GOOGLE_ENTERPRISE_ENABLED,
                                extras.getBoolean(Constants.WorkProfile.GOOGLE_ENTERPRISE_ENABLED));
                    }
                    intent.putExtra(DevicePolicyManager.EXTRA_PROVISIONING_ADMIN_EXTRAS_BUNDLE, bundle);
                }
            }
        }

        // Once the provisioning is done, user is prompted to uninstall the agent in personal profile.
        ApplicationManager applicationManager = new ApplicationManager(this.getApplicationContext());
        try {
            applicationManager.uninstallApplication(Constants.AGENT_PACKAGE, null, null);
        } catch (AndroidAgentException e) {
            Log.e(TAG,"App uninstalling failed.");
        }

        if (intent.resolveActivity(activity.getPackageManager()) != null) {
            AgentLogSender.log(this, "Starting work profile creation");
            startActivityForResult(intent, REQUEST_PROVISION_MANAGED_PROFILE);
            activity.finish();
            try {
                Thread.sleep(10000);
            } catch (InterruptedException e) {
                Log.e(TAG,"Thread is interrupted");
            }
            Toast.makeText(this,
                    Constants.WorkProfile.MESSAGE_FOR_UNINSTALLING_AGENT,
                    Toast.LENGTH_LONG).show();
        } else {
            Toast.makeText(activity,
                    Constants.WorkProfile.
                            MESSAGE_DEVICE_PROVISIONING_NOT_ENABLED, Toast.LENGTH_SHORT).show();
        }
        finish();
    }

    @Override
    public void onActivityResult(int requestCode, int resultCode, Intent data) {
        if (requestCode == REQUEST_PROVISION_MANAGED_PROFILE) {
            if (resultCode == Activity.RESULT_OK) {
                Toast.makeText(this, Constants.WorkProfile.PROVISIONING_DONE, Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(this, Constants.WorkProfile.PROVISIONING_FAILED, Toast.LENGTH_SHORT).show();
            }
            return;
        }
        super.onActivityResult(requestCode, resultCode, data);
    }
}
