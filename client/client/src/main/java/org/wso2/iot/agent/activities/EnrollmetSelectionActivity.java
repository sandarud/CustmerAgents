package org.wso2.iot.agent.activities;

import androidx.appcompat.app.AppCompatActivity;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;

import org.wso2.iot.agent.R;
import org.wso2.iot.agent.utils.Constants;

public class EnrollmetSelectionActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_enrollmet_selection);

        Button qr_button = findViewById(R.id.qr_enroll);
        qr_button.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent qrIntent = new Intent(getApplicationContext(),Enrollment_instructions.class);
                qrIntent.putExtra(Constants.ENROLLMENT_TYPE,"QR");
                startActivity(qrIntent);
            }
        });
        Button manual_enroll = findViewById(R.id.enroll_manual);
        manual_enroll.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent manualIntent = new Intent(getApplicationContext(),Enrollment_instructions.class);
                manualIntent.putExtra(Constants.ENROLLMENT_TYPE,"manual");
                startActivity(manualIntent);
            }
        });
    }
}
