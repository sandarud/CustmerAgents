package org.wso2.iot.agent.events.listeners;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

import org.wso2.iot.agent.AndroidAgentException;
import org.wso2.iot.agent.R;
import org.wso2.iot.agent.activities.BackgroundActivity;
import org.wso2.iot.agent.proxy.interfaces.APIResultCallBack;
import org.wso2.iot.agent.services.operation.OperationProcessor;
import org.wso2.iot.agent.utils.CommonUtils;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;

import java.util.Map;
import java.util.Set;

public class GeoFenceTransitionListener extends BroadcastReceiver implements APIResultCallBack {

    private static final String TAG = GeoFenceTransitionListener.class.getName();
    private OperationProcessor operationProcessor;

    @Override
    public void onReceive(Context context, Intent intent) {
        operationProcessor = new OperationProcessor(context);
        String transitionType = intent.getStringExtra(Constants.GeoFence.TRANSITION_TYPE);
        switch (transitionType) {
            case Constants.GeoFence.TRANSITION_ENTER:
                if (Preference.hasPreferenceKey(context, Constants.GEO_ENTER_ACTIONS)) {
                    Set<String> enterActionIds = Preference.getStringSet(context, Constants.GEO_ENTER_ACTIONS);
                    for (String enterActionId : enterActionIds) {
                        applyGeoFenceTransitionActions(context, enterActionId);
                    }
                    Intent intent2 = new Intent(context, BackgroundActivity.class);
                    CommonUtils.displayNotification(context,
                                                    R.drawable.data_encryption_96,
                                                    "Entered Geo fence",
                                                    "You've entered to a geofence",
                                                    intent2,
                                                    Constants.GeoFence.GEOFENCE_NOTIFICATION_TAG,
                                                    100);
                    Log.i(TAG, "++++++++Enter+++++");
                }
                break;
            case Constants.GeoFence.TRANSITION_EXIT:
                if (Preference.hasPreferenceKey(context, Constants.GEO_EXIT_ACTIONS)) {
                    Set<String> exitActionIds = Preference.getStringSet(context, Constants.GEO_EXIT_ACTIONS);
                    for (String exitActionId : exitActionIds) {
                        applyGeoFenceTransitionActions(context, exitActionId);
                    }
                    Intent intent2 = new Intent(context, BackgroundActivity.class);
                    CommonUtils.displayNotification(context,
                                                    R.drawable.data_encryption_96,
                                                    "Exited from geofence",
                                                    "You've exited from a geofence",
                                                    intent2,
                                                    Constants.GeoFence.GEOFENCE_NOTIFICATION_TAG,
                                                    100);
                }
        }
    }

    private void applyGeoFenceTransitionActions(Context context, String actionId) {
        String policyKey = Constants.CORRECTIVE_POLICY_PREFIX.concat(String.valueOf(actionId));
        if (Preference.hasPreferenceKey(context, policyKey)) {
            String policyPayload = Preference.getString(context, policyKey);
            try {
                operationProcessor.setGeofencePolicyBundle(policyPayload, actionId, Constants.FENCE_IN);
            } catch (AndroidAgentException e) {
                String msg = "Error occurred while applying geo fence policy with" +
                             " Id " + actionId;
                Log.e(TAG, msg, e);
            }
        } else if (Preference.hasPreferenceKey(context, Constants.CORRECTIVE_EMAIL)){
            String requestParams = "[\"MAIL\"]";
            String url = CommonUtils.getServerURL(context) + "/admin/devices/"+CommonUtils
                    .getDeviceId(context)+"/"+Constants.Operation.GEOFENCE;
            CommonUtils.callSecuredAPI(context, url, org.wso2.iot.agent.proxy.utils.Constants.HTTP_METHODS.POST,
                                       requestParams, GeoFenceTransitionListener.this,
                                       Constants.GEOFENCE_OPERATION_REQUEST_CODE);
        } else {
            String msg = "No associated geo fence transition actions found for the transition";
            Log.i(TAG, msg);
        }
    }

    @Override
    public void onReceiveAPIResult(Map<String, String> result, int requestCode) {
        String responseStatus;
        String response;
        if (requestCode == Constants.GEOFENCE_OPERATION_REQUEST_CODE) {
            if (result != null) {
                responseStatus = result.get(Constants.STATUS_KEY);
                if (Constants.Status.SUCCESSFUL.equals(responseStatus)) {
                    response = result.get(Constants.RESPONSE);
                    if (response != null && !response.isEmpty()) {
                        Log.i(TAG, "Successfully sent geofence transition details");
                        return;
                    }
                }
            }
        }
        Log.e(TAG, "Failed to send geofence transition details");
    }
}
