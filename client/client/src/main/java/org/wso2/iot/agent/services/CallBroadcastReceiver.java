package org.wso2.iot.agent.services;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.media.MediaRecorder;
import android.os.Bundle;
import android.os.Environment;
import android.telephony.TelephonyManager;
import android.util.Log;
import org.wso2.iot.agent.utils.Constants;
import java.io.File;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;

/**
 * This is the Broadcast Listener and its Record
 * the All Incoming and Outgoing Calls and save it.
 * */
public class CallBroadcastReceiver extends BroadcastReceiver {

    public static final String TAG = CallBroadcastReceiver.class.getName();
    private static final String ACTION_IN = "android.intent.action.PHONE_STATE";
    private static final String ACTION_OUT = "android.intent.action.NEW_OUTGOING_CALL";
    MediaRecorder recorder;
    File audiofile;
    Context context;
    private boolean recordstarted = false;
    Bundle bundle;
    String state;
    String inCall;
    String outCall;
    public boolean wasRinging = false;
    public boolean incoming = false;
    public boolean isOutgoing = false;
    public boolean isRecording = false;


    /**
     * Filter the Incoming and Outgoing Calls and start recording and
     * check the calls statuses
     * @param intent
     * @param context
     * */
    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent.getAction().equals(ACTION_IN)) {
//            Log.i(TAG, "INCOMING");
            if ((bundle = intent.getExtras()) != null) {
                state = bundle.getString(TelephonyManager.EXTRA_STATE);
                inCall = bundle.getString(TelephonyManager.EXTRA_INCOMING_NUMBER);
                if (state.equals(TelephonyManager.EXTRA_STATE_RINGING)) {
                    inCall = bundle.getString(TelephonyManager.EXTRA_INCOMING_NUMBER);
                    wasRinging = true;
                } else if (state.equals(TelephonyManager.EXTRA_STATE_OFFHOOK)) {
                    if (wasRinging == true) {
                        startRecord(Constants.CallerUtils.IN);
                    }
                } else if (state.equals(TelephonyManager.EXTRA_STATE_IDLE)) {
                    wasRinging = false;
//                    Log.i(TAG, "IN : REJECT || DISCO");
                    if (recordstarted) {
                        recorder.stop();
                        recordstarted = false;
                    }
                }
            }
        } else if (intent.getAction().equals(ACTION_OUT)) {
//            Log.i(TAG, "OUTGOING");
            if ((bundle = intent.getExtras()) != null) {
                outCall = intent.getStringExtra(Intent.EXTRA_PHONE_NUMBER);
                isOutgoing = true;
                if (!isRecording && recorder!=null) {
                    isRecording = true;
                    startRecord(Constants.CallerUtils.OUT);
                }
                if ((bundle = intent.getExtras()) != null) {
                    state = bundle.getString(TelephonyManager.EXTRA_STATE);
                    if (state != null) {
                        if (state.equals(TelephonyManager.EXTRA_STATE_IDLE)) {
                            wasRinging = false;
//                            Log.i(TAG, "OUT : REJECT || DISCO");
                            if (recordstarted && recorder!=null) {
                                recorder.stop();
                                recordstarted = false;
                            }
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
     * @param seed this is the seed type "IN" or "OUT"
     * */
    private void startRecord(String seed) {
        Boolean isSDPresent = android.os.Environment.getExternalStorageState().equals(android.os.Environment.MEDIA_MOUNTED);
        Boolean isSDSupportedDevice = Environment.isExternalStorageRemovable();
        File directory;
        String out = new SimpleDateFormat("dd-MM-yyyy:hh-mm-ss").format(new Date());
        String file_name = seed + ":" + out;
        //Checking the SD CARD availability
        if (isSDPresent && isSDSupportedDevice) {
            //Check the seed type Incoming or Outgoing
            if (seed.equals(Constants.CallerUtils.OUT)) {
                directory = new File("/sdcard/" + Constants.CallerUtils.FOLDER_NAME + "/" + Constants.CallerUtils.OUTGOING_FOLDER_NAME);
            } else {
                directory = new File("/sdcard/" + Constants.CallerUtils.FOLDER_NAME + "/" + Constants.CallerUtils.INCOMING_FOLDER_NAME);
            }

            if (!directory.exists()) {
                directory.mkdirs();
            }
            try {
                audiofile = File.createTempFile(file_name, ".amr", directory);
            } catch (IOException e) {
                e.printStackTrace();
            }
            recorder = new MediaRecorder();
            recorder.setAudioSource(MediaRecorder.AudioSource.VOICE_COMMUNICATION);
            recorder.setOutputFormat(MediaRecorder.OutputFormat.AMR_NB);
            recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AMR_NB);
            recorder.setOutputFile(audiofile.getAbsolutePath());
            try {
                recorder.prepare();
                recorder.start();
            } catch (IllegalStateException e) {
                Log.i(TAG, "Illegal State Exception-----------------");
                e.printStackTrace();
            } catch (IOException e) {
                e.printStackTrace();
            }
        } else {
            //Check the seed type Incoming or Outgoing
            if (seed.equals(Constants.CallerUtils.OUT)) {
                directory = new File(Environment.getExternalStorageDirectory(),Constants.CallerUtils.FOLDER_NAME + "/" + Constants.CallerUtils.OUTGOING_FOLDER_NAME);
            } else {
                directory = new File(Environment.getExternalStorageDirectory(),Constants.CallerUtils.FOLDER_NAME + "/" + Constants.CallerUtils.INCOMING_FOLDER_NAME);
            }
            if (!directory.exists()) {
                directory.mkdirs();
            }
            try {
                audiofile = File.createTempFile(file_name, ".amr", directory);
            } catch (IOException e) {
                e.printStackTrace();
            }
            recorder = new MediaRecorder();
            recorder.setAudioSource(MediaRecorder.AudioSource.VOICE_COMMUNICATION);
            recorder.setOutputFormat(MediaRecorder.OutputFormat.AMR_NB);
            recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AMR_NB);
            recorder.setOutputFile(audiofile.getAbsolutePath());
            try {
                recorder.prepare();
                recorder.start();
                recordstarted = true;
            } catch (IllegalStateException e) {
                Log.i(TAG, "Illegal State Exception-----------------");
                e.printStackTrace();
            } catch (IOException e) {
                e.printStackTrace();
            }
        }

    }
}
