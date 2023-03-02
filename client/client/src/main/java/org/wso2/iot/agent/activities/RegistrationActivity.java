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

import android.accounts.Account;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.ProgressDialog;
import android.app.admin.DevicePolicyManager;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ActivityInfo;
import android.database.ContentObserver;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.util.Log;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;

import com.google.android.apps.work.dpcsupport.AndroidForWorkAccountSupport;
import com.google.android.apps.work.dpcsupport.ManagedConfigurationsSupport;
import com.google.android.apps.work.dpcsupport.WorkAccountAddedCallback;
import com.google.android.apps.work.dpcsupport.WorkingEnvironmentCallback;
import com.google.firebase.messaging.FirebaseMessaging;

import org.apache.commons.lang3.StringUtils;
import org.wso2.iot.agent.AgentLogSender;
import org.wso2.iot.agent.AndroidAgentException;
import org.wso2.iot.agent.R;
import org.wso2.iot.agent.proxy.interfaces.APIResultCallBack;
import org.wso2.iot.agent.proxy.utils.Constants.HTTP_METHODS;
import org.wso2.iot.agent.services.AgentDeviceAdminReceiver;
import org.wso2.iot.agent.services.AndroidIdChangeObserver;
import org.wso2.iot.agent.services.DeviceInfoPayload;
import org.wso2.iot.agent.services.EnrollmentService;
import org.wso2.iot.agent.services.ServiceResultCallback;
import org.wso2.iot.agent.utils.CommonDialogUtils;
import org.wso2.iot.agent.utils.CommonUtils;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;

import java.sql.Timestamp;
import java.util.Date;
import java.util.Map;

/**
 * Activity which handles user enrollment.
 */
public class RegistrationActivity extends Activity implements APIResultCallBack {

	private static final String TAG = RegistrationActivity.class.getSimpleName();

	private Context context;
	private ProgressDialog progressDialog;
	AndroidForWorkAccountSupport androidForWorkAccountSupport;
	ComponentName cdmAdmin;
	DevicePolicyManager devicePolicyManager;
	boolean skipGoogleRegistration = false;

