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

package org.wso2.iot.agent.dao;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.SQLException;
import android.database.sqlite.SQLiteDatabase;

import org.wso2.iot.agent.beans.DataUsageHistory;
import org.wso2.iot.agent.beans.ScreenUsageStatus;
import org.wso2.iot.agent.utils.DatabaseHelper;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

/**
 * This class represents the key operations associated with persisting app usage information.
 */
public class AppScreenUsageDAO {

    private SQLiteDatabase db;
    private final DatabaseHelper dbHelper;

    public AppScreenUsageDAO(Context context) {
        dbHelper = new DatabaseHelper(context);
    }

    public synchronized void open() throws SQLException {
        db = dbHelper.getWritableDatabase();
        if(db != null){
            db.beginTransaction();
        }
    }

    public void close() {
        if(db != null && db.isOpen()){
            db.setTransactionSuccessful();
            db.endTransaction();
        }
    }
    public void addOrReplaceData(List<ScreenUsageStatus> usageHistory) {
        ContentValues values = new ContentValues();
        for (ScreenUsageStatus screenUsageHistory : usageHistory) {
            values.put("package_name", screenUsageHistory.getPackageName());
            values.put("last_cycle_time", screenUsageHistory.getLastCycleTime());
            values.put("last_cycle_state", screenUsageHistory.getLastCycleState());
            values.put("last_foreground_event_time", screenUsageHistory.getLastForegroundEventTime());
            values.put("hourly_total", screenUsageHistory.getUsageHourly());
            values.put("daily_total", screenUsageHistory.getUsageDaily());
            values.put("weekly_total", screenUsageHistory.getUsageWeekly());
            values.put("monthly_total", screenUsageHistory.getUsageMonthly());
            values.put("custom_total", screenUsageHistory.getUsageCustom());
            db.replace("app_screen_usage", null, values);
        }
    }

//    public ScreenUsageStatus getPackage(String packageName) {
//        Cursor result =  db.rawQuery("SELECT * FROM app_screen_usage WHERE package_name = '" + packageName +"'", null);
//        if (result.getCount() > 0) {
//            result.moveToFirst();
//            return cursorToDataUsage(result);
//        }
//        return null;
//    }

    public HashMap<String, ScreenUsageStatus> getAllApps() {
        Cursor result =  db.rawQuery("SELECT * FROM app_screen_usage", null);
        if (result.getCount() > 0) {
            return cursorToDataUsages(result);
        }
        return new HashMap<>();
    }

//    private ScreenUsageStatus cursorToDataUsage(Cursor cursor) {
//        ScreenUsageStatus dataUsage = new ScreenUsageStatus();
//        dataUsage.setPackageName(cursor.getString(cursor.getColumnIndex("package_name")));
//        dataUsage.setLastUpdated(cursor.getLong(cursor.getColumnIndex("last_updated")));
//        dataUsage.setMobileLastTotal(cursor.getLong(cursor.getColumnIndex("mobile_last_total")));
//        dataUsage.setWifiLastTotal(cursor.getLong(cursor.getColumnIndex("wifi_last_total")));
//        dataUsage.setMobileDailyTotal(cursor.getLong(cursor.getColumnIndex("mobile_daily_total")));
//        dataUsage.setMobileWeeklyTotal(cursor.getLong(cursor.getColumnIndex("mobile_weekly_total")));
//        dataUsage.setMobileMonthlyTotal(cursor.getLong(cursor.getColumnIndex("mobile_monthly_total")));
//        dataUsage.setMobileCustomRangeTotal(cursor.getLong(cursor.getColumnIndex("mobile_custom_range_total")));
//        dataUsage.setWifiDailyTotal(cursor.getLong(cursor.getColumnIndex("wifi_daily_total")));
//        dataUsage.setWifiWeeklyTotal(cursor.getLong(cursor.getColumnIndex("wifi_weekly_total")));
//        dataUsage.setWifiMonthlyTotal(cursor.getLong(cursor.getColumnIndex("wifi_monthly_total")));
//        dataUsage.setWifiCustomRangeTotal(cursor.getLong(cursor.getColumnIndex("wifi_custom_range_total")));
//        cursor.close();
//        return dataUsage;
//    }

    private HashMap<String, ScreenUsageStatus> cursorToDataUsages(Cursor cursor) {
        HashMap<String, ScreenUsageStatus> calculatedPackages = new HashMap<>();
        try {
            while (cursor.moveToNext()) {
                String packageName = cursor
                        .getString(cursor.getColumnIndex("package_name"));
                ScreenUsageStatus screenUsageStatus = new ScreenUsageStatus(packageName);
                screenUsageStatus.setLastCycleTime(cursor.getLong(cursor
                        .getColumnIndex("last_cycle_time")));
                screenUsageStatus.setLastCycleState(cursor
                        .getInt(cursor.getColumnIndex("last_cycle_state")));
                screenUsageStatus.setLastForegroundEventTime(cursor
                        .getLong(cursor.getColumnIndex("last_foreground_event_time")));
                screenUsageStatus.setUsageHourly(cursor
                        .getLong(cursor.getColumnIndex("hourly_total")));
                screenUsageStatus.setUsageDaily(cursor
                        .getLong(cursor.getColumnIndex("daily_total")));
                screenUsageStatus.setUsageWeekly(cursor
                        .getLong(cursor.getColumnIndex("weekly_total")));
                screenUsageStatus.setUsageMonthly(cursor
                        .getLong(cursor.getColumnIndex("monthly_total")));
                screenUsageStatus.setUsageCustom(cursor
                        .getLong(cursor.getColumnIndex("custom_total")));

                calculatedPackages.put(packageName, screenUsageStatus);
            }
        } finally {
            cursor.close();
        }
        return calculatedPackages;
    }



    public void resetBillingCycle(long billingCycle) {
        ContentValues args = new ContentValues();
        args.put("wifi_custom_range_total", billingCycle);
        args.put("wifi_custom_range_total", billingCycle);
        db.update("APP_DATA_USAGE", args,null, null);
    }

    public int setCounters(long mobile, long wifi) {
        ContentValues args = new ContentValues();
        args.put("mobile_last_total", mobile);
        args.put("wifi_last_total", wifi);
        return db.update("APP_DATA_USAGE", args,null, null);
    }

}
