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
package org.wso2.iot.agent.services;

import android.content.Context;
import android.util.Log;

import org.wso2.iot.agent.beans.Operation;
import org.wso2.iot.agent.beans.ServerOperation;
import org.wso2.iot.agent.dao.OperationDAO;
import org.wso2.iot.agent.utils.Constants;

import java.util.List;

public class OperationDBService {

    private static OperationDBService operationDBService;
    private final OperationDAO operationDAO;

    private static final String TAG = OperationDBService.class.getSimpleName();

    private OperationDBService(Context context) {
        operationDAO = new OperationDAO(context.getApplicationContext());
    }

    public static OperationDBService getInstance(Context context) {
        if (operationDBService == null) {
            synchronized (OperationDBService.class) {
                if (operationDBService == null) {
                    operationDBService = new OperationDBService(context);
                }
            }
        }
        return operationDBService;
    }

    public void addUnsentOperation(Operation operation, String operationStatus, String response) {
        addOperation(operation, Constants.Operation.SERVER_SYNCED_STATUS_NO, operationStatus, response);
    }

    public void addOperation(Operation operation, String serverState, String operationStatus, String response) {
        ServerOperation serverOperation = new ServerOperation();
        serverOperation.setServerUpdateStatus(serverState);
        serverOperation.setOperationResponse(response);
        serverOperation.setOperationId(operation.getId());
        serverOperation.setOperationCode(operation.getCode());
        serverOperation.setOperationStatus(operationStatus);
        addOperation(serverOperation);
    }

    public void deleteOperation(int operationId) {
        try {
            operationDAO.open();
            operationDAO.remove(operationId);
        } finally {
            operationDAO.close();
        }
    }

    public void addOperation(ServerOperation operation) {
        Log.d(TAG, "Inserting operation");
        try {
            long time = System.currentTimeMillis();
            operationDAO.open();
            List<ServerOperation> operationById = operationDAO
                    .getOperationById(operation.getOperationId());

            operation.setUpdateTime(time);
            if (operationById != null) {
                operation.setReceivedTime(operationById.get(0).getReceivedTime());
                operation.setPayload(operationById.get(0).getPayload());
            } else {
                operation.setReceivedTime(time);
            }
            operationDAO.add(operation);
        } finally {
            operationDAO.close();
        }
    }

    public List<ServerOperation> getOperationById(int id) {
        try {
            operationDAO.open();
            return operationDAO.getOperationById(id);
        } finally {
            operationDAO.close();
        }
    }

    public List<ServerOperation> getOperationsByType(String operationCode, String sendToServer) {
        try {
            operationDAO.open();
            return operationDAO.getOperationsByType(operationCode, sendToServer);
        } finally {
            operationDAO.close();
        }
    }

    public List<ServerOperation> getOperationsBySentStatus(String sendToServer) {
        try {
            operationDAO.open();
            return operationDAO.getOperationsBySentStatus(sendToServer);
        } finally {
            operationDAO.close();
        }
    }

    public void markAsSent(List<ServerOperation> operations) {
        try {
            operationDAO.open();
            operationDAO.changeServerUpdateStatus(operations, Constants.Operation.SERVER_SYNCED_STATUS_YES);
        } finally {
            operationDAO.close();
        }
    }

    public void updateOperationStatus(List<String> ids, String status) {
        try {
            operationDAO.open();
            operationDAO.changeOperationStatus(ids, status);
        } finally {
            operationDAO.close();
        }
    }

    public void deleteOperationByStatus(String status) {
        try {
            operationDAO.open();
            operationDAO.deleteOperationByStatus(status);
        } finally {
            operationDAO.close();
        }
    }

}
