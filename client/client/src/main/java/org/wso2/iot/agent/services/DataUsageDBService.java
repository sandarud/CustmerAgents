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

import android.content.Context;
import android.util.Log;

import org.wso2.iot.agent.beans.DataUsageHistory;
import org.wso2.iot.agent.dao.AppUsageDAO;

import java.util.List;

public class DataUsageDBService {

    private static DataUsageDBService dataUsageDBService;
    private final AppUsageDAO appUsageDAO;

    private static final String TAG = DataUsageDBService.class.getSimpleName();

    private DataUsageDBService(Context context) {
        appUsageDAO = new AppUsageDAO(context.getApplicationContext());
    }

    public static DataUsageDBService getInstance(Context context) {
        if (dataUsageDBService == null) {
            synchronized (DataUsageDBService.class) {
                if (dataUsageDBService == null) {
                    dataUsageDBService = new DataUsageDBService(context);
                }
            }
        }
        return dataUsageDBService;
    }

    public void addAppUsages(List<DataUsageHistory> usageHistory, Context context) {
        Log.d(TAG, "Inserting app usages");
        try {
            appUsageDAO.open();
            appUsageDAO.addOrReplaceData(usageHistory);
        } finally {
            appUsageDAO.close();
        }
    }

    public DataUsageHistory getAppUsage(String packageName) {
        try {
            appUsageDAO.open();
            return appUsageDAO.getPackage(packageName);
        } finally {
            appUsageDAO.close();
        }
    }

    public List<DataUsageHistory> getAllAppUsage() {
        try {
            appUsageDAO.open();
            return appUsageDAO.getAllApps();
        } finally {
            appUsageDAO.close();
        }
    }

    public void resetBillingCycle(long date) {
        try {
            Log.w(TAG, "Resetting billing date to " + date);
            appUsageDAO.open();
            appUsageDAO.resetBillingCycle(date);
        } finally {
            appUsageDAO.close();
        }
    }

    public int resetCounters() {
        try {
            Log.w(TAG, "Resetting wifi and mobile counters");
            appUsageDAO.open();
            return appUsageDAO.setCounters(0, 0);
        } finally {
            appUsageDAO.close();
        }
    }
}
