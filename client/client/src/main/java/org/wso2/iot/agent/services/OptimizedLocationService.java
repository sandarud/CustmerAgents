package org.wso2.iot.agent.services;

import android.annotation.SuppressLint;
import android.app.Service;
import android.content.Intent;
import android.location.Criteria;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Binder;
import android.os.Bundle;
import android.os.IBinder;
import android.os.SystemClock;
import android.util.Log;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.wso2.iot.agent.proxy.interfaces.APIResultCallBack;
import org.wso2.iot.agent.utils.CommonUtils;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;

import java.util.ArrayList;
import java.util.Map;

public class OptimizedLocationService extends Service implements LocationListener, APIResultCallBack {

    public static final String TAG = OptimizedLocationService.class.getSimpleName();
    private final LocationServiceBinder binder = new LocationServiceBinder();
    boolean isLocationManagerUpdatingLocation;

    ArrayList<Location> locationList;
    ArrayList<Location> oldLocationList;
    ArrayList<Location> noAccuracyLocationList;
    ArrayList<Location> inaccurateLocationList;
    ArrayList<Location> kalmanNGLocationList;

    float currentSpeed = 0.0f; // meters/second

    KalmanLatLong kalmanFilter;
    long runStartTimeInMillis;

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
        Log.d(TAG, "onUnbind ");
        return true;
    }

    @Override
    public void onDestroy() {
        Log.d(TAG, "onDestroy ");
    }

    //This is where we detect the app is being killed, thus stop service.
    @Override
    public void onTaskRemoved(Intent rootIntent) {
        Log.d(TAG, "onTaskRemoved ");
        this.stopUpdatingLocation();
        stopSelf();
    }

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

