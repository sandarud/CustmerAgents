package org.wso2.iot.agent.activities;

import androidx.appcompat.app.AppCompatActivity;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;

import org.wso2.iot.agent.R;
import org.wso2.iot.agent.utils.Constants;

public class EnrollmentSelectionActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_enrollmet_selection);

        Button qrButton = findViewById(R.id.qr_enroll);
        qrButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent qrIntent = new Intent(getApplicationContext(),Enrollment_instructions.class);
                qrIntent.putExtra(Constants.IS_ENROLLMENT_TYPE_QR,true);
                startActivity(qrIntent);
            }
        });
        final Button manualEnroll = findViewById(R.id.enroll_manual);
        manualEnroll.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent manualIntent = new Intent(getApplicationContext(),Enrollment_instructions.class);
                manualIntent.putExtra(Constants.IS_ENROLLMENT_TYPE_QR,false);
                startActivity(manualIntent);
            }
        });
    }
}
