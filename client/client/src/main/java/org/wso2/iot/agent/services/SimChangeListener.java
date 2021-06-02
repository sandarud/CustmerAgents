package org.wso2.iot.agent.services;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.telephony.TelephonyManager;
import android.util.Log;

import org.wso2.iot.agent.utils.CommonUtils;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;

import java.util.Timer;
import java.util.TimerTask;

public class SimChangeListener extends BroadcastReceiver {
    private static final String TAG = SimChangeListener.class.getSimpleName();
    private final TelephonyManager telephonyManager;

    public SimChangeListener(Context context) {
        this.telephonyManager = (TelephonyManager) context.getSystemService(Context.TELEPHONY_SERVICE);
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        int simState = telephonyManager.getSimState();
        if (simState == TelephonyManager.SIM_STATE_READY) {
            if (!Preference.hasPreferenceKey(context, Constants.SIM_CHANGED)) {
                Preference.putBoolean(context, Constants.SIM_CHANGED, true);
            }
            Log.d(TAG, "Sim card is ready");
            if (Preference.getBoolean(context, Constants.SIM_CHANGED)) {
                Preference.putBoolean(context, Constants.SIM_CHANGED, false);
                new Timer().schedule(new TimerTask() {
                    @Override
                    public void run() {
                        Preference.putBoolean(context, Constants.SIM_CHANGED, true);
                        Log.d(TAG, "Check SIM card violation");
                        CommonUtils.checkSimViolation(context);
                    }
                }, 10000);
            }
        }
    }
}


