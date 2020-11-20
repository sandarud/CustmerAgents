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

package org.wso2.iot.agent.services.location;

import android.annotation.SuppressLint;
import android.app.Service;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Binder;
import android.os.Build;
import android.os.Bundle;
import android.os.IBinder;
import android.provider.Settings;
import android.util.Log;

import androidx.core.content.ContextCompat;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationCallback;
import com.google.android.gms.location.LocationRequest;
import com.google.android.gms.location.LocationResult;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.LocationSettingsRequest;
import com.google.android.gms.location.SettingsClient;
import com.google.gson.JsonArray;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.wso2.iot.agent.R;
import org.wso2.iot.agent.activities.AlreadyRegisteredActivity;
import org.wso2.iot.agent.beans.GeofenceData;
import org.wso2.iot.agent.beans.LatLngBound;
import org.wso2.iot.agent.events.beans.EventPayload;
import org.wso2.iot.agent.events.listeners.GeoFenceTransitionListener;
import org.wso2.iot.agent.events.publisher.HttpDataPublisher;
import org.wso2.iot.agent.proxy.interfaces.APIResultCallBack;
import org.wso2.iot.agent.services.LocationUpdateReceiver;
import org.wso2.iot.agent.utils.CommonUtils;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * This class holds the function implementations of the location service.
 */
public class LocationService extends Service implements LocationListener, APIResultCallBack {

    private static final String TAG = LocationService.class.getSimpleName();

    private FusedLocationProviderClient mFusedLocationClient = null;
    private LocationManager locationManager = null;
    private static final long MIN_DISTANCE_CHANGE_FOR_UPDATES = 1; //If more than 1Km
    private static final long MIN_TIME_BW_UPDATES = 1000 * 60 * 5; //If more than 5 minutes
    private static final long MIN_TIME_BW_UPDATE_CONTINUOUSLY = 1000 * 10;
    private static final long FASTEST_INTERVAL = 1000 * 60; //Only receive at most once a minute
    private static final long FASTEST_INTERVAL_CONTINUOUSLY = 1000 * 3; //
    private List<String> providers = new ArrayList<>();
    private boolean isUpdateRequested = false;
    private final IBinder mBinder = new LocalBinder();
    private long lastPublishedLocationTime;
    private static double preLatitude;
    private static double preLongitude;
    private GeoFenceTransitionListener geoFenceListener;

    private final LocationCallback mLocationCallback = new LocationCallback() {
        @Override
        public void onLocationResult(LocationResult locationResult) {
            Location location = null;
            long locationTime = 0;
            for (Location l : locationResult.getLocations()) {
                if (l != null && l.getTime() > locationTime) {
                    locationTime = l.getTime();
                    location = l;
                }
            }
            onLocationChanged(location);
        }
    };

    @Override public void onReceiveAPIResult(Map<String, String> result, int requestCode) {
        if (result != null) {
            if (Constants.Status.SUCCESSFUL.equals(result.get(Constants.STATUS))) {
                Preference.removePreference(this, Constants.PreferenceFlag.DEVICE_LOCATION_DATA);
                Log.i(TAG,"Continuous location publish successful");
            }else {
                Log.e(TAG,"Continuous location publish error"+result);
            }
        }
    }

