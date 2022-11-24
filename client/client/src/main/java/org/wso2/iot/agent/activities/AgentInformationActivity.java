/*
 * Copyright (C) 2022. Entgra (Pvt) Ltd, https://entgra.io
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

import android.app.Activity;
import android.os.Bundle;

import androidx.recyclerview.widget.DividerItemDecoration;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import org.wso2.iot.agent.BuildConfig;
import org.wso2.iot.agent.R;
import org.wso2.iot.agent.adapters.DeviceInfoRecycleViewAdapter;
import org.wso2.iot.agent.api.DeviceInfo;
import org.wso2.iot.agent.beans.DeviceInfoHolder;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;


import java.util.ArrayList;
import java.util.List;


public class AgentInformationActivity extends Activity {

    private static final String TAG = AgentInformationActivity.class.getName();

    private List<DeviceInfoHolder> itemList;
    private DeviceInfo deviceInfo;
    private Bundle bundle;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_agent_information);

        bundle = getIntent().getExtras();
        deviceInfo = new DeviceInfo(this);

        initializeItems();
        initializeComponents();
    }

    private void initializeItems() {
        itemList = new ArrayList<>();

        itemList.add(new DeviceInfoHolder(R.drawable.android_filled_96, getResources().getString(R.string.txt_device_name),
                deviceInfo.getChangedDeviceName()));

        String username = Preference.getString(getApplicationContext(),
                Constants.PreferenceFlag.SHARED_PREF_USERNAME);
        if (username == null) {
            username = "N/A";
        }
        itemList.add(new DeviceInfoHolder(R.drawable.person, getResources().getString(R.string.txt_username),
                username));

        String versionText = BuildConfig.BUILD_TYPE + " v" + BuildConfig.VERSION_NAME
                + " (" + BuildConfig.VERSION_CODE + ") ";
        itemList.add(new DeviceInfoHolder(R.drawable.android_os_100, getResources().getString(R.string.txt_android_agent),
                versionText));

        String enrolmentTime = Preference.getString(getApplicationContext(),
                Constants.PreferenceFlag.SHARED_PREF_ENROLMENT_TIME);
        String enrolmentTimeView;

        if (enrolmentTime != null) {
            String[] enrolmentTimeWithout_milli = enrolmentTime.split("\\.");

            enrolmentTimeView = enrolmentTimeWithout_milli[0];
        } else {
            enrolmentTimeView = "N/A";
        }
        itemList.add(new DeviceInfoHolder(R.drawable.date, getResources().getString(R.string.txt_enrolment_date),
                enrolmentTimeView));
    }

    private void initializeComponents() {
        RecyclerView recyclerView = findViewById(R.id.deviceInfoRecycleView);
        DeviceInfoRecycleViewAdapter deviceInfoRecycleViewAdapter =
                new DeviceInfoRecycleViewAdapter(this, itemList, true);
        LinearLayoutManager linearLayoutManager = new LinearLayoutManager(this);
        linearLayoutManager.setOrientation(RecyclerView.VERTICAL);
        recyclerView.setNestedScrollingEnabled(false);
        recyclerView.setLayoutManager(linearLayoutManager);
        deviceInfoRecycleViewAdapter.setExtraBundle(bundle);// for inside adapter use
        recyclerView.setAdapter(deviceInfoRecycleViewAdapter);
        DividerItemDecoration dividerItemDecoration = new DividerItemDecoration(recyclerView.getContext(),
                linearLayoutManager.getOrientation());
        recyclerView.addItemDecoration(dividerItemDecoration);
    }
}