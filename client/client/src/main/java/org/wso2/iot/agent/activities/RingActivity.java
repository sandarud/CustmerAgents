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
 *  Copyright (c) 2019, Entgra (Pvt) Ltd. (http://entgra.io) All Rights Reserved.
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

import android.content.Context;
import android.content.pm.ActivityInfo;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.Ringtone;
import android.media.RingtoneManager;
import android.net.Uri;

import androidx.annotation.RequiresApi;
import androidx.appcompat.app.AppCompatActivity;

import android.os.Build;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.view.animation.Animation;
import android.view.animation.AnimationUtils;
import android.widget.Button;
import android.widget.TextView;
import org.wso2.iot.agent.R;

public class RingActivity extends AppCompatActivity {
    private static final int DEFAULT_FLAG = 0;
    private static final String DEVICE_OPERATION_RING = "ring";
    private static final String TAG = RingActivity.class.getSimpleName();
    private AudioManager audio;
    private String messageTitle;
    private String messageText;
    private Ringtone defaultRingtone;
    private int ringerMode;
    private int ringerVolume;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_ring);
        this.setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
        final Animation animation = AnimationUtils.loadAnimation(this, R.anim.pulse);
        Button btnOK = findViewById(R.id.ok_btn);
        btnOK.setAnimation(animation);
        TextView txtMessage = findViewById(R.id.ring_text);
        TextView txtMessageTitle = findViewById(R.id.ring_text_title);
        audio = (AudioManager) getSystemService(Context.AUDIO_SERVICE);

        final Window window = getWindow();
        window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED |
                     WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD |
                     WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON |
                     WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON |
                     WindowManager.LayoutParams.FLAG_ALLOW_LOCK_WHILE_SCREEN_ON );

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

            String type = extras.getString(getResources().getString(R.string.intent_extra_type));

            if (DEVICE_OPERATION_RING.equalsIgnoreCase(type)) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                    startRing();
                }
            } else {
                Log.e(TAG, "Unknown operation type: " + type);
            }
        }
        if (extras != null) {
            extras.containsKey(getResources().getString(R.string.intent_extra_operation_id));
        }
        txtMessageTitle.setText(messageTitle);
        txtMessage.setText(messageText);

        btnOK.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                stopRing();
            }
        });
    }

    @Override
    protected void onUserLeaveHint() {
        super.onUserLeaveHint();
        stopRing();
    }

    private void stopRing() {
        if (defaultRingtone != null && defaultRingtone.isPlaying()) {
            defaultRingtone.stop();
        }
        audio.setStreamVolume(AudioManager.STREAM_RING, ringerVolume, DEFAULT_FLAG);
        audio.setRingerMode(ringerMode);
        RingActivity.this.finish();
    }

    /***
     * used to disable action of back button
     */
    @Override
    public void onBackPressed() {
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        stopRing();
    }

    @RequiresApi(api = Build.VERSION_CODES.LOLLIPOP)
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


}
