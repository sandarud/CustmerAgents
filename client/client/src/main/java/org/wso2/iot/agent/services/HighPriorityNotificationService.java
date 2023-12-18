package org.wso2.iot.agent.services;

import android.annotation.Nullable;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.graphics.Color;
import android.media.AudioAttributes;
import android.media.Ringtone;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import android.os.IBinder;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

import org.wso2.iot.agent.R;
import org.wso2.iot.agent.activities.RingActivity;
import org.wso2.iot.agent.utils.CommonUtils;
import org.wso2.iot.agent.utils.Constants;

public class HighPriorityNotificationService extends Service {
    private Ringtone defaultRingtone;
    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        buildNotification();

        // This is done to close system dialogs such as fully open notification panels blocking the
        // ring UI. The intent ACTION_CLOSE_SYSTEM_DIALOGS is deprecated in Android 12, removed in 13.
        // https://developer.android.com/about/versions/12/behavior-changes-all#close-system-dialogs
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            sendBroadcast(new Intent(Intent.ACTION_CLOSE_SYSTEM_DIALOGS));
        } else {
            // The solution suggected in for Android 12 is "If your app targets Android 12 and wants
            // to close the notification bar, use the GLOBAL_ACTION_DISMISS_NOTIFICATION_SHADE
            // accessibility action instead."
            // https://developer.android.com/about/versions/12/behavior-changes-all#close-system-dialogs-exceptions
            if (CommonUtils.checkAccessibilityServiceEnabled(this, GestureDispatchService.class)) {
                GestureDispatchService.dismissNotificationShade();
            }
        }
        return START_NOT_STICKY;
    }

    private void buildNotification() {
        Intent fullScreenIntent = new Intent(this, RingActivity.class);
        fullScreenIntent.putExtra(Constants.INTENT_EXTRA_TYPE, Constants.INTENT_EXTRA_RING);
        fullScreenIntent.putExtra(Constants.INTENT_EXTRA_MESSAGE_TEXT, this.getResources().getString(R.string.dialog_device_ringing));
        fullScreenIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        fullScreenIntent.setAction(Constants.CLOSE_ACTION);
        PendingIntent fullScreenPendingIntent;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            fullScreenPendingIntent = PendingIntent.getActivity(this, 0,
                    fullScreenIntent, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        } else {
            fullScreenPendingIntent = PendingIntent.getActivity(this, 0,
                    fullScreenIntent, PendingIntent.FLAG_UPDATE_CURRENT);
        }
        NotificationManager notificationManager = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        Uri defaultRingtoneUri = RingtoneManager.getActualDefaultRingtoneUri(this, RingtoneManager.TYPE_RINGTONE);
        NotificationCompat.Builder notificationBuilder =
                new NotificationCompat.Builder(this, Constants.NOTIFICATION_CHANNEL_ID_RING)
                        .setSmallIcon(R.drawable.ic_notification_logo)
                        .setSound(defaultRingtoneUri)
                        .setContentTitle(this.getResources().getString(R.string.dialog_device_ringing_title))
                        .setContentText(this.getResources().getString(R.string.dialog_device_ringing))
                        .setCategory(NotificationCompat.CATEGORY_ALARM)
                        .setPriority(NotificationCompat.PRIORITY_HIGH)
                        .setFullScreenIntent(fullScreenPendingIntent, true);
        notificationBuilder.setAutoCancel(true);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel notificationChannel = new NotificationChannel(Constants.NOTIFICATION_CHANNEL_ID_RING, Constants.NOTIFICATION_CHANNEL_ID_RING, NotificationManager.IMPORTANCE_HIGH);
            notificationChannel.setLightColor(Color.RED);
            notificationChannel.enableLights(true);
            notificationChannel.enableLights(true);
            notificationChannel.enableVibration(true);
            notificationChannel.setVibrationPattern(new long[]{100, 200, 300, 400, 500, 400, 300, 200, 400});
            if(defaultRingtoneUri != null) {
                AudioAttributes audioAttributes = new AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .build();
            notificationChannel.setSound(defaultRingtoneUri, audioAttributes);
            }
            if (notificationManager != null) {
                notificationManager.createNotificationChannel(notificationChannel);
            }
        }
        NotificationManagerCompat manager = NotificationManagerCompat.from(this);
        manager.notify(1, notificationBuilder.build());
    }
}
