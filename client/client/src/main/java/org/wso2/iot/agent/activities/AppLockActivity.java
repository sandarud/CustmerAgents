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
import android.view.KeyEvent;
import android.widget.Button;
import android.widget.TextView;

import org.wso2.iot.agent.AgentLogSender;
import org.wso2.iot.agent.R;
import org.wso2.iot.agent.utils.Constants;

public class AppLockActivity extends Activity {

    private String message;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        AgentLogSender.log(this, "on create");
        setContentView(R.layout.activity_app_lock);

        Button btnOK = findViewById(R.id.btnOK);
        TextView txtMessage = findViewById(R.id.txtMessage);

        Bundle extras = getIntent().getExtras();
        if (extras != null) {

            if (extras.containsKey(Constants.INTENT_EXTRA_MESSAGE_TEXT)) {
                message = extras.getString(Constants.INTENT_EXTRA_MESSAGE_TEXT);
            }
        }

        txtMessage.setText(message);

        btnOK.setOnClickListener(v -> loadHomeScreen());
    }

    @Override
    public void onBackPressed() {
        loadHomeScreen();
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_BACK) {
            loadHomeScreen();
            return true;
        } else if (keyCode == KeyEvent.KEYCODE_HOME) {
            loadHomeScreen();
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    private void loadHomeScreen() {
        Intent i = new Intent();
        i.setAction(Intent.ACTION_MAIN);
        i.addCategory(Intent.CATEGORY_HOME);
        this.startActivity(i);
        AppLockActivity.this.finish();
    }

}
