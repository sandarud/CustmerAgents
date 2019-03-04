/*
 * Copyright (c) 2019, Entgra (Pvt) Ltd. (http://www.entgra.io) All Rights Reserved.
 *
 * Entgra (Pvt) Ltd. licenses this file to you under the Apache License,
 * Version 2.0 (the "License"); you may not use this file except
 * in compliance with the License.
 * You may obtain a copy of the License at
 *
 *    http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied. See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */

package org.wso2.iot.agent.services;

import android.app.Service;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.os.Handler;
import android.os.IBinder;
import android.os.RemoteException;
import android.support.annotation.Nullable;
import android.util.Log;

import org.wso2.iot.agent.activities.OpenVPNPermissionActivity;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;

import de.blinkt.openvpn.api.IOpenVPNAPIService;
import de.blinkt.openvpn.api.IOpenVPNStatusCallback;

public class OpenVPNConnectService extends Service {

    private static final String TAG = OpenVPNConnectService.class.getSimpleName();

    protected IOpenVPNAPIService openVPNAPIService = null;
    private String config;

    /**
     * Class for interacting with the main interface of the service.
     */
    private ServiceConnection openVPNServiceConnection = new ServiceConnection() {

        @Override
        public void onServiceConnected(ComponentName className, IBinder service) {
            // This is called when the connection with the service has been
            // established, giving us the service object we can use to
            // interact with the service.  We are communicating with our
            // service through an IDL interface, so get a client-side
            // representation of that from the raw service object.
            openVPNAPIService = IOpenVPNAPIService.Stub.asInterface(service);
            try {
                // Request permission to use the API
                Intent intent = openVPNAPIService.prepare(getPackageName());
                if (intent != null) {
                    Log.e(TAG, "Open VPN service is not authorized! This should never happen.");
                    stopSelf();
                    return;
                }
            } catch (RemoteException e) {
                Log.e(TAG, "Error occurred when connecting with OpenVPN service.", e);
                Preference.putString(OpenVPNConnectService.this, Constants.PreferenceFlag.VPN_STATUS, "ERROR");
                return;
            }
            try {
                openVPNAPIService.registerStatusCallback(openVPNStatusCallback);
            } catch (RemoteException e) {
                Log.e(TAG, "Error occurred when connecting with OpenVPN service.", e);
            }
        }

        @Override
        public void onServiceDisconnected(ComponentName className) {
            // This is called when the connection with the service has been
            // unexpectedly disconnected -- that is, its process crashed.
            openVPNAPIService = null;
            Log.w(TAG, "OpenVPN service disconnected unexpectedly");
        }
    };

    private IOpenVPNStatusCallback openVPNStatusCallback = new IOpenVPNStatusCallback.Stub() {
        /**
         * This is called by the remote service regularly to tell us about
         * new values.  Note that IPC calls are dispatched through a thread
         * pool running in each process, so the code executing here will
         * NOT be running in our main thread like most other things -- so,
         * to update the UI, we need to use a Handler to hop over there.
         */

        @Override
        public void newStatus(String uuid, String state, String message, String level) {
            Log.i(TAG, level + "|" + state + "|" + message);
            Preference.putString(OpenVPNConnectService.this, Constants.PreferenceFlag.VPN_STATUS, state);
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();
        bindWithOpenVPNService();
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        unbindService(openVPNServiceConnection);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        super.onStartCommand(intent, flags, startId);
        if (Constants.DEBUG_MODE_ENABLED) {
            Log.d(TAG, "Starting service with ID: " + startId);
        }
        if (intent != null) {
            if (intent.hasExtra(Constants.OPENVPN_CONFIG_KEY)) {
                config = intent.getStringExtra(Constants.OPENVPN_CONFIG_KEY);
                new Handler().postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        try {
                            openVPNAPIService.startVPN(config);
                        } catch (RemoteException e) {
                            Log.e(TAG, "Unable to start vpn with config: " + config, e);
                        }
                    }
                }, 1000);
            } else if (intent.hasExtra(Constants.OPENVPN_DISCONNECT_KEY)) {
                new Handler().postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        try {
                            openVPNAPIService.disconnect();
                        } catch (RemoteException e) {
                            Log.e(TAG, "Unable to disconnect from vpn.", e);
                        }
                    }
                }, 1000);
            } else {
                Preference.putString(OpenVPNConnectService.this, Constants.PreferenceFlag.VPN_STATUS, "NOT_CONFIGURED");
            }
        }
        return START_STICKY;
    }

    private void bindWithOpenVPNService() {
        Intent openVPNServiceIntent = new Intent(IOpenVPNAPIService.class.getName());
        openVPNServiceIntent.setPackage(Constants.OPENVPN_APP_ID);
        bindService(openVPNServiceIntent, openVPNServiceConnection, Context.BIND_AUTO_CREATE);
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

}
