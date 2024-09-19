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

import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.KeyEvent;
import android.view.View;
import android.view.View.OnClickListener;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.google.android.material.textfield.TextInputLayout;
import com.google.gson.Gson;

import org.wso2.iot.agent.AgentLogSender;
import org.wso2.iot.agent.R;
import org.wso2.iot.agent.file.browser.FileBrowserActivity;
import org.wso2.iot.agent.file.browser.FileBrowserRules;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;

import java.util.Calendar;

/**
 * Activity which handles PIN code setting/editing.
 */
public class PinCodeActivity extends AppCompatActivity {
	private EditText evPin;
	private EditText evReTypePin;
	private EditText evOldPin;
	private Button btnPin;
	private TextInputLayout inputLayoutOldPinCode;
	private String username;
	private String registrationId;
	private static final int TAG_BTN_SET_PIN = 0;
	private static int PIN_MIN_LENGTH = 4;
	private String fromActivity;
	private Context context;
	private String action;
	FileBrowserRules rules;

	@Override
	protected void onCreate(Bundle savedInstanceState) {
		super.onCreate(savedInstanceState);
		setContentView(R.layout.activity_pin_code);
		AgentLogSender.log(this, "on create");
		context = PinCodeActivity.this;
		Bundle extras = getIntent().getExtras();
		if (extras != null) {
			if (extras.containsKey(Constants.INTENT_EXTRA_USERNAME)) {
				username =
						extras.getString(Constants.INTENT_EXTRA_USERNAME);
			}

			if (extras.containsKey(Constants.INTENT_EXTRA_REG_ID)) {
				registrationId =
						extras.getString(Constants.INTENT_EXTRA_REG_ID);
			}

			if (extras.containsKey(Constants.FROM_ACTIVITY_NAME)) {
				fromActivity = extras.getString(Constants.FROM_ACTIVITY_NAME);
				if (extras.containsKey(Constants.INTENT_EXTRA_ACTION)) {
					action = extras.getString(Constants.INTENT_EXTRA_ACTION);
				}
			}
		}

		String payload = Preference.getString(this, Constants.PreferenceFlag.SECURE_FOLDER_POLICY);
		if (payload != null) {
			rules = new Gson().fromJson(payload, FileBrowserRules.class);
			PIN_MIN_LENGTH = rules.getMinimumPINLength();
		}

		TextView txtPin = findViewById(R.id.lblPin);
		evPin = findViewById(R.id.txtPinCode);
		evReTypePin = findViewById(R.id.txtRetypePinCode);
		evOldPin = findViewById(R.id.txtOldPinCode);
		btnPin = findViewById(R.id.btnSetPin);
		btnPin.setTag(TAG_BTN_SET_PIN);
		btnPin.setOnClickListener(onClickListenerButtonClicked);
		btnPin.setEnabled(false);
		btnPin.setBackgroundResource(R.drawable.btn_disabled);
		btnPin.setTextColor(ContextCompat.getColor(this, R.color.black));
		inputLayoutOldPinCode = findViewById(R.id.inputLayoutOldPinCode);

		if (Constants.OWNERSHIP_COSU
				.equals(Preference.getString(this, Constants.PreferenceFlag.SHARED_PREF_REG_TYPE))) {
			if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
				startLockTask();
			}
		}

		if (AlreadyRegisteredActivity.class.getSimpleName().equals(fromActivity)
				|| (FileBrowserActivity.class.getSimpleName().equals(fromActivity)
				&& Constants.INTENT_EXTRA_ACTION_CHANGE_PIN.equals(action))) {
			inputLayoutOldPinCode.setVisibility(View.VISIBLE);
			txtPin.setVisibility(View.GONE);
			evOldPin.requestFocus();

			evOldPin.addTextChangedListener(new TextWatcher() {
				@Override
				public void afterTextChanged(Editable s) {

				}

				@Override
				public void beforeTextChanged(CharSequence s, int start, int count, int after) {

				}

				@Override
				public void onTextChanged(CharSequence s, int start, int before, int count) {
					inputLayoutOldPinCode.setErrorEnabled(false);
				}
			});

			TextInputLayout inputLayoutPinCode = findViewById(R.id.inputLayoutPinCode);
			inputLayoutPinCode.setHint(getResources().getString(R.string.hint_new_pin));
			inputLayoutPinCode.invalidate();
		}

