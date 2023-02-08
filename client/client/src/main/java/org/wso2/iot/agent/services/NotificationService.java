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

package org.wso2.iot.agent.services;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Build;
import android.util.Log;

import androidx.core.app.NotificationCompat;

import org.json.JSONException;
import org.json.JSONObject;
import org.wso2.iot.agent.AndroidAgentException;
import org.wso2.iot.agent.R;
import org.wso2.iot.agent.activities.ChatActivity;
import org.wso2.iot.agent.beans.Notification;
import org.wso2.iot.agent.beans.Operation;
import org.wso2.iot.agent.dao.NotificationDAO;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/**
 * This class contains the all the operations that are related to
 * notification management
 */
public class NotificationService extends BroadcastReceiver {

    private final NotificationDAO notificationDAO;
    private final Context context;
    private static NotificationService notificationService;
    private final NotificationManager notifyManager;

    private static final String TAG = NotificationService.class.getSimpleName();
    private static final int DEFAULT_VALUE = 0;
    private static final String STATUS = "status";
    private static final String TIMESTAMP = "timestamp";
    private static final String DEVICE_STATE = "deviceState";
    private static final String DEVICE_LOCKED = "locked";
    private static final String DEVICE_UNLOCKED = "unlocked";

    private NotificationService(Context context) {
        this.context = context.getApplicationContext();
        notificationDAO = new NotificationDAO(context.getApplicationContext());
        notifyManager = (NotificationManager) context.getApplicationContext().getSystemService(Context.NOTIFICATION_SERVICE);
    }

    public static NotificationService getInstance(Context context) {
        if (notificationService == null) {
            synchronized (NotificationService.class) {
                if (notificationService == null) {
                    notificationService = new NotificationService(context);
                    context.registerReceiver(notificationService, new IntentFilter(Intent.CATEGORY_DEFAULT));
                }
            }
        }
        return notificationService;
    }

    /**
     * This method is used to add notification to the embedded db.
     * @param notificationId notification id (operation id).
     * @param messageTitle notification title.
     * @param messageText notification body.
     * @param status current status of the notification.
     */
    public void addNotification(int notificationId, String messageTitle, String messageText, Notification.Status status) {
        Notification notification = new Notification();
        notification.setId(notificationId);
        notification.setMessageTitle(messageTitle);
        notification.setMessageText(messageText);
        notification.setStatus(status);
        notification.setReceivedTime(Calendar.getInstance().getTime().toString());
        try {
            notificationDAO.open();
            if (notificationDAO.getNotification(notificationId) == null) {
                notificationDAO.addNotification(notification);
            }
        } finally {
            notificationDAO.close();
        }
    }

    /**
     * This method is used to update the notification which is stored in the embedded db.
     * @param notificationId notification id (operation id).
     */
    public void updateNotification (int notificationId) {
        try {
            notificationDAO.open();
            notificationDAO.updateNotification(notificationId, Notification.Status.DISMISSED);
        } finally {
            notificationDAO.close();
        }
    }

