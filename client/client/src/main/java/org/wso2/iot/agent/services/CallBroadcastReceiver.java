/*
 * Copyright (c) 2018, Entgra (pvt) Ltd. (http://entgra.io)
 *
 * All Rights Reserved.
 *
 * Entgra (pvt) Ltd. licenses this file to you under the Apache License,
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
 */

package org.wso2.iot.agent.services;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.media.MediaRecorder;
import android.os.Bundle;
import android.os.Environment;
import android.telephony.TelephonyManager;
import android.util.Log;

import org.wso2.iot.agent.utils.CommonUtils;
import org.wso2.iot.agent.utils.Constants;

import java.io.File;
import java.io.IOException;

/**
 * This is the Broadcast Listener and its Record
 * the All Incoming and Outgoing Calls and save it.
 */
public class CallBroadcastReceiver extends BroadcastReceiver {

    public static final String TAG = CallBroadcastReceiver.class.getName();
    private static final String ACTION_IN = "android.intent.action.PHONE_STATE";
    private static final String ACTION_OUT = "android.intent.action.NEW_OUTGOING_CALL";
    private MediaRecorder recorder;
    private File audioFile;
    private boolean recordStarted = false;
    public boolean wasRinging = false;
    public boolean isOutgoing = false;
    public boolean isRecording = false;

    /**
     * Filter the Incoming and Outgoing Calls and start recording and
     * check the calls statuses
     */
    @Override
    public void onReceive(Context context, Intent intent) {
        Bundle bundle = intent.getExtras();
        String state;
        if (ACTION_IN.equals(intent.getAction())) {
            if (Constants.DEBUG_MODE_ENABLED) {
                Log.d(TAG, "INCOMING");
            }
            if (bundle != null) {
                state = bundle.getString(TelephonyManager.EXTRA_STATE);
                if (TelephonyManager.EXTRA_STATE_RINGING.equals(state)) {
                    wasRinging = true;
                } else if (TelephonyManager.EXTRA_STATE_OFFHOOK.equals(state)) {
                    if (wasRinging) {
                        startRecord(Constants.CallerUtils.IN);
                    }
                } else if (TelephonyManager.EXTRA_STATE_IDLE.equals(state)) {
                    wasRinging = false;
                    if (Constants.DEBUG_MODE_ENABLED) {
                        Log.d(TAG, "IN : REJECT || DISCO");
                    }
                    if (recordStarted) {
                        recorder.stop();
                        recordStarted = false;
                    }
                }
            }
        } else if (ACTION_OUT.equals(intent.getAction())) {
            if (Constants.DEBUG_MODE_ENABLED) {
                Log.d(TAG, "OUTGOING");
            }
            if (bundle != null) {
                isOutgoing = true;
                if (!isRecording && recorder != null) {
                    isRecording = true;
                    startRecord(Constants.CallerUtils.OUT);
                }
                state = bundle.getString(TelephonyManager.EXTRA_STATE);
                if (state != null) {
                    if (state.equals(TelephonyManager.EXTRA_STATE_IDLE)) {
                        wasRinging = false;
                        if (Constants.DEBUG_MODE_ENABLED) {
                            Log.i(TAG, "OUT : REJECT || DISCO");
                        }
                        if (recordStarted && recorder != null) {
                            recorder.stop();
                            recordStarted = false;
                        }
                    }
                }
            }
        }
    }

    /**
     * Start Recording and save it
     * Check the SD CARD available and if ots available check support state
     * and if SD CARD not available then save it on the INTERNAL MEMORY
     *
     * @param seed this is the seed type "IN" or "OUT"
     */
    private void startRecord(String seed) {
        File directory;
        String file_name = seed + ":" + CommonUtils.getCurrentDateAndTime("dd-MM-yyyy:hh-mm-ss");
        //Check the seed type Incoming or Outgoing
        if (seed.equals(Constants.CallerUtils.OUT)) {
            directory = new File(Environment.getExternalStorageDirectory(), Constants.CallerUtils.FOLDER_NAME +
                    "/" + Constants.CallerUtils.OUTGOING_FOLDER_NAME);
        } else {
            directory = new File(Environment.getExternalStorageDirectory(), Constants.CallerUtils.FOLDER_NAME +
                    "/" + Constants.CallerUtils.INCOMING_FOLDER_NAME);
        }
        if (!directory.exists()) {
            directory.mkdirs();
        }
        try {
            audioFile = File.createTempFile(file_name, ".amr", directory);
        } catch (IOException e) {
            Log.i(TAG, e.getMessage());
        }
        recorder = new MediaRecorder();
        recorder.setAudioSource(MediaRecorder.AudioSource.VOICE_COMMUNICATION);
        recorder.setOutputFormat(MediaRecorder.OutputFormat.AMR_NB);
        recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AMR_NB);
        recorder.setOutputFile(audioFile.getAbsolutePath());
        try {
            recorder.prepare();
            recorder.start();
            recordStarted = true;
        } catch (IllegalStateException e) {
            Log.i(TAG, e.getMessage());
        } catch (IOException e) {
            Log.i(TAG, e.getMessage());
        }
    }

}
