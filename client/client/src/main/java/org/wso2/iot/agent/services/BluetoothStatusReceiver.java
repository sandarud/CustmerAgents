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

import android.bluetooth.BluetoothDevice;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;

public class BluetoothStatusReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        String action = intent.getAction();
        if (BluetoothDevice.ACTION_ACL_CONNECTED.equals(action) ||
                BluetoothDevice.ACTION_BOND_STATE_CHANGED.equals(action)) {
            // Found a device. Get the BluetoothDevice
            BluetoothDevice device = intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE);
            String deviceHardwareAddress = device.getAddress(); // MAC address

            String deviceData = Preference
                    .getString(context, Constants.PreferenceFlag.USER_PERIPHERALS_PAYLOAD);

            JsonParser parser = new JsonParser();
            JsonObject policyPayload = (JsonObject) parser.parse(deviceData);

            String bluetoothPeripherals = policyPayload.get(Constants.BLUETOOTH_PERIPHERALS)
                    .toString();

            if (bluetoothPeripherals.contains(Constants.WHITELIST) &&
                    !policyPayload.get(Constants.BLUETOOTH_DEVICES)
                            .toString().contains(deviceHardwareAddress)) {
                device.removeBond();
            } else if (bluetoothPeripherals.contains(Constants.BLACKLIST) &&
                    policyPayload.get(Constants.BLUETOOTH_DEVICES).toString()
                            .contains(deviceHardwareAddress)) {
                device.removeBond();
            }
        }
    }
}
