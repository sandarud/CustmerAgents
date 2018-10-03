package org.wso2.iot.agent.services;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Environment;
import android.util.Log;

import org.wso2.iot.agent.utils.CommonUtils;
import org.wso2.iot.agent.utils.Constants;

import java.io.File;
import java.text.DateFormat;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;

/**
 * This is a Alarm Listener class
 * This class trigger every 00:00 pm and get
 * all the incoming and outgoing call records and
 * if records are expired then delete if from the device
 * Ex: if records older than 7 days it will be removed
 * */
public class CleanupTaskAlarm extends BroadcastReceiver {

    private static final String TAG = CleanupTaskAlarm.class.getName();

    private static final String SD_CARD_OUTGOING_FOLDER = "/sdcard/" + Constants.CallerUtils.FOLDER_NAME
            + "/" + Constants.CallerUtils.OUTGOING_FOLDER_NAME;
    private static final String SD_CARD_INCOMING_FOLDER = "/sdcard/" + Constants.CallerUtils.FOLDER_NAME
            + "/" + Constants.CallerUtils.INCOMING_FOLDER_NAME;

    private static final String OUTGOING_FOLDER = Environment.getExternalStorageDirectory()
            + "/" + Constants.CallerUtils.FOLDER_NAME
            + "/" + Constants.CallerUtils.OUTGOING_FOLDER_NAME;
    private static final String INCOMING_FOLDER = Environment.getExternalStorageDirectory()
            +"/"+ Constants.CallerUtils.FOLDER_NAME
            + "/" + Constants.CallerUtils.INCOMING_FOLDER_NAME;

    private File directory;

    /**
     * When receive the Context and intent check the
     * SD CARD availability
     * @param context
     * @param intent
     * */
    @Override
    public void onReceive(Context context, Intent intent) {
        Log.i(TAG, "Cleanup Invoke...!");
        Boolean isSDPresent = android.os.Environment.getExternalStorageState().equals(android.os.Environment.MEDIA_MOUNTED);
        Boolean isSDSupportedDevice = Environment.isExternalStorageRemovable();
        String out = new SimpleDateFormat("dd-MM-yyyy:hh-mm-ss").format(new Date());
        if (isSDPresent && isSDSupportedDevice) {
            incomingCleanup(SD_CARD_INCOMING_FOLDER);
            outgoingCleanup(SD_CARD_OUTGOING_FOLDER);
        } else {
            incomingCleanup(INCOMING_FOLDER);
            outgoingCleanup(OUTGOING_FOLDER);
        }
    }

    /**
     * This method gets all the incoming records
     * from the device and compare with expire day
     * and if its expired then delete
     * @param path get the incoming file located path
     * */
    private void incomingCleanup(String path) {
        directory = new File(path);
        File[] files = directory.listFiles();
        if(files!=null) {
            for (File file : files) {
                String[] split = file.getName().toString().split(":");
                Log.i(TAG, file.getName() + getDateDifferent(split[1].trim()));
                if (getDateDifferent(split[1]) >= Constants.CallerUtils.CLEAN_UP_DAYS) {
                    file.delete();
                }
            }
        }
    }

    /**
     * This method gets all the outgoing records
     * from the device and compare with expire day
     * and if its expired then delete
     * @param path get the outgoing file located path
     * */
    private void outgoingCleanup(String path) {
        directory = new File(path);
        File[] files = directory.listFiles();
        if(files!=null) {
            for (File file : files) {
                String[] split = file.getName().toString().split(":");
                Log.i(TAG, file.getName() + getDateDifferent(split[1].trim()));
                if (getDateDifferent(split[1]) >= Constants.CallerUtils.CLEAN_UP_DAYS) {
                    file.delete();
                }
            }
        }
    }

    /**
     * Get the Current Date and Time
     * @return - Send the Date and Time dd-MM-yyyy:hh-mm-ss format.
     */
//    private String getCurrentDateAndTime() {
//        DateFormat dateFormat = new SimpleDateFormat("dd-MM-yyyy");
//        Date date = Calendar.getInstance().getTime();
//        return dateFormat.format(date);
//    }

    /**
     * Compare with the file created date and
     * current date
     * @return days difference
     * @param date get the file created date
     * */
    private int getDateDifferent(String date){
        SimpleDateFormat formatter = new SimpleDateFormat("dd-MM-yyyy");
        try {
            Date fileDate = formatter.parse(date);
            Date currentDate = formatter.parse(CommonUtils.getCurrentDateAndTime("dd-MM-yyyy"));
            long difference = currentDate.getTime() - fileDate.getTime();
            if (difference < 0) {
                difference = currentDate.getTime() - fileDate.getTime();
            }
            int days = (int) (difference / (1000 * 60 * 60 * 24));
            int hours = (int) ((difference - (1000 * 60 * 60 * 24 * days)) / (1000 * 60 * 60));
            int min = (int) (difference - (1000 * 60 * 60 * 24 * days) - (1000 * 60 * 60 * hours)) / (1000 * 60);
            return days;
        } catch (ParseException e) {
            e.printStackTrace();
        }
        return 0;
    }
}
