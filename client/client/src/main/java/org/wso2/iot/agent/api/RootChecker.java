/*
 * Copyright (c) 2014, WSO2 Inc. (http://www.wso2.org) All Rights Reserved.
 * 
 * WSO2 Inc. licenses this file to you under the Apache License,
 * Version 2.0 (the "License"); you may not use this file except
 * in compliance with the License.
 * You may obtain a copy of the License at
 * 
 * http://www.apache.org/licenses/LICENSE-2.0
 * 
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied. See the License for the
 * specific language governing permissions and limitations
 * under the License.
 *
 *
 *  Copyright (c) 2018, Entgra (Pvt) Ltd. (http://entgra.io) All Rights Reserved.
 *
 *  Entgra (Pvt) Ltd licenses this file to you under the Apache License,
 *  Version 2.0 (the "License"); you may not use this file except
 *  in compliance with the License.
 *  You may obtain a copy of the License at
 *
 *  http://www.apache.org/licenses/LICENSE-2.0
 *
 *  Unless required by applicable law or agreed to in writing,
 *  software distributed under the License is distributed on an
 *  "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 *  KIND, either express or implied. See the License for the
 *  specific language governing permissions and limitations
 *  under the License.
 */
package org.wso2.iot.agent.api;

import android.content.Context;
import android.util.Log;

import com.scottyab.rootbeer.RootBeer;

import org.wso2.iot.agent.utils.Constants;
import java.io.File;

/**
 * This class represents all the APIs to check if the device is Rooted or not.
 */
public class RootChecker {

	private static final String TAG = RootChecker.class.getSimpleName();
	private final RootBeer rootBeer;

	public RootChecker(Context context) {
		rootBeer = new RootBeer(context);
		rootBeer.checkForNativeLibraryReadAccess();
	}

	/**
	 * Returns true if the device is rooted (if any of the root methods returns
	 * true).
	 * @return - Device rooted status.
	 */
	@SuppressWarnings("ConstantConditions")
	public boolean isDeviceRooted() {
		return rootBeer.detectRootManagementApps() || rootBeer.detectPotentiallyDangerousApps()
				|| rootBeer.checkForSuBinary() || rootBeer.checkForMagiskBinary()
				|| (!Constants.ALLOW_TEST_BUILD_TAGS && rootBeer.detectTestKeys())
				|| (!Constants.ALLOW_BUSY_BOX_BINARY && rootBeer.checkForBusyBoxBinary())
				|| rootBeer.checkForDangerousProps() || rootBeer.checkForRWPaths()
				|| rootBeer.checkSuExists() || rootBeer.checkForRootNative();
	}

	public boolean isDeviceHasSupportForRoot(){
		return rootBeer.checkForSuBinary() || rootBeer.checkForMagiskBinary()
				|| rootBeer.detectTestKeys() || rootBeer.checkSuExists() || rootBeer.checkForRootNative();
	}

}
