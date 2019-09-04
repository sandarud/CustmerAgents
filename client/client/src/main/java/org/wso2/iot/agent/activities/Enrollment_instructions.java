package org.wso2.iot.agent.activities;

import androidx.appcompat.app.AppCompatActivity;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;

import org.wso2.iot.agent.R;
import org.wso2.iot.agent.api.DeviceState;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;
import org.wso2.iot.agent.utils.Response;

public class Enrollment_instructions extends AppCompatActivity {
    private static Class<?> instantiatedActivityClass = null;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_enrollment_instructions);
        viewInstructions();
        Button qrButton = findViewById(R.id.qr_enrollment);
        Button byodButton = findViewById(R.id.byod_enrollment);
        Button copeButton = findViewById(R.id.cope_enrollment);

        qrButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent qrIntent = new Intent(getApplicationContext(),QrScanActivity.class);
                startActivity(qrIntent);
            }
        });
        byodButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Preference.putString(getApplicationContext(), Constants.PreferenceFlag.SHARED_DEFAULT_OWNERSHIP,
                             Constants.OWNERSHIP_BYOD);
                startActivity();
            }
        });
        copeButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Preference.putString(getApplicationContext(), Constants.PreferenceFlag.SHARED_DEFAULT_OWNERSHIP,
                             Constants.OWNERSHIP_COPE);
                startActivity();
            }
        });
    }

    private void startActivity() {
        //noinspection ConstantConditions
        if (Constants.OWNERSHIP_COPE.equals(Preference.getString(this,Constants.PreferenceFlag.SHARED_DEFAULT_OWNERSHIP))) {
            instantiatedActivityClass = ServerConfigsActivity.class;
        } else if (Preference.getBoolean(this, Constants.PreferenceFlag.REGISTERED)) {
            instantiatedActivityClass = AlreadyRegisteredActivity.class;
        } else if (Preference.hasPreferenceKey(this, Constants.TOKEN_EXPIRED) ) {
            instantiatedActivityClass = AuthenticationActivity.class;
        } else if (hasWorkProfileCapability()) {
            instantiatedActivityClass = WorkProfileSelectionActivity.class;
        } else {
            instantiatedActivityClass = ServerConfigsActivity.class;
        }
        Intent intent = new Intent(getApplicationContext(), instantiatedActivityClass);
        intent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
        startActivity(intent);
        finish();
    }
    private boolean hasWorkProfileCapability() {
        DeviceState state = new DeviceState(this);
        Response androidForWorkCompatibility = state.evaluateAndroidForWorkCompatibility();
        return androidForWorkCompatibility.getCode();
    }

    public void viewInstructions() {
        Bundle extras = getIntent().getExtras();
        LinearLayout qrLayout = findViewById(R.id.qr_instructions);
        LinearLayout manualLayout = findViewById(R.id.manual_instructions);
        manualLayout.setVisibility(View.GONE);
        qrLayout.setVisibility(View.GONE);

        if (extras != null) {
            if (extras.getString(Constants.ENROLLMENT_TYPE).equals("QR")){
                qrLayout.setVisibility(View.VISIBLE);
            }else {
                manualLayout.setVisibility(View.VISIBLE);
            }
        }
    }
}
