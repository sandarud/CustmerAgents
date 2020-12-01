package org.wso2.iot.agent.services;

import android.app.admin.DevicePolicyManager;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.location.Location;
import android.location.LocationManager;
import android.os.Build;
import android.util.Log;
import android.widget.Toast;

import androidx.annotation.RequiresApi;

import org.wso2.iot.agent.R;
import org.wso2.iot.agent.activities.LockActivity;
import org.wso2.iot.agent.proxy.IdentityProxy;
import org.wso2.iot.agent.services.location.impl.OpenStreetMapService;
import org.wso2.iot.agent.utils.CommonUtils;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;

import static android.os.UserManager.DISALLOW_SAFE_BOOT;

public class LocationUpdateReceiver extends BroadcastReceiver {

    private static final String TAG = LocationUpdateReceiver.class.getSimpleName();
    private static Location location;
    private LocationManager locationManager = null;


    public LocationUpdateReceiver() {
    }

    public static Location getLocation() {
        if (location == null) {
            Log.w(TAG, "Location not found");
        }
        return location;
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        if (Constants.PUBLIC_GPS_CHANGE_ACTION.equals(intent.getAction())) {
            if (Preference.hasPreferenceKey(context, Constants.PreferenceFlag.DISALLOW_TURN_OFF_LOCATION) &&
                    Preference.getBoolean(context, Constants.PreferenceFlag.DISALLOW_TURN_OFF_LOCATION) &&
                    !Preference.getBoolean(context, Constants.POLICY_PASSWORD_IS_DEVICE_LOCKED)){
                if (!CommonUtils.isLocationEnabled(context)) {
                    Toast.makeText(context, R.string.toast_message_turn_on_location, Toast.LENGTH_LONG)
                            .show();
                    DevicePolicyManager devicePolicyManager = (DevicePolicyManager) context
                            .getSystemService(Context.DEVICE_POLICY_SERVICE);
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                        // Setting Agent App to Lock Task mode
                        devicePolicyManager.setLockTaskPackages(AgentDeviceAdminReceiver.getComponentName(context),
                                new String[] { Constants.AGENT_PACKAGE });

                        // Disallowing Safe Boot
                        setUserRestriction(devicePolicyManager, LocationUpdateReceiver.getComponentName(context),
                                DISALLOW_SAFE_BOOT, true);
                    }
                    Log.w(TAG, "Device Locked");
                    Log.d(TAG,"location lock enabled");
                    Preference.putBoolean(context, Constants.POLICY_PASSWORD_IS_DEVICE_LOCKED, true);
                    Preference.putString(context,Constants.PreferenceFlag.DEVICE_LOCK_TYPE,Constants.Operation.DISALLOW_CONFIG_LOCATION);
                    Preference.putBoolean(context,Constants.PreferenceFlag.LOCATION_LOCK_ENABLED,true);
                    Intent lockIntent = new Intent(context, LockActivity.class);
                    lockIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    lockIntent.putExtra(Constants.PreferenceFlag.DEVICE_LOCK_TYPE,Constants.Operation.DISALLOW_CONFIG_LOCATION);
                    context.startActivity(lockIntent);
                }else if (Preference.getBoolean(context, Constants.POLICY_PASSWORD_IS_DEVICE_LOCKED)){
                    Log.d(TAG,"location lock disabled");
                    Preference.putBoolean(context,Constants.PreferenceFlag.LOCATION_LOCK_ENABLED,false);
                    Preference.putInt(context, Constants.PreferenceFlag.DEVICE_LOCK_TIME, Constants.APP_LOCK_TIME);
                    Intent changeLockTask = new Intent(Constants.PreferenceCOSUProfile.LOCK_TASK_MODE_CHANGE);
                    context.sendBroadcast(changeLockTask);
                    Intent checkRestriction = new Intent(context, CheckRestriction.class);
                    context.stopService(checkRestriction);
                }
            }
        }
        if (intent.hasExtra(Constants.Location.LOCATION)) {
            location = intent.getParcelableExtra(Constants.Location.LOCATION);
        }
        if (location == null) {
            Log.w(TAG, "Location not received");
        } else {
            if (IdentityProxy.getInstance().getContext() != null) {
                OpenStreetMapService.getInstance().fetchReverseGeoCodes(location);
            }
            if (Constants.DEBUG_MODE_ENABLED) {
                Log.d(TAG, "Location> Lat:" + location.getLatitude()
                        + " Lon:" + location.getLongitude());
            }
        }
    }
    /**
     * Generates a {@link ComponentName} that is used throughout the app.
     *
     * @return a {@link ComponentName}
     */
    public static ComponentName getComponentName(Context context) {
        return new ComponentName(context.getApplicationContext(), AgentDeviceAdminReceiver.class);
    }

    @RequiresApi(api = Build.VERSION_CODES.LOLLIPOP)
    private void setUserRestriction(DevicePolicyManager devicePolicyManager,
                                    ComponentName adminComponentName, String restriction, boolean disallow) {
        if (disallow) {
            devicePolicyManager.addUserRestriction(adminComponentName, restriction);
        } else {
            devicePolicyManager.clearUserRestriction(adminComponentName, restriction);
        }
    }
}
