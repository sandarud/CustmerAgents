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
import org.wso2.iot.agent.utils.DatabaseHelper;

import java.util.ArrayList;
import java.util.List;

/**
 * This class represents the key operations associated with persisting app usage information.
 */
public class AppUsageDAO {

    private SQLiteDatabase db;
    private final DatabaseHelper dbHelper;

    public AppUsageDAO(Context context) {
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
    public void addOrReplaceData(List<DataUsageHistory> usageHistory) {
        ContentValues values = new ContentValues();
        for (DataUsageHistory dataUsageHistory : usageHistory) {
            values.put("package_name", dataUsageHistory.getPackageName());
            values.put("last_updated", dataUsageHistory.getLastUpdated());
            values.put("mobile_last_total", dataUsageHistory.getMobileLastTotal());
            values.put("wifi_last_total", dataUsageHistory.getWifiLastTotal());
            values.put("mobile_daily_total", dataUsageHistory.getMobileDailyTotal());
            values.put("mobile_weekly_total", dataUsageHistory.getMobileWeeklyTotal());
            values.put("mobile_monthly_total", dataUsageHistory.getMobileMonthlyTotal());
            values.put("mobile_custom_range_total", dataUsageHistory.getMobileCustomRangeTotal());
            values.put("wifi_daily_total", dataUsageHistory.getWifiDailyTotal());
            values.put("wifi_weekly_total", dataUsageHistory.getWifiWeeklyTotal());
            values.put("wifi_monthly_total", dataUsageHistory.getWifiMonthlyTotal());
            values.put("wifi_custom_range_total", dataUsageHistory.getWifiCustomRangeTotal());
            db.replace("app_data_usage", null, values);
        }
    }

    public DataUsageHistory getPackage(String packageName) {
        Cursor result =  db.rawQuery("SELECT * FROM app_data_usage WHERE package_name = '" + packageName +"'", null);
        if (result.getCount() > 0) {
            result.moveToFirst();
            return cursorToDataUsage(result);
        }
        return null;
    }

    public List<DataUsageHistory> getAllApps() {
        Cursor result =  db.rawQuery("SELECT * FROM app_data_usage", null);
        if (result.getCount() > 0) {
            return cursorToDataUsages(result);
        }
        return null;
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

//    public void updateNotification(int id, Notification.Status status) {
//        ContentValues args = new ContentValues();
//        args.put(Constants.NotificationTable.STATUS, status.toString());
//        args.put(Constants.NotificationTable.RESPONSE_TIME, Calendar.getInstance().getTime().toString());
//        db.update(Constants.NotificationTable.NAME, args, "id" + "=" + id, null);
//    }
//
//    public List<Notification> getAllDismissedNotifications() {
//        List<Notification> notifications = new ArrayList<>();
//        Cursor result = db.rawQuery("SELECT * FROM " + Constants.NotificationTable.NAME + " WHERE status = 'DISMISSED'", null);
//        result.moveToFirst();
//        while (!result.isAfterLast()) {
//            Notification comment = cursorToNotification(result);
//            notifications.add(comment);
//            result.moveToNext();
//        }
//        result.close();
//        return notifications;
//    }

    private DataUsageHistory cursorToDataUsage(Cursor cursor) {
        DataUsageHistory dataUsage = new DataUsageHistory();
        dataUsage.setPackageName(cursor.getString(cursor.getColumnIndex("package_name")));
        dataUsage.setLastUpdated(cursor.getLong(cursor.getColumnIndex("last_updated")));
        dataUsage.setMobileLastTotal(cursor.getLong(cursor.getColumnIndex("mobile_last_total")));
        dataUsage.setWifiLastTotal(cursor.getLong(cursor.getColumnIndex("wifi_last_total")));
        dataUsage.setMobileDailyTotal(cursor.getLong(cursor.getColumnIndex("mobile_daily_total")));
        dataUsage.setMobileWeeklyTotal(cursor.getLong(cursor.getColumnIndex("mobile_weekly_total")));
        dataUsage.setMobileMonthlyTotal(cursor.getLong(cursor.getColumnIndex("mobile_monthly_total")));
        dataUsage.setMobileCustomRangeTotal(cursor.getLong(cursor.getColumnIndex("mobile_custom_range_total")));
        dataUsage.setWifiDailyTotal(cursor.getLong(cursor.getColumnIndex("wifi_daily_total")));
        dataUsage.setWifiWeeklyTotal(cursor.getLong(cursor.getColumnIndex("wifi_weekly_total")));
        dataUsage.setWifiMonthlyTotal(cursor.getLong(cursor.getColumnIndex("wifi_monthly_total")));
        dataUsage.setWifiCustomRangeTotal(cursor.getLong(cursor.getColumnIndex("wifi_custom_range_total")));
        cursor.close();
        return dataUsage;
    }

    private List<DataUsageHistory> cursorToDataUsages(Cursor cursor) {
        List<DataUsageHistory> results = new ArrayList<>();
        try {
            while (cursor.moveToNext()) {
                DataUsageHistory dataUsage = new DataUsageHistory();
                dataUsage.setPackageName(cursor.getString(cursor.getColumnIndex("package_name")));
                dataUsage.setLastUpdated(cursor.getLong(cursor.getColumnIndex("last_updated")));
                dataUsage.setMobileLastTotal(cursor.getLong(cursor.getColumnIndex("mobile_last_total")));
                dataUsage.setWifiLastTotal(cursor.getLong(cursor.getColumnIndex("wifi_last_total")));
                dataUsage.setMobileDailyTotal(cursor.getLong(cursor.getColumnIndex("mobile_daily_total")));
                dataUsage.setMobileWeeklyTotal(cursor.getLong(cursor.getColumnIndex("mobile_weekly_total")));
                dataUsage.setMobileMonthlyTotal(cursor.getLong(cursor.getColumnIndex("mobile_monthly_total")));
                dataUsage.setMobileCustomRangeTotal(cursor.getLong(cursor.getColumnIndex("mobile_custom_range_total")));
                dataUsage.setWifiDailyTotal(cursor.getLong(cursor.getColumnIndex("wifi_daily_total")));
                dataUsage.setWifiWeeklyTotal(cursor.getLong(cursor.getColumnIndex("wifi_weekly_total")));
                dataUsage.setWifiMonthlyTotal(cursor.getLong(cursor.getColumnIndex("wifi_monthly_total")));
                dataUsage.setWifiCustomRangeTotal(cursor.getLong(cursor.getColumnIndex("wifi_custom_range_total")));
                results.add(dataUsage);
            }
        } finally {
            cursor.close();
        }
        return results;
    }

}
