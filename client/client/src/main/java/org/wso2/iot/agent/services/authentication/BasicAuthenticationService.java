/*
 * Copyright (c) 2024, Entgra (Pvt) Ltd. (http://www.entgra.io) All Rights Reserved.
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
import android.util.Log;

import org.wso2.iot.agent.beans.Tenant;
import org.wso2.iot.agent.proxy.authenticators.BasicAuthenticator;
import org.wso2.iot.agent.proxy.beans.AuthenticatorConfig;
import org.wso2.iot.agent.proxy.interfaces.AuthenticationCallback;
import org.wso2.iot.agent.utils.CommonUtils;
import org.wso2.iot.agent.utils.Constants;

/**
 * This class is used to authenticate device user based on username and password
 */
public class BasicAuthenticationService extends AuthenticationService {

    private static final String TAG = BasicAuthenticationService.class.getSimpleName();

    BasicAuthenticationService(Context context, String username, String password,
                               Tenant tenant) {
        super(context, username, password, tenant);
    }

    @Override
    public void doAuthenticate(AuthenticationCallback callback) {
        setAuthenticationCallback(callback);
        Log.i(TAG, "EMM auto enrollment using basic auth (user credentials)");
        AuthenticatorConfig config = new AuthenticatorConfig();
        config.setCallback(callback);
        config.setContext(context);
        config.setUsername(username);
        config.setPassword(password);
        config.setTenant(currentTenant.getTenantDomain());
        config.setRequestCode(Constants.AUTHENTICATION_REQUEST_CODE);
        config.setUrl(CommonUtils.getServerURL(context) + Constants.CONFIGURATION_ENDPOINT);

        BasicAuthenticator basicAuthenticator = new BasicAuthenticator(config);
        basicAuthenticator.doAuthenticate();
    }
}
