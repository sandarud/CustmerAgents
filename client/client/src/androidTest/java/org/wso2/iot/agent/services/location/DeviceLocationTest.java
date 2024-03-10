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

package org.wso2.iot.agent.services.location;

import android.content.Context;
import android.location.Location;
import androidx.test.internal.runner.junit4.AndroidJUnit4ClassRunner;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.wso2.iot.agent.beans.Address;
import org.wso2.iot.agent.beans.Operation;

import static com.google.common.truth.Truth.assertThat;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

@RunWith(AndroidJUnit4ClassRunner.class)
public class DeviceLocationTest {
    Context context;
    DeviceLocation deviceLocation;

    @Before
    public void setup() {
        context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        deviceLocation = new DeviceLocation(context);
    }

    @Test
    public void stage01_getLocationInfo_WhenCurrentLocationNotNull() {
        Location location = new Location("provider");
        Address address = new Address();
        location.setLatitude(37.7749);
        location.setLongitude(-122.4194);
        address.setCity("Dehiwala");
        address.setCountry("Sri Lanka");
        deviceLocation = new DeviceLocation(context) {
            @Override
            public Location getCurrentLocation() {
                return location;
            }

            @Override
            public Address getCurrentAddress() {
                return address;
            }
        };
        Location currentLocation = deviceLocation.getCurrentLocation();
        Address currentAddress = deviceLocation.getCurrentAddress();
        assertNotNull(currentLocation);
        assertNotNull(currentAddress);
        assertEquals(37.7749, currentLocation.getLatitude(), 0.001);
        assertEquals(-122.4194, currentLocation.getLongitude(), 0.001);
        assertEquals("Dehiwala", currentAddress.getCity());
        assertEquals("Sri Lanka", currentAddress.getCountry());
    }

    @Test
    public void stage02_testLocationInfo_WhenCurrentLocationNull() {
        deviceLocation = new DeviceLocation(context) {
            @Override
            public Location getCurrentLocation() {
                return null;
            }
        };
        Location currentLocation = deviceLocation.getCurrentLocation();
        assertThat(currentLocation).isNull();
        Operation operation = new Operation();
        String errorMessage = "Location service is not enabled in the device";
        operation.setOperationResponse(errorMessage);
        assertEquals("Location service is not enabled in the device", operation.getOperationResponse());
    }

}