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

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.res.Resources;
import android.os.Build;
import android.util.Log;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;

import org.json.JSONException;
import org.json.JSONObject;
import org.wso2.iot.agent.AndroidAgentException;
import org.wso2.iot.agent.R;
import org.wso2.iot.agent.activities.FullScreenNotification;
import org.wso2.iot.agent.activities.LockActivity;
import org.wso2.iot.agent.activities.SplashActivity;
import org.wso2.iot.agent.beans.Operation;
import org.wso2.iot.agent.events.EventRegistry;
import org.wso2.iot.agent.services.operation.OperationProcessor;
import org.wso2.iot.agent.utils.CommonUtils;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;

import java.io.IOException;
import java.util.List;

/**
 * Broadcast receiver for device boot action used to start agent local
 * notification service at device startup.
 */
public class AgentStartupReceiver extends BroadcastReceiver {

    private static final int DEFAULT_ID = -1;
    private static final String TAG = AgentStartupReceiver.class.getSimpleName();
    private Resources resources;

    @Override
    public void onReceive(final Context context, Intent intent) {
        String action = intent.getAction();
        if (Constants.DEBUG_MODE_ENABLED) {
            Log.d(TAG, "Action received: " + action);
        }
        if (!Preference.getBoolean(context, Constants.PreferenceFlag.REGISTERED)) {
            if (Constants.ACTIVATION_REQUIRED) {
                if (CommonUtils.isNetworkAvailable(context)) {
                    Intent agentForegroundServiceIntent = new Intent(context, AgentForegroundService.class);
                    agentForegroundServiceIntent.setAction(Constants.AGENT_ACTIVATE_ACTION);
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        context.startForegroundService(agentForegroundServiceIntent);
                    } else {
                        context.startService(agentForegroundServiceIntent);
                    }
                    Log.i(TAG, "Started agent activation");
                } else {
                    Log.w(TAG, "Network unavailable. Waiting to start service");
                    Preference.removePreference(context, Constants.PreferenceFlag.FRESH_BOOTUP_FLAG);
                }
            } else {
                Log.e(TAG, "Device is not registered.");
                return;
            }
        }

        this.resources = context.getApplicationContext().getResources();
        int lastRebootOperationId = Preference.getInt(context, Constants.PreferenceFlag.SHARED_PREF_REBOOT_OP_ID);
        if (lastRebootOperationId != 0) {
            Preference.putString(context, Constants.PreferenceFlag.SHARED_PREF_REBOOT_STATUS,
                    Constants.OPERATION_VALUE_COMPLETED);
            Preference.putString(context, Constants.PreferenceFlag.SHARED_PREF_REBOOT_RESULT,
                    Constants.OPERATION_VALUE_COMPLETED);
        }

        setDeviceLock(context.getApplicationContext());

        if (!EventRegistry.eventListeningStarted) {
            EventRegistry registerEvent = new EventRegistry(context.getApplicationContext());
            registerEvent.register();
        }

