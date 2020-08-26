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

import java.io.Serializable;

public class GeofenceData implements Serializable {
    private static final long serialVersionUID = 7171177166476196849L;

    private int fenceId;
    private double latitude;
    private double longitude;
    private int radius;
    private String fenceName;
    private int compliancePolicyId;
    private int correctivePolicyId;

    public long getExpirationInMillis() {
        return expirationInMillis;
    }

    public void setExpirationInMillis(long expirationInMillis) {
        this.expirationInMillis = expirationInMillis;
    }

    private long expirationInMillis;

    public static long getSerialVersionUID() {
        return serialVersionUID;
    }

    public double getLatitude() {
        return latitude;
    }

    public void setLatitude(double latitude) {
        this.latitude = latitude;
    }

    public double getLongitude() {
        return longitude;
    }

    public void setLongitude(double longitude) {
        this.longitude = longitude;
    }

    public int getRadius() {
        return radius;
    }

    public void setRadius(int radius) {
        this.radius = radius;
    }

    public String getFenceName() {
        return fenceName;
    }

    public void setFenceName(String fenceName) {
        this.fenceName = fenceName;
    }

    public int getFenceId() {
        return fenceId;
    }

    public void setFenceId(int fenceId) {
        this.fenceId = fenceId;
    }

    public int getCompliancePolicyId() {
        return compliancePolicyId;
    }

    public void setCompliancePolicyId(int compliancePolicyId) {
        this.compliancePolicyId = compliancePolicyId;
    }

    public int getCorrectivePolicyId() {
        return correctivePolicyId;
    }

    public void setCorrectivePolicyId(int correctivePolicyId) {
        this.correctivePolicyId = correctivePolicyId;
    }
}
