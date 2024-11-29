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

package org.wso2.iot.agent.beans;

import android.text.TextUtils;

import java.io.Serializable;
import java.util.ArrayList;

public class KioskProfile implements Serializable {

    private static final long serialVersionUID = 7127842716454532152L;
    private String cosuProfileRestrictionStartTime;
    private String cosuProfileRestrictionEndTime;
    private String kioskPackageNames;
    private boolean isDeviceGlobalConfigEnabled;
    private DeviceGlobalConfigurations deviceGlobalConfigurations;
    private ArrayList<PerAppConfigurations> perAppConfigurations = new ArrayList<>();
    // This must be activated only if isMultiUserDevice true
    private ArrayList<UserAppConfigurations> userAppConfigurations = new ArrayList<>();

    public boolean isDeviceGlobalConfigEnabled() {
        return isDeviceGlobalConfigEnabled;
    }

    public void setDeviceGlobalConfigEnabled(boolean deviceGlobalConfigEnabled) {
        isDeviceGlobalConfigEnabled = deviceGlobalConfigEnabled;
    }

    public ArrayList<PerAppConfigurations> getPerAppConfigurations() {
        return perAppConfigurations;
    }

    public void setPerAppConfigurations(ArrayList<PerAppConfigurations> perAppConfigurations) {
        this.perAppConfigurations = perAppConfigurations;
    }

    public ArrayList<UserAppConfigurations> getUserAppConfigurations() {
        return userAppConfigurations;
    }

    public void setUserAppConfigurations(ArrayList<UserAppConfigurations> userAppConfigurations) {
        this.userAppConfigurations = userAppConfigurations;
    }

    // Getter Methods
    public String getCosuProfileRestrictionStartTime() {
        return cosuProfileRestrictionStartTime;
    }

    public String getCosuProfileRestrictionEndTime() {
        return cosuProfileRestrictionEndTime;
    }

    public DeviceGlobalConfigurations getDeviceGlobalConfigurations() {
        return deviceGlobalConfigurations;
    }

    public String getKioskPackageNames() {
        return kioskPackageNames;
    }

    // Setter Methods
    public void setCosuProfileRestrictionStartTime(String cosuProfileRestrictionStartTime) {
        this.cosuProfileRestrictionStartTime = cosuProfileRestrictionStartTime;
    }

    public void setCosuProfileRestrictionEndTime(String cosuProfileRestrictionEndTime) {
        this.cosuProfileRestrictionEndTime = cosuProfileRestrictionEndTime;
    }

    public void setDeviceGlobalConfigurations(DeviceGlobalConfigurations deviceGlobalConfigurations) {
        this.deviceGlobalConfigurations = deviceGlobalConfigurations;
    }
    public void setKioskPackageNames(String kioskPackageNames) {
        this.kioskPackageNames = kioskPackageNames;
    }

    public static class UserAppConfigurations implements Serializable {
        private static final long serialVersionUID = 2222842716454532152L;

        String username;
        ArrayList<String> visibleAppList = new ArrayList<>();

        public String getUsername() {
            return username;
        }

        public void setUsername(String username) {
            this.username = username;
        }

        public ArrayList<String> getVisibleAppList() {
            return visibleAppList;
        }

        public void setVisibleAppList(ArrayList<String> visibleAppList) {
            this.visibleAppList = visibleAppList;
        }
    }

    static class PerAppConfigurations implements Serializable {
        private static final long serialVersionUID = 3333842716454532152L;
        String appId;
        String displayOrientation;
        BrowserProperties browserProperties;

        public String getAppId() {
            return appId;
        }

        public void setAppId(String appId) {
            this.appId = appId;
        }

        public String getDisplayOrientation() {
            return displayOrientation;
        }

        public void setDisplayOrientation(String displayOrientation) {
            this.displayOrientation = displayOrientation;
        }

        public BrowserProperties getBrowserProperties() {
            return browserProperties;
        }

        public void setBrowserProperties(BrowserProperties browserProperties) {
            this.browserProperties = browserProperties;
        }
    }

    public static class DeviceGlobalConfigurations implements Serializable {
        private static final long serialVersionUID = 4444842716454532152L;
        private String idleMediaURL;
        private String kioskBackgroundImage;
        private boolean isIdleGraphicsEnabled;
        private float idleTimeout;
        private BrowserProperties browserProperties;
        private boolean isAvailableDeviceInfo;
        private boolean isEnableNotificationPanel;
        private boolean isMultiUserDevice;
        private boolean isLoginRequired;
        private String kioskLogoImage;
        private String kioskAppName;
        private String tenantDomainName;
        private boolean isSingleModeApp;
        private String singleModeApp;
        private boolean isSingleModeAppBuiltForKiosk;
        private String displayOrientation;
        private boolean keepDisplayAwake;
        private boolean isSettingsEnabled;
        private boolean isPowerOffEnabled;
        private boolean isRebootEnabled;
        private boolean isWiFiEnabled;
        private boolean isMobileDataEnabled;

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
            return browserProperties;
        }

