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

import android.accounts.Account;
import android.app.Activity;
import android.app.ProgressDialog;
import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.database.ContentObserver;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.support.annotation.NonNull;
import android.util.Log;
import android.view.KeyEvent;
import android.view.WindowManager;

import com.google.android.apps.work.dpcsupport.AndroidForWorkAccountSupport;
import com.google.android.apps.work.dpcsupport.WorkAccountAddedCallback;
import com.google.android.apps.work.dpcsupport.WorkingEnvironmentCallback;
import com.google.android.gms.tasks.OnFailureListener;
import com.google.android.gms.tasks.OnSuccessListener;
import com.google.firebase.iid.FirebaseInstanceId;
import com.google.firebase.iid.InstanceIdResult;

import org.wso2.iot.agent.AndroidAgentException;
import org.wso2.iot.agent.R;
import org.wso2.iot.agent.beans.EnterpriseUserDevice;
import org.wso2.iot.agent.beans.ServerConfig;
import org.wso2.iot.agent.proxy.interfaces.APIResultCallBack;
import org.wso2.iot.agent.proxy.utils.Constants.HTTP_METHODS;
import org.wso2.iot.agent.services.AgentDeviceAdminReceiver;
import org.wso2.iot.agent.services.DeviceInfoPayload;
import org.wso2.iot.agent.utils.CommonDialogUtils;
import org.wso2.iot.agent.utils.CommonUtils;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;

import java.util.Map;

/**
 * Activity which handles user enrollment.
 */
public class RegistrationActivity extends Activity implements APIResultCallBack {

	private static final String TAG = RegistrationActivity.class.getSimpleName();

	private Context context;
	private ProgressDialog progressDialog;
	AndroidForWorkAccountSupport androidForWorkAccountSupport;

