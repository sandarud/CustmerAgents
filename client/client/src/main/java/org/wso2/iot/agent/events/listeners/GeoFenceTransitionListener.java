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

    @Override
    public void onReceive(Context context, Intent intent) {
        String transitionType = intent.getStringExtra(Constants.GeoFence.TRANSITION_TYPE);
        int fenceId = intent.getIntExtra(Constants.GeoFence.FENCE_ID, 0);
        if (transitionType != null && fenceId > 0) {
            switch (transitionType) {
                case Constants.GeoFence.TRANSITION_ENTER:
                    if (Preference.hasPreferenceKey(context, Constants.GeoFence.FENCE_EVENTS)) {
                        Map<String, String> eventMap = Preference.getStringMap(context,
                                                                        Constants.GeoFence.FENCE_EVENTS);
                        String eventString = eventMap.get(Constants.GeoFence.FENCE_ID_PREFIX
                                                                  .concat(Integer.toString(fenceId)));
                        applyGeoFenceTransitionActions(context, eventString, Constants.GeoFence.EVENT_IN,
                                                       Constants.Event.GEOFENCE_EVENT);

                    }
                    Intent intent2 = new Intent(context, BackgroundActivity.class);
                    CommonUtils.displayNotification(context,
                                                    R.drawable.data_encryption_96,
                                                    "Entered Geo fence",
                                                    "You've entered to a geofence",
                                                    intent2,
                                                    Constants.GeoFence.GEOFENCE_NOTIFICATION_TAG,
                                                    100);
                    break;
                case Constants.GeoFence.TRANSITION_EXIT:
                    if (Preference.hasPreferenceKey(context, Constants.GeoFence.FENCE_EVENTS)) {
                        Map<String, String> eventMap = Preference.getStringMap(context,
                                                                               Constants.GeoFence.FENCE_EVENTS);
                        String eventString = eventMap.get(Constants.GeoFence.FENCE_ID_PREFIX
                                                                  .concat(Integer.toString(fenceId)));
                        applyGeoFenceTransitionActions(context, eventString, Constants.GeoFence.EVENT_OUT, Constants.Event.GEOFENCE_EVENT);
                    }
                    intent2 = new Intent(context, BackgroundActivity.class);
                    CommonUtils.displayNotification(context,
                                                    R.drawable.data_encryption_96,
                                                    "Exited from geofence",
                                                    "You've exited from a geofence",
                                                    intent2,
                                                    Constants.GeoFence.GEOFENCE_NOTIFICATION_TAG,
                                                    100);
                    break;
                case Constants.GeoFence.TRANSITION_STAT:
                    if (Preference.hasPreferenceKey(context, Constants.GeoFence.FENCE_EVENTS)) {
                        Map<String, String> eventMap = Preference.getStringMap(context,
                                                                               Constants.GeoFence.FENCE_EVENTS);
                        String eventString = eventMap.get(Constants.GeoFence.FENCE_ID_PREFIX
                                                                  .concat(Integer.toString(fenceId)));
                        applyGeoFenceTransitionActions(context, eventString, Constants.GeoFence.EVENT_STAT, Constants.Event.GEOFENCE_EVENT);
                    }
                    intent2 = new Intent(context, BackgroundActivity.class);
                    CommonUtils.displayNotification(context,
                                                    R.drawable.data_encryption_96,
                                                    "Stationary in fence",
                                                    "You're stationary in geofence",
                                                    intent2,
                                                    Constants.GeoFence.GEOFENCE_NOTIFICATION_TAG,
                                                    100);
            }
        }
    }

    private void applyGeoFenceTransitionActions(Context context, String eventString,
                                                String eventLogic, String eventSource) {
        try {
            JSONArray eventArray = new JSONArray(eventString);
            for (int i = 0; i < eventArray.length(); i++) {
                JSONObject event = eventArray.getJSONObject(i);
                if (event.getString(Constants.Event.EVENT_LOGIC).equalsIgnoreCase(eventLogic)) {
                    JSONArray eventActions = new JSONArray(event.getString(Constants.Event.EVENT_ACTIONS));
                    for (int j = 0; j < eventActions.length(); j++) {
                        JSONObject eventAction = eventActions.getJSONObject(j);
                        String actionType = eventAction.getString(Constants.Event.ACTION_TYPE);
                        if (actionType.equalsIgnoreCase(Constants.Event.ACTION_TYPE_MAIL)) {
                            String requestParams = "[\"MAIL\"]";
                            String url = CommonUtils.getServerURL(context) + "/admin/devices/"+CommonUtils
                                    .getDeviceId(context)+"/"+Constants.Operation.GEOFENCE;
                            CommonUtils.callSecuredAPI(context, url, org.wso2.iot.agent.proxy.utils.Constants.HTTP_METHODS.POST,
                                                       requestParams, GeoFenceTransitionListener.this,
                                                       Constants.GEOFENCE_OPERATION_REQUEST_CODE);
                        } else if (actionType.equalsIgnoreCase(Constants.Event.ACTION_TYPE_POLICY)) {
                            //not implemented yet
                        } else {
                            Log.w(TAG, "Invalid action type found for event " + eventSource);
                        }
                    }
                }
            }
        } catch (JSONException e) {
            Log.e(TAG, "Failed to parse event payload " + eventString, e);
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
