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
package org.wso2.iot.agent.activities;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.util.Log;
import android.widget.Button;
import android.widget.EditText;

import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import org.apache.commons.lang3.StringUtils;
import org.wso2.iot.agent.AgentLogSender;
import org.wso2.iot.agent.R;
import org.wso2.iot.agent.adapters.ChatMessageListAdapter;
import org.wso2.iot.agent.beans.Message;
import org.wso2.iot.agent.beans.Operation;
import org.wso2.iot.agent.proxy.interfaces.APIResultCallBack;
import org.wso2.iot.agent.transport.exception.TransportHandlerException;
import org.wso2.iot.agent.transport.websocket.WebSocketSessionHandler;
import org.wso2.iot.agent.utils.CommonDialogUtils;
import org.wso2.iot.agent.utils.CommonUtils;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;

import java.lang.reflect.Type;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Activity which allows user to chat with admin
 */
public class ChatActivity extends Activity
        implements SharedPreferences.OnSharedPreferenceChangeListener, APIResultCallBack {

    private static final String TAG = ChatActivity.class.getSimpleName();

    private RecyclerView mMessageRecycler;
    private ChatMessageListAdapter mMessageAdapter;
    Button sendButton;
    EditText sendMessageBody;
    List<Message> messageList = new ArrayList<>();
    Gson gson = new Gson();
    Type type = new TypeToken<List<Message>>() {
    }.getType();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_chat);
        AgentLogSender.log(this, "on create");

        mMessageRecycler = findViewById(R.id.recyclerViewMessageList);

        // If a chat session is not initiated by admin, Show an alert dialog to request a chat session.
        if (!Preference.getBoolean(this, Constants.PreferenceFlag.CHAT_SESSION_INITIATED)) {
            Preference.removePreference(this, Constants.PreferenceFlag.CHAT_LIST);
            Preference.removePreference(this, Constants.PreferenceFlag.CHAT_OPERATION_ID);

            AlertDialog.Builder alertDialog = CommonDialogUtils.getAlertDialogWithTwoButtonAndTitle(
                    this,
                    getResources().getString(R.string.chat_initiate_dialogbox_title),
                    getResources().getString(R.string.chat_initiate_dialogbox_message),
                    getResources().getString(R.string.chat_initiate_positive_button),
                    getResources().getString(R.string.chat_initiate_negative_button),
                    alertDialogYesClickListner,
                    alertDialogNoClickListner);
            alertDialog.show();
        } else {
            messageList = gson.fromJson(Preference.getString(this, Constants.PreferenceFlag.CHAT_LIST), type);
            setRecyclerViewAdapter(messageList);
        }

        sendMessageBody = findViewById(R.id.edittext_chatbox);
        sendButton = findViewById(R.id.button_chatbox_send);

        sendButton.setOnClickListener(v -> {
            if (StringUtils.isNotBlank(sendMessageBody.getText().toString())) {
                addMessage(sendMessageBody.getText().toString(), Constants.USER);
                try {
                    Operation operation = new Operation();
                    operation.setId(Preference.getInt(this, Constants.PreferenceFlag.CHAT_OPERATION_ID));
                    operation.setCode(Constants.Operation.CHAT);
                    operation.setOperationResponse(sendMessageBody.getText().toString());
                    operation.setStatus(Constants.Operation.OPERATION_VALUE_COMPLETED);

                    // Messages from device end are send as operation responses through the websocket
                    WebSocketSessionHandler.getInstance(this).sendMessage(operation);
                } catch (TransportHandlerException e) {
                    Log.e(TAG, "Error occurred while sending web socket message :" + e);
                }
                sendMessageBody.setText("");
            }
        });

    }

    // If select Yes, Invoke request-chat API to send a chat request notification to server
    private final DialogInterface.OnClickListener alertDialogYesClickListner = (dialog, which) -> {
        addMessage(getResources().getString(R.string.user_initiated_chat_message), Constants.USER);
        Preference.putBoolean(this, Constants.PreferenceFlag.CHAT_SESSION_INITIATED, true);

        String url = CommonUtils
                .getServerURL(this) + Constants.DEVICE_ENDPOINT + CommonUtils.getDeviceId(this) +
                Constants.REMOTE_CHAT_REQUEST_ENDPOINT;

        CommonUtils.callSecuredAPI(this, url, org.wso2.iot.agent.proxy.utils.Constants.HTTP_METHODS.POST,
                "", ChatActivity.this, 200);

    };

    // If select No, Go back to already registered activity
    private final DialogInterface.OnClickListener alertDialogNoClickListner = (dialog, which) -> {
        Intent intent = new Intent(ChatActivity.this, AlreadyRegisteredActivity.class);
        startActivity(intent);
        finish();
    };

    // When a message receives from either admin or device end. This method is used to add that message to
    // shared preference as a stringyfied json and set the message list recycler view adapter to show the new message.
    public void addMessage(String message, String sender) {
        SimpleDateFormat s = new SimpleDateFormat("ddMMyyyyhhmm", Locale.getDefault());
        String time = s.format(new Date());
        Message messageToSend = new Message(
                time,
                message,
                sender
        );
        if (Preference.getString(this, Constants.PreferenceFlag.CHAT_LIST) != null) {
            messageList = gson.fromJson(Preference.getString(this, Constants.PreferenceFlag.CHAT_LIST), type);
        }
        messageList.add(messageToSend);
        setRecyclerViewAdapter(messageList);
        String json = gson.toJson(messageList);
        Preference.putString(this, Constants.PreferenceFlag.CHAT_LIST, json);
    }

    // This method is used to detect changes in shared preference.
    // Messages which are received from admin's end are persisted on the shared preference,
    // so listening to those changes is required to update the chat realtime
    @Override
    public void onSharedPreferenceChanged(SharedPreferences sharedPreferences, String key) {
        if (Constants.PreferenceFlag.CHAT_LIST.equals(key)) {
            messageList = gson.fromJson(Preference.getString(this, Constants.PreferenceFlag.CHAT_LIST), type);
            setRecyclerViewAdapter(messageList);
        }
    }

    private void setRecyclerViewAdapter(List<Message> messageList) {
        mMessageAdapter = new ChatMessageListAdapter(this, messageList);
        LinearLayoutManager linearLayoutManager = new LinearLayoutManager(this);
        mMessageRecycler.setLayoutManager(linearLayoutManager);
        mMessageRecycler.setAdapter(mMessageAdapter);
        mMessageRecycler.post(() -> {
            // Scroll recyclerview
            mMessageRecycler.scrollToPosition(mMessageAdapter.getItemCount() - 1);
        });
    }

    @Override
    protected void onStart() {
        super.onStart();
        Preference.registerPreference(this, this);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        Preference.unRegisterPreference(this, this);
    }

    @Override
    public void onReceiveAPIResult(Map<String, String> result, int requestCode) {
        Log.i(TAG, "Chat request has send to the server, wating for admin to initiate a chat session..");
    }
}
