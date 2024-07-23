/*
 * Copyright (C) 2024. Entgra (Pvt) Ltd, https://entgra.io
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
import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;

import org.wso2.iot.agent.R;
import org.wso2.iot.agent.file.browser.FileBrowserActivity;
import org.wso2.iot.agent.file.secure.folder.FileMonitorService;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;

public class ExtendTimeActivity extends Activity {

    private String filePath;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_extend_time);

        filePath = getIntent().getStringExtra("filePath");
        Preference.removeFromStringSet(this, Constants.PreferenceFlag.SECURE_FOLDER_DISPLAYED_NOTIFICATIONS, filePath);
        NotificationManager notificationManager = (NotificationManager) this.getSystemService(Context.NOTIFICATION_SERVICE);
        notificationManager.cancel(filePath, Constants.SecureFolder.EXPIRED_NOTIFICATION_ID);
        Button extendButton = findViewById(R.id.extend_button);
        extendButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                extendTime();
                finish();
            }
        });

        Button encryptNowButton = findViewById(R.id.encrypt_now_button);
        encryptNowButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                encryptNow();
                finish();
            }
        });
    }

    private void extendTime() {
        Intent intent = new Intent(this, FileMonitorService.class);
        intent.setAction("EXTEND_TIME");
        intent.putExtra("filePath", filePath);
        startService(intent);
    }

    private void encryptNow() {
        Intent intent = new Intent(this, FileBrowserActivity.class);
        startActivity(intent);
    }
}