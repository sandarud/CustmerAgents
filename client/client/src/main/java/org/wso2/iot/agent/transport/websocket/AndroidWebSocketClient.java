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

package org.wso2.iot.agent.transport.websocket;

import android.content.Context;
import android.os.Build;
import android.util.Log;

import androidx.annotation.RequiresApi;

import org.java_websocket.client.WebSocketClient;
import org.java_websocket.drafts.Draft;
import org.java_websocket.handshake.ServerHandshake;
import org.wso2.iot.agent.transport.exception.TransportHandlerException;

import java.net.URI;

/**
 * Class for web socket client connection
 */
public class AndroidWebSocketClient extends WebSocketClient {

    private static final String TAG = AndroidWebSocketClient.class.getSimpleName();

    private final Context context;
    private final int operationId;

    /**
     * Create new web socket client connection
     * @param context device context
     * @param serverUri server uri
     * @param draft draft
     * @param operationId operation id for remote session request
     */
    AndroidWebSocketClient(Context context, URI serverUri, Draft draft, int operationId) {
        super(serverUri, draft);
        this.context = context;
        this.operationId = operationId;

    }

    @Override
    public void onOpen(ServerHandshake handshakedata) {
        if (this.operationId != WebSocketSessionHandler.getInstance(context).getOperationId()) {
            this.close();
        }
    }

    @RequiresApi(api = Build.VERSION_CODES.LOLLIPOP)
    @Override
    public void onMessage(String message) {
        try {
            WebSocketSessionHandler.getInstance(context).handleSessionMessage(message);
        } catch (TransportHandlerException e) {
            Log.e(TAG, "Error occurred while handling incoming web socket message");
        }
    }

    @Override
    public void onClose(int code, String reason, boolean remote) {
        Log.e(TAG, "Close the web socket connection due to  " + reason);
        WebSocketSessionHandler.getInstance(context).endSession();
    }

    @Override
    public void onError(Exception ex) {
        WebSocketSessionHandler.getInstance(context).endSession();
        Log.e(TAG, "Error occurred while handling web socket session ", ex);

    }
}
