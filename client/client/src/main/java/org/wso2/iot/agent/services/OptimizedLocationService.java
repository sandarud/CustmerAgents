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

import android.annotation.SuppressLint;
import android.app.Service;
import android.content.Intent;
import android.location.Criteria;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Binder;
import android.os.Build;
import android.os.Bundle;
import android.os.IBinder;
import android.os.SystemClock;
import android.util.Log;
import android.widget.Toast;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.wso2.iot.agent.AndroidAgentException;
import org.wso2.iot.agent.beans.GeofenceData;
import org.wso2.iot.agent.beans.Operation;
import org.wso2.iot.agent.proxy.interfaces.APIResultCallBack;
import org.wso2.iot.agent.services.operation.OperationProcessor;
import org.wso2.iot.agent.utils.CommonUtils;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;

import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class OptimizedLocationService extends Service implements LocationListener, APIResultCallBack {

    public static final String TAG = OptimizedLocationService.class.getSimpleName();
    private static final int CHUCK_THRESHOLD = 200;
    private static final int CHUCK_SIZE = 200;
    private static boolean CHUNK_STARTED = false;
    private final LocationServiceBinder binder = new LocationServiceBinder();
    private boolean isLocationManagerUpdatingLocation;
    private float currentSpeed = 0.0f; // meters/second
    private long runStartTimeInMillis;
    private static final long LOCATION_AGE = 1000 * 10;
    private static final long GPS_FREQ_IN_DISTANCE = 5; // meters
    private static final int DISTANCE_BETWEEN_LOCATIONS = 60;
    private static final int MAL_LOCATIONS_COUNT = 3;
    private Location previousLocation = null;

    ArrayList<Location> locationList;
    ArrayList<Location> oldLocationList;
    ArrayList<Location> noAccuracyLocationList;
    ArrayList<Location> inaccurateLocationList;
    ArrayList<Location> kalmanNGLocationList;
    KalmanLatLong kalmanFilter;
    LocationManager locationManager;

    public OptimizedLocationService() {
    }

    @Override
    public void onCreate() {
        isLocationManagerUpdatingLocation = false;
        locationList = new ArrayList<>();
        noAccuracyLocationList = new ArrayList<>();
        oldLocationList = new ArrayList<>();
        inaccurateLocationList = new ArrayList<>();
        kalmanNGLocationList = new ArrayList<>();
        kalmanFilter = new KalmanLatLong(3);
        startUpdatingLocation();
    }

    @Override
    public int onStartCommand(Intent i, int flags, int startId) {
        super.onStartCommand(i, flags, startId);
        return Service.START_STICKY;
    }

    @Override
    public IBinder onBind(Intent intent) {
        return binder;
    }

    @Override
    public void onRebind(Intent intent) {
        Log.d(TAG, "onRebind ");
    }

    @Override
    public boolean onUnbind(Intent intent) {
        return true;
    }

    @Override
    public void onDestroy() {
    }

    @Override
    public void onTaskRemoved(Intent rootIntent) {
        Log.d(TAG, "onTaskRemoved ");
        this.stopUpdatingLocation();
        stopSelf();
    }

    @Override
    public void onReceiveAPIResult(Map<String, String> result, int requestCode) {
        if (requestCode == Constants.DEVICE_LOCATION_REQUEST_CODE) {
            if (result != null && Constants.Status.SUCCESSFUL.equals(result.get(Constants.STATUS))) {
                Preference.removePreference(this, Constants.PreferenceFlag.DEVICE_LOCATION_DATA);
                Log.i(TAG, "Continuous location publish successful");
                Log.i("PUBLISH_LOCATION", "Continuous location publish successful");
            } else {
                Log.e(TAG, "Continuous location publish error" + result);
                Log.e("PUBLISH_LOCATION", "Continuous location publish error" + result);
            }
        } else if (requestCode == Constants.DEVICE_LOCATION_CHUNK_REQUEST_CODE) {
            if (result != null && Constants.Status.SUCCESSFUL.equals(result.get(Constants.STATUS))) {
                try {
                    JSONArray oldLocationsArray = new JSONArray(
                            Preference.getString(this, Constants.PreferenceFlag.DEVICE_LOCATION_DATA));
                    if (oldLocationsArray.length() > CHUCK_THRESHOLD) {
                        Log.i(TAG, "more chunks to send");
                        Log.i("PUBLISH_LOCATION", "more chunks to send");
                        sendChunk();
                    } else {
                        CHUNK_STARTED = false;
                    }
                } catch (JSONException e) {
                    CHUNK_STARTED = false;
                    Log.i(TAG, "Chuck location publish remove error");
                    Log.i("PUBLISH_LOCATION", "Chuck location publish remove error");
                }

                Log.i(TAG, "Chuck location publish successful");
                Log.i("PUBLISH_LOCATION", "Chuck location publish successful");
            } else if (result != null && Constants.Status.INTERNAL_SERVER_ERROR.equals(result.get(Constants.STATUS))) {
                CHUNK_STARTED = false;
                Log.e(TAG, "Chuck location publish error 500 " + result);
                Log.e("PUBLISH_LOCATION", "Chuck location publish error 500 " + result);
            } else {
                CHUNK_STARTED = false;
                Log.e(TAG, "Chuck location publish error" + result);
                Log.e("PUBLISH_LOCATION", "Chuck location publish error" + result);
            }
        }
    }

    public class LocationServiceBinder extends Binder {
        public OptimizedLocationService getService() {
            return OptimizedLocationService.this;
        }
    }

    @Override
    public void onProviderDisabled(String provider) {
        if (Constants.DEBUG_MODE_ENABLED) {
            Log.d(TAG, "Provider disabled: " + provider);
        }
    }

    @Override
    public void onProviderEnabled(String provider) {
        if (Constants.DEBUG_MODE_ENABLED) {
            Log.d(TAG, "Provider enabled: " + provider);
        }
    }

    @Override
    public void onStatusChanged(String provider, int status, Bundle extras) {
        if (Constants.DEBUG_MODE_ENABLED) {
            Log.d(TAG, "Status changed to: " + status + " Provider: " + provider);
        }
    }

    public void startUpdatingLocation() {
        if (!this.isLocationManagerUpdatingLocation) {
            isLocationManagerUpdatingLocation = true;
            runStartTimeInMillis = SystemClock.elapsedRealtimeNanos() / 1000000;
            locationList.clear();
            oldLocationList.clear();
            noAccuracyLocationList.clear();
            inaccurateLocationList.clear();
            kalmanNGLocationList.clear();

            locationManager = (LocationManager) getSystemService(LOCATION_SERVICE);

            //Exception thrown when GPS or Network provider were not available on the user's device.
            try {
                Criteria criteria = new Criteria();
                criteria.setAccuracy(Criteria.ACCURACY_FINE);
                criteria.setPowerRequirement(Criteria.POWER_HIGH);
                criteria.setAltitudeRequired(false);
                criteria.setSpeedRequired(true);
                criteria.setCostAllowed(true);
                criteria.setBearingRequired(false);
                criteria.setHorizontalAccuracy(Criteria.ACCURACY_HIGH);
                criteria.setVerticalAccuracy(Criteria.ACCURACY_HIGH);

                long gpsFreqInMillis = Preference.getInt(this, Constants.LOCATION_PUBLISH_FREQUENCY);
                long gpsFreqInSecs = gpsFreqInMillis*1000;
//                locationManager.requestLocationUpdates(gpsFreqInSecs, GPS_FREQ_IN_DISTANCE, criteria, this, null);
                locationManager.requestLocationUpdates(gpsFreqInSecs, GPS_FREQ_IN_DISTANCE, criteria, this, null);

            } catch (IllegalArgumentException e) {
                Log.e(TAG, e.getLocalizedMessage());
            } catch (SecurityException e) {
                Log.e(TAG, e.getLocalizedMessage());
            } catch (RuntimeException e) {
                Log.e(TAG, e.getLocalizedMessage());
            }
        }
    }

    public void stopUpdatingLocation() {
        if (this.isLocationManagerUpdatingLocation) {
            locationManager.removeUpdates(this);
            isLocationManagerUpdatingLocation = false;
        }
    }

    private Location mLastLocation;


    @Override
    public void onLocationChanged(final Location pCurrentLocation) {
        Log.i("LOCATION_TRACKING_LOG/" + TAG, "Lat:" + pCurrentLocation.getLatitude() + " Long:" + pCurrentLocation.getLongitude());
        //Add new location to filter method
        filterCurrentLocation(pCurrentLocation);

        //calcul manually speed
        double speed = 0;
        if (this.mLastLocation != null)
            speed = Math.sqrt(
                    Math.pow(pCurrentLocation.getLongitude() - mLastLocation.getLongitude(), 2)
                            + Math.pow(pCurrentLocation.getLatitude() - mLastLocation.getLatitude(), 2)
            ) / (pCurrentLocation.getTime() - this.mLastLocation.getTime());
        //if there is speed from location
        if (pCurrentLocation.hasSpeed())
            //get location speed
            speed = pCurrentLocation.getSpeed();

        this.mLastLocation = pCurrentLocation;

        int speedKM = (int) ((speed * 3600) / 1000);

        String speedLimit = Preference.getString(this, Constants.PreferenceFlag.SPEED_LIMIT);
        if (speedLimit != null) {
            String payload = Preference.getString(this, Constants.PreferenceFlag.APPLIED_POLICY);
            OperationProcessor operationProcessor = new OperationProcessor(this);
            ObjectMapper mapper = new ObjectMapper();
            PolicyOperationsMapper operationsMapper = new PolicyOperationsMapper();
            mapper.configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
            mapper.configure(SerializationFeature.FAIL_ON_EMPTY_BEANS, false);

            String correctivePolicy = null;
            String alreadyAppliedCorrectivePolicy = null;
            List<Integer> correctiveActionIds = new ArrayList<>();
            String operationCode = null;
            try {
                List<org.wso2.iot.agent.beans.Operation> operations = mapper.readValue(payload, mapper.getTypeFactory()
                        .constructCollectionType(List.class, Operation.class));
                for (org.wso2.iot.agent.beans.Operation op : operations) {
                    if (Constants.Operation.SPEED_LIMIT_CHECK.equals(op.getCode())) {
                        op = operationsMapper.getOperation(op);
                        operationCode = op.getCode();
                        correctiveActionIds = op.getCorrectiveActionIds();
                        String correctivePolicyKey;
                        if (correctiveActionIds.isEmpty() ) {
                            correctivePolicyKey = Constants.CORRECTIVE_POLICY_PREFIX
                                    .concat(String.valueOf(correctiveActionIds.get(0)));
                            correctivePolicy = Preference.getString(this, correctivePolicyKey);
                        }
                        String appliedCorrectivePolicyKey = Constants.APPLIED_CORRECTIVE_POLICY_PREFIX
                                .concat(String.valueOf(correctiveActionIds.get(0)));
                        alreadyAppliedCorrectivePolicy = Preference.getString(this, appliedCorrectivePolicyKey);
                    }
                }
            } catch (JsonProcessingException e) {
                Log.e(TAG, "Error occurred while mapping operation bean " + e.getMessage());
            } catch (AndroidAgentException e) {
                Log.e(TAG, "Error occurred while retrieving operation " + e.getMessage());
            }


            if (speedKM > Integer.parseInt(speedLimit) && operationCode != null && operationCode.equals(Constants.Operation.SPEED_LIMIT_CHECK)) {
                try {
                    if (alreadyAppliedCorrectivePolicy == null) {
                        operationProcessor.setCorrectivePolicyBundle(correctivePolicy, correctiveActionIds.get(0));
                    }
                } catch (AndroidAgentException e) {
                    Log.e(TAG, "Error occurred while trying to set corrective policy bundle " + e.getMessage());
                }
            } else {
                if (alreadyAppliedCorrectivePolicy != null) {
                    String key = Constants.APPLIED_CORRECTIVE_POLICY_PREFIX
                            .concat(String.valueOf(correctiveActionIds.get(0)));
                    try {
                        CommonUtils.revokeCorrectivePolicy(this, alreadyAppliedCorrectivePolicy, key);
                    } catch (AndroidAgentException e) {
                        Log.e(TAG, "Error occurred while trying to revoke corrective policy " + e.getMessage());
                    }
                }
            }
        }
    }

    @SuppressLint("NewApi")
    private long getLocationAge(Location newLocation) {
        long locationAge;
        if (android.os.Build.VERSION.SDK_INT >= Build.VERSION_CODES.JELLY_BEAN_MR1) {
            long currentTimeInMilli = SystemClock.elapsedRealtimeNanos() / 1000000;
            long locationTimeInMilli = newLocation.getElapsedRealtimeNanos() / 1000000;
            locationAge = currentTimeInMilli - locationTimeInMilli;
        } else {
            locationAge = System.currentTimeMillis() - newLocation.getTime();
        }
        return locationAge;
    }

    private boolean filterCurrentLocation(Location location) {

        Log.d("PUBLISH_LOCATION", "PUBLISH_LOCATION");

        long age = getLocationAge(location);
        Log.i(TAG, "Location new");
        if (previousLocation != null){
            Log.d("PUBLISH_LOCATION", "previousLocation");
            double distance = previousLocation.distanceTo(location);
            if (distance >= 600){
                Log.d("PUBLISH_LOCATION", "distance >= 500: " + distance );
                Log.i(TAG, "Distance is greater that 50, speed " + location.getSpeed());
                previousLocation = location;
                return false;
            }
        }
        Toast.makeText(OptimizedLocationService.this, "Speed: " + location.getSpeed(), Toast.LENGTH_LONG).show();

        Log.d("PUBLISH_LOCATION", "Speed: " + location.getSpeed());
        previousLocation = location;
        if (location.getSpeed() <= 0.5){
            // not moving
            return false;
        }

        if (age > LOCATION_AGE) {
            Log.i(TAG, "Location is old");
            oldLocationList.add(location);
            return false;
        }

        if (location.getAccuracy() <= 0) {
            Log.i(TAG, "Invalid location values.");
            noAccuracyLocationList.add(location);
            return false;
        }

        // Filter location using kalman filter
        float speed;
        long locationTimeInMillis = location.getElapsedRealtimeNanos() / 1000000;
        long elapsedTimeInMillis = locationTimeInMillis - runStartTimeInMillis;
        if (currentSpeed == 0.0f) {
            //meters per second
            speed = 3.0f;
        } else {
            speed = currentSpeed;
        }

        kalmanFilter.Process(location.getLatitude(), location.getLongitude(), location.getAccuracy(),
                elapsedTimeInMillis, speed);
        double predictedLat = kalmanFilter.get_lat();
        double predictedLng = kalmanFilter.get_lng();

        Location predictedLocation = new Location("");
        predictedLocation.setLatitude(predictedLat);
        predictedLocation.setLongitude(predictedLng);
        float predictedDeltaInMeters = predictedLocation.distanceTo(location);

        if (predictedDeltaInMeters > DISTANCE_BETWEEN_LOCATIONS) {
            //Removing kalman Filter detected mal GPS
            kalmanFilter.consecutiveRejectCount += 1;

            if (kalmanFilter.consecutiveRejectCount > MAL_LOCATIONS_COUNT) {
                //reset kalman Filter if it rejects more than 3 times in raw.
                kalmanFilter = new KalmanLatLong(3);
            }
            kalmanNGLocationList.add(location);
            return false;
        } else {
            kalmanFilter.consecutiveRejectCount = 0;
        }
        currentSpeed = location.getSpeed();
        locationList.add(location);

        // store and push locations
        JSONArray oldLocationsArray = new JSONArray();
        JSONObject currentLocation = new JSONObject();
        JSONObject locationDataPayload = new JSONObject();
        String url =
                CommonUtils.getServerURL(this) + Constants.DEVICE_LOCATION_ENDPOINT + CommonUtils.getDeviceId(this);
        try {
            Log.d("PUBLISH_LOCATION", "Trying..");
            currentLocation.put(Constants.LocationInfo.DEVICE_LOCATION_TIME_STAMP, System.currentTimeMillis());
            currentLocation.put(Constants.LocationInfo.LATITUDE, predictedLocation.getLatitude());
            currentLocation.put(Constants.LocationInfo.LONGITUDE, predictedLocation.getLongitude());

            if (Preference.hasPreferenceKey(this, Constants.PreferenceFlag.DEVICE_LOCATION_DATA)) {
                oldLocationsArray = new JSONArray(
                        Preference.getString(this, Constants.PreferenceFlag.DEVICE_LOCATION_DATA));
            }
            oldLocationsArray.put(currentLocation);
            checkTransition(oldLocationsArray);
            locationDataPayload.put(Constants.LocationInfo.LATITUDE, predictedLocation.getLatitude());
            locationDataPayload.put(Constants.LocationInfo.LONGITUDE, predictedLocation.getLongitude());
            locationDataPayload.put(Constants.OPERATION_ID, Constants.DEVICE_LOCATION_REQUEST_CODE);
            locationDataPayload.put(Constants.LocationInfo.LOCATIONS, oldLocationsArray);
            Preference.putString(this, Constants.PreferenceFlag.DEVICE_LOCATION_DATA, oldLocationsArray.toString());
            Log.i(TAG, "Points size " + oldLocationsArray.length());
            Log.d("PUBLISH_LOCATION", "Points: " + oldLocationsArray.length());
            if (oldLocationsArray.length() >= 30 && (oldLocationsArray.length() % 10 == 0) && !CHUNK_STARTED) {
                Log.d("PUBLISH_LOCATION", "if..");
                if(CommonUtils.isNetworkAvailable(this)) {
                    Log.d("PUBLISH_LOCATION", String.valueOf(CommonUtils.isNetworkAvailable(this)));
                    Log.d("PUBLISH_LOCATION", locationDataPayload.toString());

                    if (oldLocationsArray.length() >= CHUCK_THRESHOLD) { // start batch mode
                        CHUNK_STARTED = true;
                        Log.i("LOCATION_TRACKING_LOG/" + TAG, "Batch mode locations publishing");
                        sendChunk();
                        Log.i(TAG, "locations published batch mode. Points size:" + oldLocationsArray.length());
                    } else {
                        CHUNK_STARTED = false;
                        Log.i("LOCATION_TRACKING_LOG/" + TAG, "Single location publishing");
                        CommonUtils.callSecuredAPI(this, url, org.wso2.iot.agent.proxy.utils.Constants.HTTP_METHODS.PUT,
                                locationDataPayload.toString(), OptimizedLocationService.this,
                                Constants.DEVICE_LOCATION_REQUEST_CODE);
                        Log.i(TAG, "locations published");
                    }
                } else {
                    Log.i(TAG, "Network connection not available");
                }
            }
        } catch (JSONException e) {
            CHUNK_STARTED = false;
            Log.e(TAG, "Error occurred while creating a location data payload", e);
        }
        return true;
    }

    private void sendChunk() throws JSONException {
        String url = CommonUtils.getServerURL(this) + Constants.DEVICE_LOCATION_ENDPOINT
                + CommonUtils.getDeviceId(this);
        JSONArray oldLocationsArray = new JSONArray(
                Preference.getString(this, Constants.PreferenceFlag.DEVICE_LOCATION_DATA));
        JSONObject lastPositionInChuck = oldLocationsArray.getJSONObject(CHUCK_SIZE - 1);

        JSONObject locationDataPayload = new JSONObject();
        locationDataPayload.put(Constants.LocationInfo.LATITUDE, lastPositionInChuck.get(Constants.LocationInfo.LATITUDE));
        locationDataPayload.put(Constants.LocationInfo.LONGITUDE, lastPositionInChuck.get(Constants.LocationInfo.LONGITUDE));
        locationDataPayload.put(Constants.OPERATION_ID, Constants.DEVICE_LOCATION_CHUNK_REQUEST_CODE); // This has no use
        JSONArray payloadArray = new JSONArray();
        for (int i = 0; i < CHUCK_SIZE; i++) {
            payloadArray.put(oldLocationsArray.get(0));
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT) {
                oldLocationsArray.remove(0);
            }
        }
        locationDataPayload.put(Constants.LocationInfo.LOCATIONS, payloadArray);
        Log.i(TAG, "sending chuck out of " + oldLocationsArray.length());
        CommonUtils.callSecuredAPI(this, url, org.wso2.iot.agent.proxy.utils.Constants.HTTP_METHODS.PUT,
                locationDataPayload.toString(), OptimizedLocationService.this,
                Constants.DEVICE_LOCATION_CHUNK_REQUEST_CODE);
    }

    private void checkTransition(JSONArray previousLocationsList) {
        try {
            if (Preference.hasPreferenceKey(getApplicationContext(), Constants.GeoFence.FENCE_DATA)) {
                if (previousLocationsList.length() > 5) {
                    Set<String> fenceList = Preference.getStringSet(getApplicationContext(),
                            Constants.GeoFence.FENCE_DATA);
                    ObjectMapper mapper = new ObjectMapper();
                    GeofenceData inFence = null;
                    if (Preference.hasPreferenceKey(getApplicationContext(), Constants.GeoFence.IN_FENCE)) {
                        //If the device recorded already inside a fence
                        String inFenceData = Preference.getString(getApplicationContext(), Constants.GeoFence.IN_FENCE);
                        inFence = mapper.readValue(inFenceData, new TypeReference<GeofenceData>(){});
                        int count = CommonUtils.checkGeoFenceState(previousLocationsList, mapper,
                                inFence);
                        if (count == Constants.GeoFence.FENCE_IN) {
                            Preference.putString(getApplicationContext(), Constants.GeoFence.LAST_GEO_TRANSITION_TYPE,
                                    Constants.GeoFence.TRANSITION_STAT);
                            sendTransition(Constants.GeoFence.TRANSITION_STAT, inFence.getId());
                            return;
                        }
                    }

                    int fenceCount = fenceList.size();
                    int index = 0;
                    for (String fenceData : fenceList) {
                        GeofenceData geoFenceData = mapper.readValue(fenceData, new TypeReference<GeofenceData>() {});
                        index++;
                        if (inFence != null && inFence.equals(geoFenceData) && fenceCount > 1) {
                            continue;
                        }
                        int count = CommonUtils.checkGeoFenceState(previousLocationsList, mapper,
                                geoFenceData);
                        if (count == Constants.GeoFence.FENCE_OUT && index == fenceCount) {
                            String lastTransition = Preference.getString(getApplicationContext(),
                                    Constants.GeoFence.LAST_GEO_TRANSITION_TYPE);
                            if (lastTransition == null || !lastTransition.equalsIgnoreCase(Constants.GeoFence.TRANSITION_EXIT)) {
                                Preference.putString(getApplicationContext(), Constants.GeoFence.LAST_GEO_TRANSITION_TYPE,
                                        Constants.GeoFence.TRANSITION_EXIT);
                                Preference.removePreference(getApplicationContext(), Constants.GeoFence.IN_FENCE);
                                sendTransition(Constants.GeoFence.TRANSITION_EXIT, geoFenceData.getId());
                            }
                        } else if (count == Constants.GeoFence.FENCE_IN) {
                            Preference.putString(getApplicationContext(), Constants.GeoFence.LAST_GEO_TRANSITION_TYPE,
                                    Constants.GeoFence.TRANSITION_ENTER);
                            Preference.putString(getApplicationContext(),
                                    Constants.GeoFence.IN_FENCE, geoFenceData.toJson());
                            sendTransition(Constants.GeoFence.TRANSITION_ENTER, geoFenceData.getId());
                        }
                    }
                }
            }
        } catch (JsonProcessingException e) {
            Log.e(TAG, "Failed to retrieve geo fence state. Fence parsing error", e);
        } catch (JSONException e) {
            Log.e(TAG, "Failed while mapping json payload to Geofence bean", e);
        }

    }

    private void sendTransition(String transitionType, int fenceId) {
        if (Constants.DEBUG_MODE_ENABLED) {
            Log.d(TAG, "GeoFence transition detected " + transitionType);
        }
        Intent intent = new Intent(Constants.GeoFence.TRANSITION_DETECTION);
        intent.putExtra(Constants.GeoFence.TRANSITION_TYPE, transitionType);
        intent.putExtra(Constants.GeoFence.FENCE_ID, fenceId);
        sendBroadcast(intent);
    }
}


