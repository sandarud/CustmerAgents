/*
 * Copyright (C) 2024. Entgra (Pvt) Ltd, https://entgra.io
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
import android.content.Context;
import android.telephony.TelephonyManager;
import androidx.test.internal.runner.junit4.AndroidJUnit4ClassRunner;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.wso2.iot.agent.AndroidAgentException;
import org.wso2.iot.agent.api.DeviceInfo;
import org.wso2.iot.agent.beans.Device;
import org.wso2.iot.agent.services.DeviceInfoPayload;
import org.wso2.iot.agent.utils.CommonUtils;

import static com.google.common.truth.Truth.assertThat;

@RunWith(AndroidJUnit4ClassRunner.class)
public class DeviceInfoPayloadTest {
    Context context;
    Device device = new Device();
    DeviceInfo deviceInfo;

    @Before
    public void setup() {
        context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        deviceInfo = new DeviceInfo(context);
    }

    @Test
    public void getDeviceInfoPayloadNotNull() throws AndroidAgentException {
        DeviceInfoPayload deviceInfoPayload = new DeviceInfoPayload(context);
        deviceInfoPayload.build("BYOD", "admin");
        String replyPayload = deviceInfoPayload.getDeviceInfoPayload();
        assertThat(replyPayload).isNotNull();
    }

    @Test
    public void getDeviceIdentifier() {
        String deviceId = CommonUtils.getDeviceId(context);
        device.setDeviceIdentifier(deviceId);
        assertThat(device.getDeviceIdentifier()).isEqualTo(deviceId);
    }

    @Test
    public void getDeviceModel() {
        assertThat(deviceInfo.getDeviceModel()).isNotNull();
    }

    @Test
    public void getDeviceManufacturer() {
        assertThat(deviceInfo.getDeviceManufacturer()).isNotNull();
    }

    @SuppressLint("CheckResult")
    @Test
    public void getNetworkOperatorName() {
        String operatorName = deviceInfo.getNetworkOperatorName();
        assertThat(operatorName).isNotNull();
        assertThat(operatorName.matches("^[a-zA-Z0-9\\\\s-]*$"));
    }

    @Test
    public void getOSBuildDate() {
        assertThat(deviceInfo.getOSBuildDate()).isNotNull();
    }

    @Test
    public void getOSVersion() {
        String expectedVersion = android.os.Build.VERSION.RELEASE + " (" + getExpectedCodename() + ")";
        String actualVersion = deviceInfo.getOsVersion();
        assertThat(actualVersion).isEqualTo(expectedVersion);
    }

    private String getExpectedCodename() {
        int sdkInt = android.os.Build.VERSION.SDK_INT;
        switch (sdkInt) {
            case android.os.Build.VERSION_CODES.LOLLIPOP:
            case android.os.Build.VERSION_CODES.LOLLIPOP_MR1:
                return "Lollipop";
            case android.os.Build.VERSION_CODES.M:
                return "Marshmallow";
            case android.os.Build.VERSION_CODES.N:
            case android.os.Build.VERSION_CODES.N_MR1:
                return "Nougat";
            case android.os.Build.VERSION_CODES.O:
                return "Oreo";
            case android.os.Build.VERSION_CODES.P:
                return "Pie";
            case 29:
                return "Q";
            default:
                return String.valueOf(sdkInt);
        }
    }

    @Test
    public void getDeviceName() {
        assertThat(deviceInfo.getDeviceName()).isNotNull();
    }

    @Test
    public void testIsWiFiTetheringEnabled() throws AndroidAgentException {
        assertThat(deviceInfo.isWiFiTetheringEnabled()).isEqualTo(true);
    }

    @Test
    public void testIsWiFiTetheringNotEnabled() throws AndroidAgentException {
        assertThat(deviceInfo.isWiFiTetheringEnabled()).isEqualTo(false);
    }

    @Test
    public void testIsUSBTetheringEnabled() throws AndroidAgentException {
        assertThat(deviceInfo.isUSBTetheringEnabled()).isEqualTo(true);
    }

    @Test
    public void testIsUSBTetheringNotEnabled() throws AndroidAgentException {
        assertThat(deviceInfo.isUSBTetheringEnabled()).isEqualTo(false);
    }

    @Test
    public void testIsEncryptionEnabled() {
        assertThat(deviceInfo.isEncryptionEnabled()).isEqualTo(true);
    }

    @Test
    public void getPhoneNumberWhenTelephonyManagerIsNotNull()
            throws AndroidAgentException {
        TelephonyManager telephonyManager = new TelephonyManager(context);
        String result = telephonyManager.getLine1Number();
        assertThat(result).isEqualTo(deviceInfo.getPhoneNumber());
    }
}
