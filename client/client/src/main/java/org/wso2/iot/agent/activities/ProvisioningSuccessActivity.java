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
package org.wso2.iot.agent.activities;

import androidx.appcompat.app.AppCompatActivity;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Bundle;
import android.util.Log;

import org.apache.commons.lang3.StringUtils;
import org.wso2.iot.agent.AgentLogSender;
import org.wso2.iot.agent.R;
import org.wso2.iot.agent.utils.CommonUtils;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;

public class ProvisioningSuccessActivity extends AppCompatActivity {

    private static boolean proceedEnrollment = false;

    private final BroadcastReceiver provisioningComplete = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            continueEnrollment();
        }
    };
    private static final String TAG = ProvisioningSuccessActivity.class.getSimpleName();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_provisioning_success);
        Log.i(TAG, "ProvisioningSuccessActivity started");
        AgentLogSender.log(this, "Provisioning completed activity");
        String ownership = Preference.getString(this, Constants.PreferenceFlag.DEVICE_ENROLLMENT_TYPE);
        if (!Constants.GOOGLE_ENTERPRISE.equals(ownership)) {
            finish();
        }
        IntentFilter provisioningCompleteFilter = new IntentFilter(Constants.PROVISIONING_BROADCAST_ACTION);
        registerReceiver(provisioningComplete, provisioningCompleteFilter);

        String token = Preference.getString(this, Constants.PROVISIONING_TOKEN);
        if (StringUtils.isNoneEmpty(token)) {
            continueEnrollment();
        }
    }

    private synchronized void continueEnrollment() {
        Log.i(TAG, "continueEnrollment from success");
        if (!proceedEnrollment) {
            Log.i(TAG, "continueEnrollment proceeding");
            proceedEnrollment = true;
            if (CommonUtils.isDeviceOwner(this)) {
                CommonUtils.checkFirewallRequirement(this);
            }
            CommonUtils.generateLockResetToken(this);

            Intent intentEnableProfile = new Intent(ProvisioningSuccessActivity
                    .this, EnableProfileActivity.class);
            intentEnableProfile.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            intentEnableProfile.putExtra(Constants.WorkProfile.IS_WORKPROFILE_ENABLED_QR, true);
            String token = Preference.getString(this, Constants.PROVISIONING_TOKEN);
            intentEnableProfile.putExtra(Constants.PROVISIONING_TOKEN, token);
            intentEnableProfile.putExtra(Constants.PROVISIONING_SERVER_IP, CommonUtils
                    .getServerURL(this));
            startActivity(intentEnableProfile);
        }
    }
}