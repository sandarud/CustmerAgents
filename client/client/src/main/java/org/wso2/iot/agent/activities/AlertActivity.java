/*
 * Copyright (c) 2014, WSO2 Inc. (http://www.wso2.org) All Rights Reserved.
 *
 * WSO2 Inc. licenses this file to you under the Apache License,
 * Version 2.0 (the "License"); you may not use this file except
 * in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied. See the License for the
 * specific language governing permissions and limitations
 * under the License.
 *
 *
 *  Copyright (c) 2018, Entgra (Pvt) Ltd. (http://entgra.io) All Rights Reserved.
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
import android.app.admin.DevicePolicyManager;
import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.Ringtone;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.view.View.OnClickListener;
import android.widget.Button;
import android.widget.TextView;

import org.wso2.iot.agent.R;
import org.wso2.iot.agent.services.NotificationService;

/**
 * Activity which is used to show alerts throughout the application.
 */
public class AlertActivity extends Activity {
    private String messageTitle;
    private String messageText;
    private Ringtone defaultRingtone;
    private String type;
    private AudioManager audio;
    private int operationId;
    private int ringerMode;
    private int ringerVolume;
    private static final int DEFAULT_FLAG = 0;
    private static final String DEVICE_OPERATION_RING = "ring";
    private static final String OPEN_LOCK_SETTINGS = "lock_settings";

    private static final String TAG = AlertActivity.class.getSimpleName();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_alert);

        Button btnOK = findViewById(R.id.btnOK);
        TextView txtMessage = findViewById(R.id.txtMessage);
        TextView txtMessageTitle = findViewById(R.id.txtMessageTitle);
        audio = (AudioManager) getSystemService(Context.AUDIO_SERVICE);

        Bundle extras = getIntent().getExtras();
        if (extras != null) {

            if (extras.containsKey(getResources().getString(R.string.intent_extra_message_title))) {
                messageTitle = extras.getString(getResources().getString(R.string.intent_extra_message_title));
            } else {
                messageTitle = getResources().getString(R.string.txt_message_title);
            }

            if (extras.containsKey(getResources().getString(R.string.intent_extra_message_text))) {
                messageText = extras.getString(getResources().getString(R.string.intent_extra_message_text));
            } else {
                messageText = getResources().getString(R.string.txt_message);
            }

            type = extras.getString(getResources().getString(R.string.intent_extra_type));

            if (DEVICE_OPERATION_RING.equalsIgnoreCase(type)) {
                startRing();
            } else {
                Log.e(TAG, "Unknown operation type: " + type);
            }
        }
        if (extras != null && extras.containsKey(getResources().getString(R.string.intent_extra_operation_id))) {
            operationId = extras.getInt(getResources().getString(R.string.intent_extra_operation_id));
        }

        txtMessageTitle.setText(messageTitle);
        txtMessage.setText(messageText);

        btnOK.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                if (DEVICE_OPERATION_RING.equalsIgnoreCase(type)) {
                    stopRing();
                    AlertActivity.this.finish();
                } else if (OPEN_LOCK_SETTINGS.equalsIgnoreCase(type)) {
                    openPasswordSettings();
                    AlertActivity.this.finish();
                } else {
                    updateNotification(operationId);
                    AlertActivity.this.finish();
                }
            }
        });
    }

    /**
     * This method stops the device ring.
     */
    private void stopRing() {
        if (defaultRingtone != null && defaultRingtone.isPlaying()) {
            defaultRingtone.stop();
        }
        audio.setStreamVolume(AudioManager.STREAM_RING, ringerVolume, DEFAULT_FLAG);
        audio.setRingerMode(ringerMode);
    }

    /**
     * This method is used to start ringing the phone.
     */
    private void startRing() {
        if (audio != null) {
            ringerMode = audio.getRingerMode();
            ringerVolume = audio.getStreamVolume(AudioManager.STREAM_RING);
            audio.setRingerMode(AudioManager.RINGER_MODE_NORMAL);
            audio.setStreamVolume(AudioManager.STREAM_RING, audio.getStreamMaxVolume(AudioManager.STREAM_RING),
                    AudioManager.FLAG_PLAY_SOUND);

            Uri defaultRingtoneUri = RingtoneManager.getActualDefaultRingtoneUri(this, RingtoneManager.TYPE_RINGTONE);

            if (defaultRingtoneUri != null) {
                defaultRingtone = RingtoneManager.getRingtone(this, defaultRingtoneUri);

                if (defaultRingtone != null) {
                    AudioAttributes attributes = new AudioAttributes.Builder().
                            setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE).
                            setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).
                            build();
                    defaultRingtone.setAudioAttributes(attributes);
                    defaultRingtone.play();
                }
            }
        }
    }

    /**
     * This method is used to open screen lock password settings screen.
     */
    private void openPasswordSettings() {
        Intent intent = new Intent(DevicePolicyManager.ACTION_SET_NEW_PASSWORD);
        startActivity(intent);
    }

    /**
     * This is used to disable the action of back button press.
     */
    @Override
    public void onBackPressed() {
        //do nothing
    }

    private void updateNotification(int id) {
        NotificationService notificationService = NotificationService.getInstance(this);
        if (notificationService == null) {
            Log.e(TAG, "Cannot update notification status");
        }
        if (notificationService != null) {
            notificationService.updateNotification(id);
        } else {
            Log.e(TAG, "Notification manager unavailable");
        }
    }

}
