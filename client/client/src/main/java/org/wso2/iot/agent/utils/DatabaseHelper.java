/*
 * Copyright (c) 2016, WSO2 Inc. (http://www.wso2.org) All Rights Reserved.
 *
 * WSO2 Inc. licenses this file to you under the Apache License,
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
 *
 *
 *  Copyright (c) 2018, Entgra (Pvt) Ltd. (http://entgra.io) All Rights Reserved.
 *
 *  Entgra (Pvt) Ltd licenses this file to you under the Apache License,
 *  Version 2.0 (the "License"); you may not use this file except
 *  in compliance with the License.
 *  You may obtain a copy of the License at
 *
 *  http://www.apache.org/licenses/LICENSE-2.0
 *
 *  Unless required by applicable law or agreed to in writing,
 *  software distributed under the License is distributed on an
 *  "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 *  KIND, either express or implied. See the License for the
 *  specific language governing permissions and limitations
 *  under the License.
 */

package org.wso2.iot.agent.utils;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import android.util.Log;

/**
 * This class is used to create database for the agent app.
 */
public class DatabaseHelper extends SQLiteOpenHelper {

    private static final String TAG = DatabaseHelper.class.getSimpleName();

    private static final String DATABASE_NAME = "emm_db";
    private static final int DATABASE_VERSION = 3;

    // Information related to the notification table
    private static final String CREATE_NOTIFICATION_TABLE = "CREATE TABLE IF NOT EXISTS " + Constants.NotificationTable.NAME +
                                                            "(" + Constants.NotificationTable.ID + " integer primary key, " +
                                                            Constants.NotificationTable.MESSAGE_TITLE + " text not null, " +
                                                            Constants.NotificationTable.MESSAGE_TEXT + " text not null, " +
                                                            Constants.NotificationTable.RECEIVED_TIME + " text not null, " + // sqlite does not support date
                                                            Constants.NotificationTable.STATUS + " text, " +
                                                            Constants.NotificationTable.RESPONSE_TIME + " text)";
    private static final String DROP_NOTIFICATION_TABLE = "DROP TABLE IF EXISTS " + Constants.NotificationTable.NAME;
    private static final String DROP_APP_DATA_USAGE_TABLE = "DROP TABLE IF EXISTS APP_DATA_USAGE";
    private static final String DROP_OPERATION_TABLE = "DROP TABLE IF EXISTS OPERATION";

    private static final String CREATE_APP_DATA_USAGE_TABLE = "CREATE TABLE IF NOT EXISTS APP_DATA_USAGE (" +
            "  package_name TEXT primary key, " +
            "  last_updated REAL, " +
            "  mobile_last_total REAL, " +
            "  wifi_last_total REAL, " +
            "  mobile_daily_total REAL, " +
            "  mobile_weekly_total REAL, " +
            "  mobile_monthly_total REAL, " +
            "  wifi_daily_total REAL, " +
            "  wifi_weekly_total REAL, " +
            "  wifi_monthly_total REAL, " +
            "  wifi_custom_range_total REAL, " +
            "  mobile_custom_range_total REAL " +
            ");";

    private static final String CREATE_APP_SCREEN_USAGE_TABLE = "CREATE TABLE IF NOT EXISTS APP_SCREEN_USAGE (" +
            "  package_name TEXT primary key, " +
            "  last_cycle_time REAL, " +
            "  last_cycle_state TEXT, " +
            "  last_foreground_event_time REAL, " +
            "  hourly_total REAL, " +
            "  daily_total REAL, " +
            "  weekly_total REAL, " +
            "  monthly_total REAL, " +
            "  custom_total REAL " +
            ");";

    private static final String CREATE_OPERATION_TABLE = "CREATE TABLE IF NOT EXISTS OPERATION (" +
            "  id integer primary key, " +
            "  operation_id TEXT, " +
            "  operation_code TEXT, " +
            "  operation_status TEXT, " +
            "  operation_response TEXT, " +
            "  payload TEXT, " +
            "  server_update_status TEXT, " +
            "  update_time REAL, " +
            "  received_time REAL " +
            ");";

    public DatabaseHelper(Context context) {
        super(context, DATABASE_NAME, null, DATABASE_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        if (Constants.DEBUG_MODE_ENABLED) {
            Log.d(TAG, "Adding tables");
        }
        db.execSQL(CREATE_NOTIFICATION_TABLE);
        db.execSQL(CREATE_APP_DATA_USAGE_TABLE);
        db.execSQL(CREATE_APP_SCREEN_USAGE_TABLE);
        db.execSQL(CREATE_OPERATION_TABLE);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (Constants.DEBUG_MODE_ENABLED) {
            Log.d(TAG, "Upgrading tables");
        }
//        db.execSQL(DROP_APP_DATA_USAGE_TABLE);
//        db.execSQL(DROP_APP_DATA_USAGE_TABLE);
        onCreate(db);
    }

}
