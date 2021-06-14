/*
 * Copyright (C) 2021. Entgra (Pvt) Ltd, https://entgra.io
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

import org.wso2.iot.agent.beans.ServerOperation;
import org.wso2.iot.agent.utils.DatabaseHelper;

import java.util.ArrayList;
import java.util.List;

/**
 * This class represents the key operations associated with persisting app usage information.
 */
public class OperationDAO {

    private SQLiteDatabase db;
    private final DatabaseHelper dbHelper;

    public OperationDAO(Context context) {
        dbHelper = new DatabaseHelper(context);
    }

    public synchronized void open() throws SQLException {
        db = dbHelper.getWritableDatabase();
        if (db != null) {
            db.beginTransaction();
        }
    }

    public void close() {
        if (db != null && db.isOpen()) {
            db.setTransactionSuccessful();
            db.endTransaction();
        }
    }

    public void remove(int operationId) {
        db.delete("operation", "operation_id = ?"
                + operationId, new String[]{Integer.toString(operationId)});
    }

    public void add(ServerOperation operation) {
        ContentValues values = new ContentValues();
        values.put("operation_id", operation.getOperationId());
        values.put("operation_code", operation.getOperationCode());
        values.put("operation_status", operation.getOperationStatus());
        values.put("operation_response", operation.getOperationResponse());
        values.put("payload", operation.getPayload());
        values.put("server_update_status", operation.getServerUpdateStatus());
        values.put("update_time", operation.getUpdateTime());
        values.put("received_time", operation.getReceivedTime());
        db.replace("operation", null, values);
    }

    public List<ServerOperation> getOperationById(int id) {
        Cursor result = db.rawQuery("SELECT * FROM operation WHERE operation_id ='" + id + "'", null);
        if (result.getCount() > 0) {
            return cursorToDataUsages(result);
        }
        return null;
    }

    public ServerOperation getOperationByType(String code, String sentStatus) {
        Cursor result = db.rawQuery("SELECT * FROM operation WHERE server_update_status='"
                + sentStatus + "' AND operation_code='" + code + "' ORDER BY id DESC LIMIT 1", null);
        if (result.getCount() > 0) {
            return cursorToDataUsages(result).get(0);
        }
        return null;
    }

    public List<ServerOperation> getOperationsByType(String code, String sentStatus) {
        Cursor result = db.rawQuery("SELECT * FROM operation WHERE server_update_status='"
                + sentStatus + "' AND operation_code='" + code + "'", null);
        if (result.getCount() > 0) {
            return cursorToDataUsages(result);
        }
        return null;
    }

    public List<ServerOperation> getOperationsBySentStatus(String sentStatus) {
        Cursor result = db.rawQuery("SELECT * FROM operation WHERE server_update_status='"
                + sentStatus + "'", null);
        if (result.getCount() > 0) {
            return cursorToDataUsages(result);
        }
        return null;
    }

    public void changeServerUpdateStatus(List<ServerOperation> operations, String status) {
        ContentValues cv = new ContentValues();
        cv.put("server_update_status", status);
        for (ServerOperation operation : operations) {
            db.update("operation", cv, "operation_id = ?",
                    new String[]{String.valueOf(operation.getOperationId())});
        }
    }

    public void changeOperationStatus(List<String> ids, String status) {
        ContentValues cv = new ContentValues();
        cv.put("operation_status", status);
        for (String id : ids) {
            db.update("operation", cv, "operation_id = ?",
                    new String[]{String.valueOf(id)});
        }
    }

    public void deleteOperationByStatus(String status) {
        db.delete("operation", "server_update_status = ?", new String[]{status});
    }

    private List<ServerOperation> cursorToDataUsages(Cursor cursor) {
        List<ServerOperation> calculatedPackages = new ArrayList<>();
        try {
            while (cursor.moveToNext()) {
                ServerOperation serverOperation = new ServerOperation();
                serverOperation.setId(cursor.getInt(cursor
                        .getColumnIndex("id")));
                serverOperation.setOperationId(cursor.getInt(cursor
                        .getColumnIndex("operation_id")));
                serverOperation.setOperationCode(cursor.getString(cursor
                        .getColumnIndex("operation_code")));
                serverOperation.setOperationStatus(cursor.getString(cursor
                        .getColumnIndex("operation_status")));
                serverOperation.setOperationResponse(cursor.getString(cursor
                        .getColumnIndex("operation_response")));
                serverOperation.setPayload(cursor.getString(cursor
                        .getColumnIndex("payload")));
                serverOperation.setServerUpdateStatus(cursor.getString(cursor
                        .getColumnIndex("server_update_status")));
                serverOperation.setUpdateTime(cursor.getLong(cursor
                        .getColumnIndex("update_time")));
                serverOperation.setReceivedTime(cursor.getLong(cursor
                        .getColumnIndex("received_time")));
                calculatedPackages.add(serverOperation);
            }
        } finally {
            cursor.close();
        }
        return calculatedPackages;
    }

}
