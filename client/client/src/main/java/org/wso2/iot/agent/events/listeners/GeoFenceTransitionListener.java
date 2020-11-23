package org.wso2.iot.agent.events.listeners;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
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
    private Context context;
    @Override
    public void onReceive(Context context, Intent intent) {
        this.context = context;
        String transitionType = intent.getStringExtra(Constants.GeoFence.TRANSITION_TYPE);
        int fenceId = intent.getIntExtra(Constants.GeoFence.FENCE_ID, 0);
        if (transitionType != null && fenceId > 0) {
            Intent fenceTransitionIntent = new Intent(context, BackgroundActivity.class);
            switch (transitionType) {
                case Constants.GeoFence.TRANSITION_ENTER:
                    if (Preference.hasPreferenceKey(context, Constants.GeoFence.FENCE_EVENTS)) {
                        triggerGeoFenceActions(fenceId, Constants.GeoFence.EVENT_IN);
                    }
                    sendFenceInNotification(fenceTransitionIntent);
                    break;
                case Constants.GeoFence.TRANSITION_EXIT:
                    if (Preference.hasPreferenceKey(context, Constants.GeoFence.FENCE_EVENTS)) {
                        triggerGeoFenceActions(fenceId, Constants.GeoFence.EVENT_OUT);
                    }
                    sendFenceOutNotification(fenceTransitionIntent);
                    break;
                default:
                    Log.w(TAG, "Defined transition type " + transitionType + "is invalid");
            }
        }
    }

    private void sendFenceOutNotification(Intent fenceTransitionIntent) {
        fenceTransitionIntent = new Intent(context, BackgroundActivity.class);
        CommonUtils.displayNotification(context,
                                        R.drawable.data_encryption_96,
                                        context.getResources().getString(R.string.title_geofence_exit),
                                        context.getResources().getString(R.string.msg_geofence_exit),
                                        fenceTransitionIntent,
                                        Constants.GeoFence.GEOFENCE_NOTIFICATION_TAG,
                                        100);
    }

    private void sendFenceInNotification(Intent fenceTransitionIntent) {
        CommonUtils.displayNotification(context,
                                        R.drawable.data_encryption_96,
                                        context.getResources().getString(R.string.title_geofence_enter),
                                        context.getResources().getString(R.string.msg_geofence_enter),
                                        fenceTransitionIntent,
                                        Constants.GeoFence.GEOFENCE_NOTIFICATION_TAG,
                                        100);
    }

    private void triggerGeoFenceActions(int fenceId, String eventLogic) {
        Map<String, String> eventMap = Preference.getStringMap(context, Constants.GeoFence.FENCE_EVENTS);
        if (eventMap != null && !eventMap.isEmpty()) {
            String eventKey = Constants.GeoFence.FENCE_ID_PREFIX.concat(Integer.toString(fenceId));
            String eventData = eventMap.get(eventKey);
            if (eventData != null) {
                if (Constants.DEBUG_MODE_ENABLED) {
                    Log.d(TAG, "Geo fence transition event triggering with event payload " + eventData);
                }
                applyGeoFenceTransitionActions(eventData, eventLogic);
            } else {
                Log.e(TAG, "Failed to trigger geo fence actions for transition type " + eventLogic +
                           " No event data found for geo fence event with ID " + eventKey);
            }
        }
    }

    private void applyGeoFenceTransitionActions(String eventString, String eventLogic) {
        try {
            JSONArray eventArray = new JSONArray(eventString);
            for (int i = 0; i < eventArray.length(); i++) {
                JSONObject event = eventArray.getJSONObject(i);
                if (event.getString(Constants.Event.EVENT_LOGIC).equalsIgnoreCase(eventLogic)) {
                    if (event.getString(Constants.Event.EVENT_ACTIONS) != null) {
                        JSONArray eventActions = new JSONArray(event.getString(Constants.Event.EVENT_ACTIONS));
                        for (int j = 0; j < eventActions.length(); j++) {
                            JSONObject eventAction = eventActions.getJSONObject(j);
                            String actionType = eventAction.getString(Constants.Event.ACTION_TYPE);
                            if (actionType != null && !actionType.trim().isEmpty()) {
                                if (actionType.equalsIgnoreCase(Constants.Event.ACTION_TYPE_MAIL)) {
                                    triggerEmailAction();
                                } else if (actionType.equalsIgnoreCase(Constants.Event.ACTION_TYPE_POLICY)) {
                                    //not implemented yet
                                } else {
                                    Log.w(TAG, "Invalid action type found for event " + Constants.Event.GEOFENCE_EVENT);
                                }
                            }
                        }
                    } else {
                        Log.e(TAG, "Failed to trigger geo fence actions." +
                                   " No suitable actions found for geo fence transition type " + eventLogic);
                    }
                }
            }
        } catch (JSONException e) {
            Log.e(TAG, "Failed to parse event payload " + eventString, e);
        }
    }

    private void triggerEmailAction() {
        String requestParams = "[\"MAIL\"]";
        String url = CommonUtils.getServerURL(context) + "/admin/devices/" + CommonUtils
                .getDeviceId(context) + "/" + Constants.Operation.GEOFENCE;
        CommonUtils.callSecuredAPI(context, url, org.wso2.iot.agent.proxy.utils.Constants.HTTP_METHODS.POST,
                                   requestParams, GeoFenceTransitionListener.this,
                                   Constants.GEOFENCE_OPERATION_REQUEST_CODE);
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
                        Log.i(TAG, "Successfully sent geo fence transition details");
                        return;
                    }
                }
            }
        }
        Log.e(TAG, "Failed to send geo fence transition details");
    }
}
