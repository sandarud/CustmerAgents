/*
 *  Copyright (c) 2019, Entgra (pvt) Ltd. (http://entgra.io)
 *
 *  All Rights Reserved.
 *
 *  Unauthorized copying of this file, via any medium is strictly prohibited.
 *  Proprietary and confidential.
 */

package io.entgra.emm.android.cliprovisioner;

public class Enrollment {

    private String imei;
    private String userName;
    private String role;

    public Enrollment() {
    }

    public Enrollment(String[] split) {
        if (split.length != 3) {
            throw new IllegalArgumentException("Record does not have all 4 parameters");
        }
        imei = split[0];
        userName = split[1];
        role = split[2];
    }

    public String getImei() {
        return imei;
    }

    public void setImei(String imei) {
        this.imei = imei;
    }

    public String getUserName() {
        return userName;
    }

    public void setUserName(String userName) {
        this.userName = userName;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }
}
