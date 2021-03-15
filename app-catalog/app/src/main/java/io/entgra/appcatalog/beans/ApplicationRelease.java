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

package io.entgra.appcatalog.beans;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.io.Serializable;
import java.util.List;

public class ApplicationRelease implements Serializable {

    @JsonProperty("description")
    private String description;

    @JsonProperty("version")
    private String version;

    @JsonProperty("uuid")
    private String uuid;

    @JsonProperty("installerPath")
    private String installerPath;

    @JsonProperty("bannerPath")
    private String bannerPath;

    @JsonProperty("iconPath")
    private String iconPath;

    @JsonProperty("screenshots")
    private List<String> screenshots;

    @JsonProperty("releaseType")
    private String releaseType;

    @JsonProperty("currentStatus")
    private String currentStatus;

    @JsonProperty("price")
    private double price;

    @JsonProperty("isSharedWithAllTenants")
    private boolean isSharedWithAllTenants;

    @JsonProperty("metaData")
    private String metaData;

    @JsonProperty("supportedOsVersions")
    private String supportedOsVersions;

    @JsonProperty("rating")
    private double rating;

    @JsonProperty("packageName")
    private String packageName;

    public String getReleaseType() {
        return releaseType;
    }

    public void setReleaseType(String releaseType) {
        this.releaseType = releaseType;
    }

    public void setIsSharedWithAllTenants(boolean isSharedWithAllTenants) {
        this.isSharedWithAllTenants = isSharedWithAllTenants;
    }

    public void setMetaData(String metaData) {
        this.metaData = metaData;
    }

    public double getPrice() {
        return price;
    }

    public void setPrice(double price) {
        this.price = price;
    }

    public boolean getIsSharedWithAllTenants() {
        return isSharedWithAllTenants;
    }

    public String getMetaData() {
        return metaData;
    }

    public String getDescription() { return description; }

    public void setDescription(String description) { this.description = description; }

    public String getVersion() { return version; }

    public void setVersion(String version) { this.version = version; }

    public String getUuid() { return uuid; }

    public void setUuid(String uuid) { this.uuid = uuid; }

    public String getInstallerPath() { return installerPath; }

    public void setInstallerPath(String installerPath) { this.installerPath = installerPath; }

    public String getBannerPath() { return bannerPath; }

    public void setBannerPath(String bannerPath) { this.bannerPath = bannerPath; }

    public String getIconPath() { return iconPath; }

    public void setIconPath(String iconPath) { this.iconPath = iconPath; }

    public boolean isSharedWithAllTenants() { return isSharedWithAllTenants; }

    public void setSharedWithAllTenants(boolean sharedWithAllTenants) { isSharedWithAllTenants = sharedWithAllTenants; }

    public String getSupportedOsVersions() { return supportedOsVersions; }

    public void setSupportedOsVersions(String supportedOsVersions) { this.supportedOsVersions = supportedOsVersions; }

    public String getCurrentStatus() { return currentStatus; }

    public void setCurrentStatus(String currentStatus) { this.currentStatus = currentStatus; }

    public double getRating() { return rating; }

    public void setRating(double rating) { this.rating = rating; }

    public List<String> getScreenshots() { return screenshots; }

    public void setScreenshots(List<String> screenshots) { this.screenshots = screenshots; }

    public String getPackageName() { return packageName; }

    public void setPackageName(String packageName) { this.packageName = packageName; }
}