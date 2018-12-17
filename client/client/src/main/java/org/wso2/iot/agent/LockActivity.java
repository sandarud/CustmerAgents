/* Copyright (c) 2018, Entgra (Pvt) Ltd. (http://www.wso2.org) All Rights Reserved.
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

package org.wso2.iot.agent;

import android.annotation.TargetApi;
import android.os.Build;
import android.util.Log;
import android.view.Window;
import android.view.WindowManager;

import android.app.Activity;
import android.os.Bundle;
import android.widget.TextView;
import android.widget.Toast;
import org.wso2.iot.agent.utils.Constants;

/**
 * This activity is used to lock the device.
 * LockActivty only works if agent is registered as the device owner.
 *
 */
public class LockActivity extends Activity {

    private static final String TAG = LockActivity.class.getSimpleName();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN,
                             WindowManager.LayoutParams.FLAG_FULLSCREEN);
        setContentView(R.layout.activity_lock);

        Bundle extras = getIntent().getExtras();

        enablePinnedActivity();

        TextView adminMessage = findViewById(R.id.admin_message);
        if (extras.getString(Constants.ADMIN_MESSAGE) != null) {
            adminMessage.setText(extras.getString(Constants.ADMIN_MESSAGE));
        }
    }

    @Override
    protected void onPostCreate(Bundle savedInstanceState) {
        super.onPostCreate(savedInstanceState);
    }

    @TargetApi(Build.VERSION_CODES.LOLLIPOP)
    private void enablePinnedActivity() {
        startLockTask();
        if (Constants.DEBUG_MODE_ENABLED) {
            Log.d(TAG, "Hard lock is enabled");
        }
    }

    @Override
    public void onBackPressed() {
        Toast.makeText(this, "Device is locked", Toast.LENGTH_LONG).show();
    }

}
