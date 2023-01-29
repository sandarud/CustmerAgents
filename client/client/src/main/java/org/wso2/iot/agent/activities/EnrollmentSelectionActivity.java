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
package org.wso2.iot.agent.activities;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;

import androidx.appcompat.app.AppCompatActivity;

import org.wso2.iot.agent.AgentLogSender;
import org.wso2.iot.agent.R;
import org.wso2.iot.agent.utils.Constants;

/**
 * Activity that used to select enrollment type.
 */
public class EnrollmentSelectionActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_enrollmet_selection);
        AgentLogSender.log(this, "on create");

        Button qrButton = findViewById(R.id.qr_enroll);
        qrButton.setOnClickListener(v -> {
            Intent qrIntent = new Intent(getApplicationContext(), EnrollmentInstructions.class);
            qrIntent.putExtra(Constants.IS_ENROLLMENT_TYPE_QR, true);
            qrIntent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
            startActivity(qrIntent);
            finish();
        });
        final Button manualEnroll = findViewById(R.id.enroll_manual);
        manualEnroll.setOnClickListener(v -> {
            Intent manualIntent = new Intent(getApplicationContext(), EnrollmentInstructions.class);
            manualIntent.putExtra(Constants.IS_ENROLLMENT_TYPE_QR, false);
            manualIntent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
            startActivity(manualIntent);
            finish();
        });
    }
}
