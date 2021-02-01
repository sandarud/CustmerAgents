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
import android.content.Intent;
import android.os.Build;
import android.os.Environment;
import android.os.FileObserver;
import android.util.Log;

import com.google.gson.Gson;

import org.apache.commons.net.ftp.FTP;
import org.apache.commons.net.ftp.FTPClient;
import org.apache.commons.net.ftp.FTPFile;
import org.apache.commons.net.ftp.FTPReply;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import org.apache.commons.net.ftp.FTP;
import org.apache.commons.net.ftp.FTPClient;
import org.apache.commons.net.ftp.FTPFile;
import org.apache.commons.net.ftp.FTPReply;
import org.java_websocket.drafts.Draft_6455;
import org.java_websocket.enums.ReadyState;
import org.json.JSONException;
import org.json.JSONObject;
import org.wso2.iot.agent.AndroidAgentException;
import org.wso2.iot.agent.api.RuntimeInfo;
import org.wso2.iot.agent.beans.Message;
import org.wso2.iot.agent.beans.Notification;
import org.wso2.iot.agent.beans.Operation;
import org.wso2.iot.agent.file.browser.FileBrowserUtils;
import org.wso2.iot.agent.file.browser.FileListItem;
import org.wso2.iot.agent.services.NotificationService;
import org.wso2.iot.agent.file.browser.RecursiveFileObserver;
import org.wso2.iot.agent.file.browser.FileBrowserUtils;
import org.wso2.iot.agent.file.browser.FileListItem;
import org.wso2.iot.agent.file.browser.RecursiveFileObserver;
import org.wso2.iot.agent.services.operation.OperationManager;
import org.wso2.iot.agent.services.operation.OperationManagerFactory;
import org.wso2.iot.agent.services.screenshare.ScreenSharingService;
import org.wso2.iot.agent.transport.exception.TransportHandlerException;
import org.wso2.iot.agent.utils.CommonUtils;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;

import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.lang.reflect.Type;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.ArrayList;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Map;

/**
 * Class for handling web socket sessions
 */
public class WebSocketSessionHandler {

    private static final String TAG = WebSocketSessionHandler.class.getSimpleName();

    private static volatile WebSocketSessionHandler wsInstance;
    private final Context context;
    private int operationId;
    private AndroidWebSocketClient androidWebSocketClient;
    private static final Object instance_lock = new Object();
    private final OperationManager operationManager;
    private final Object writeLockObject = new Object();
    private RecursiveFileObserver recursiveFileObserver;
    private boolean isDeleted=false;
    private boolean isFileObserverTrigerred=false;
    FTPClient ftpClient;
    private RecursiveFileObserver recursiveFileObserver;
    private final NotificationService notificationService;
    private boolean isDeleted=false;
    private boolean isFileObserverTrigerred=false;
    FTPClient ftpClient;

    /**
     * Default constructor for the WebSocketSessionHandler.
     */
    private WebSocketSessionHandler(Context context) {
        this.context = context;
        OperationManagerFactory operationManagerFactory = new OperationManagerFactory(context);
        operationManager = operationManagerFactory.getOperationManager();
        notificationService = NotificationService.getInstance(context);
    }

    /**
     * return a singleton Instance
     *
     * @param context is the android context object.
     * @return WebSocketSessionHandler.
     */
    public static WebSocketSessionHandler getInstance(Context context) {
        if (wsInstance == null) {
            synchronized (instance_lock) {
                if (wsInstance == null) {
                    wsInstance = new WebSocketSessionHandler(context);
                }
            }
        }
        return wsInstance;
    }

