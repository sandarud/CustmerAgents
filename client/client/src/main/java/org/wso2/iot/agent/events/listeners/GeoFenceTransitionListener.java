package org.wso2.iot.agent.events.listeners;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

import org.wso2.iot.agent.AndroidAgentException;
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
                }
                break;
            case Constants.GeoFence.TRANSITION_EXIT:
                if (Preference.hasPreferenceKey(context, Constants.GEO_EXIT_ACTIONS)) {
                    Set<String> exitActionIds = Preference.getStringSet(context, Constants.GEO_EXIT_ACTIONS);
                    for (String exitActionId : exitActionIds) {
                        applyGeoFenceTransitionActions(context, exitActionId);
                    }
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
            CommonUtils.callSecuredAPI(context, "/{DEVICE_TYPE}/{DEVICE_ID}/{corrective}/{email}",
                                       org.wso2.iot.agent.proxy.utils.Constants.HTTP_METHODS.POST
                    , null, GeoFenceTransitionListener.this, 400);
        } else {
            String msg = "No associated geo fence transition actions found for the transition";
            Log.i(TAG, msg);
        }
    }

    @Override
    public void onReceiveAPIResult(Map<String, String> result, int requestCode) {

    }
}