        if (Preference.getBoolean(context, Constants.PreferenceFlag.REGISTERED)
                && CommonUtils.isServiceNotRunning(context, AgentForegroundService.class)) {
            Intent agentForegroundServiceIntent = new Intent(context, AgentForegroundService.class);
            agentForegroundServiceIntent.setAction(Constants.AGENT_FOREGROUND_START_ACTION);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(agentForegroundServiceIntent);
            } else {
                context.startService(agentForegroundServiceIntent);
            }
        }

        if (Intent.ACTION_BOOT_COMPLETED.equals(action) || Constants.AGENT_UPDATED_BROADCAST_ACTION.equals(action)) {
            // Check if user has changed the SIM card while device off
            CommonUtils.checkSimViolation(context);

            if(Preference.getBoolean(context,Constants.POLICY_PASSWORD_IS_DEVICE_LOCKED)){
                Intent lockIntent = new Intent(context, LockActivity.class);
                if (Preference.hasPreferenceKey(context, Constants.PreferenceFlag.DISALLOW_TURN_OFF_LOCATION) &&
                        Preference.getBoolean(context, Constants.PreferenceFlag.DISALLOW_TURN_OFF_LOCATION)){

                    LocationUpdateReceiver locationUpdateReceiver = new LocationUpdateReceiver();
                    IntentFilter intentFilter = new IntentFilter();
                    intentFilter.addAction(Constants.PUBLIC_GPS_CHANGE_ACTION);
                    context.getApplicationContext().registerReceiver(locationUpdateReceiver,intentFilter);
                } else if (Preference.hasPreferenceKey(context, Constants.PreferenceFlag.DISALLOW_TURN_ON_AIRPLANE_MODE)
                        && Preference.getBoolean(context, Constants.PreferenceFlag.DISALLOW_TURN_ON_AIRPLANE_MODE)){

                    AirplaneModeChangeReceiver airplaneModeChangeReceiver = new AirplaneModeChangeReceiver();
                    IntentFilter intentFilter = new IntentFilter();
                    intentFilter.addAction(Constants.PUBLIC_AIR_PLANE_MODE_CHANGE_ACTION);
                    context.getApplicationContext().registerReceiver(airplaneModeChangeReceiver,intentFilter);
                }
                if (Preference.hasPreferenceKey(context, Constants.PreferenceFlag.DEVICE_LOCK_TYPE)) {
                    if (Constants.Operation.DISALLOW_CONFIG_LOCATION.equals
                            (Preference.getString(context, Constants.PreferenceFlag.DEVICE_LOCK_TYPE))) {
                        lockIntent.putExtra(Constants.PreferenceFlag.DEVICE_LOCK_TYPE, Constants.Operation.DISALLOW_CONFIG_LOCATION);
                        lockIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                        context.startActivity(lockIntent);
                    } else if (Constants.Operation.DISALLOW_AIRPLANE_MODE.equals
                            (Preference.getString(context, Constants.PreferenceFlag.DEVICE_LOCK_TYPE))) {
                        lockIntent.putExtra(Constants.PreferenceFlag.DEVICE_LOCK_TYPE, Constants.Operation.DISALLOW_AIRPLANE_MODE);
                        lockIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                        context.startActivity(lockIntent);
                    } else if (Constants.Operation.DISALLOW_DISABLE_MOBILE_DATA.equals
                            (Preference.getString(context, Constants.PreferenceFlag.DEVICE_LOCK_TYPE))) {
                        lockIntent.putExtra(Constants.PreferenceFlag.DEVICE_LOCK_TYPE, Constants.Operation.DISALLOW_DISABLE_MOBILE_DATA);
                        lockIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                        context.startActivity(lockIntent);
                    } else if (Constants.DISALLOW_RESTRICTED_SIM.equals
                            (Preference.getString(context, Constants.PreferenceFlag.DEVICE_LOCK_TYPE))) {
                        lockIntent.putExtra(Constants.PreferenceFlag.DEVICE_LOCK_TYPE, Constants.DISALLOW_RESTRICTED_SIM);
                        lockIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                        context.startActivity(lockIntent);
                    } else if (Constants.INTENT_EXTRA_PRIORITIZED_MESSAGE.equals
                            (Preference.getString(context, Constants.PreferenceFlag.DEVICE_LOCK_TYPE))) {
                        Intent notificationLockIntent = new Intent(context, FullScreenNotification.class);
                        lockIntent.putExtra(Constants.PreferenceFlag.DEVICE_LOCK_TYPE, Constants.INTENT_EXTRA_PRIORITIZED_MESSAGE);
                        if (Preference.hasPreferenceKey(context, Constants.INTENT_EXTRA_PRIORITIZED_MESSAGE_TITLE) &&
                                Preference.hasPreferenceKey(context, Constants.INTENT_EXTRA_PRIORITIZED_MESSAGE_DATA)) {
                            notificationLockIntent.putExtra(Constants.INTENT_EXTRA_MESSAGE_TITLE,
                                    Preference.getString(context, Constants.INTENT_EXTRA_PRIORITIZED_MESSAGE_TITLE));
                            notificationLockIntent.putExtra(Constants.INTENT_EXTRA_MESSAGE_TEXT,
                                    Preference.getString(context, Constants.INTENT_EXTRA_PRIORITIZED_MESSAGE_DATA));
                            notificationLockIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                            context.startActivity(notificationLockIntent);
                        }
                    }
                }
                lockIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                context.startActivity(lockIntent);
            }
            else if (Constants.OWNERSHIP_COSU
                    .equals(Preference.getString(context, Constants.PreferenceFlag.SHARED_PREF_REG_TYPE))) {
                Preference.putBoolean(context.getApplicationContext(), Constants.AGENT_FRESH_START, true);
                Intent i = new Intent(context, SplashActivity.class);
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                context.startActivity(i);
            }
        }

        if (Intent.ACTION_BOOT_COMPLETED.equals(action)) {
            String policyBundle = Preference.getString(context, Constants.PreferenceFlag.APPLIED_POLICY);
            if (policyBundle != null) {
                PolicyOperationsMapper operationsMapper = new PolicyOperationsMapper();
                ObjectMapper mapper = new ObjectMapper();
                mapper.configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
                mapper.configure(SerializationFeature.FAIL_ON_EMPTY_BEANS, false);
                try {
                    List<Operation> operations = mapper.readValue(
                            policyBundle,
                            mapper.getTypeFactory().
                                    constructCollectionType(List.class, Operation.class));
                    OperationProcessor operationProcessor = new OperationProcessor(context);
                    for (org.wso2.iot.agent.beans.Operation op : operations) {
                        op = operationsMapper.getOperation(op);
                        operationProcessor.doTask(op);
                    }
                    if (Constants.DEBUG_MODE_ENABLED) {
                        Log.d(TAG, "Policy applied on agent startup.");
                    }
                } catch (AndroidAgentException | IOException e) {
                    Log.e(TAG, "Error occurred when applying stored policies.", e);
                }
            }
        }
    }

    /**
     * Set device lock on device startup if enabled.
     *
     * @param context - Application context.
     */
    private void setDeviceLock(Context context) {
        boolean isLocked = Preference.getBoolean(context, Constants.IS_LOCKED);
        String lockMessage = Preference.getString(context, Constants.LOCK_MESSAGE);

        if (lockMessage == null || lockMessage.isEmpty()) {
            lockMessage = resources.getString(R.string.txt_lock_activity);
        }

        if (isLocked) {
            Operation lockOperation = new Operation();
            lockOperation.setId(DEFAULT_ID);
            lockOperation.setCode(Constants.Operation.DEVICE_LOCK);
            try {
                JSONObject payload = new JSONObject();
                payload.put(Constants.ADMIN_MESSAGE, lockMessage);
                payload.put(Constants.IS_HARD_LOCK_ENABLED, true);
                lockOperation.setPayLoad(payload.toString());
                OperationProcessor operationProcessor = new OperationProcessor(context);
                operationProcessor.doTask(lockOperation);
            } catch (AndroidAgentException e) {
                Log.e(TAG, "Error occurred while executing hard lock operation at the device startup");
            } catch (JSONException e) {
                Log.e(TAG, "Error occurred while building hard lock operation payload");
            }
        }
    }

}
