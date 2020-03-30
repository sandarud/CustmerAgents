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

package org.wso2.iot.agent.services.location;

import android.location.Location;

import org.wso2.iot.agent.beans.Address;

/**
 * This interface represents the functions related to retrieve address of a given location.
 */
public interface ReverseGeoCodingService {

    /**
     * This method is used to fetch the address details of a given location.
     * @param location latitude and longitude
     */
    void fetchReverseGeoCodes(Location location);

    /**
     * This method is used to get the address details of previously fetched location.
     * @return Returns an address object.
     */
    Address getReverseGeoCodes();
}
