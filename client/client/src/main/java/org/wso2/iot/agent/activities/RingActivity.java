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

import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.Ringtone;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.util.Log;
import android.view.Window;
import android.view.WindowManager;
import android.view.animation.Animation;
import android.view.animation.AnimationUtils;
import android.widget.Button;
import android.widget.TextView;

import androidx.annotation.RequiresApi;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.NotificationManagerCompat;

import org.wso2.iot.agent.AgentLogSender;
import org.wso2.iot.agent.R;
import org.wso2.iot.agent.services.HighPriorityNotificationService;
import org.wso2.iot.agent.utils.CommonUtils;
import org.wso2.iot.agent.utils.Constants;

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
        AgentLogSender.log(this, "on create");
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true);
            setTurnScreenOn(true);
        }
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

            if (extras.containsKey(Constants.INTENT_EXTRA_MESSAGE_TITLE)) {
                messageTitle = extras.getString(Constants.INTENT_EXTRA_MESSAGE_TITLE);
            } else {
                messageTitle = getResources().getString(R.string.txt_message_title);
            }

            if (extras.containsKey(Constants.INTENT_EXTRA_MESSAGE_TEXT)) {
                messageText = extras.getString(Constants.INTENT_EXTRA_MESSAGE_TEXT);
            } else {
                messageText = getResources().getString(R.string.txt_message);
            }

            String type = extras.getString(Constants.INTENT_EXTRA_TYPE);

            if (DEVICE_OPERATION_RING.equalsIgnoreCase(type)) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                    startRing();
                }
            } else {
                Log.e(TAG, "Unknown operation type: " + type);
            }
        }
        if (extras != null) {
            extras.containsKey(Constants.INTENT_EXTRA_OPERATION_ID);
        }
        if (getIntent().getAction() != null && getIntent().getAction().equals(Constants.CLOSE_ACTION)) {
            NotificationManagerCompat.from(this).cancel(1);
        }
        txtMessageTitle.setText(messageTitle);
        txtMessage.setText(messageText);

        btnOK.setOnClickListener(v -> stopRing());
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
        if (!CommonUtils.isServiceNotRunning(this, HighPriorityNotificationService.class)) {
            Intent intent = new Intent(this, HighPriorityNotificationService.class);
            stopService(intent);
        }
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
