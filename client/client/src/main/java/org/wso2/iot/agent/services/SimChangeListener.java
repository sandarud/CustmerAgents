package org.wso2.iot.agent.services;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.telephony.TelephonyManager;
import android.util.Log;

import org.wso2.iot.agent.utils.CommonUtils;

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
            Log.d(TAG,"Sim card is ready");
            CommonUtils.checkSimViolation(context);
        }
    }
}