		evPin.addTextChangedListener(new TextWatcher() {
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

		evReTypePin.addTextChangedListener(new TextWatcher() {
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

	private final OnClickListener onClickListenerButtonClicked = view -> {
        int viewTag = (Integer) view.getTag();
        if (viewTag == TAG_BTN_SET_PIN) {
            savePin();
        }
    };

	private void savePin() {

		if (AlreadyRegisteredActivity.class.getSimpleName().equals(fromActivity)) {
			Intent intent = new Intent(PinCodeActivity.this, AlreadyRegisteredActivity.class);
			intent.putExtra(Constants.FROM_ACTIVITY_NAME, PinCodeActivity.class.getSimpleName());
			intent.putExtra(Constants.INTENT_EXTRA_REG_ID, registrationId);
			if (!changePIN(intent)) {
				return;
			}
		} else if (FileBrowserActivity.class.getSimpleName().equals(fromActivity)
				|| BiometricAuthenticationActivity.class.getSimpleName().equals(fromActivity)) {
			if (action != null) {
				if (Constants.INTENT_EXTRA_ACTION_NEW_PIN.equals(action)) {
					Preference.putString(context, Constants.PreferenceFlag.SHARED_PREF_PIN,
							evPin.getText().toString().trim());
					Preference.putLong(context, Constants.PreferenceFlag.SECURE_FOLDER_PIN_DATE,
							Calendar.getInstance().getTimeInMillis());
					Intent intent = null;
					if (FileBrowserActivity.class.getSimpleName().equals(fromActivity)) {
						intent = new Intent(PinCodeActivity.this, FileBrowserActivity.class);
					} else if (BiometricAuthenticationActivity.class.getSimpleName().equals(fromActivity)) {
						intent = new Intent(PinCodeActivity.this, BiometricAuthenticationActivity.class);
					}
					intent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
					startActivity(intent);
				} else if (Constants.INTENT_EXTRA_ACTION_CHANGE_PIN.equals(action)) {
					Intent intent = new Intent(PinCodeActivity.this, FileBrowserActivity.class);
					if (!changePIN(intent)) {
						return;
					}
				}
			}
		} else {
			Intent intent = new Intent(PinCodeActivity.this, RegistrationActivity.class);
			intent.putExtra(Constants.INTENT_EXTRA_REG_ID, registrationId);
			intent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
			intent.putExtra(Constants.INTENT_EXTRA_USERNAME, username);
			if (EnableProfileActivity.class.getSimpleName().equals(fromActivity)) {
				intent.putExtra(Constants.FROM_ACTIVITY_NAME, PinCodeActivity.class.getSimpleName());
			}
			startActivity(intent);
		}
		Preference.putLong(context, Constants.PreferenceFlag.SECURE_FOLDER_PIN_DATE,
				Calendar.getInstance().getTimeInMillis());
		Preference.putString(context, Constants.PreferenceFlag.SHARED_PREF_PIN,
				evPin.getText().toString().trim());
		finish();
	}

	private boolean changePIN(Intent intent) {
		String pin = Preference.getString(context, Constants.PreferenceFlag.SHARED_PREF_PIN);
		if (!evOldPin.getText().toString().trim().equals(pin.trim())) {
			evOldPin.requestFocus();
			evOldPin.setText("");
			inputLayoutOldPinCode.setError(getResources().getString(R.string.toast_message_pin_change_failed));
			inputLayoutOldPinCode.setErrorEnabled(true);
			return false;
		} else {
			Preference.putLong(context, Constants.PreferenceFlag.SECURE_FOLDER_PIN_DATE,
					Calendar.getInstance().getTimeInMillis());
			Toast.makeText(getApplicationContext(),
					getResources().getString(R.string.toast_message_pin_change_success),
					Toast.LENGTH_SHORT).show();
			startActivity(intent);
		}
		return true;
	}

	private void enableSubmitIfReady() {

		boolean isReady = false;

		if (evPin.getText().toString().length() >= PIN_MIN_LENGTH
				&& evPin.getText().toString().equals(evReTypePin.getText().toString())) {
			isReady = true;
		}

		if (isReady) {
			btnPin.setBackgroundResource(R.drawable.btn_prominent);
			btnPin.setTextColor(ContextCompat.getColor(this, R.color.white));
			btnPin.setEnabled(true);
		} else {
			btnPin.setBackgroundResource(R.drawable.btn_disabled);
			btnPin.setTextColor(ContextCompat.getColor(this, R.color.black));
			btnPin.setEnabled(false);
		}
	}

	@Override
	public boolean onKeyDown(int keyCode, KeyEvent event) {
		if (keyCode == KeyEvent.KEYCODE_BACK &&
				AlreadyRegisteredActivity.class.getSimpleName().equals(fromActivity)) {
			Intent intent = new Intent(PinCodeActivity.this, AlreadyRegisteredActivity.class);
			intent.putExtra(Constants.FROM_ACTIVITY_NAME, PinCodeActivity.class.getSimpleName());
			intent.putExtra(Constants.INTENT_EXTRA_REG_ID, registrationId);
			startActivity(intent);
			finish();
			return true;
		} else if (keyCode == KeyEvent.KEYCODE_BACK) {
			Intent i = new Intent();
			i.setAction(Intent.ACTION_MAIN);
			i.addCategory(Intent.CATEGORY_HOME);
			startActivity(i);
			finish();
			return true;
		}
		return super.onKeyDown(keyCode, event);
	}

}
