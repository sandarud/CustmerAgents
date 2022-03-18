package org.wso2.iot.agent.services;

import android.content.Context;
import android.util.Log;

import org.json.JSONException;
import org.json.JSONObject;
import org.wso2.iot.agent.AndroidAgentException;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;

import java.util.List;
import java.util.Map;
import java.util.Set;

public class EventRevokeHandler {
    private static final String TAG = EventRevokeHandler.class.getSimpleName();
    private final Context context;
    public EventRevokeHandler(Context context) {
        this.context = context;
    }

    public void revokeExistingEvents(Map<String, List<String>> revokeEventMap)
            throws AndroidAgentException {
        for (String eventSourceKey : revokeEventMap.keySet()) {
            List<String> revokeEventList = revokeEventMap.get(eventSourceKey);
            if (revokeEventList != null && !revokeEventList.isEmpty()) {
                for (String revokingEvent : revokeEventList) {
                    try {
                        JSONObject revokingObj = new JSONObject(revokingEvent);
                        int eventDefId = revokingObj.getInt(Constants.Event.DEFINITION_ID);
                        if (eventSourceKey.equalsIgnoreCase(Constants.Event.GEOFENCE_EVENT)) {
                            revokeGeoFenceEvent(eventDefId);
                        }
                    } catch (JSONException e) {
                        String msg = "Failed to parse event payload " + revokingEvent;
                        Log.e(TAG, msg, e);
                        throw new AndroidAgentException(msg, e);
                    }
                }
            }
        }
    }

    private void revokeGeoFenceEvent(int eventDefId) throws JSONException {

        Set<String> geoFenceDataSet = null;
        if (Preference.getStringSet(context, Constants.GeoFence.FENCE_DATA) != null) {
            geoFenceDataSet = Preference.getStringSet(context, Constants.GeoFence.FENCE_DATA);
            for (String geoFenceData : geoFenceDataSet) {
                int fenceId = new JSONObject(geoFenceData).getInt(Constants.GeoFence.FENCE_ID);
                if (fenceId == eventDefId) {
                    geoFenceDataSet.remove(geoFenceData);
                    break;
                }
            }
        }
        Map<String, String> fenceEventMap = null;
        if (Preference.getStringMap(context, Constants.GeoFence.FENCE_EVENTS) != null) {
            fenceEventMap = Preference.getStringMap(context, Constants.GeoFence.FENCE_EVENTS);
            String eventKey = Constants.GeoFence.FENCE_ID_PREFIX.concat(Integer.toString(eventDefId));
            String fenceEvents = fenceEventMap.get(eventKey);
            if (fenceEvents != null) {
                fenceEventMap.remove(eventKey);
            }
        }
        if (fenceEventMap!=null) {
            Preference.putStringMap(context, Constants.GeoFence.FENCE_EVENTS, fenceEventMap);
        } else {
            Preference.removePreference(context, Constants.GeoFence.FENCE_EVENTS);
        }
        if (geoFenceDataSet!=null) {
            Preference.putStringSet(context, Constants.GeoFence.FENCE_DATA, geoFenceDataSet);
        } else {
            Preference.removePreference(context, Constants.GeoFence.FENCE_DATA);
        }
        Log.i(TAG, "Removed geo fence successfully with ID " + eventDefId);
    }
}
