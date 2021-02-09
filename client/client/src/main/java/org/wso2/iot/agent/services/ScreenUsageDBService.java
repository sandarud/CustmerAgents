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
import org.wso2.iot.agent.beans.ScreenUsageStatus;
import org.wso2.iot.agent.dao.AppScreenUsageDAO;
import org.wso2.iot.agent.dao.AppUsageDAO;

import java.util.HashMap;
import java.util.List;

public class ScreenUsageDBService {

    private static ScreenUsageDBService dataUsageDBService;
    private final AppScreenUsageDAO appUsageDAO;

    private static final String TAG = ScreenUsageDBService.class.getSimpleName();

    private ScreenUsageDBService(Context context) {
        appUsageDAO = new AppScreenUsageDAO(context.getApplicationContext());
    }

    public static ScreenUsageDBService getInstance(Context context) {
        if (dataUsageDBService == null) {
            synchronized (ScreenUsageDBService.class) {
                if (dataUsageDBService == null) {
                    dataUsageDBService = new ScreenUsageDBService(context);
                }
            }
        }
        return dataUsageDBService;
    }

    public void addAppUsages(List<ScreenUsageStatus> usageHistory, Context context) {
        Log.d(TAG, "Inserting app screen usages");
        try {
            appUsageDAO.open();
            appUsageDAO.addOrReplaceData(usageHistory);
        } finally {
            appUsageDAO.close();
        }
    }

    public HashMap<String, ScreenUsageStatus> getAllAppUsage() {
        try {
            appUsageDAO.open();
            return appUsageDAO.getAllApps();
        } finally {
            appUsageDAO.close();
        }
    }
}
