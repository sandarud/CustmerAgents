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

package org.wso2.iot.agent.services.authentication;

import android.annotation.Nullable;
import android.app.Service;
import android.content.Intent;
import android.os.IBinder;
import android.os.RemoteException;

import io.entgra.iot.agent.api.ITokenService;

public class RemoteTokenService extends Service {

    private final ITokenService.Stub iTokenServiceBinder = new ITokenService.Stub() {

        @Override
        public String getToken(boolean doRefresh) throws RemoteException {
            return "your_token_here"; // TODO: this needs to be returned properly
        }
    };

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return iTokenServiceBinder;
    }

}