//    public void stopLogging(){
//        if (locationList.size() > 1 && batteryLevelArray.size() > 1){
//            long currentTimeInMillis = (long)(SystemClock.elapsedRealtimeNanos() / 1000000);
//            long elapsedTimeInSeconds = (currentTimeInMillis - runStartTimeInMillis) / 1000;
//            float totalDistanceInMeters = 0;
//            for(int i = 0; i < locationList.size() - 1; i++){
//                totalDistanceInMeters +=  locationList.get(i).distanceTo(locationList.get(i + 1));
//            }
//            int batteryLevelStart = batteryLevelArray.get(0).intValue();
//            int batteryLevelEnd = batteryLevelArray.get(batteryLevelArray.size() - 1).intValue();
//
//            float batteryLevelScaledStart = batteryLevelScaledArray.get(0).floatValue();
//            float batteryLevelScaledEnd = batteryLevelScaledArray.get(batteryLevelScaledArray.size() - 1).floatValue();
//
//            saveLog(elapsedTimeInSeconds, totalDistanceInMeters, gpsCount, batteryLevelStart, batteryLevelEnd, batteryLevelScaledStart, batteryLevelScaledEnd);
//        }
//        isLogging = false;
//    }



    public void startUpdatingLocation() {
        if(!this.isLocationManagerUpdatingLocation){
            isLocationManagerUpdatingLocation = true;
            runStartTimeInMillis = (long)(SystemClock.elapsedRealtimeNanos() / 1000000);


            locationList.clear();

            oldLocationList.clear();
            noAccuracyLocationList.clear();
            inaccurateLocationList.clear();
            kalmanNGLocationList.clear();

            LocationManager locationManager = (LocationManager) getSystemService(LOCATION_SERVICE);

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


                long gpsFreqInMillis = Preference.getInt(this,Constants.LOCATION_PUBLISH_FREQUENCY);
                long gpsFreqInDistance = 5;  // in meters


                locationManager.requestLocationUpdates(gpsFreqInMillis, gpsFreqInDistance, criteria, this, null);

            } catch (IllegalArgumentException e) {
                Log.e(TAG, e.getLocalizedMessage());
            } catch (SecurityException e) {
                Log.e(TAG, e.getLocalizedMessage());
            } catch (RuntimeException e) {
                Log.e(TAG, e.getLocalizedMessage());
            }
        }
    }


    public void stopUpdatingLocation(){
        if(this.isLocationManagerUpdatingLocation == true){
            LocationManager locationManager = (LocationManager) getSystemService(LOCATION_SERVICE);
            locationManager.removeUpdates(this);
            isLocationManagerUpdatingLocation = false;
        }
    }

    @Override
    public void onLocationChanged(final Location newLocation) {
            filterCurrentLocation(newLocation);
    }

    @SuppressLint("NewApi")
    private long getLocationAge(Location newLocation){
        long locationAge;
        if(android.os.Build.VERSION.SDK_INT >= 17) {
            long currentTimeInMilli = (long)(SystemClock.elapsedRealtimeNanos() / 1000000);
            long locationTimeInMilli = (long)(newLocation.getElapsedRealtimeNanos() / 1000000);
            locationAge = currentTimeInMilli - locationTimeInMilli;
        }else{
            locationAge = System.currentTimeMillis() - newLocation.getTime();
        }
        return locationAge;
    }


    private boolean filterCurrentLocation(Location location){

        long age = getLocationAge(location);

        if(age > 10 * 1000){ //more than 5 seconds
            Log.e(TAG, "Location is old");
            Toast.makeText(this,"Location is old",Toast.LENGTH_SHORT).show();
            oldLocationList.add(location);
            return false;
        }

        if(location.getAccuracy() <= 0){
            Log.e(TAG, "Invalid location values.");
            Toast.makeText(this,"invalid location",Toast.LENGTH_SHORT).show();
            noAccuracyLocationList.add(location);
            return false;
        }

        //setAccuracy(newLocation.getAccuracy());
//        float horizontalAccuracy = location.getAccuracy();
//        if(horizontalAccuracy > 20){ //10meter filter
//            Toast.makeText(this,"Accuracy too low."+horizontalAccuracy,Toast.LENGTH_SHORT).show();
//            Log.e(TAG, "Accuracy is too low.");
//            inaccurateLocationList.add(location);
//            return false;
//        }


//      Filter location using kalman filter
        float speed;
        long locationTimeInMillis = (long)(location.getElapsedRealtimeNanos() / 1000000);
        long elapsedTimeInMillis = locationTimeInMillis - runStartTimeInMillis;

        if(currentSpeed == 0.0f){
            speed = 1.0f; //3 meters per second
        }else{
            speed = currentSpeed; // meters per second
        }

        kalmanFilter.Process(location.getLatitude(), location.getLongitude(), location.getAccuracy(), elapsedTimeInMillis, speed);
        double predictedLat = kalmanFilter.get_lat();
        double predictedLng = kalmanFilter.get_lng();

        Location predictedLocation = new Location("");
        predictedLocation.setLatitude(predictedLat);
        predictedLocation.setLongitude(predictedLng);
        float predictedDeltaInMeters =  predictedLocation.distanceTo(location);

        if(predictedDeltaInMeters > 60){
            Log.e(TAG, "Kalman Filter detects mal GPS, we should probably remove this from track");
            kalmanFilter.consecutiveRejectCount += 1;

            if(kalmanFilter.consecutiveRejectCount > 3){
                kalmanFilter = new KalmanLatLong(3); //reset Kalman Filter if it rejects more than 3 times in raw.
            }
            kalmanNGLocationList.add(location);
            return false;
        }else{
            kalmanFilter.consecutiveRejectCount = 0;
        }
        currentSpeed = location.getSpeed();
        locationList.add(location);

        // store and push locations
        JSONArray oldLocationsArray = new JSONArray();
        JSONObject currentLocation = new JSONObject();
        JSONObject locationDataPayload = new JSONObject();
        String url = CommonUtils.getServerURL(this) + Constants.DEVICE_LOCATION_ENDPOINT
                + CommonUtils.getDeviceId(this) ;
        try {
            currentLocation.put(Constants.LocationInfo.DEVICE_LOCATION_TIME_STAMP, System.currentTimeMillis());
            currentLocation.put(Constants.LocationInfo.LATITUDE, predictedLocation.getLatitude());
            currentLocation.put(Constants.LocationInfo.LONGITUDE, predictedLocation.getLongitude());

            if (Preference.hasPreferenceKey(this, Constants.PreferenceFlag.DEVICE_LOCATION_DATA)) {
                oldLocationsArray = new JSONArray(
                        Preference.getString(this, Constants.PreferenceFlag.DEVICE_LOCATION_DATA));

            }
            oldLocationsArray.put(currentLocation);

            locationDataPayload.put(Constants.LocationInfo.LATITUDE, predictedLocation.getLatitude());
            locationDataPayload.put(Constants.LocationInfo.LONGITUDE, predictedLocation.getLongitude());
            locationDataPayload.put(Constants.OPERATION_ID,Constants.DEVICE_LOCATION_REQUEST_CODE);
            locationDataPayload.put(Constants.LocationInfo.LOCATIONS,oldLocationsArray);
            Preference.putString(this,Constants.PreferenceFlag.DEVICE_LOCATION_DATA,
                    oldLocationsArray.toString());
            if (oldLocationsArray.length() >= 15) {
                CommonUtils.callSecuredAPI(this, url, org.wso2.iot.agent.proxy.utils.Constants.HTTP_METHODS.PUT,
                        locationDataPayload.toString(), OptimizedLocationService.this, Constants.DEVICE_LOCATION_REQUEST_CODE);
                Log.e(TAG,"locations final "+locationDataPayload);
                Toast.makeText(this,"locations published",Toast.LENGTH_SHORT).show();
            }
        } catch (JSONException e) {
            Log.e(TAG, "Error occurred while creating a location data payload", e);
        }
        return true;
    }
}


