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
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;

import androidx.appcompat.app.AppCompatActivity;

import org.wso2.iot.agent.AgentLogSender;
import org.wso2.iot.agent.R;
import org.wso2.iot.agent.utils.CommonUtils;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;

/**
 * Activity that shows agent enrolling instructions to the user.
 */
public class EnrollmentInstructions extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_enrollment_instructions);
        viewInstructions();
        Button qrButton = findViewById(R.id.qr_enrollment);
        Button byodButton = findViewById(R.id.byod_enrollment);
        Button copeButton = findViewById(R.id.cope_enrollment);
        Button cosuButton = findViewById(R.id.cosu_enrollment);

        AgentLogSender.log(this, "on create");

        qrButton.setOnClickListener(v -> {
            Intent qrIntent = new Intent(getApplicationContext(), QRScanActivity.class);
            startActivity(qrIntent);
            qrIntent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
            finish();
        });
        byodButton.setOnClickListener(v -> {
            Preference.putString(getApplicationContext(), Constants.PreferenceFlag.SHARED_PREF_REG_TYPE,
                    Constants.OWNERSHIP_BYOD);
            startActivity();
        });
        copeButton.setOnClickListener(v -> {
            Preference.putString(getApplicationContext(), Constants.PreferenceFlag.SHARED_PREF_REG_TYPE,
                    Constants.OWNERSHIP_COPE);
            startActivity();
        });
        cosuButton.setOnClickListener(v -> {
            Preference.putString(getApplicationContext(), Constants.PreferenceFlag.SHARED_PREF_REG_TYPE,
                    Constants.OWNERSHIP_COSU);
            Preference.putBoolean(getApplicationContext(), Constants.PreferenceFlag.IS_MANUAL_KIOSK,
                    true);
            startActivity();
        });
    }

    private void startActivity() {
        Class<?> instantiatedActivityClass;
        if (Constants.OWNERSHIP_COPE
                .equals(Preference.getString(this, Constants.PreferenceFlag.SHARED_PREF_REG_TYPE)) ||
                Constants.OWNERSHIP_COSU
                        .equals(Preference.getString(this, Constants.PreferenceFlag.SHARED_PREF_REG_TYPE))) {
            instantiatedActivityClass = ServerConfigsActivity.class;
        } else {
            if (Preference.getBoolean(this, Constants.PreferenceFlag.REGISTERED)) {
                instantiatedActivityClass = AlreadyRegisteredActivity.class;
            } else {
                if (Preference.hasPreferenceKey(this, Constants.TOKEN_EXPIRED)) {
                    instantiatedActivityClass = AuthenticationActivity.class;
                } else {
                    if (CommonUtils.hasWorkProfileCapability(this)) {
                        instantiatedActivityClass = WorkProfileSelectionActivity.class;
                    } else {
                        instantiatedActivityClass = ServerConfigsActivity.class;
                    }
                }
            }
        }
        Intent intent = new Intent(getApplicationContext(), instantiatedActivityClass);
        intent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
        startActivity(intent);
        finish();
    }

    public void viewInstructions() {
        Bundle extras = getIntent().getExtras();
        LinearLayout qrLayout = findViewById(R.id.qr_instructions);
        LinearLayout manualLayout = findViewById(R.id.manual_instructions);
        manualLayout.setVisibility(View.GONE);
        qrLayout.setVisibility(View.GONE);

        if (extras != null) {
            if (extras.getBoolean(Constants.IS_ENROLLMENT_TYPE_QR)) {
                qrLayout.setVisibility(View.VISIBLE);
            } else {
                manualLayout.setVisibility(View.VISIBLE);
            }
        }
    }
}
