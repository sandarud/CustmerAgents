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

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

import org.wso2.iot.agent.AgentLogSender;
import org.wso2.iot.agent.R;
import org.wso2.iot.agent.services.AgentDeviceAdminReceiver;
import org.wso2.iot.agent.utils.Constants;

public class AdminPolicyComplianceActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_admin_policy_compliance);
        AgentLogSender.log(this, "on create");
        BroadcastReceiver enrollmentCompleteListener = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent1) {
                runOnUiThread(() -> {
                    AdminPolicyComplianceActivity.this.setResult(RESULT_OK);
                    AdminPolicyComplianceActivity.this.finish();
                });
            }
        };
        IntentFilter filter = new IntentFilter(Constants.AGENT_ENROLLMENT_SUCCESS_ACTION);
        registerReceiver(enrollmentCompleteListener, filter);

        AgentDeviceAdminReceiver agentDeviceAdminReceiver = new AgentDeviceAdminReceiver();
        agentDeviceAdminReceiver.onProfileProvisioningComplete(this, getIntent());
    }


}