        public boolean getIsAvailableDeviceInfo() {
            return isAvailableDeviceInfo;
        }

        public boolean getIsEnableNotificationPanel() {
            return isEnableNotificationPanel;
        }

        public boolean getIsMultiUserDevice() {
            return isMultiUserDevice;
        }

        public boolean getIsLoginRequired() {
            return isLoginRequired;
        }

        public String getKioskLogoImage() {
            return kioskLogoImage;
        }

        public String getKioskAppName() {
            return kioskAppName;
        }

        public String getTenantDomainName() {
            return tenantDomainName;
        }

        public boolean getIsSingleModeApp() {
            return isSingleModeApp;
        }

        public String getSingleModeApp() {
            return singleModeApp;
        }

        public boolean getIsSingleModeAppBuiltForKiosk() {
            return isSingleModeAppBuiltForKiosk;
        }

        public String getDisplayOrientation(){
            return displayOrientation;
        }

        public boolean getKeepDisplayAwake() {
            return keepDisplayAwake;
        }

        public boolean getIsSettingsEnabled() {
            return isSettingsEnabled;
        }

        public boolean getIsPowerOffEnabled() {
            return isPowerOffEnabled;
        }

        public boolean getIsRebootEnabled() {
            return isRebootEnabled;
        }

        public boolean getIsWiFiEnabled() {
            return isWiFiEnabled;
        }

        public boolean getIsMobileDataEnabled() {
            return isMobileDataEnabled;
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
            this.browserProperties = browserPropertiesObject;
        }

        public void setAvailableDeviceInfo(boolean isAvailableDeviceInfo) {
            this.isAvailableDeviceInfo = isAvailableDeviceInfo;
        }

        public void setEnableNotificationPanel(boolean isEnableNotificationPanel) {
            this.isEnableNotificationPanel = isEnableNotificationPanel;
        }

        public void setIsMultiUserDevice(boolean isMultiUserDevice) {
            this.isMultiUserDevice = isMultiUserDevice;
        }

        public void setIsLoginRequired(boolean isLoginRequired) {
            this.isLoginRequired = isLoginRequired;
        }

        public void setKioskLogoImage(String kioskLogoImage) {
            this.kioskLogoImage = kioskLogoImage;
        }

        public void setKioskAppName(String kioskAppName) {
            this.kioskAppName = kioskAppName;
        }

        public void setTenantDomainName(String tenantDomainName) {
            this.tenantDomainName = tenantDomainName;
        }

        public void setIsSingleModeApp(boolean singleModeApp) {
            isSingleModeApp = singleModeApp;
        }

        public void setSingleModeApp(String singleModeApp) {
            this.singleModeApp = singleModeApp;
        }

        public void setSingleModeAppBuiltForKiosk(boolean singleModeAppBuiltForKiosk) {
            isSingleModeAppBuiltForKiosk = singleModeAppBuiltForKiosk;
        }

        public void setDisplayOrientation(String displayOrientation){
            this.displayOrientation = displayOrientation;
        }

        public void setKeepDisplayAwake(boolean keepDisplayAwake) {
            this.keepDisplayAwake = keepDisplayAwake;
        }

        public void setIsSettingsEnabled(boolean isSettingsEnabled) {
            this.isSettingsEnabled = isSettingsEnabled;
        }

        public void setIsPowerOffEnabled(boolean isSettingsEnabled) {
            this.isPowerOffEnabled = isPowerOffEnabled;
        }

        public void setIsRebootEnabled(boolean isSettingsEnabled) {
            this.isRebootEnabled = isRebootEnabled;
        }

        public void setIsWiFiEnabled(boolean isSettingsEnabled) {
            this.isWiFiEnabled = isWiFiEnabled;
        }

        public void setIsMobileDataEnabled(boolean isSettingsEnabled) {
            this.isMobileDataEnabled = isMobileDataEnabled;
        }
    }

    /**
     * This is first consider if there is a per app(web clip) browser property configuration and
     * if not it will user global configuration
     * @param appId web clip url
     * @return browser properties for the web clip
     */
    public BrowserProperties getEffectiveBrowserProperties(String appId) {
        if (appId != null && perAppConfigurations != null && perAppConfigurations.size() > 0) {
            for (PerAppConfigurations perAppConfiguration : perAppConfigurations) {
                if (perAppConfiguration.appId.equalsIgnoreCase(appId) && perAppConfiguration
                        .browserProperties != null && !TextUtils.isEmpty(perAppConfiguration
                        .browserProperties.getPrimaryURL())) {
                    return perAppConfiguration.browserProperties;
                }
            }
        }

        if (deviceGlobalConfigurations.browserProperties != null &&
                deviceGlobalConfigurations.browserProperties.isBrowserPropertyEnabled) {
            return deviceGlobalConfigurations.browserProperties;
        }
        return null;
    }
}