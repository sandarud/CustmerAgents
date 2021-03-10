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

public class Application implements Serializable {
    @JsonProperty("id")
    private int id;

    @JsonProperty("name")
    private String name;

    @JsonProperty("installerName")
    private String installerName;

    @JsonProperty("description")
    private String description;

    @JsonProperty("categories")
    private List<String> categories;

    @JsonProperty("type")
    private String type;

    @JsonProperty("isAndroidEnterpriseApp")
    private boolean isAndroidEnterpriseApp;

    @JsonProperty("subMethod")
    private String subMethod;

    @JsonProperty("paymentCurrency")
    private String paymentCurrency;

    @JsonProperty("tags")
    private List<String> tags;

    @JsonProperty("unrestrictedRoles")
    private List<String> unrestrictedRoles;

    @JsonProperty("deviceType")
    private String deviceType;

    @JsonProperty("rating")
    private double rating;

    @JsonProperty("isDeletableApp")
    private boolean isDeletableApp;

    @JsonProperty("isHideableApp")
    private boolean isHideableApp;

    @JsonProperty("applicationReleases")
    private List<ApplicationRelease> applicationReleases;

    @JsonProperty("packageName")
    private String packageName;

    public String getPackageName() {
        return packageName;
    }

    public void setPackageName(String packageName) {
        this.packageName = packageName;
    }

    public int getId() { return id; }

    public void setId(int id) { this.id = id; }

    public String getName() {
        return name;
    }

    public void setName(String name) { this.name = name; }

    public List<String> getCategories() {
        return categories;
    }

    public void setCategories(List<String> categories) {
        this.categories = categories;
    }

    public List<String> getTags() { return tags; }

    public void setTags(List<String> tags) { this.tags = tags; }

    public String getType() { return type; }

    public void setType(String type) { this.type = type; }

    public String getSubMethod() { return subMethod; }

    public void setSubMethod(String subMethod) { this.subMethod = subMethod; }

    public String getPaymentCurrency() { return paymentCurrency; }

    public void setPaymentCurrency(String paymentCurrency) { this.paymentCurrency = paymentCurrency; }

    public List<String> getUnrestrictedRoles() { return unrestrictedRoles; }

    public void setUnrestrictedRoles(List<String> unrestrictedRoles) { this.unrestrictedRoles = unrestrictedRoles; }

    public String getDeviceType() { return deviceType; }

    public void setDeviceType(String deviceType) { this.deviceType = deviceType; }

    public String getDescription() { return description; }

    public void setDescription(String description) { this.description = description; }

    public double getRating() { return rating; }

    public void setRating(double rating) { this.rating = rating; }

    public boolean isDeletableApp() { return isDeletableApp; }

    public void setDeletableApp(boolean deletableApp) { isDeletableApp = deletableApp; }

    public boolean isHideableApp() { return isHideableApp; }

    public void setHideableApp(boolean hideableApp) { isHideableApp = hideableApp; }

    public List<ApplicationRelease> getApplicationReleases() { return applicationReleases; }

    public void setApplicationReleases(List<ApplicationRelease> applicationReleases) {
        this.applicationReleases = applicationReleases; }

    public boolean isAndroidEnterpriseApp() { return isAndroidEnterpriseApp; }

    public void setAndroidEnterpriseApp(boolean androidEnterpriseApp) { isAndroidEnterpriseApp = androidEnterpriseApp; }

    public String getInstallerName() { return installerName; }

    public void setInstallerName(String installerName) { this.installerName = installerName; }
}
