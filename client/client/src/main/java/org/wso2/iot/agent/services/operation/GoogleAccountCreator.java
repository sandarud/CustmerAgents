/*
 * Copyright (C) 2021. Entgra (Pvt) Ltd, https://entgra.io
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
package org.wso2.iot.agent.services.operation;

import android.accounts.Account;
import android.content.ComponentName;
import android.content.Context;
import android.os.Build;
import android.os.Handler;
import android.util.Log;

import com.google.android.apps.work.dpcsupport.AndroidForWorkAccountSupport;
import com.google.android.apps.work.dpcsupport.ManagedConfigurationsSupport;
import com.google.android.apps.work.dpcsupport.WorkAccountAddedCallback;
import com.google.android.apps.work.dpcsupport.WorkingEnvironmentCallback;

import org.wso2.iot.agent.beans.Operation;
import org.wso2.iot.agent.services.AndroidIdChangeObserver;
import org.wso2.iot.agent.services.OperationDBService;
import org.wso2.iot.agent.services.ServiceResultCallback;
import org.wso2.iot.agent.utils.CommonUtils;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;

import java.util.Arrays;

public class GoogleAccountCreator {
    private static final String TAG = GoogleAccountCreator.class.getSimpleName();
    private static ServiceResultCallback resultCallback;
    private static Context context;
    private static OperationDBService service;
    private static Operation operation;

    public static void createGoogleAccount(Context ctx, ServiceResultCallback serviceResultCallback,
                                           Operation op) {
        context = ctx;
        resultCallback = serviceResultCallback;
        service = OperationDBService.getInstance(context.getApplicationContext());
        operation = op;
        ComponentName componentName = CommonUtils.getComponentName(context);
        AndroidForWorkAccountSupport androidForWorkAccountSupport
                = new AndroidForWorkAccountSupport(context, componentName);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            String msg = "Initialize GooglePlay enrollment";
            Log.i(TAG, msg);
            if (operation != null) {
                service.addUnsentOperation(operation, Constants.OPERATION_VALUE_PROGRESS, msg);
            }
            WorkingEnvironmentCallback callback = new WorkingEnvironmentCallback() {
                @Override
                public void onSuccess() {
                    updateLogAndDB("Device supports AFW", operation);
                    new AndroidIdChangeObserver(new Handler(), context, new ServiceResultCallback() {
                        @Override
                        public void onServiceCompletion(String androidPlayId) {
                            updateLogAndDB("Play Token fetched", operation);
                            Preference.putString(context,
                                    Constants.PreferenceFlag.GOOGLE_AFW_EMM_ANDROID_ID, androidPlayId);
                            Preference.putString(context,
                                    Constants.PreferenceFlag.GOOGLE_AFW_DEVICE_ID,
                                    CommonUtils.getDeviceId(context));
                            Preference.putBoolean(context,
                                    Constants.PreferenceFlag.IS_PROVISIONING_COMPLETE, true);

                            String url = CommonUtils.getServerURL(context) + Constants.DEVICES_ENDPOINT
                                    + CommonUtils.getDeviceId(context) + Constants.GOOGLE_ACCOUNT_UPDATE_ENDPOINT;
                            url += Constants.GOOGLE_ACCOUNT_INPROGRESS + "&googleEMMAndroidId="
                                    + androidPlayId;
                            CommonUtils.callSecuredAPI(context, url,
                                    org.wso2.iot.agent.proxy.utils.Constants.HTTP_METHODS.POST,
                                    null, (result, requestCode) -> {
                                        updateLogAndDB("User Token response", operation);
                                        if (result != null) {
                                            String responseStatus = result.get(Constants.STATUS);
                                            updateLogAndDB("User Token response code " + responseStatus, operation);
                                            if (Constants.Status.SUCCESSFUL.equals(result.get(Constants.STATUS))) {
                                                String token = result.get(Constants.RESPONSE);
                                                createAccount(token);
                                            } else {
                                                markAsError("Failure in user token fetching", operation);
                                            }

                                        } else {
                                            markAsError("No result for user token fetching", operation);
                                        }
                                    }, Constants.GOOGLE_ACCOUNT_INPROGRESS_CODE);
                        }
                    });

                }

                @Override
                public void onFailure(Error error) {
                    // Notify user, handle error (check network connection)
                    markAsError("Device does not supports AFW " + error.toString(), operation);
                }
            };

            androidForWorkAccountSupport.ensureWorkingEnvironment(callback);
        } else {
            markAsError("Device is bellow the minimum Android version for AE", operation);
        }
    }

    private static void createAccount(String token) {
        AndroidForWorkAccountSupport androidForWorkAccountSupport =
                new AndroidForWorkAccountSupport(context, CommonUtils.getComponentName(context));
        androidForWorkAccountSupport.addAndroidForWorkAccount(token.replaceAll("\"", ""),
                new WorkAccountAddedCallback() {
                    @Override
                    public void onAccountReady(Account account, String deviceHint) {
                        // Device account was successfully added to the device
                        // and is ready to be used.
                        if (account != null) {
                            updateLogAndDB(account.type + " Acc prov success with name " + account.name, operation);
                        }

                        ManagedConfigurationsSupport managedConfigurationsSupport
                                = new ManagedConfigurationsSupport(context, CommonUtils.getComponentName(context));
                        managedConfigurationsSupport.enableManagedConfigurations();
                        service.updateOperationStatus(Arrays.asList(String.valueOf(operation.getId())),
                                Constants.OPERATION_VALUE_COMPLETED);
                        notifyCompletionToServer();
                        resultCallback.onServiceCompletion(Constants.OPERATION_VALUE_COMPLETED);
                    }

                    @Override
                    public void onFailure(Error error) {
                        // The account was not successfully added. Check that the token
                        // provided was valid (it expires after a certain period of time).
                        markAsError("Failure in creating a google account on device "
                                + error.toString(), operation);
                    }
                });
    }

    private static void notifyCompletionToServer() {
        String url = CommonUtils.getServerURL(context) + Constants.DEVICES_ENDPOINT
                + CommonUtils.getDeviceId(context) + Constants.GOOGLE_ACCOUNT_UPDATE_ENDPOINT
                + Constants.GOOGLE_ACCOUNT_CREATED;
        CommonUtils.callSecuredAPI(context, url,
                org.wso2.iot.agent.proxy.utils.Constants.HTTP_METHODS.POST,
                null, (result, requestCode) -> {
                    updateLogAndDB("Called to add policy bundle", operation);
                    if (result != null) {
                        String responseStatus = result.get(Constants.STATUS);
                        if (Constants.Status.SUCCESSFUL.equals(result.get(Constants.STATUS))) {
                            service.updateOperationStatus(Arrays.asList(String.valueOf(operation.getId())),
                                    Constants.OPERATION_VALUE_COMPLETED);
                        } else {
                            markAsError("Called to add policy bundle failed "
                                    + responseStatus, operation);
                        }

                    } else {
                        markAsError("No result for add policy bundle", operation);
                    }
                }, Constants.GOOGLE_ACCOUNT_INPROGRESS_CODE);
    }


    private static void updateLogAndDB(String msg, Operation operation) {
        Log.i(TAG, msg);
        if (operation != null) {
            service.addUnsentOperation(operation, operation.getStatus(), msg);
        }
    }

    private static void markAsError(String msg, Operation operation) {
        updateLogAndDB(msg, operation);
        if (operation != null) {
            service.updateOperationStatus(Arrays.asList(String.valueOf(operation.getId())),
                    Constants.OPERATION_VALUE_ERROR);
        }
    }
}