	@Override
	protected void onCreate(Bundle savedInstanceState) {
		super.onCreate(savedInstanceState);
		setContentView(R.layout.activity_registration);
		context = this;
		setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_NOSENSOR);
		getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
		getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN);
		ComponentName cdmAdmin = new ComponentName(context, AgentDeviceAdminReceiver.class);
		androidForWorkAccountSupport = new AndroidForWorkAccountSupport(context, cdmAdmin);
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
		DevicePolicyManager devicePolicyManager =
				(DevicePolicyManager) context.getSystemService(Context.DEVICE_POLICY_SERVICE);
		progressDialog = CommonDialogUtils.showProgressDialog(RegistrationActivity.this,
				getResources().getString(R.string.dialog_enrolling),
				getResources().getString(R.string.dialog_please_wait),
				null);
		if (devicePolicyManager.isProfileOwnerApp(Constants.AGENT_PACKAGE)) {
			androidForWorkAccountSupport.ensureWorkingEnvironment(new WorkingEnvironmentCallback() {
				@Override
				public void onSuccess() {
					Log.i(TAG, "Device supports work profiles");
					if (CommonUtils.isNetworkAvailable(context)) {
						// Call device registration API.
						String ipSaved = Constants.DEFAULT_HOST;
						String prefIP = Preference.getString(context.getApplicationContext(),
								Constants.PreferenceFlag.IP);
						if (prefIP != null) {
							ipSaved = prefIP;
						}
						if (ipSaved != null && !ipSaved.isEmpty()) {
							ServerConfig utils = new ServerConfig();
							utils.setServerIP(ipSaved);

							EnterpriseUserDevice user = new EnterpriseUserDevice();
							user.setAndroidPlayDeviceId(getGoogleAndroidId(RegistrationActivity.this));
							user.setEmmDeviceIdentifier(CommonUtils.getAndroidId(context));
							try {
								String userData = CommonUtils.toJSON(user);
								CommonUtils.callSecuredAPI(RegistrationActivity.this,
										utils.getAPIServerURL(context)
												+ Constants.GOOGLE_USER_REGISTER_ENDPOINT,
										HTTP_METHODS.POST, userData, RegistrationActivity.this,
										Constants.GOOGLE_USER_REGISTER_REQUEST_CODE);
							} catch (AndroidAgentException e) {
								Log.e(TAG, "Could not covert enterprise user object.");
								displayInternalServerError();
							}
						} else {
							Log.e(TAG, "There is no valid IP to contact the server");
							CommonDialogUtils.stopProgressDialog(progressDialog);
							CommonDialogUtils.showNetworkUnavailableMessage(RegistrationActivity.this);
						}
					} else {
						CommonDialogUtils.stopProgressDialog(progressDialog);
						CommonDialogUtils.showNetworkUnavailableMessage(RegistrationActivity.this);
					}
				}

				@Override
				public void onFailure(Error error) {
					// Notify user, handle error (check network connection)
					Log.i(TAG, "Device does not supports google work profiles: " + error.toString());
					registerDevices();
				}
			});
		} else {
			registerDevices();
		}
	}

	private String getGoogleAndroidId(Context context) {
		//register the
		AndroidIdObserver androidIdObserver = new AndroidIdObserver(new Handler());
		context.getContentResolver().registerContentObserver
				(Uri.parse("content://com.google.android.gsf.gservices"),
						false, androidIdObserver);
		return androidIdObserver.getGsfAndroidId(context);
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

	private void registerDevices() {

		DeviceInfoPayload deviceInfoBuilder = new DeviceInfoPayload(context);
		Preference.putString(context, Constants.PreferenceFlag.REG_ID, CommonUtils.getAndroidId(context));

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
			String ipSaved = Constants.DEFAULT_HOST;
			String prefIP = Preference.getString(context.getApplicationContext(), Constants.PreferenceFlag.IP);
			if (prefIP != null) {
				ipSaved = prefIP;
			}
			if (ipSaved != null && !ipSaved.isEmpty()) {
				ServerConfig utils = new ServerConfig();
				utils.setServerIP(ipSaved);

				CommonUtils.callSecuredAPI(RegistrationActivity.this,
				                           utils.getAPIServerURL(context) + Constants.REGISTER_ENDPOINT,
				                           HTTP_METHODS.POST,
				                           deviceInfoBuilder.getDeviceInfoPayload(),
				                           RegistrationActivity.this,
				                           Constants.REGISTER_REQUEST_CODE);
			} else {
				Log.e(TAG, "There is no valid IP to contact the server");
				CommonDialogUtils.stopProgressDialog(progressDialog);
				CommonDialogUtils.showNetworkUnavailableMessage(RegistrationActivity.this);
			}
		} else {
			CommonDialogUtils.stopProgressDialog(progressDialog);
			CommonDialogUtils.showNetworkUnavailableMessage(RegistrationActivity.this);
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
			new DialogInterface.OnClickListener() {
				@Override
                public void onClick(DialogInterface arg0, int arg1) {
					loadAuthenticationActivity();
				}
            };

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
		intent.putExtra(getResources().getString(R.string.intent_extra_fresh_reg_flag), true);
		intent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
		startActivity(intent);
		finish();
	}

	private void loadKioskActivity(){
		Preference.putBoolean(this, Constants.PreferenceFlag.REGISTERED, true);
		Intent intent =
				new Intent(RegistrationActivity.this, KioskActivity.class);
		intent.putExtra(getResources().getString(R.string.intent_extra_fresh_reg_flag), true);
		intent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
		startActivity(intent);
		finish();
	}
	
	/**
	 * Display connectivity error.
	 */
	private void displayConnectionError(){
		RegistrationActivity.this.runOnUiThread(new Runnable() {
			@Override
			public void run() {
				CommonDialogUtils.getAlertDialogWithOneButtonAndTitle(context,
						getResources().getString(R.string.title_head_connection_error),
						getResources().getString(R.string.error_internal_server),
						getResources().getString(R.string.button_ok),
                        registrationFailedOKBtnClickListener);
			}
		});
	}
	
	/**
	 * Display internal server error.
	 */
	private void displayInternalServerError(){
		RegistrationActivity.this.runOnUiThread(new Runnable() {
			@Override
			public void run() {
				CommonDialogUtils.getAlertDialogWithOneButtonAndTitle(context,
						getResources().getString(R.string.title_head_registration_error),
						getResources().getString(R.string.error_for_all_unknown_registration_failures),
						getResources().getString(R.string.button_ok),
                        registrationFailedOKBtnClickListener);
			}
		});
	}

	/**
	 * Display FCM services error
	 */
	private void displayFCMServicesError() {
		RegistrationActivity.this.runOnUiThread(new Runnable() {
			@Override public void run() {
				CommonDialogUtils.getAlertDialogWithOneButtonAndTitle(context,
                        getResources().getString(R.string.title_head_fcm_unavailable),
						getResources().getString(R.string.error_for_fcm_unavailability),
                        getResources().getString(R.string.button_ok), fcmUnavailableOKBtnClickListener);
			}
		});
	}

	@Override
	public void onReceiveAPIResult(Map<String, String> result, int requestCode) {
		if (Constants.GOOGLE_USER_REGISTER_REQUEST_CODE == requestCode) {
			String responseStatus;
			if (result != null) {
				responseStatus = result.get(Constants.STATUS);
				String token = result.get(Constants.RESPONSE);
				if (Constants.Status.SUCCESSFUL.equals(responseStatus)) {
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
								registerDevices();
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
					registerDevices();
				}
			} else {
				displayConnectionError();
			}
		} else if (Constants.REGISTER_REQUEST_CODE == requestCode) {
			String responseStatus;
			if (result != null) {
				responseStatus = result.get(Constants.STATUS);
				Preference.putString(context, Constants.PreferenceFlag.REG_ID, CommonUtils.getAndroidId(context));
				if (Constants.Status.SUCCESSFUL.equals(responseStatus) || Constants.Status.CREATED.equals(responseStatus)) {
					CommonDialogUtils.stopProgressDialog(progressDialog);
					//noinspection ConstantConditions //Ignore as this is set by build.prop
					if (Constants.OWNERSHIP_COSU.equals(Constants.DEFAULT_OWNERSHIP)) {
						loadKioskActivity();
					} else {
						loadAlreadyRegisteredActivity();
					}

				} else {
					displayInternalServerError();
				}
			} else {
				displayConnectionError();
			}
		} else if (Constants.POLICY_REQUEST_CODE == requestCode) {
			CommonDialogUtils.stopProgressDialog(progressDialog);
			//noinspection ConstantConditions //Ignore as this is set by build.prop
			if (Constants.OWNERSHIP_COSU.equals(Constants.DEFAULT_OWNERSHIP)) {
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
				//noinspection ConstantConditions //Ignore as this is set by build.prop
				if (Constants.OWNERSHIP_COSU.equals(Constants.DEFAULT_OWNERSHIP)) {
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
			FirebaseInstanceId.getInstance().getInstanceId()
					.addOnSuccessListener(RegistrationActivity.this, new OnSuccessListener<InstanceIdResult>() {
				@Override
				public void onSuccess(InstanceIdResult instanceIdResult) {
					String token = instanceIdResult.getToken();
					Preference.putString(context, Constants.FCM_REG_ID, token);
					CommonDialogUtils.stopProgressDialog(progressDialog);
					createGoogleAccount();
				}
			}).addOnFailureListener(RegistrationActivity.this, new OnFailureListener() {
				@Override
				public void onFailure(@NonNull Exception e) {
                    Log.w(TAG, "Registration Id is not available during enrollment.", e);
					displayFCMServicesError();
				}
			});
		}
	}

	/**
	 * Loads Authentication activity.
	 */
	private void loadAuthenticationActivity() {
		Preference.putString(context, Constants.PreferenceFlag.IP, null);
		Intent intent = new Intent( RegistrationActivity.this, AuthenticationActivity.class);
		intent.putExtra(getResources().getString(R.string.intent_extra_from_activity), RegistrationActivity.class.getSimpleName());
		intent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
		startActivity(intent);
		finish();
	}

}
