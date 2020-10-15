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
package org.wso2.iot.agent.activities;

import android.Manifest;
import android.annotation.SuppressLint;
import android.annotation.TargetApi;
import android.app.Activity;
import android.content.Context;
import android.content.pm.PackageManager;
import android.net.ConnectivityManager;
import android.os.AsyncTask;
import android.os.Build;
import android.os.Bundle;
import android.telephony.TelephonyManager;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.core.app.ActivityCompat;
import androidx.core.widget.NestedScrollView;
import androidx.recyclerview.widget.DividerItemDecoration;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.github.lzyzsd.circleprogress.ArcProgress;

import org.wso2.iot.agent.AndroidAgentException;
import org.wso2.iot.agent.R;
import org.wso2.iot.agent.adapters.AppInfoRecycleViewAdapter;
import org.wso2.iot.agent.adapters.DeviceInfoRecycleViewAdapter;
import org.wso2.iot.agent.api.ApplicationManager;
import org.wso2.iot.agent.api.DeviceInfo;
import org.wso2.iot.agent.api.DeviceState;
import org.wso2.iot.agent.beans.DataUsageHistory;
import org.wso2.iot.agent.beans.DataUsagePolicyApp;
import org.wso2.iot.agent.beans.DataUsageRule;
import org.wso2.iot.agent.beans.DeviceAppInfo;
import org.wso2.iot.agent.beans.DeviceAppInfoHolder;
import org.wso2.iot.agent.beans.DeviceInfoHolder;
import org.wso2.iot.agent.events.EventAlarmReceiver;
import org.wso2.iot.agent.events.listeners.RuntimeStateListener;
import org.wso2.iot.agent.services.DataUsageDBService;
import org.wso2.iot.agent.utils.CommonUtils;
import org.wso2.iot.agent.utils.Constants;

import java.lang.ref.WeakReference;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Activity which displays device information.
 */
public class DisplayAppInfoActivity extends Activity {

    private static final String TAG = DisplayAppInfoActivity.class.getName();
    private List<DeviceAppInfoHolder> itemList;
    private boolean firstTime = true;
    RecyclerView recyclerView;
    ProgressBar appLoadingProgress;



    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_display_app_info);


        recyclerView = findViewById(R.id.deviceInfoRecycleView);
        appLoadingProgress = findViewById(R.id.appLoadingProgress);

        ViewTreeObserver vto = recyclerView.getViewTreeObserver();
        vto.addOnGlobalLayoutListener(new ViewTreeObserver.OnGlobalLayoutListener() {
            @Override
            public void onGlobalLayout() {
                if (recyclerView.getChildCount() > 5 && DisplayAppInfoActivity.this.firstTime){
                    DisplayAppInfoActivity.this.firstTime = false;
                    appLoadingProgress.setVisibility(View.GONE);
                }
            }
        });

        new RuntimeListenerTask(this, 1).execute();

    }

    private class RuntimeListenerTask extends AsyncTask<Void, Void, Integer> {

        private final WeakReference<Context> contextReference;
        private final int requestCode;

        RuntimeListenerTask(Context context, int requestCode) {
            this.contextReference = new WeakReference<>(context);
            this.requestCode = requestCode;
        }

        @Override
        protected Integer doInBackground(Void... params) {
            DisplayAppInfoActivity.this.initializeData();
            AppInfoRecycleViewAdapter deviceInfoRecycleViewAdapter = new AppInfoRecycleViewAdapter(contextReference.get(), itemList);
            LinearLayoutManager linearLayoutManager = new LinearLayoutManager(contextReference.get());
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    linearLayoutManager.setOrientation(RecyclerView.VERTICAL);
                    recyclerView.setNestedScrollingEnabled(false);
                    recyclerView.setLayoutManager(linearLayoutManager);
                    recyclerView.setAdapter(deviceInfoRecycleViewAdapter);
                    DividerItemDecoration dividerItemDecoration = new DividerItemDecoration(recyclerView.getContext(),
                            linearLayoutManager.getOrientation());
                    recyclerView.addItemDecoration(dividerItemDecoration);
                }
            });


            return requestCode;
        }

        @Override
        protected void onPostExecute(Integer reqCode) {
        }
    }

    // TODO: delete this
    private void initializeData() {
        itemList = new ArrayList<>();

        DataUsageDBService dataUsageDBService = DataUsageDBService.getInstance(this);
        DataUsageHistory dataUsageHistory = dataUsageDBService.getAppUsage("com.google.android.youtube");
        DeviceAppInfo app = new DeviceAppInfo();
        app.setPackagename("com.google.android.youtube");
        app.setAppname("Youtube");
        DeviceAppInfoHolder holder = new DeviceAppInfoHolder(app, dataUsageHistory);
        itemList.add(holder);

    }

    //TODO: uncomment
//    private void initializeData() {
//        itemList = new ArrayList<>();
//        ApplicationManager applicationManager = new ApplicationManager(this.getApplicationContext());
//        ArrayList<DeviceAppInfo> apps = new ArrayList<>(applicationManager.getInstalledApps().values());
//
//        DataUsageDBService dataUsageDBService = DataUsageDBService.getInstance(this);
//        List<DataUsageHistory> storedAppUsage = dataUsageDBService.getAllAppUsage();
//        if (storedAppUsage == null) { // Do data in DB yet
//            for (DeviceAppInfo app : apps) {
//                DeviceAppInfoHolder holder = new DeviceAppInfoHolder(app, null);
//                itemList.add(holder);
//            }
//        } else {
//            for (DataUsageHistory dataUsageHistory : storedAppUsage) {
//                    for (DeviceAppInfo app : apps) {
//                        if (dataUsageHistory.getPackageName().equals(app.getPackagename())) {
//                            DeviceAppInfoHolder holder = new DeviceAppInfoHolder(app, dataUsageHistory);
//                            itemList.add(holder);
//                        }
//                    }
//            }
//        }
//    }


}
