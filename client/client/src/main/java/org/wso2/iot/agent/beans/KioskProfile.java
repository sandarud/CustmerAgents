/*
 * Copyright (c) 2019, Entgra Pvt Ltd. (http://www.wso2.org) All Rights Reserved.
 *
 * Entgra Pvt Ltd. licenses this file to you under the Apache License,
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
 */

package org.wso2.iot.agent.beans;

import java.io.Serializable;
import java.util.ArrayList;

public class KioskProfile implements Serializable {

    private static final long serialVersionUID = 7127842716454532152L;
    private String cosuProfileRestrictionStartTime;
    private String cosuProfileRestrictionEndTime;
    DeviceGlobalConfigurations DeviceGlobalConfigurationsObject;
    ArrayList<Object> perAppConfigurations = new ArrayList<Object>();
    ArrayList<Object> userAppConfigurations = new ArrayList<Object>();

    // Getter Methods
    public String getCosuProfileRestrictionStartTime() {
        return cosuProfileRestrictionStartTime;
    }

    public String getCosuProfileRestrictionEndTime() {
        return cosuProfileRestrictionEndTime;
    }

    public DeviceGlobalConfigurations getDeviceGlobalConfigurations() {
        return DeviceGlobalConfigurationsObject;
    }

    // Setter Methods
    public void setCosuProfileRestrictionStartTime(String cosuProfileRestrictionStartTime) {
        this.cosuProfileRestrictionStartTime = cosuProfileRestrictionStartTime;
    }

    public void setCosuProfileRestrictionEndTime(String cosuProfileRestrictionEndTime) {
        this.cosuProfileRestrictionEndTime = cosuProfileRestrictionEndTime;
    }

    public void setDeviceGlobalConfigurations(DeviceGlobalConfigurations deviceGlobalConfigurationsObject) {
        this.DeviceGlobalConfigurationsObject = deviceGlobalConfigurationsObject;
    }

    public class DeviceGlobalConfigurations {
        private String idleMediaURL;
        private String kioskBackgroundImage;
        private boolean isIdleGraphicsEnabled;
        private float idleTimeout;
        BrowserProperties BrowserPropertiesObject;
        private boolean isMultiUserDevice;
        private boolean isLoginRequired;

        // Getter Methods

        public String getIdleMediaURL() {
            return idleMediaURL;
        }

        public String getKioskBackgroundImage() {
            return kioskBackgroundImage;
        }

        public boolean getIsIdleGraphicsEnabled() {
            return isIdleGraphicsEnabled;
        }

        public float getIdleTimeout() {
            return idleTimeout;
        }

        public BrowserProperties getBrowserProperties() {
            return BrowserPropertiesObject;
        }

        public boolean getIsMultiUserDevice() {
            return isMultiUserDevice;
        }

        public boolean getIsLoginRequired() {
            return isLoginRequired;
        }

        // Setter Methods

        public void setIdleMediaURL(String idleMediaURL) {
            this.idleMediaURL = idleMediaURL;
        }

        public void setKioskBackgroundImage(String kioskBackgroundImage) {
            this.kioskBackgroundImage = kioskBackgroundImage;
        }

        public void setIsIdleGraphicsEnabled(boolean isIdleGraphicsEnabled) {
            this.isIdleGraphicsEnabled = isIdleGraphicsEnabled;
        }

        public void setIdleTimeout(float idleTimeout) {
            this.idleTimeout = idleTimeout;
        }

        public void setBrowserProperties(BrowserProperties browserPropertiesObject) {
            this.BrowserPropertiesObject = browserPropertiesObject;
        }

        public void setIsMultiUserDevice(boolean isMultiUserDevice) {
            this.isMultiUserDevice = isMultiUserDevice;
        }

        public void setIsLoginRequired(boolean isLoginRequired) {
            this.isLoginRequired = isLoginRequired;
        }
    }
}