    /**
     * This method is used to post a notification in the device.
     *
     * @param operationId id of the calling notification operation.
     * @param messageTitle message title to be displayed
     * @param messageText message text to be displayed
     */
    public void showNotification(int operationId, String messageTitle, String messageText) {
        int chatOperationId = Preference.getInt(context, Constants.PreferenceFlag.CHAT_OPERATION_ID);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            int importance = NotificationManager.IMPORTANCE_HIGH;
            NotificationChannel mChannel = notifyManager
                    .getNotificationChannel(Constants.NOTIFICATION_CHANNEL_ID);
            if (mChannel == null) {
                mChannel = new NotificationChannel(Constants.NOTIFICATION_CHANNEL_ID, messageTitle, importance);
                mChannel.enableVibration(true);
                mChannel.setVibrationPattern(new long[]{100, 200, 300, 400, 500, 400, 300, 200, 400});
                notifyManager.createNotificationChannel(mChannel);
            }
            NotificationCompat.Builder builder = new NotificationCompat
                    .Builder(context, Constants.NOTIFICATION_CHANNEL_ID)
                    .setContentTitle(messageTitle)
                    .setSmallIcon(R.drawable.ic_notifications_white_24dp)   // required
                    .setContentText(context.getString(R.string.app_name)) // required
                    .setDefaults(android.app.Notification.DEFAULT_ALL)
                    .setStyle(new NotificationCompat.BigTextStyle().bigText(messageText))
                    .setTicker(messageText)
                    .setVibrate(new long[]{100, 200, 300, 400, 500, 400, 300, 200, 400});
            if (operationId == chatOperationId) {
                //Create PendingIntent to open chat activity if operation based on chat
                PendingIntent pendingIntent;
                Intent notification = new Intent(context, ChatActivity.class);
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    pendingIntent = PendingIntent.getActivity(context, operationId, notification, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_ONE_SHOT);
                } else {
                    pendingIntent = PendingIntent.getActivity(context, operationId, notification, PendingIntent.FLAG_ONE_SHOT);
                }
                builder.setAutoCancel(true).setContentIntent(pendingIntent);
            } else {
                Intent notification = new Intent(context, NotificationReceiver.class);
                notification.putExtra(Constants.OPERATION_ID, operationId);
                PendingIntent pendingIntent;
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    pendingIntent = PendingIntent.getBroadcast(context, operationId, notification, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_ONE_SHOT);
                } else {
                    pendingIntent = PendingIntent.getBroadcast(context, operationId, notification, PendingIntent.FLAG_ONE_SHOT);
                }
                builder.setOngoing(true).addAction(R.drawable.dismiss, context.getResources().getString(R.string.dismiss), pendingIntent);
            }
            notifyManager.notify(operationId, builder.build());
        } else {
            NotificationCompat.Builder mBuilder =
                    new NotificationCompat.Builder(context, Constants.NOTIFICATION_CHANNEL_ID)
                            .setSmallIcon(R.drawable.ic_notifications_white_24dp)
                            .setContentTitle(messageTitle)
                            .setContentText(messageText)
                            .setPriority(android.app.Notification.PRIORITY_MAX)
                            .setDefaults(android.app.Notification.DEFAULT_VIBRATE)
                            .setDefaults(android.app.Notification.DEFAULT_SOUND)
                            .setCategory(android.app.Notification.CATEGORY_CALL)
                            .setStyle(new NotificationCompat.BigTextStyle().bigText(messageText))
                            .setOnlyAlertOnce(true)
                            .setTicker(context.getResources().getString(R.string.txt_notification));
            if (operationId == chatOperationId) {
                //Create PendingIntent to open chat activity if operation based on chat
                Intent notification = new Intent(context, ChatActivity.class);
                PendingIntent pendingIntent = PendingIntent.getActivity(context, operationId, notification, PendingIntent.FLAG_ONE_SHOT);
                mBuilder.setAutoCancel(true).setContentIntent(pendingIntent);
            } else {
                Intent notification = new Intent(context, NotificationReceiver.class);
                notification.putExtra(Constants.OPERATION_ID, operationId);
                PendingIntent pendingIntent = PendingIntent.getBroadcast(context, operationId, notification, PendingIntent.FLAG_ONE_SHOT);
                mBuilder.setOngoing(true).addAction(R.drawable.dismiss, "Dismiss", pendingIntent);
            }
            notifyManager.notify(operationId, mBuilder.build());
        }
    }

    /**
     * This method checks whether there are any previous notifications which were not sent
     * and send if found any.
     */
    public List<org.wso2.iot.agent.beans.Operation> checkPreviousNotifications() throws AndroidAgentException {
        List<Operation> notificationOperations;
        try {
            notificationDAO.open();
            List<Notification> dismissedNotifications = notificationDAO.getAllDismissedNotifications();
            notificationOperations = new ArrayList<>();
            org.wso2.iot.agent.beans.Operation operation;
            for (Notification notification : dismissedNotifications) {
                operation = new org.wso2.iot.agent.beans.Operation();
                operation.setId(notification.getId());
                operation.setCode(Constants.Operation.NOTIFICATION);
                operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
                operation.setOperationResponse(buildResponse(Notification.Status.DISMISSED));
                notificationOperations.add(operation);
                notificationDAO.updateNotification(notification.getId(), Notification.Status.SENT);
            }
            return notificationOperations;
        } finally {
            notificationDAO.close();
        }
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        int operationId = intent.getIntExtra(Constants.OPERATION_ID, DEFAULT_VALUE);
        if (Constants.DEBUG_MODE_ENABLED) {
            Log.d(TAG, "NotificationId: " + operationId);
        }
        updateNotification(operationId); // updating notification state to DISMISSED
        NotificationManager notificationManager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        notificationManager.cancel(operationId);
    }

    public String buildResponse(Notification.Status status) throws AndroidAgentException {
        JSONObject response = new JSONObject();
        try {
            boolean isLocked = Preference.getBoolean(context, Constants.IS_LOCKED);
            response.put(STATUS, status);
            response.put(TIMESTAMP, Calendar.getInstance().getTime().toString());
            if (Notification.Status.RECEIVED.equals(status)) {
                if (isLocked) {
                    response.put(DEVICE_STATE, DEVICE_LOCKED);
                } else {
                    response.put(DEVICE_STATE, DEVICE_UNLOCKED);
                }
            }
        } catch (JSONException e) {
            Log.e(TAG, "Error occurred while building notification response", e);
            throw new AndroidAgentException(e);
        }
        return response.toString();
    }
}
