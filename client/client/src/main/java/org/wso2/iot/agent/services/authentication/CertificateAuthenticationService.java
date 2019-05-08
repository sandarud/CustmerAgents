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

import org.wso2.iot.agent.proxy.authenticators.ClientAuthenticator;
import org.wso2.iot.agent.proxy.authenticators.MutualSSLAuthenticator;
import org.wso2.iot.agent.proxy.interfaces.AuthenticationCallback;
import org.wso2.iot.agent.utils.Constants;

/**
 * This class is used to authenticate device user based on certificate
 */
public class CertificateAuthenticationService extends AuthenticationService {

    @Override
    public void doAuthenticate(AuthenticationCallback callback) {
        ClientAuthenticator authenticator =
                new MutualSSLAuthenticator(callback, Constants.AUTHENTICATION_REQUEST_CODE);
        authenticator.doAuthenticate();
    }
}
