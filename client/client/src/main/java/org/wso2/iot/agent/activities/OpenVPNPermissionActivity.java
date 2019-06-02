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

package org.wso2.iot.agent.activities;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.os.Bundle;
import android.os.IBinder;
import android.os.RemoteException;
import android.util.Log;

import org.wso2.iot.agent.services.OpenVPNConnectService;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;

import de.blinkt.openvpn.api.IOpenVPNAPIService;

public class OpenVPNPermissionActivity extends Activity {

    private static final String TAG = OpenVPNPermissionActivity.class.getSimpleName();
    private static final int ICS_OPENVPN_PERMISSION = 7;

    private String config = null;

    private final ServiceConnection openVPNServiceConnection = new ServiceConnection() {

        @Override
        public void onServiceConnected(ComponentName className, IBinder service) {
            // This is called when the connection with the service has been
            // established, giving us the service object we can use to
            // interact with the service.  We are communicating with our
            // service through an IDL interface, so get a client-side
            // representation of that from the raw service object.
            IOpenVPNAPIService openVPNAPIService = IOpenVPNAPIService.Stub.asInterface(service);
            try {
                // Request permission to use the API
                Intent intent = openVPNAPIService.prepare(getPackageName());
                if (intent != null) {
                    startActivityForResult(intent, ICS_OPENVPN_PERMISSION);
                } else {
                    configureOpenVPN();
                    finish();
                }
            } catch (RemoteException e) {
                Log.e(TAG, "Error occurred when connecting with OpenVPN service.", e);
                Preference.putString(OpenVPNPermissionActivity.this, Constants.PreferenceFlag.VPN_STATUS, "ERROR");
                finish();
            }
        }

        @Override
        public void onServiceDisconnected(ComponentName name) {

        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Bundle extras = getIntent().getExtras();
        if (extras != null && (extras.containsKey(Constants.OPENVPN_CONFIG_KEY) || extras.containsKey(Constants.OPENVPN_DISCONNECT_KEY))) {
            config = extras.getString(Constants.OPENVPN_CONFIG_KEY);
            bindWithOpenVPNService();
        }
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        unbindService(openVPNServiceConnection);
    }

    private void bindWithOpenVPNService() {
        Intent OpenVPNServiceIntent = new Intent(IOpenVPNAPIService.class.getName());
        OpenVPNServiceIntent.setPackage(Constants.OPENVPN_APP_ID);
        bindService(OpenVPNServiceIntent, openVPNServiceConnection, Context.BIND_AUTO_CREATE);
    }

    @Override
    public void onActivityResult(int requestCode, int resultCode, Intent data) {
        if (resultCode == Activity.RESULT_OK) {
            if (requestCode == ICS_OPENVPN_PERMISSION) {
                Log.i(TAG, "Permission granted for OpenVPN.");
                configureOpenVPN();
            }
        }
        finish();
    }

    private void configureOpenVPN() {
        Intent serviceIntent = new Intent(this, OpenVPNConnectService.class);
        if (config == null) {
            serviceIntent.putExtra(Constants.OPENVPN_DISCONNECT_KEY, true);
        } else {
            serviceIntent.putExtra(Constants.OPENVPN_CONFIG_KEY, config);
        }
        startService(serviceIntent);
    }
}
