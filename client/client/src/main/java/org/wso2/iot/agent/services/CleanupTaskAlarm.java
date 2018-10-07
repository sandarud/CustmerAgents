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
import android.os.Environment;
import android.util.Log;

import org.wso2.iot.agent.utils.Constants;

import java.io.File;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

/**
 * This is a Alarm Listener class
 * This class trigger every 00:00 pm and get
 * all the incoming and outgoing call records and
 * if records are expired then delete if from the device
 * Ex: if records older than 7 days it will be removed
 * */
public class CleanupTaskAlarm extends BroadcastReceiver {

    private static final String TAG = CleanupTaskAlarm.class.getName();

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
     * */
    @Override
    public void onReceive(Context context, Intent intent) {
        Log.i(TAG, "Cleanup Invoke...!");
        Boolean isSDPresent = android.os.Environment.getExternalStorageState().equals(android.os.Environment.MEDIA_MOUNTED);
        if (isSDPresent) {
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
                String[] split = file.getName().split(":");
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
                String[] split = file.getName().split(":");
                Log.i(TAG, file.getName() + getDateDifferent(split[1].trim()));
                if (getDateDifferent(split[1]) >= Constants.CallerUtils.CLEAN_UP_DAYS) {
                    file.delete();
                }
            }
        }
    }

    /**
     * Compare with the file created date and
     * current date
     * @return days difference
     * @param date get the file created date
     * */
    private int getDateDifferent(String date){
        SimpleDateFormat formatter = new SimpleDateFormat("dd-MM-yyyy", Locale.getDefault());
        try {
            Date fileDate = formatter.parse(date);
            Date currentDate = Calendar.getInstance().getTime();
            long difference = currentDate.getTime() - fileDate.getTime();
            if (difference < 0) {
                difference = currentDate.getTime() - fileDate.getTime();
            }
            return (int) (difference / (1000 * 60 * 60 * 24));
        } catch (ParseException e) {
            e.printStackTrace();
        }
        return 0;
    }
}
