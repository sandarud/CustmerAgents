/* Copyright (c) 2021, Entgra (Pvt) Ltd. (http://entgra.io) All Rights Reserved.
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

import android.app.Activity;
import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.webkit.WebView;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import org.wso2.iot.agent.R;
import org.wso2.iot.agent.services.NotificationService;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;

import java.util.regex.Pattern;

public class FullScreenNotification extends Activity {

    private static final String TAG = FullScreenNotification.class.getSimpleName();
    private TextView title;
    private TextView message;
    private Button ackButton;
    private WebView messageWebView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_full_screen_notification);

        title = findViewById(R.id.txt_title);
        message = findViewById(R.id.txt_message);
        ackButton = findViewById(R.id.btn_ack);
        messageWebView = findViewById(R.id.message_web_view);

        View decorView = getWindow().getDecorView();
        decorView.setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_FULLSCREEN
                | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
        enablePinnedActivity();

        Intent intent = getIntent();
        if (intent.hasExtra(Constants.PreferenceFlag.DEVICE_LOCK_TYPE)) {
            if (Constants.INTENT_EXTRA_PRIORITIZED_MESSAGE.
                    equals(intent.getStringExtra(Constants.PreferenceFlag.DEVICE_LOCK_TYPE))) {
                title.setText(intent.getStringExtra(Constants.INTENT_EXTRA_MESSAGE_TITLE));
                String messageData = intent.getStringExtra(Constants.INTENT_EXTRA_MESSAGE_TEXT);
                if (isHtml(messageData)) {
                    messageWebView.setVisibility(View.VISIBLE);
                    messageWebView.loadData(messageData, "text/html; charset=utf-8", "UTF-8");
                } else {
                    message.setVisibility(View.VISIBLE);
                    message.setText(messageData);
                }
            }
        }
        ackButton.setOnClickListener(V -> {
            int operationId = Preference.getInt(getApplicationContext(), Constants.PRIORITIZED_NOTIFICATION_OP_ID);
            NotificationService.getInstance(getApplicationContext()).updateNotification(operationId); // updating notification state to DISMISSED
            NotificationManager notificationManager = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            if (notificationManager != null) {
                notificationManager.cancel(operationId);
            }
            Preference.putBoolean(getApplicationContext(), Constants.POLICY_PASSWORD_IS_DEVICE_LOCKED, false);
            Preference.removePreference(FullScreenNotification.this, Constants.INTENT_EXTRA_PRIORITIZED_MESSAGE_TITLE);
            Preference.removePreference(FullScreenNotification.this, Constants.INTENT_EXTRA_PRIORITIZED_MESSAGE_DATA);
            Toast.makeText(FullScreenNotification.this, R.string.toast_message_lock_task_disabled, Toast.LENGTH_LONG).show();
            Log.i(TAG, "Lock task disabled");
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                stopLockTask();
            }
            finish();
        });
    }

    public static boolean isHtml(String htmlString) {
        final String startTag = "<\\w+((\\s+\\w+(\\s*=\\s*(?:\".*?\"|'.*?'|[^'\">\\s]+))?)+\\s*|\\s*)>";
        final String endTag = "</\\w+>";
        final String selfClosingTag = "<\\w+((\\s+\\w+(\\s*=\\s*(?:\".*?\"|'.*?'|[^'\">\\s]+))?)+\\s*|\\s*)/>";
        final String htmlEntity = "&[a-zA-Z][a-zA-Z0-9]+;";
        final Pattern htmlPattern = Pattern
                .compile("(" + startTag + ".*" + endTag + ")|(" + selfClosingTag + ")|(" + htmlEntity + ")", Pattern.DOTALL);
        boolean isHTML = false;
        if (htmlString != null) {
            isHTML = htmlPattern.matcher(htmlString).find();
        }
        return isHTML;
    }

    private void enablePinnedActivity() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            startLockTask();
        }
        if (Constants.DEBUG_MODE_ENABLED) {
            Log.d(TAG, "Hard lock is enabled");
        }
    }
}
