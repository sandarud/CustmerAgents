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

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;

import org.wso2.iot.agent.AgentLogSender;
import org.wso2.iot.agent.R;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;

/**
 * Activity which displays device information.
 */
public class DisclaimerActivity extends Activity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_disclaimer);
        AgentLogSender.log(this, "on create");
        Button btnContinue = findViewById(R.id.btn_continue);
        btnContinue.setOnClickListener(v -> {
            Class<?> nextActivityClass;
            if (!Preference.getBoolean(getApplicationContext(), Constants.PreferenceFlag.REGISTERED)
                    && Constants.DEFAULT_OWNERSHIP != null && !Constants.DEFAULT_OWNERSHIP.isEmpty()) {
                Preference.putString(DisclaimerActivity.this,
                        Constants.PreferenceFlag.SHARED_PREF_REG_TYPE,
                        Constants.DEFAULT_OWNERSHIP);
                Intent intent = new Intent(DisclaimerActivity.this, QRScanActivity.class);
                startActivity(intent);
                finish();
            } else {
                if (Constants.OWNERSHIP_COSU.equals(Preference
                        .getString(getApplicationContext(), Constants.PreferenceFlag.SHARED_PREF_REG_TYPE))
                        && Preference.getBoolean(getApplicationContext(), Constants.PreferenceFlag.REGISTERED)) {
                    nextActivityClass = KioskActivity.class;
                } else {
                    if (Preference.getBoolean(getApplicationContext(), Constants.PreferenceFlag.REGISTERED)) {
                        nextActivityClass = AlreadyRegisteredActivity.class;
                    } else {
                        nextActivityClass = EnrollmentSelectionActivity.class;
                    }
                }
                Intent intent = new Intent(getApplicationContext(), nextActivityClass);
                intent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
                startActivity(intent);
                finish();
            }
        });
        Button btnExit = findViewById(R.id.btn_exit);
        btnExit.setOnClickListener(v -> finish());
    }
}
