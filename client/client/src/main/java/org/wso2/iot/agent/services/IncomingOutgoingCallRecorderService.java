package org.wso2.iot.agent.services;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.IBinder;
import android.util.Log;

import java.util.Calendar;

/**
 * This Service class used to
 * Register Call Broadcast Listener and
 * Alarm to Clean up expired Recordings
 * */
public class IncomingOutgoingCallRecorderService extends Service {

    private static final String TAG = IncomingOutgoingCallRecorderService.class.getName();
    private static final String ACTION_IN = "android.intent.action.PHONE_STATE";
    private static final String ACTION_OUT = "android.intent.action.NEW_OUTGOING_CALL";
    private CallBroadcastReceiver br_call;
    private AlarmManager alarmManager;
    private PendingIntent alarmIntent;


    @Override
    public IBinder onBind(Intent arg0) {
        // TODO Auto-generated method stub
        return null;
    }

    @Override
    public void onDestroy() {
        Log.d(TAG, "destroy");
        Intent i = new Intent(IncomingOutgoingCallRecorderService.this, IncomingOutgoingCallRecorderService.class);
        startService(i);
        super.onDestroy();
    }

    @Override
    public void onCreate() {
        Log.d(TAG, "onCreate");
        alarmManager = (AlarmManager) this.getSystemService(Context.ALARM_SERVICE);
        Intent intent = new Intent(this, CleanupTaskAlarm.class);
        alarmIntent = PendingIntent.getBroadcast(this, 0, intent, 0);
        // Set the alarm to start at 00:00 PM
        Calendar calendar = Calendar.getInstance();
        calendar.setTimeInMillis(System.currentTimeMillis());
        calendar.set(Calendar.HOUR_OF_DAY, 00);
        calendar.set(Calendar.MINUTE, 00);
        // Repeat Every day
        alarmManager.setRepeating(AlarmManager.RTC_WAKEUP, calendar.getTimeInMillis(),
        AlarmManager.INTERVAL_DAY, alarmIntent);
        super.onCreate();
    }

    /**
     *Register Call Broadcast Listener
     * @param flags
     * @param intent
     * @param startId
     * @return START_NOT_STICKY
    **/
    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        final IntentFilter filter = new IntentFilter();
        filter.addAction(ACTION_OUT);
        filter.addAction(ACTION_IN);
        this.br_call = new CallBroadcastReceiver();
        this.registerReceiver(this.br_call, filter);
        Log.d(TAG, "onStartCommand : register receiver CallBroadcastReceiver for trigger incoming and" +
                "outgoing calls");
        return START_NOT_STICKY;
    }
}
