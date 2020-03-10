/*
 * Copyright (c) 2017, WSO2 Inc. (http://www.wso2.org) All Rights Reserved.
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
package org.wso2.iot.agent.activities;

import android.app.Activity;
import android.content.Intent;
import android.media.projection.MediaProjectionManager;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.util.Log;
import android.widget.Toast;

import androidx.annotation.RequiresApi;

import org.wso2.iot.agent.services.GestureDispatchService;
import org.wso2.iot.agent.services.screenshare.ScreenSharingService;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;

import static org.wso2.iot.agent.utils.CommonUtils.checkAccessibilityServiceEnabled;

/**
 * Activity which is used to show alerts throughout the application.
 */
@RequiresApi(api = Build.VERSION_CODES.LOLLIPOP)
public class ScreenShareActivity extends Activity {

    private static final String TAG = ScreenShareActivity.class.getSimpleName();

    private static final int REQUEST_SCREEN_CAST = 59706;
    private int maxWidth = 0;
    private int maxHeight = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Bundle extras = getIntent().getExtras();
        if (extras != null) {
            this.maxWidth = extras.getInt(Constants.MAX_WIDTH, Constants.DEFAULT_SCREEN_CAPTURE_IMAGE_WIDTH);
            this.maxHeight = extras.getInt(Constants.MAX_HEIGHT, Constants.DEFAULT_SCREEN_CAPTURE_IMAGE_HEIGHT);
        }
        MediaProjectionManager mgr = (MediaProjectionManager) getSystemService(MEDIA_PROJECTION_SERVICE);
        if (mgr != null) {
            startActivityForResult(mgr.createScreenCaptureIntent(), REQUEST_SCREEN_CAST);
        } else {
            Log.e(TAG, "Medial Projection Manager unavailable");
        }
        //noinspection ConstantConditions
        if (Constants.OWNERSHIP_COSU
                .equals(Preference.getString(this, Constants.PreferenceFlag.SHARED_DEFAULT_OWNERSHIP))) {
            startLockTask();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode,
                                    Intent data) {
        if (requestCode == REQUEST_SCREEN_CAST) {
            if (resultCode == RESULT_OK) {
                Intent i = new Intent(this, ScreenSharingService.class)
                        .putExtra(ScreenSharingService.EXTRA_RESULT_CODE, resultCode)
                        .putExtra(ScreenSharingService.EXTRA_RESULT_INTENT, data)
                        .putExtra(Constants.MAX_WIDTH, maxWidth)
                        .putExtra(Constants.MAX_HEIGHT, maxHeight);
                startService(i);
                if (!checkAccessibilityServiceEnabled(this, GestureDispatchService.class)
                        && Constants.ASK_TO_ENABLE_ACCESSIBILITY_SERVICE) {
                    Toast.makeText(
                            this,
                            "Please turn on Accessibility Service",
                            Toast.LENGTH_LONG).show();
                    Intent intent = new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS);
                    startActivity(intent);
                }
            }
        }
        //noinspection ConstantConditions
        if (Constants.OWNERSHIP_COSU
                .equals(Preference.getString(this, Constants.PreferenceFlag.SHARED_DEFAULT_OWNERSHIP))) {
            Intent i = new Intent(this, KioskActivity.class);
            startActivity(i);
        }
        finish();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        //noinspection ConstantConditions
        if (Constants.OWNERSHIP_COSU
                .equals(Preference.getString(this, Constants.PreferenceFlag.SHARED_DEFAULT_OWNERSHIP))
                && Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            stopLockTask();
        }
    }
}