    public class LocalBinder extends Binder {
        LocationService getService() {
            return LocationService.this;
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        super.onStartCommand(intent, flags, startId);
        if (Constants.DEBUG_MODE_ENABLED) {
            Log.d(TAG, "Starting service with ID: " + startId);
        }
        if (Constants.ASK_TO_ENABLE_LOCATION && Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT) {
            try {
                int locationSetting = Settings.Secure.getInt(this.getContentResolver(),
                        Settings.Secure.LOCATION_MODE);
                if (locationSetting == 0) {
                    Intent resultIntent = new Intent(this, AlreadyRegisteredActivity.class);
                    CommonUtils.displayNotification(this,
                            R.drawable.ic_warning_white_24dp,
                            this.getResources().getString(R.string.title_need_location),
                            this.getResources().getString(R.string.msg_need_location),
                            resultIntent,
                            Constants.LOCATION_DISABLED,
                            Constants.LOCATION_DISABLED_NOTIFICATION_ID);
                }
            } catch (Settings.SettingNotFoundException e) {
                Log.w(TAG, "Location setting is not available on this device");
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M
                && ContextCompat.checkSelfPermission(this,
                android.Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED
                && ContextCompat.checkSelfPermission(this,
                android.Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            displayPermissionMissingNotification();
            return START_NOT_STICKY;
        }
        if (mFusedLocationClient != null) {
            mFusedLocationClient.getLastLocation()
                    .addOnSuccessListener(location -> {
                        // Got last known location. In some rare situations this can be null.
                        if (location != null) {
                            publishLocationInfo(location);
                        } else {
                            Log.w(TAG, "No last known location found from Fused Client");
                            if (locationManager != null) {
                                Log.i(TAG, "Falling back to location Manager");
                                getLastKnownViaLocationManager();
                            }
                        }
                    });
        } else if (locationManager != null) {
            getLastKnownViaLocationManager();
        } else {
            Log.e(TAG, "Location manager and Fused Location Client are not available.");
        }
        return START_STICKY;
    }

    private void getLastKnownViaLocationManager() {
        Location location = null;
        long locationTime = 0;
        //We are trying for all enabled providers
        List<String> _providers = locationManager.getProviders(true);
        for (String p : _providers) {
            @SuppressLint("MissingPermission") //This method will not call if location permissions not granted
                    Location l = locationManager.getLastKnownLocation(p);
            if (l != null && l.getTime() > locationTime) {
                locationTime = l.getTime();
                location = l;
            } else if (Constants.DEBUG_MODE_ENABLED) {
                Log.d(TAG, "Last known location from provider " + p
                        + " is not found or too old.");
            }
        }
        if (location != null) {
            publishLocationInfo(location);
        } else {
            Log.w(TAG, "No last known location found");
        }
    }

    private void broadcastLocation(Location location) {
        Intent broadcastIntent = new Intent(this, LocationUpdateReceiver.class);
        broadcastIntent.setAction(Constants.LOCATION_UPDATE_BROADCAST_ACTION);
        broadcastIntent.putExtra(Constants.Location.LOCATION, location);
        sendBroadcast(broadcastIntent);
    }

    @Override
    public void onCreate() {
        geoFenceListener = new GeoFenceTransitionListener();
        IntentFilter filter = new IntentFilter(Constants.GeoFence.TRANSITION_DETECTION);
        this.registerReceiver(geoFenceListener, filter);

        if (Constants.DEBUG_MODE_ENABLED) {
            Log.d(TAG, "Creating service");
        }
        if (CommonUtils.isPlayServicesAvailable(this)) {
            mFusedLocationClient = LocationServices.getFusedLocationProviderClient(this);
        } else {
            Log.i(TAG, "Play services not available on this device. Using location manager");
            locationManager = (LocationManager) getSystemService(LOCATION_SERVICE);
        }
        requestLocationUpdates();
    }

    @Override
    public void onDestroy() {
        this.unregisterReceiver(geoFenceListener);
        if (isUpdateRequested) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M
                    && ContextCompat.checkSelfPermission(this,
                    android.Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED
                    && ContextCompat.checkSelfPermission(this,
                    android.Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
                displayPermissionMissingNotification();
                return;
            }
            if (locationManager != null) {
                try {
                    locationManager.removeUpdates(this);
                    isUpdateRequested = false;
                } catch (Exception ex) {
                    Log.e(TAG, "fail to remove location listeners", ex);
                }
            }
            if (mFusedLocationClient != null) {
                mFusedLocationClient.removeLocationUpdates(mLocationCallback);
                isUpdateRequested = false;
            }
        }
        if (Constants.DEBUG_MODE_ENABLED) {
            Log.d(TAG, "Service destroyed.");
        }
    }

    /**
     * In this method, it gets the latest location updates from gps/ network.
     */
    private void requestLocationUpdates() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M
                && ContextCompat.checkSelfPermission(this,
                android.Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED
                && ContextCompat.checkSelfPermission(this,
                android.Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            displayPermissionMissingNotification();
            return;
        }
        if (mFusedLocationClient != null) {
            LocationRequest mLocationRequest = new LocationRequest();
            mLocationRequest.setPriority(LocationRequest.PRIORITY_HIGH_ACCURACY);
            if (Constants.STORE_DEVICE_LOCATION_CONTINUOUSLY){
                mLocationRequest.setInterval(MIN_TIME_BW_UPDATE_CONTINUOUSLY);
                mLocationRequest.setFastestInterval(FASTEST_INTERVAL_CONTINUOUSLY);
            }else {
                mLocationRequest.setInterval(MIN_TIME_BW_UPDATES);
                mLocationRequest.setFastestInterval(FASTEST_INTERVAL);
            }

            // Create LocationSettingsRequest object using location request
            LocationSettingsRequest.Builder builder = new LocationSettingsRequest.Builder();
            builder.addLocationRequest(mLocationRequest);
            LocationSettingsRequest locationSettingsRequest = builder.build();

            // Check whether location settings are satisfied
            // https://developers.google.com/android/reference/com/google/android/gms/location/SettingsClient
            SettingsClient settingsClient = LocationServices.getSettingsClient(this);
            settingsClient.checkLocationSettings(locationSettingsRequest);

            mFusedLocationClient.requestLocationUpdates(mLocationRequest, mLocationCallback, null);
            isUpdateRequested = true;
        } else if (locationManager != null) {
            try {
                providers = locationManager.getProviders(true);
                if (providers != null && !providers.isEmpty()) {
                    if (isUpdateRequested) {
                        locationManager.removeUpdates(this);
                    }
                    for (String provider : providers) {
                        if (Constants.DEBUG_MODE_ENABLED) {
                            Log.d(TAG, "Requesting locations from provider: " + provider);
                        }
                        if (Constants.STORE_DEVICE_LOCATION_CONTINUOUSLY){
                            locationManager.requestLocationUpdates(provider, MIN_TIME_BW_UPDATE_CONTINUOUSLY,
                                    MIN_DISTANCE_CHANGE_FOR_UPDATES, this);
                        }else {
                            locationManager.requestLocationUpdates(provider, MIN_TIME_BW_UPDATES,
                                    MIN_DISTANCE_CHANGE_FOR_UPDATES, this);
                        }
                    }
                    isUpdateRequested = true;
                } else {
                    Log.w(TAG, "No suitable location providers found");
                }
            } catch (RuntimeException e) {
                Log.e(TAG, "No network or GPS Switched off.", e);
            }
        } else {
            Log.e(TAG, "Location manager and Fused Location Client are not available.");
            stopSelf();
        }
    }

    @Override
    public IBinder onBind(Intent intent) {
        return mBinder;
    }

    @Override
    public void onLocationChanged(Location location) {
        if (location != null) {
            JSONArray oldLocationsArray = new JSONArray();
            JSONObject currentLocation = new JSONObject();
            JSONObject locationDataPayload = new JSONObject();
            String url = CommonUtils.getServerURL(this) + Constants.DEVICE_LOCATION_ENDPOINT
                    + CommonUtils.getDeviceId(this) ;

            try {
                currentLocation.put(Constants.LocationInfo.DEVICE_LOCATION_TIME_STAMP, System.currentTimeMillis());
                currentLocation.put(Constants.LocationInfo.LATITUDE, location.getLatitude());
                currentLocation.put(Constants.LocationInfo.LONGITUDE, location.getLongitude());

                if (Preference.hasPreferenceKey(this, Constants.PreferenceFlag.DEVICE_LOCATION_DATA)) {
                    oldLocationsArray = new JSONArray(
                            Preference.getString(this, Constants.PreferenceFlag.DEVICE_LOCATION_DATA));

                }
                oldLocationsArray.put(currentLocation);

                locationDataPayload.put(Constants.LocationInfo.LATITUDE, location.getLatitude());
                locationDataPayload.put(Constants.LocationInfo.LONGITUDE, location.getLongitude());
                locationDataPayload.put(Constants.OPERATION_ID,Constants.DEVICE_LOCATION_REQUEST_CODE);
                locationDataPayload.put(Constants.LocationInfo.LOCATIONS,oldLocationsArray);
                Preference.putString(this,Constants.PreferenceFlag.DEVICE_LOCATION_DATA,
                        oldLocationsArray.toString());
                checkTransition(oldLocationsArray);
            } catch (JSONException e) {
                Log.e(TAG, "Error occurred while creating a location data payload", e);
            } catch (JsonProcessingException e) {
                e.printStackTrace();
            }
        }

        if (Constants.DEBUG_MODE_ENABLED) {
            Log.d(TAG,
                    "Location changed> lat:" + location.getLatitude() + " lon:" + location.getLongitude() + " provider:"
                            + location.getProvider() + "speed: " + location.getSpeed() + "bearing: " + location
                            .bearingTo(location) + "altitude: " + location.getAltitude() + "distance: " + location
                            .distanceTo(location));
        }
        publishLocationInfo(location);
    }

    private boolean pointInPolygon(double pointLat, double pointLng, List<LatLngBound> bounds) {
        int i, j, nVerticles = bounds.size();
        boolean c = false;
        for(i = 0, j = nVerticles - 1; i < nVerticles; j   = i++) {
            if( ( (bounds.get(i).getLat() >= pointLat ) != (bounds.get(j).getLat() >= pointLat) ) &&
                (pointLng <= (bounds.get(j).getLng() - bounds.get(i).getLng()) * (pointLat - bounds.get(i).getLat()) /
                             (bounds.get(j).getLat() - bounds.get(i).getLat()) + bounds.get(i).getLng())
            ) c = !c;
        }
        return c;
    }

    private void checkTransition(JSONArray previousLocationsList)
            throws JsonProcessingException, JSONException {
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
                    int count = checkGeoFenceState(previousLocationsList, mapper, inFence);
                    if (count == -5) {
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
                    int count = checkGeoFenceState(previousLocationsList, mapper, geoFenceData);
                    if (count == 5 && index == fenceCount) {
                        String lastTransition = Preference.getString(getApplicationContext(),
                                                                     Constants.GeoFence.LAST_GEO_TRANSITION_TYPE);
                        if (lastTransition == null || !lastTransition.equalsIgnoreCase(Constants.GeoFence.TRANSITION_EXIT)) {
                            Preference.putString(getApplicationContext(), Constants.GeoFence.LAST_GEO_TRANSITION_TYPE,
                                                 Constants.GeoFence.TRANSITION_EXIT);
                            Preference.removePreference(getApplicationContext(), Constants.GeoFence.IN_FENCE);
                            sendTransition(Constants.GeoFence.TRANSITION_EXIT, geoFenceData.getId());
                        }
                    } else if (count == -5) {
                        Preference.putString(getApplicationContext(), Constants.GeoFence.LAST_GEO_TRANSITION_TYPE,
                                             Constants.GeoFence.TRANSITION_ENTER);
                        Preference.putString(getApplicationContext(),
                                             Constants.GeoFence.IN_FENCE, geoFenceData.toJson());
                        sendTransition(Constants.GeoFence.TRANSITION_ENTER, geoFenceData.getId());
                    }
                }
            }
        }
    }

    private int checkGeoFenceState(JSONArray previousLocationsList, ObjectMapper mapper,
                                   GeofenceData geoFenceData)
            throws JSONException, JsonProcessingException {
        List<LatLngBound> latLngBounds = new ArrayList<>();
        if (geoFenceData.getGeoJson() != null) {
            String geoJson = new JSONArray(geoFenceData.getGeoJson())
                    .getJSONArray(0).toString();
            geoFenceData.setGeoJson(geoJson);
            latLngBounds = mapper.readValue(geoFenceData.getGeoJson(),
                                            new TypeReference<List<LatLngBound>>() {});
        }
        int count = 0;
        for (int i = (previousLocationsList.length() - 1); i >= (previousLocationsList.length() - 5); i--) {
            JSONObject previousLocation = new JSONObject(previousLocationsList.getString(i));
            if (geoFenceData.getFenceShape().equalsIgnoreCase("polygon")) {
                if (!pointInPolygon(previousLocation.getDouble(Constants.LocationInfo.LATITUDE),
                                    previousLocation.getDouble(Constants.LocationInfo.LONGITUDE),
                                    latLngBounds)) {
                    count++;
                } else {
                    count--;
                }
            } else {
                float[] distance = new float[2];
                Location.distanceBetween(geoFenceData.getLatitude(),
                                         geoFenceData.getLongitude(),
                                         previousLocation.getDouble(Constants.LocationInfo.LATITUDE),
                                         previousLocation.getDouble(Constants.LocationInfo.LONGITUDE),
                                         distance);
                if(distance[0] > geoFenceData.getRadius()) {
                    count++;
                } else {
                    count--;
                }
            }
        }
        return count;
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

    @Override
    public void onStatusChanged(String provider, int status, Bundle extras) {
        if (Constants.DEBUG_MODE_ENABLED) {
            Log.d(TAG, "Status changed to: " + status + " Provider: " + provider);
        }
    }

    @Override
    public void onProviderEnabled(String provider) {
        if (Constants.DEBUG_MODE_ENABLED) {
            Log.d(TAG, "Provider enabled: " + provider);
        }
        requestLocationUpdates();
    }

    @Override
    public void onProviderDisabled(String provider) {
        if (Constants.DEBUG_MODE_ENABLED) {
            Log.d(TAG, "Provider disabled: " + provider);
        }
        if (providers.contains(provider)) {
            requestLocationUpdates();
        }
    }

    /**
     * To publish the location event to the server
     *
     * @param location location details
     */
    private void publishLocationInfo(Location location) {
        String locationPayload = getLocationPayload(location);
        if (lastPublishedLocationTime < location.getTime()) {
            broadcastLocation(location);
            lastPublishedLocationTime = location.getTime();
            if (!Constants.LOCATION_PUBLISHING_ENABLED) {
                return;
            }
            EventPayload eventPayload = new EventPayload();
            eventPayload.setPayload(locationPayload);
            eventPayload.setType(Constants.EventListeners.LOCATION_EVENT_TYPE);
            HttpDataPublisher httpDataPublisher = new HttpDataPublisher(this);
            httpDataPublisher.publish(eventPayload);
            if (Constants.DEBUG_MODE_ENABLED) {
                Log.d(TAG, "Location Event is published.");
            }
        } else {
            if (Constants.DEBUG_MODE_ENABLED) {
                Log.d(TAG, "Ignore publishing. Duplicate location timestamp.");
            }
        }
    }

    /**
     * Returns the location payload.
     *
     * @param deviceLocation Location object
     * @return locationString
     */
    private String getLocationPayload(Location deviceLocation) {
        String locationString = null;
        float[] results = new float[2];
        double distance;

        double currLatitude;
        double currLongitude;
        if (preLatitude == 0 && preLongitude == 0) {
            preLatitude = deviceLocation.getLatitude();
            preLongitude = deviceLocation.getLongitude();
            currLatitude = deviceLocation.getLatitude();
            currLongitude = deviceLocation.getLongitude();
            Location.distanceBetween(preLatitude, preLongitude, currLatitude,
                    currLongitude, results);
            distance = results[0];
        } else {
            currLatitude = deviceLocation.getLatitude();
            currLongitude = deviceLocation.getLongitude();
            Location.distanceBetween(preLatitude, preLongitude, currLatitude,
                    currLongitude, results);
            distance = results[0];
            preLatitude = currLatitude;
            preLongitude = currLongitude;
        }
        float speed = deviceLocation.getSpeed();
        float bearing = deviceLocation.getBearing();
        double altitude = deviceLocation.getAltitude();
        if (currLatitude != 0 && currLongitude != 0) {
            JSONObject locationObject = new JSONObject();
            try {
                locationObject.put(Constants.LocationInfo.LATITUDE, currLatitude);
                locationObject.put(Constants.LocationInfo.LONGITUDE, currLongitude);
                locationObject.put(Constants.LocationInfo.TIME_STAMP, new Date().getTime());
                locationObject.put(Constants.LocationInfo.SPEED, speed);
                locationObject.put(Constants.LocationInfo.BEARING, bearing);
                locationObject.put(Constants.LocationInfo.ALTITUDE, altitude);
                locationObject.put(Constants.LocationInfo.DISTANCE, distance);
                locationString = locationObject.toString();
            } catch (JSONException e) {
                Log.e(TAG, "Error occurred while creating a location payload for location " +
                        "event publishing", e);
            }
        }
        return locationString;
    }

    private void displayPermissionMissingNotification() {
        Intent resultIntent = new Intent(this, AlreadyRegisteredActivity.class);
        CommonUtils.displayNotification(this,
                R.drawable.ic_warning_white_24dp,
                this.getResources().getString(R.string.title_need_permissions),
                this.getResources().getString(R.string.msg_need_permissions),
                resultIntent,
                Constants.PERMISSION_MISSING,
                Constants.PERMISSION_MISSING_NOTIFICATION_ID);
    }
}