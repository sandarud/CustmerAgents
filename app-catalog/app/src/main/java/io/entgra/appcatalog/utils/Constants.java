/*
 * Copyright (C) 2021. Entgra (Pvt) Ltd, https://entgra.io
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

package io.entgra.appcatalog.utils;

import io.entgra.appcatalog.BuildConfig;

public class Constants {


    public static final String API_PATH = "/api/application-mgt-store/v1.0";
    public static final String SERVER_URL = "SERVER_URL";
    public static final String DEVICE_ID = "DEVICE_ID";
    public static final String USERNAME = "USERNAME";
    public static final String API_TOKEN = "API_TOKEN";
    public static final String AGENT_PACKAGE = BuildConfig.APPLICATION_ID;
    public static final String REMOTE_SERVICE_ACTION = "io.entgra.iot.agent.fetch.token.START_SERVICE";
    public static final String REMOTE_PACKAGE_NAME = "io.entgra.iot.agent";

    public static final String ALL = "ALL";
    public static final String PUBLIC = "PUBLIC";
    public static final String ENTERPRISE = "ENTERPRISE";
    public static final String WEB_CLIP = "WEB_CLIP";

    public static final String PACKAGE_ADDED = "android.intent.action.PACKAGE_ADDED";
    public static final String PACKAGE_REMOVED = "android.intent.action.PACKAGE_REMOVED";

    public static final String OFFSET = "offset";
    public static final String LIMIT = "limit";
    public static final String LIMIT_COUNT = "10";
    public static final String DEVICE_TYPE = "deviceType";
    public static final String APP_TYPE = "appType";
    public static final String APP_NAME = "appName";
    public static final String ANDROID = "android";

    public static final String INSTALL = "INSTALL";
    public static final String UNINSTALL = "UNINSTALL";
    public static final String PENDING = "PENDING";

    public static final String APPLICATION_DATA = "APPLICATION_DATA";

    public static final class PreferenceFlag {
        private PreferenceFlag() {
            throw new AssertionError();
        }
    }
}