	@Override
	protected void onCreate(Bundle savedInstanceState) {
		super.onCreate(savedInstanceState);
		setContentView(R.layout.activity_registration);
		AgentLogSender.log(this, "on create");
		context = this;
		setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_NOSENSOR);
		getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
		getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN);
		cdmAdmin = new ComponentName(context, AgentDeviceAdminReceiver.class);
		devicePolicyManager =
				(DevicePolicyManager) context.getSystemService(Context.DEVICE_POLICY_SERVICE);
		androidForWorkAccountSupport = new AndroidForWorkAccountSupport(context, cdmAdmin);
		Bundle extras = getIntent().getExtras();
		if (extras != null) {
			if (extras.containsKey(Constants.FROM_ACTIVITY_NAME)) {
				String fromActivity = extras.getString(Constants.FROM_ACTIVITY_NAME);
				if(Preference.getBoolean(context,Constants.WorkProfile.GOOGLE_ENTERPRISE_ENABLED)
						&& Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP
						&& devicePolicyManager.isProfileOwnerApp(Constants.AGENT_PACKAGE)
						&& PinCodeActivity.class.getSimpleName().equals(fromActivity)){
					skipGoogleRegistration = true;
				}
			}
		}

	}

	@Override
	protected void onResume(){
		super.onResume();
		if (Constants.NOTIFIER_FCM.equals(Preference.getString(context, Constants.PreferenceFlag.NOTIFIER_TYPE))) {
			registerFCM();
		} else {
			createGoogleAccount();
		}
	}

	@Override
	protected void onPause(){
		super.onPause();
		CommonDialogUtils.stopProgressDialog(progressDialog);
	}

	private void createGoogleAccount() {
		progressDialog = CommonDialogUtils.showProgressDialog(RegistrationActivity.this,
				getResources().getString(R.string.dialog_enrolling),
				getResources().getString(R.string.dialog_please_wait),
				null);
		if (skipGoogleRegistration) {
			Log.i(TAG, "Skip Google registration as it is already done");
			loadAlreadyRegisteredActivity();
		} else {
			Log.i(TAG, "Attempt to create a Google account");
			if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP
					&& devicePolicyManager.isProfileOwnerApp(Constants.AGENT_PACKAGE)
					&& Preference.getBoolean(context, Constants.WorkProfile.GOOGLE_ENTERPRISE_ENABLED)) {

				WorkingEnvironmentCallback callback = new WorkingEnvironmentCallback() {
					@Override
					public void onSuccess() {
						Log.i(TAG, "Device supports work profiles");
						AgentLogSender.log(RegistrationActivity.this, "Device supports AFW");
						new AndroidIdChangeObserver(new Handler(),
								RegistrationActivity.this, new ServiceResultCallback() {
							@Override
							public void onServiceCompletion(String androidPlayId) {
								if (androidPlayId == null) {
									Log.e(TAG, "Lost network during Google account creation.");
									CommonDialogUtils.stopProgressDialog(progressDialog);
									CommonDialogUtils.showNetworkUnavailableMessage(RegistrationActivity.this);
								} else {
									AgentLogSender.log(RegistrationActivity.this, "Token fetched");
									Preference.putString(RegistrationActivity.this,
											Constants.PreferenceFlag.GOOGLE_AFW_EMM_ANDROID_ID, androidPlayId);
									Preference.putString(RegistrationActivity.this,
											Constants.PreferenceFlag.GOOGLE_AFW_DEVICE_ID,
											CommonUtils.getDeviceId(RegistrationActivity.this));
									Preference.putBoolean(RegistrationActivity.this,
											Constants.PreferenceFlag.IS_PROVISIONING_COMPLETE, true);
									changeDeviceName();
								}
							}
						});
					}

					@Override
					public void onFailure(Error error) {
						// Notify user, handle error (check network connection)
						Log.i(TAG, "Device does not supports google work profiles: " + error.toString());
					}
				};

				androidForWorkAccountSupport.ensureWorkingEnvironment(callback);

			} else {
				changeDeviceName();
			}
		}
	}

	class AndroidIdObserver extends ContentObserver {
		public AndroidIdObserver(Handler handler) {
			super(handler);
		}

		@Override
		public void onChange(boolean selfChange, Uri uri) {
			// note : it may happen that this code is called,
			// but that the android id has not been set yet.
			// So we should check if the android id is not null at this point.
			// display the android id
			String id = getGsfAndroidId(RegistrationActivity.this);
			Log.d(TAG, "android id: " + id);
		}

		// get the android id
		private String getGsfAndroidId(Context context) {
			Uri URI = Uri.parse("content://com.google.android.gsf.gservices");
			String ID_KEY = "android_id";
			String params[] = {ID_KEY};
			Cursor c = context.getContentResolver().query(URI, null, null,
					params, null);
			if (!c.moveToFirst() || c.getColumnCount() < 2)
				return null;
			try {
				return Long.toHexString(Long.parseLong(c.getString(1)));
			} catch (NumberFormatException e) {
				return null;
			}
		}
	}

	private void registerDevice() {

		DeviceInfoPayload deviceInfoBuilder = new DeviceInfoPayload(context);
		Preference.putString(context, Constants.PreferenceFlag.REG_ID, CommonUtils.getDeviceId(context));

		String type = Preference.getString(context, Constants.PreferenceFlag.SHARED_PREF_REG_TYPE);
		String username = Preference.getString(context, Constants.PreferenceFlag.SHARED_PREF_USERNAME);
		try {
			deviceInfoBuilder.build(type, username);
		} catch (AndroidAgentException e) {
			Log.e(TAG, "Error occurred while building the device info payload.", e);
		}

		// Check network connection availability before calling the API.
		if (CommonUtils.isNetworkAvailable(context)) {
			// Call device registration API.
			CommonUtils.callSecuredAPI(RegistrationActivity.this,
					CommonUtils.getServerURL(context) + Constants.REGISTER_ENDPOINT,
					HTTP_METHODS.POST, deviceInfoBuilder.getDeviceInfoPayload(),
					RegistrationActivity.this, Constants.REGISTER_REQUEST_CODE);

			if (Preference.getString(getApplicationContext(),
					Constants.PreferenceFlag.SHARED_PREF_ENROLMENT_TIME) == null) {
				Date date = new Date();
				Timestamp enrolmentTime = new Timestamp(date.getTime());
				Preference.putString(getApplicationContext(),
						Constants.PreferenceFlag.SHARED_PREF_ENROLMENT_TIME, enrolmentTime.toString());
			}

		} else {
			CommonDialogUtils.stopProgressDialog(progressDialog);
			CommonDialogUtils.showNetworkUnavailableMessage(RegistrationActivity.this);
		}
	}

	private void changeDeviceName() {
		boolean alterDeviceNameRequired = Preference.getBoolean(this, Constants.PreferenceFlag
				.SHARED_PREF_DEVICE_NAME_REQUIRED);
		String alterDeviceName = Preference.getString(this, Constants.PreferenceFlag
				.SHARED_PREF_DEVICE_NAME);
		if (alterDeviceNameRequired && alterDeviceName == null) {
			EditText etDeviceName = new EditText(this);
			AlertDialog dialog =
					CommonDialogUtils.getAlertDialogWithOneButtonAndEditView(this,
							getString(R.string.dialog_device_name_title),
							getString(R.string.button_ok), null, etDeviceName).create();
			etDeviceName.setHint(getString(R.string.dialog_device_name_hint));
			dialog.setOnShowListener(new DialogInterface.OnShowListener() {

				@Override
				public void onShow(DialogInterface dialogInterface) {

					Button button = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
					button.setOnClickListener(new View.OnClickListener() {

						@Override
						public void onClick(View view) {
							String name = etDeviceName.getText().toString();
							if (StringUtils.isEmpty(name)) {
								etDeviceName.setError(getString(R.string.validation_device_name_empty));
							} else {
								if (name.trim().length() < 2) {
									etDeviceName.setError(getString(R.string.validation_device_name_length));
								} else {
									Preference.putString(getApplicationContext(),
											Constants.PreferenceFlag.SHARED_PREF_DEVICE_NAME, name);
									Preference.putString(getApplicationContext(),
											Constants.PreferenceFlag.SHARED_PREF_CHANGED_DEVICE_NAME,
											name);
									dialog.dismiss();
									registerDevice();
								}
							}
						}
					});
				}
			});
			dialog.show();
		} else {
			registerDevice();
		}
	}

	@Override
	public boolean onKeyDown(int keyCode, KeyEvent event) {
		if (keyCode == KeyEvent.KEYCODE_BACK) {
			Intent i = new Intent();
			i.setAction(Intent.ACTION_MAIN);
			i.addCategory(Intent.CATEGORY_HOME);
			this.startActivity(i);
			finish();
			return true;
		} else if (keyCode == KeyEvent.KEYCODE_HOME) {
			finish();
			return true;
		}
		return super.onKeyDown(keyCode, event);
	}

    private final DialogInterface.OnClickListener registrationFailedOKBtnClickListener =
			(arg0, arg1) -> loadAuthenticationActivity();

    private final DialogInterface.OnClickListener fcmUnavailableOKBtnClickListener =
            new DialogInterface.OnClickListener() {
                @Override
                public void onClick(DialogInterface arg0, int arg1) {
                    CommonDialogUtils.stopProgressDialog(progressDialog);
					createGoogleAccount();
                }
            };
	
	/**
	 * Loads Already registered activity.
	 */
	private void loadAlreadyRegisteredActivity(){
		Intent intent =
				new Intent(RegistrationActivity.this,
				           AlreadyRegisteredActivity.class);
		intent.putExtra(Constants.INTENT_EXTRA_REFRESH_REG_FLAG, true);
		intent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
		startActivity(intent);
		finish();
	}

	private void loadKioskActivity(){
		Preference.putBoolean(this, Constants.PreferenceFlag.REGISTERED, true);
		Intent intent =
				new Intent(RegistrationActivity.this, KioskActivity.class);
		intent.putExtra(Constants.INTENT_EXTRA_REFRESH_REG_FLAG, true);
		intent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
		startActivity(intent);
		finish();
	}
	
	/**
	 * Display connectivity error.
	 */
	private void displayConnectionError(){
		RegistrationActivity.this.runOnUiThread(() -> CommonDialogUtils.getAlertDialogWithOneButtonAndTitle(context,
				getResources().getString(R.string.title_head_connection_error),
				getResources().getString(R.string.error_internal_server),
				getResources().getString(R.string.button_ok),
registrationFailedOKBtnClickListener));
	}
	
	/**
	 * Display internal server error.
	 */
	private void displayInternalServerError(){
		RegistrationActivity.this.runOnUiThread(() -> CommonDialogUtils.getAlertDialogWithOneButtonAndTitle(context,
				getResources().getString(R.string.title_head_registration_error),
				getResources().getString(R.string.error_for_all_unknown_registration_failures),
				getResources().getString(R.string.button_ok),
registrationFailedOKBtnClickListener));
	}

	/**
	 * Display FCM services error
	 */
	private void displayFCMServicesError() {
		RegistrationActivity.this.runOnUiThread(() -> CommonDialogUtils.getAlertDialogWithOneButtonAndTitle(context,
getResources().getString(R.string.title_head_fcm_unavailable),
				getResources().getString(R.string.error_for_fcm_unavailability),
getResources().getString(R.string.button_ok), fcmUnavailableOKBtnClickListener));
	}

	@Override
	public void onReceiveAPIResult(Map<String, String> result, int requestCode) {
		if (Constants.GOOGLE_USER_REGISTER_REQUEST_CODE == requestCode) {
			Log.i(TAG, "Google user register call back.");
			String responseStatus;
			if (result != null) {
				Log.i(TAG, "Google user register call back. Found response");
				responseStatus = result.get(Constants.STATUS);
				String token = result.get(Constants.RESPONSE);
				if (Constants.Status.SUCCESSFUL.equals(responseStatus)) {
					Log.i(TAG, "Google user register call back. Success");
					// End point may not be present in older versions of the server
					androidForWorkAccountSupport.addAndroidForWorkAccount(token.replaceAll("\"",""),
						new WorkAccountAddedCallback() {
							@Override
							public void onAccountReady(Account account, String deviceHint) {
								// Device account was successfully added to the device
								// and is ready to be used.
								Log.e(TAG, "acc prov success: " + deviceHint);
								if(account != null) {
									Log.d(TAG, "acc prov success: " + account.name);
									Log.d(TAG, "acc prov success: " + account.type);
									Log.d(TAG, "acc prov success: " + account.toString());
								}

								ManagedConfigurationsSupport managedConfigurationsSupport
										= new ManagedConfigurationsSupport(context, cdmAdmin);
								managedConfigurationsSupport.enableManagedConfigurations();
								changeDeviceName();
							}

							@Override
							public void onFailure(Error error) {
								// The account was not successfully added. Check that the token
								// provided was valid (it expires after a certain period of time).
								displayInternalServerError();
								Log.e(TAG, error.toString());
							}
						});
				} else if (Constants.Status.INTERNAL_SERVER_ERROR.equals(responseStatus)) {
					displayInternalServerError();
				} else {
					Log.i(TAG, "Google user register call back. Failed");
					changeDeviceName();
				}
			} else {
				Log.e(TAG, "Google user register call back. Response not found.");
				displayConnectionError();
			}
		} else if (Constants.REGISTER_REQUEST_CODE == requestCode) {
			String responseStatus;
			if (result != null) {
				responseStatus = result.get(Constants.STATUS);
				Preference.putString(context, Constants.PreferenceFlag.REG_ID, CommonUtils.getDeviceId(context));
				if (Constants.Status.SUCCESSFUL.equals(responseStatus) || Constants.Status.CREATED.equals(responseStatus)) {

					CommonDialogUtils.stopProgressDialog(progressDialog);

					String responseText = result.get(Constants.RESPONSE);
					if (responseText != null && responseText.contains("Google response token")) {
						String token = responseText.split("Google response token")[1];

						final ComponentName cdmAdmin = new ComponentName(this, AgentDeviceAdminReceiver.class);
						AndroidForWorkAccountSupport androidForWorkAccountSupport = new AndroidForWorkAccountSupport(this, cdmAdmin);
						androidForWorkAccountSupport.addAndroidForWorkAccount(token.replaceAll("\"", ""),
								new WorkAccountAddedCallback() {
									@Override
									public void onAccountReady(Account account, String deviceHint) {
										// Device account was successfully added to the device
										// and is ready to be used.
										Log.e(TAG, "acc prov success: " + deviceHint);
										if (account != null) {
											Log.d(TAG, "acc prov success: " + account.name);
											Log.d(TAG, "acc prov success: " + account.type);
											Log.d(TAG, "acc prov success: " + account.toString());
										}

										ManagedConfigurationsSupport managedConfigurationsSupport
												= new ManagedConfigurationsSupport(RegistrationActivity.this, cdmAdmin);
										managedConfigurationsSupport.enableManagedConfigurations();
										loadAlreadyRegisteredActivity();
									}

									@Override
									public void onFailure(Error error) {
										// The account was not successfully added. Check that the token
										// provided was valid (it expires after a certain period of time).
										Log.e(TAG, error.toString());
									}
								});

					} else {
						if (Constants.OWNERSHIP_COSU
								.equals(Preference.getString(this, Constants.PreferenceFlag.SHARED_PREF_REG_TYPE))) {
							loadKioskActivity();
						} else {
							loadAlreadyRegisteredActivity();
						}
					}

				} else {
					displayInternalServerError();
				}
			} else {
				displayConnectionError();
			}
		} else if (Constants.POLICY_REQUEST_CODE == requestCode) {
			CommonDialogUtils.stopProgressDialog(progressDialog);
			if (Constants.OWNERSHIP_COSU.equals(Preference.getString(this,Constants.PreferenceFlag.SHARED_PREF_REG_TYPE))) {
				loadKioskActivity();
			} else {
				loadAlreadyRegisteredActivity();
			}
		} else if (requestCode == Constants.FCM_REGISTRATION_ID_SEND_CODE && result != null) {
			String status = result.get(Constants.STATUS_KEY);
			if (!(Constants.Status.SUCCESSFUL.equals(status) || Constants.Status.ACCEPT.equals(status))) {
				displayConnectionError();
			} else {
				CommonDialogUtils.stopProgressDialog(progressDialog);
				if (Constants.OWNERSHIP_COSU.equals(Preference.getString(this,Constants.PreferenceFlag.SHARED_PREF_REG_TYPE))) {
					loadKioskActivity();
				} else {
					loadAlreadyRegisteredActivity();
				}
			}
		} else {
			CommonDialogUtils.stopProgressDialog(progressDialog);
		}
	}

	/**
     * This will start the FCM flow by registering the device with Google and sending the
     * registration ID to IoTS. This is done in a Async task as a network call may be done, and
     * it should be done out side the UI thread. After retrieving the registration Id, it is send
     * to the MDM server so that it can send notifications to the device.
     */
	private void registerFCM() {
		String token = Preference.getString(this, Constants.FCM_REG_ID);
		if(token != null) {
			if (Constants.DEBUG_MODE_ENABLED){
				Log.d(TAG, "FCM Token: " + token);
			}
			createGoogleAccount();
		} else {
			Log.w(TAG, "FCM Token is null. Will depend on FCMInstanceIdService.");
			Preference.removePreference(context, Constants.FCM_REG_ID);
			progressDialog = CommonDialogUtils.showProgressDialog(RegistrationActivity.this,
					getResources().getString(R.string.dialog_enrolling),
					getResources().getString(R.string.dialog_configuring_fcm),
					null);
			Log.i(TAG, "FCM registration initiated.");
			FirebaseMessaging.getInstance().getToken().addOnCompleteListener(task -> {
				if(task.isSuccessful()){
					String token1 = task.getResult();
					Preference.putString(context, Constants.FCM_REG_ID, token1);
					CommonDialogUtils.stopProgressDialog(progressDialog);
					createGoogleAccount();
				}
			});
			FirebaseMessaging.getInstance().getToken().addOnFailureListener(task -> {
				Log.w(TAG, "Registration Id is not available during enrollment.", task.fillInStackTrace());
				displayFCMServicesError();
			});

			final BroadcastReceiver provisioningComplete = new BroadcastReceiver() {
				@Override
				public void onReceive(Context context, Intent intent) {
					createGoogleAccount();
				}
			};

			IntentFilter provisioningCompleteFilter = new IntentFilter(Constants.FCM_BROADCAST_ACTION);
			registerReceiver(provisioningComplete, provisioningCompleteFilter);
		}
	}

	/**
	 * Loads Authentication activity.
	 */
	private void loadAuthenticationActivity() {
		Preference.clearPreferences(this);
		Intent intent = new Intent( RegistrationActivity.this, AuthenticationActivity.class);
		intent.putExtra(Constants.FROM_ACTIVITY_NAME, RegistrationActivity.class.getSimpleName());
		intent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
		startActivity(intent);
		finish();
	}

}
