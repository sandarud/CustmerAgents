/*
 * Copyright (c) 2014, WSO2 Inc. (http://www.wso2.org) All Rights Reserved.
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

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import androidx.core.content.ContextCompat;
import androidx.appcompat.app.AppCompatActivity;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.View.OnClickListener;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;

import org.apache.commons.lang3.StringUtils;
import org.wso2.iot.agent.R;
import org.wso2.iot.agent.utils.CommonUtils;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;

/**
 * This the the activity that is used to capture the server's host name.
 */
public class ServerConfigsActivity extends AppCompatActivity {

	private EditText editTextServerIP;
	private Button btnStartRegistration;
	private Context context;

	@Override
	protected void onCreate(Bundle savedInstanceState) {
		super.onCreate(savedInstanceState);

		if (Preference.getString(this, Constants.PreferenceFlag.SHARED_DEFAULT_HOST) != null) {
			CommonUtils.saveHostDetails(this, Preference.getString(this, Constants.PreferenceFlag.SHARED_DEFAULT_HOST));
		}

		//noinspection ConstantConditions
		if (Constants.OWNERSHIP_COSU
				.equals(Preference.getString(this, Constants.PreferenceFlag.SHARED_DEFAULT_OWNERSHIP))) {
			Intent intent = new Intent(ServerConfigsActivity.this, KioskActivity.class);
			intent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
			startActivity(intent);
			finish();
		} else if (Preference.getString(this,Constants.PreferenceFlag.SHARED_DEFAULT_HOST) != null) {
			startAuthenticationActivity();
			finish();
		}

		setContentView(R.layout.activity_server_configs);

		context = this.getApplicationContext();
		editTextServerIP = findViewById(R.id.editTextServerIP);
		btnStartRegistration = findViewById(R.id.btnStartRegistration);

		btnStartRegistration.setOnClickListener(new OnClickListener() {
			@Override
			public void onClick(View v) {
				if (!editTextServerIP.getText().toString().trim().isEmpty()) {
					String host = editTextServerIP.getText().toString().trim();
					CommonUtils.saveHostDetails(context, host);
					startAuthenticationActivity();
				} else {
					Toast.makeText(context.getApplicationContext(),
							getResources().getString(
									R.string.toast_message_enter_server_address),
							Toast.LENGTH_LONG).show();
				}
			}
		});

		btnStartRegistration.setVisibility(View.VISIBLE);
		editTextServerIP.setVisibility(View.VISIBLE);
		String serverUrl = CommonUtils.getServerURL(this);
		// check if we have the IP saved previously.
		if (StringUtils.isNoneEmpty(serverUrl)) {
			editTextServerIP.setText(serverUrl);
			btnStartRegistration.setBackgroundResource(R.drawable.btn_orange);
			btnStartRegistration.setTextColor(ContextCompat.getColor(this, R.color.white));
			btnStartRegistration.setEnabled(true);
			btnStartRegistration.invalidate();
		}

        if (Preference.getBoolean(context, Constants.PreferenceFlag.REGISTERED)) {
			//noinspection ConstantConditions
			if (Constants.OWNERSHIP_COSU.equals(Preference.getString(this,Constants.PreferenceFlag.SHARED_DEFAULT_OWNERSHIP))) {
				Intent intent = new Intent(ServerConfigsActivity.this, KioskActivity.class);
				intent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
				startActivity(intent);
			} else {
				Intent intent = new Intent(ServerConfigsActivity.this, AlreadyRegisteredActivity.class);
				intent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
				startActivity(intent);
			}
			finish();
		}

		editTextServerIP.addTextChangedListener(new TextWatcher() {
			@Override
			public void beforeTextChanged(CharSequence s, int start, int count, int after) {
			}

			@Override
			public void onTextChanged(CharSequence s, int start, int before, int count) {
				enableSubmitIfReady();
			}

			@Override
			public void afterTextChanged(Editable s) {
				enableSubmitIfReady();
			}
		});
	}

	/**
	 * Validation done to see if the server IP field is properly
	 * entered.
	 */
	private void enableSubmitIfReady() {

		boolean isReady = false;

		if (editTextServerIP.getText().toString().length() >= 1) {
			isReady = true;
		}

		if (isReady) {
			btnStartRegistration.setBackgroundResource(R.drawable.btn_orange);
			btnStartRegistration.setTextColor(ContextCompat.getColor(this, R.color.white));
			btnStartRegistration.setEnabled(true);
		} else {
			btnStartRegistration.setBackgroundResource(R.drawable.btn_grey);
			btnStartRegistration.setTextColor(ContextCompat.getColor(this, R.color.black));
			btnStartRegistration.setEnabled(false);
		}
		btnStartRegistration.invalidate();
	}

	/**
	 * This method is called to open AuthenticationActivity.
	 */
	private void startAuthenticationActivity() {
		Intent intent = new Intent(ServerConfigsActivity.this, AuthenticationActivity.class);
		intent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
		startActivity(intent);
	}

	@Override
	protected void onDestroy() {
		context = null;
		super.onDestroy();
	}
}
