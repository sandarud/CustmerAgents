package org.wso2.iot.agent.services;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;

public class FirewallStatusReciever extends BroadcastReceiver {
    private static final String BROADCAST_LAST_TIMESTAMP = "BROADCAST_LAST_TIMESTAMP";

    @Override
    public void onReceive(Context context, Intent intent) {

        if (intent != null && intent.getExtras()
                .getString(Constants.FIREWALL.FIREWALL_RESTART_BROADCAST) != null) {
            // Broadcast receiver getting unrelated events
            long time = System.currentTimeMillis() / 1000;
            long lastTime = Preference.getLong(context, BROADCAST_LAST_TIMESTAMP);

            if (lastTime == 0) {
                Preference.putLong(context, BROADCAST_LAST_TIMESTAMP, time);
                start(context);
            } else {
                long gap = time - lastTime;
                if (gap > 5) {
                    Preference.putLong(context, BROADCAST_LAST_TIMESTAMP, time);
                    start(context);
                }
            }
        }
    }

    private void start(Context context) {
        Intent serviceIntent = new Intent(context, AgentForegroundService.class);
        serviceIntent.setAction(Constants.FIREWALL.FIREWALL_RESTART_SERVICE_CALL);
        context.startService(serviceIntent);
    }
}