package org.wso2.iot.agent.activities;

import androidx.appcompat.app.AppCompatActivity;

import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;

import org.wso2.iot.agent.AgentLogSender;
import org.wso2.iot.agent.R;
import org.wso2.iot.agent.services.NotificationService;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;

public class Dialog extends AppCompatActivity {

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_dialog);
        AgentLogSender.log(this, "on create");
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            startLockTask();
        }
        Intent intent = getIntent();
        final int id = intent.getIntExtra(Constants.PreferenceCOSUProfile.NOTIFICATION_ID, 0);
        String title = intent.getStringExtra(Constants.PreferenceCOSUProfile.NOTIFICATION_TITLE);
        String message = intent.getStringExtra(Constants.PreferenceCOSUProfile.NOTIFICATION_MESSAGE);

        TextView text_title = findViewById(R.id.dialogTitle);
        TextView text_message = findViewById(R.id.dialogContent);
        text_title.setText(title);
        text_message.setText(message);

        Button mButton = findViewById(R.id.buttonAccept);
        mButton.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View view) {
                if (id > -1) {
                    NotificationService.getInstance(Dialog.this).updateNotification(id);
                    finish();
                }
            }
        });

    }

    @Override public void onBackPressed() {
        super.onBackPressed();
        this.finish();
    }
}
