package org.wso2.iot.agent.activities;

import androidx.appcompat.app.AppCompatActivity;

import android.content.Intent;
import android.os.Bundle;

import org.wso2.iot.agent.R;
import org.wso2.iot.agent.services.AgentForegroundService;
import org.wso2.iot.agent.utils.Constants;

public class FirewallStatusActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_firewall_status);

        Intent x = this
                .getPackageManager().getLaunchIntentForPackage(Constants.FIREWALL.FIREWALL_PACKAGE);
        startActivity(x);
        finish();
    }
}