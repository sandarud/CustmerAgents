package org.wso2.iot.agent.beans;

import java.io.Serializable;

public class LatLngBound implements Serializable {
    private static final long serialVersionUID = -7492324411324443981L;

    private double lat;
    private double lng;

    public double getLat() {
        return lat;
    }

    public void setLat(double lat) {
        this.lat = lat;
    }

    public double getLng() {
        return lng;
    }

    public void setLng(double lng) {
        this.lng = lng;
    }
}
