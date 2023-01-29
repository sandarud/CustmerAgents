/* Copyright (c) 2023, Entgra (Pvt) Ltd. (http://entgra.io) All Rights Reserved.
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

import android.app.admin.DevicePolicyManager;
import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import org.wso2.iot.agent.AgentLogSender;
import org.wso2.iot.agent.R;

import java.util.List;

public class ProvisioningModeActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_provisioning_mode);
        AgentLogSender.log(this, "on create");

        Intent intent = getIntent();
        List<Integer> allowedProvisioningModes = intent.getIntegerArrayListExtra(DevicePolicyManager.EXTRA_PROVISIONING_ALLOWED_PROVISIONING_MODES);

        Button workProfileEnrollment = findViewById(R.id.work_profile_enrollment);
        Button corporateDeviceEnrollment = findViewById(R.id.corporate_device_enrollment);
        workProfileEnrollment.setOnClickListener(v -> {
            // allowedProvisioningModes is null in Android 11 or bellow
            if (allowedProvisioningModes != null && !allowedProvisioningModes
                    .contains(DevicePolicyManager.PROVISIONING_MODE_MANAGED_PROFILE)) {
                Toast.makeText(this, getString(R.string.provisioning_mode_work_profile_not_supported), Toast.LENGTH_LONG).show();
            } else {
                endProvisioningMode(DevicePolicyManager.PROVISIONING_MODE_MANAGED_PROFILE);
            }
        });

        corporateDeviceEnrollment.setOnClickListener(v -> {
            if (allowedProvisioningModes != null && !allowedProvisioningModes
                    .contains(DevicePolicyManager.PROVISIONING_MODE_FULLY_MANAGED_DEVICE)) {
                Toast.makeText(this, getString(R.string.provisioning_mode_cope_not_supported), Toast.LENGTH_LONG).show();
            } else {
                endProvisioningMode(DevicePolicyManager.PROVISIONING_MODE_FULLY_MANAGED_DEVICE);
            }
        });

    }

    private void endProvisioningMode(int provisioningMode) {
        Intent resultIntent = new Intent();
        resultIntent.putExtra(DevicePolicyManager.EXTRA_PROVISIONING_MODE, provisioningMode);
        setResult(RESULT_OK, resultIntent);
        finish();
    }
}
