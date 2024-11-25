/*
 * Copyright (c) 2019, Entgra (Pvt) Ltd. (http://www.entgra.io) All Rights Reserved.
 *
 * Entgra (Pvt) Ltd. licenses this file to you under the Apache License,
 * Version 2.0 (the "License"); you may not use this file except
 * in compliance with the License.
 * You may obtain a copy of the License at
 *
 *    http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied. See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */
package org.wso2.iot.agent.services.authentication;

import android.content.Context;

import org.wso2.iot.agent.beans.Tenant;
import org.wso2.iot.agent.proxy.utils.Constants;

/**
 * This is a factory class in order to create relevant authentication service
 */
public class AuthenticationServiceFactory {

    private AuthenticationServiceFactory() {
    }

    /**
     * This returns an access token based authentication service
     *
     * @param context
     * @param accessToken
     * @return access token based authentication service
     */
    public static AuthenticationService getAuthenticationService(Context context,
                                                                 String accessToken) {
        if (Constants.Authenticator.AUTHENTICATOR_IN_USE
                .equals(Constants.Authenticator.MUTUAL_SSL_AUTHENTICATOR)) {
            return new CertificateAuthenticationService();
        } else {
            return new AccessTokenAuthenticationService(context, accessToken);
        }
    }

    /**
     * This returns an user name based authentication service
     *
     * @param context
     * @param username
     * @param password
     * @param t        tenant
     * @return
     */
    public static AuthenticationService getAuthenticationService(Context context, String username,
                                                                 String password, Tenant t) {
        if (Constants.Authenticator.AUTHENTICATOR_IN_USE
                .equals(Constants.Authenticator.BASIC_AUTH_AUTHENTICATOR)) {
            return new BasicAuthenticationService(context, username, password, t);
        } else {
            if (Constants.Authenticator.AUTHENTICATOR_IN_USE
                    .equals(Constants.Authenticator.MUTUAL_SSL_AUTHENTICATOR)) {
                return new CertificateAuthenticationService();
            } else {
                return new UsernameAuthenticationService(context, username, password, t);
            }
        }
    }

    /**
     * This returns a certificate based authentication service
     *
     * @return
     */
    public static AuthenticationService getAuthenticationService(Context context) {
        return new CertificateAuthenticationService();
    }

}
