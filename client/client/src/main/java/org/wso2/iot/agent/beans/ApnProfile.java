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

import android.net.Uri;

import java.net.InetAddress;

public class ApnProfile {

    public static final String APN_NAME = "name";
    public static final String APN_APN = "apn";
    public static final String APN_PROXY_ADDRESS = "proxyAddress";
    public static final String APN_PROXY_PORT = "proxyPort";
    public static final String APN_USERNAME = "username";
    public static final String APN_PASSWORD = "password";
    public static final String APN_SERVER = "server";
    public static final String APN_MMSC = "mMSC";
    public static final String APN_MMS_PROXY_ADDRESS = "mmsProxyAddress";
    public static final String APN_MMS_PORT = "mMSProxyPort";
    public static final String APN_MCC = "mCC";
    public static final String APN_MNC = "mNC";
    public static final String APN_AUTHENTICATION_TYPE = "authenticationType";
    public static final String APN_TYPE = "type";
    public static final String APN_PROTOCOL = "protocol";
    public static final String APN_ROAMING_PROTOCOL = "roamingProtocol";
    public static final String APN_IS_ENABLE = "isEnable";
    public static final String APN_BEARER = "bearer";
    public static final String APN_MVNO_TYPE = "mVNOType";
    public static final String APN_MVNO_VALUE = "mVNOValue";

    private String apnName;
    private String apnApn;
    private InetAddress apnProxyAddress;
    private int apnProxyPort;
    private String apnUserName;
    private String apnPassword;
    private String apnServer;
    private Uri apnMMSC;
    private InetAddress apnMMSProxyAddress;
    private int apnMMSProxyPort;
    private String apnMCC;
    private String apnMNC;
    private int authenticationType;
    private int apnType;
    private int apnProtocol;
    private int apnRoamingProtocol;
    private boolean apnIsEnable;
    private int apnBearer;
    private int apnMvnoType;
    private String apnMvnoValue;

    public String getApnName() {
        return apnName;
    }

    public void setApnName(String apnName) {
        this.apnName = apnName;
    }

    public String getApnApn() {
        return apnApn;
    }

    public void setApnApn(String apnApn) {
        this.apnApn = apnApn;
    }

    public InetAddress getApnProxyAddress() {
        return apnProxyAddress;
    }

    public void setApnProxyAddress(InetAddress apnProxyAddress) {
        this.apnProxyAddress = apnProxyAddress;
    }

    public int getApnProxyPort() {
        return apnProxyPort;
    }

    public void setApnProxyPort(int apnProxyPort) {
        this.apnProxyPort = apnProxyPort;
    }

    public String getApnUserName() {
        return apnUserName;
    }

    public void setApnUserName(String apnUserName) {
        this.apnUserName = apnUserName;
    }

    public String getApnPassword() {
        return apnPassword;
    }

    public void setApnPassword(String apnPassword) {
        this.apnPassword = apnPassword;
    }

    public String getApnServer() {
        return apnServer;
    }

    public void setApnServer(String apnServer) {
        this.apnServer = apnServer;
    }

    public Uri getApnMMSC() {
        return apnMMSC;
    }

    public void setApnMMSC(Uri apnMMSC) {
        this.apnMMSC = apnMMSC;
    }

    public InetAddress getApnMMSProxyAddress() {
        return apnMMSProxyAddress;
    }

    public void setApnMMSProxyAddress(InetAddress apnMMSProxyAddress) {
        this.apnMMSProxyAddress = apnMMSProxyAddress;
    }

    public int getApnMMSProxyPort() {
        return apnMMSProxyPort;
    }

    public void setApnMMSProxyPort(int apnMMSProxyPort) {
        this.apnMMSProxyPort = apnMMSProxyPort;
    }

    public String getApnMCC() {
        return apnMCC;
    }

    public void setApnMCC(String apnMCC) {
        this.apnMCC = apnMCC;
    }

    public String getApnMNC() {
        return apnMNC;
    }

    public void setApnMNC(String apnMNC) {
        this.apnMNC = apnMNC;
    }

    public int getAuthenticationType() {
        return authenticationType;
    }

    public void setAuthenticationType(int authenticationType) {
        this.authenticationType = authenticationType;
    }

    public int getApnType() {
        return apnType;
    }

    public void setApnType(int apnType) {
        this.apnType = apnType;
    }

    public int getApnProtocol() {
        return apnProtocol;
    }

    public void setApnProtocol(int apnProtocol) {
        this.apnProtocol = apnProtocol;
    }

    public int getApnRoamingProtocol() {
        return apnRoamingProtocol;
    }

    public void setApnRoamingProtocol(int apnRoamingProtocol) {
        this.apnRoamingProtocol = apnRoamingProtocol;
    }

    public boolean getIsEnable() {
        return apnIsEnable;
    }

    public void setIsEnable(boolean apnIsEnable) {
        this.apnIsEnable = apnIsEnable;
    }

    public int getApnBearer() {
        return apnBearer;
    }

    public void setApnBearer(int apnBearer) {
        this.apnBearer = apnBearer;
    }

    public int getApnMvnoType() {
        return apnMvnoType;
    }

    public void setApnMvnoType(int apnMvnoType) {
        this.apnMvnoType = apnMvnoType;
    }

    public String getApnMvnoValue() {
        return apnMvnoValue;
    }

    public void setApnMvnoValue(String apnMvnoValue) {
        this.apnMvnoValue = apnMvnoValue;
    }
}