    /**
     * Create new web socket session
     *
     * @param serverURL   Server URL
     * @param operationId operation id for initialized session
     * @throws TransportHandlerException throws when error occur with web socket session
     */
    public void initializeSession(String serverURL, int operationId, String uuidToValidateDevice)
            throws TransportHandlerException {
        Preference.putInt(context,Constants.PreferenceFlag.CHAT_OPERATION_ID,operationId);
        Preference.putBoolean(context,Constants.PreferenceFlag.CHAT_SESSION_INITIATED,true);
        setChatMessageToPref("Admin has initiated a chat session. Say Hi...");
        if (this.operationId == operationId) {
            Log.w(TAG, "operation id : " + operationId + " is already connected");
            return;
        }
        if (serverURL.contains("localhost")) {
            serverURL = serverURL.replace("localhost", Preference.getString(context, Constants.PreferenceFlag.IP));
        }
        this.operationId = operationId;
        if (androidWebSocketClient != null && androidWebSocketClient.getConnection() != null) {
            if (androidWebSocketClient.getConnection().getReadyState() == ReadyState.NOT_YET_CONNECTED
                    || androidWebSocketClient.getConnection().isOpen()) {
                androidWebSocketClient.close();
            }
        }
        URI uri;
        String remoteEndpoint = serverURL + Constants.REMOTE_SESSION_DEVICE_ENDPOINT_CONTEXT + "/" +
                CommonUtils.getDeviceId(context) + "/" + operationId + "?websocketToken=" + uuidToValidateDevice;
        try {
            uri = new URI(remoteEndpoint);
            Log.i(TAG, "web socket session connected for operation id:" + operationId);
        } catch (URISyntaxException e) {
            throw new TransportHandlerException("Invalid Url : " + remoteEndpoint, e);
        }
        androidWebSocketClient = new AndroidWebSocketClient(context, uri, new Draft_6455(), operationId);
        try {
            androidWebSocketClient.connectBlocking();
        } catch (InterruptedException e) {
            Log.e(TAG, "Web socket connection failed");
        }
    }

    /*
     * Use to handle web socket message
     */
    void handleSessionMessage(String message) throws TransportHandlerException {
        Operation operation = new Operation();
        try {
            JSONObject request = new JSONObject(message);
            Object operationCode = request.get("code");
            if (operationCode != null) {
                operation.setCode(operationCode.toString());
                if (request.has("payload")) {
                    operation.setPayLoad(request.get("payload").toString());
                }
                operation.setId(this.operationId);
                switch (operation.getCode()) {
                    case Constants.Operation.REMOTE_INPUT:
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                            operationManager.processInputInject(operation);
                        }
                        break;
                    case Constants.Operation.REMOTE_SHELL:
                        operationManager.processRemoteShell(operation);
                        break;
                    case Constants.Operation.REMOTE_LOGCAT:
                        Log.i("logcat","success");
                        RuntimeInfo info = new RuntimeInfo(context);
                        try {
                            operation.setOperationResponse(OperationManager.getOperationResponseFromLogcat(context,
                                    info.getLogCat(Constants.LogPublisher.LOG_LEVEL)));
                            operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
                        } catch (IOException e) {
                            operation.setOperationResponse("Unable to get logs. " + e.getMessage());
                            operation.setStatus(Constants.OPERATION_VALUE_ERROR);
                        }
                        WebSocketSessionHandler.getInstance(context).sendMessage(operation);
                        break;
                    case Constants.Operation.REMOTE_SCREEN:
                        Log.d("screenShare","started");
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                            operationManager.screenCapture(operation);
                        } else {
                            operation.setOperationResponse("Screen sharing not supported on API " + Build.VERSION.SDK_INT);
                            operation.setStatus(Constants.OPERATION_VALUE_ERROR);
                            WebSocketSessionHandler.getInstance(context).sendMessage(operation);
                        }
                        break;
                    case Constants.Operation.FILE_SYSTEM_SERVICE:
                        File root = new File(Environment.getExternalStorageDirectory().getAbsolutePath());
                        recursiveFileObserver = new RecursiveFileObserver(root.getPath()) {
                            @Override
                            public void onEvent(int event, String path) {
                                super.onEvent(event, path);
                                if (path != null) {
                                    if (event == FileObserver.CREATE || event == FileObserver.DELETE || event == FileObserver.MODIFY ||
                                            event == FileObserver.MOVED_TO || event == FileObserver.MOVE_SELF || event == FileObserver.MOVED_FROM ||
                                            event == FileObserver.DELETE_SELF){
                                        operation.setOperationResponse(operationManager.getFileSystem());
                                        operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
                                        try {
                                            WebSocketSessionHandler.getInstance(context).sendMessage(operation);
                                        } catch (TransportHandlerException e) {
                                            e.printStackTrace();
                                        }
                                    }
                                }
                            }
                        };
                        recursiveFileObserver.startWatching();
                        operation.setOperationResponse(operationManager.getFileSystem());
                        operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
                        WebSocketSessionHandler.getInstance(context).sendMessage(operation);
                        break;
                    case Constants.Operation.DELETE_FILE:
                        String path=operation.getPayLoad().toString();
                        File fdelete = new File(path);
                        if (fdelete.exists()) {
                            if (fdelete.delete()) {
                                operation.setOperationResponse("File Deleted Successfully");
                                operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
                            }else{
                                operation.setOperationResponse("File Cannot be deleted");
                                operation.setStatus(Constants.OPERATION_VALUE_ERROR);
                            }
                        }
                        WebSocketSessionHandler.getInstance(context).sendMessage(operation);
                        break;
                    case Constants.Operation.RENAME_FILE:
                        JSONObject payload = new JSONObject((String) operation.getPayLoad());
                        String rename= (String) payload.get("rename");
                        String pathRename=(String) payload.get("filePath");
                        String[] pathSplit=pathRename.split("/");
                        String absPath ="";
                        for(int i=0;i<pathSplit.length-1;i++){
                            absPath+=pathSplit[i]+"/";
                        }
                        File from = new File(pathRename);
                        File to = new File(absPath,rename);
                        boolean renamed = from.renameTo(to);
                        if (renamed) {
                            operation.setOperationResponse("File Renamed Successfully");
                            operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
                        }else {
                            operation.setOperationResponse("This file Cannot Be Renamed ");
                            operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
                        }
                        WebSocketSessionHandler.getInstance(context).sendMessage(operation);
                        break;
                    case Constants.Operation.CONNECT_FTP_SERVER:
                        ArrayList<FileListItem> serverFiles=new ArrayList<>();
                        JSONObject serverPayload = new JSONObject((String) operation.getPayLoad());
                        String serverUrl=(String) serverPayload.get("serverurl");
                        String userName=(String) serverPayload.get("username");
                        String password=(String) serverPayload.get("password");
                        ftpClient = new FTPClient();
                        int reply;
                        try {
                            ftpClient.connect(serverUrl);
                            ftpClient.enterLocalPassiveMode();
                            System.out.println("Connected to " + serverUrl + ".");
                            ftpClient.login(userName, password);
                            serverFiles=operationManager.getServerFiles(ftpClient,"");
                            String json = new Gson().toJson(serverFiles);
                            operation.setOperationResponse(json);
                            operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
                        } catch (IOException e) {
                            operation.setOperationResponse("Cannot connect to the server");
                            operation.setStatus(Constants.OPERATION_VALUE_ERROR);
                            e.printStackTrace();
                        }

                        System.out.print(ftpClient.getReplyString());

                        // After connection attempt, you should check the reply code to verify
                        // success.
                        reply = ftpClient.getReplyCode();
                        if (!FTPReply.isPositiveCompletion(reply)) {
                            try {
                                ftpClient.disconnect();
                            } catch (IOException e) {
                                e.printStackTrace();
                            }
                            operation.setOperationResponse("FTP server refused connection");
                            operation.setStatus(Constants.OPERATION_VALUE_ERROR);
                            Log.i("Ftp Connection Error", "FTP server refused connection.");
                        }
                        WebSocketSessionHandler.getInstance(context).sendMessage(operation);
                        break;
                    case Constants.Operation.DOWNLOAD_SERVICE:
                        JSONObject downloadPayload = new JSONObject((String) operation.getPayLoad());
                        String localFilePath=(String) downloadPayload.get("localFile");
                        String remoteFilePath=(String) downloadPayload.get("serverFile");
                        String[] remoteFileDirectory=remoteFilePath.split("/");
                        String directory ="";
                        for(int i=0;i<remoteFileDirectory.length-1;i++){
                            directory+=remoteFileDirectory[i]+"/";
                        }
                        String fileName=remoteFileDirectory[remoteFileDirectory.length-1];
                        FileOutputStream fileOutputStream = new FileOutputStream(localFilePath + File.separator + fileName);
                        OutputStream outputStream=new BufferedOutputStream(fileOutputStream);
                        ftpClient.changeWorkingDirectory(directory);
                        try{
                            if (ftpClient.retrieveFile(fileName, outputStream)) {
                                operation.setOperationResponse("File Transfer Completed");
                                operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
                            } else {
                                operation.setOperationResponse("File Transfer Not Completed");
                                operation.setStatus(Constants.OPERATION_VALUE_ERROR);
                            }
                        }catch(Exception e){
                            Log.i("File Transfer Error",e.getMessage());
                        }
                        WebSocketSessionHandler.getInstance(context).sendMessage(operation);
                        break;
                    case Constants.Operation.UPLOAD_SERVICE:
                        JSONObject uploadPayload = new JSONObject((String) operation.getPayLoad());
                        String localFile= (String) uploadPayload.get("localFile");
                        String serverFile=(String) uploadPayload.get("serverFile");
                        Log.i("local",localFile);
                        Log.i("server",serverFile);
                        try{
                          File file=new File(localFile);
                          ftpClient.setFileType(FTP.BINARY_FILE_TYPE);
                          Log.i("file",file.getName());
                          InputStream inputStream=new FileInputStream(localFile);
                          ftpClient.changeWorkingDirectory(serverFile);
                          if (ftpClient.storeFile(file.getName(), inputStream)){
                                inputStream.close();
                                operation.setOperationResponse("File uploaded from the device completed");
                                operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
                            } else {
                              operation.setOperationResponse("File uploaded from the device not completed");
                              operation.setStatus(Constants.OPERATION_VALUE_ERROR);
                          }
                        }catch (Exception e){
                              Log.i("File Transfer Error",e.getMessage());
                        }
                        WebSocketSessionHandler.getInstance(context).sendMessage(operation);
                        break;
                    case Constants.Operation.CHAT:
                        notificationService.addNotification(operation.getId(), "New Message From Admin", operation.getPayLoad().toString(), Notification.Status.RECEIVED);
                        notificationService.showNotification(operation.getId(), "New Message From Admin", operation.getPayLoad().toString());
                        setChatMessageToPref(operation.getPayLoad().toString());
                        break;
                    case Constants.Operation.FILE_SYSTEM_SERVICE:
                        File root = new File(Environment.getExternalStorageDirectory().getAbsolutePath());
                        recursiveFileObserver = new RecursiveFileObserver(root.getPath()) {
                            @Override
                            public void onEvent(int event, String path) {
                                super.onEvent(event, path);
                                if (path != null) {
                                    if (event == FileObserver.CREATE || event == FileObserver.DELETE || event == FileObserver.MODIFY ||
                                            event == FileObserver.MOVED_TO || event == FileObserver.MOVE_SELF || event == FileObserver.MOVED_FROM ||
                                            event == FileObserver.DELETE_SELF){
                                        operation.setOperationResponse(operationManager.getFileSystem());
                                        operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
                                        try {
                                            WebSocketSessionHandler.getInstance(context).sendMessage(operation);
                                        } catch (TransportHandlerException e) {
                                            e.printStackTrace();
                                        }
                                    }
                                }
                            }
                        };
                        recursiveFileObserver.startWatching();
                        operation.setOperationResponse(operationManager.getFileSystem());
                        operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
                        WebSocketSessionHandler.getInstance(context).sendMessage(operation);
                        break;
                    case Constants.Operation.DELETE_FILE:
                        String path=operation.getPayLoad().toString();
                        File fdelete = new File(path);
                        if (fdelete.exists()) {
                            if (fdelete.delete()) {
                                operation.setOperationResponse("File Deleted Successfully");
                                operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
                            }else{
                                operation.setOperationResponse("File Cannot be deleted");
                                operation.setStatus(Constants.OPERATION_VALUE_ERROR);
                            }
                        }
                        WebSocketSessionHandler.getInstance(context).sendMessage(operation);
                        break;
                    case Constants.Operation.RENAME_FILE:
                        JSONObject payload = new JSONObject((String) operation.getPayLoad());
                        String rename= (String) payload.get("rename");
                        String pathRename=(String) payload.get("filePath");
                        String[] pathSplit=pathRename.split("/");
                        String absPath ="";
                        for(int i=0;i<pathSplit.length-1;i++){
                            absPath+=pathSplit[i]+"/";
                        }
                        File from = new File(pathRename);
                        File to = new File(absPath,rename);
                        boolean renamed = from.renameTo(to);
                        if (renamed) {
                            operation.setOperationResponse("File Renamed Successfully");
                            operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
                        }else {
                            operation.setOperationResponse("This file Cannot Be Renamed ");
                            operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
                        }
                        WebSocketSessionHandler.getInstance(context).sendMessage(operation);
                        break;
                    case Constants.Operation.CONNECT_FTP_SERVER:
                        ArrayList<FileListItem> serverFiles=new ArrayList<>();
                        JSONObject serverPayload = new JSONObject((String) operation.getPayLoad());
                        String serverUrl=(String) serverPayload.get("serverurl");
                        String userName=(String) serverPayload.get("username");
                        String password=(String) serverPayload.get("password");
                        ftpClient = new FTPClient();
                        int reply;
                        try {
                            ftpClient.connect(serverUrl);
                            ftpClient.enterLocalPassiveMode();
                            System.out.println("Connected to " + serverUrl + ".");
                            ftpClient.login(userName, password);
                            serverFiles=operationManager.getServerFiles(ftpClient,"");
                            String json = new Gson().toJson(serverFiles);
                            operation.setOperationResponse(json);
                            operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
                        } catch (IOException e) {
                            operation.setOperationResponse("Cannot connect to the server");
                            operation.setStatus(Constants.OPERATION_VALUE_ERROR);
                            e.printStackTrace();
                        }

                        System.out.print(ftpClient.getReplyString());

                        // After connection attempt, you should check the reply code to verify
                        // success.
                        reply = ftpClient.getReplyCode();
                        if (!FTPReply.isPositiveCompletion(reply)) {
                            try {
                                ftpClient.disconnect();
                            } catch (IOException e) {
                                e.printStackTrace();
                            }
                            operation.setOperationResponse("FTP server refused connection");
                            operation.setStatus(Constants.OPERATION_VALUE_ERROR);
                            Log.i("Ftp Connection Error", "FTP server refused connection.");
                        }
                        WebSocketSessionHandler.getInstance(context).sendMessage(operation);
                        break;
                    case Constants.Operation.DOWNLOAD_SERVICE:
                        JSONObject downloadPayload = new JSONObject((String) operation.getPayLoad());
                        String localFilePath=(String) downloadPayload.get("localFile");
                        String remoteFilePath=(String) downloadPayload.get("serverFile");
                        String[] remoteFileDirectory=remoteFilePath.split("/");
                        String directory ="";
                        for(int i=0;i<remoteFileDirectory.length-1;i++){
                            directory+=remoteFileDirectory[i]+"/";
                        }
                        String fileName=remoteFileDirectory[remoteFileDirectory.length-1];
                        FileOutputStream fileOutputStream = new FileOutputStream(localFilePath + File.separator + fileName);
                        OutputStream outputStream=new BufferedOutputStream(fileOutputStream);
                        ftpClient.changeWorkingDirectory(directory);
                        try{
                            if (ftpClient.retrieveFile(fileName, outputStream)) {
                                operation.setOperationResponse("File Transfer Completed");
                                operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
                            } else {
                                operation.setOperationResponse("File Transfer Not Completed");
                                operation.setStatus(Constants.OPERATION_VALUE_ERROR);
                            }
                        }catch(Exception e){
                            Log.i("File Transfer Error",e.getMessage());
                        }
                        WebSocketSessionHandler.getInstance(context).sendMessage(operation);
                        break;
                    case Constants.Operation.UPLOAD_SERVICE:
                        JSONObject uploadPayload = new JSONObject((String) operation.getPayLoad());
                        String localFile= (String) uploadPayload.get("localFile");
                        String serverFile=(String) uploadPayload.get("serverFile");
                        Log.i("local",localFile);
                        Log.i("server",serverFile);
                        try{
                          File file=new File(localFile);
                          ftpClient.setFileType(FTP.BINARY_FILE_TYPE);
                          Log.i("file",file.getName());
                          InputStream inputStream=new FileInputStream(localFile);
                          ftpClient.changeWorkingDirectory(serverFile);
                          if (ftpClient.storeFile(file.getName(), inputStream)){
                                inputStream.close();
                                operation.setOperationResponse("File uploaded from the device completed");
                                operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
                            } else {
                              operation.setOperationResponse("File uploaded from the device not completed");
                              operation.setStatus(Constants.OPERATION_VALUE_ERROR);
                          }
                        }catch (Exception e){
                              Log.i("File Transfer Error",e.getMessage());
                        }
                        WebSocketSessionHandler.getInstance(context).sendMessage(operation);
                        break;
                    default:
                        operation.setOperationResponse("operation code is not supported");
                        WebSocketSessionHandler.getInstance(context).sendMessage(operation);
                        break;
                }
            } else {
                throw new TransportHandlerException("WebSocket message is missing operation code");
            }
        } catch (JSONException | IOException e) {
            Log.e(TAG, e.getMessage());
            operation.setOperationResponse("Message payload cannot be parsed");
            WebSocketSessionHandler.getInstance(context).sendMessage(operation);
        }
    }

    /**
     * Close the web socket session
     */
    void endSession() {
        context.stopService(new Intent(context, ScreenSharingService.class));
        if (androidWebSocketClient != null && androidWebSocketClient.getConnection() != null &&
                androidWebSocketClient.getConnection().isOpen()) {
            androidWebSocketClient.close();
            recursiveFileObserver.stopWatching();
        }
        context.stopService(new Intent(context, ScreenSharingService.class));

        setChatMessageToPref("Chat session has ended..");
        Preference.removePreference(context, Constants.PreferenceFlag.CHAT_OPERATION_ID);
        Preference.putBoolean(context,Constants.PreferenceFlag.CHAT_SESSION_INITIATED,false);
    }

    private void setChatMessageToPref(String message){
        SimpleDateFormat simpleDateFormat = new SimpleDateFormat("ddMMyyyyhhmmss", Locale.getDefault());
        String time = simpleDateFormat.format(new Date());

        List<Message> messageList = new ArrayList<>();
        if(Preference.getString(context,Constants.PreferenceFlag.CHAT_LIST)!= null) {
            Gson gson = new Gson();
            Type type = new TypeToken<List<Message>>(){}.getType();
            messageList = gson.fromJson(Preference.getString(context,Constants.PreferenceFlag.CHAT_LIST),type);
        }

        messageList.add(new Message(time,message,Constants.ADMIN));

        Gson gson = new Gson();
        String json = gson.toJson(messageList);
        Preference.putString(context,Constants.PreferenceFlag.CHAT_LIST,json);
    }

    /**
     * Send byte message to remote client using web socket session
     *
     * @param message Byte message
     */
    public void sendMessage(byte[] message) {
        if (message != null && androidWebSocketClient != null && androidWebSocketClient.getConnection().isOpen()) {
            synchronized (writeLockObject) {
                androidWebSocketClient.send(message);
            }
        } else if (message == null) {
            Log.w(TAG, "Message cannot be null for operation id " + operationId);
        } else {
            Log.w(TAG, "android web service client already closed for operation id " + operationId);
        }
    }

    /**
     * Send message to remote client using web socket session
     *
     * @param operation Operation info for given message
     */
    public void sendMessage(Operation operation) throws TransportHandlerException {
        try {
            if (operation != null && operation.getId() == operationId) {
                JSONObject payload = new JSONObject();
                payload.put("id", operation.getId());
                payload.put("code", operation.getCode());
                payload.put("operationResponse", operation.getOperationResponse());
                payload.put("status", operation.getStatus());
                if (androidWebSocketClient != null && androidWebSocketClient.getConnection().isOpen()) {
                    synchronized (writeLockObject) {
                        androidWebSocketClient.send(payload.toString());
                    }
                }
            } else if (operation == null) {
                throw new TransportHandlerException("Operation cannot be null");
            } else {
                throw new TransportHandlerException("client session related to operation id is already closed");
            }
        } catch (JSONException e) {
            throw new TransportHandlerException("Message send failed due to JSON error ", e);
        }
    }

    /**
     * Gets operation id for currently connected session
     *
     * @return operation id
     */
    int getOperationId() {
        return operationId;
    }

}
