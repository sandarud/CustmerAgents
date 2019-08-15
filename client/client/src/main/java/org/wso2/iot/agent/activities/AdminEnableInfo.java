package org.wso2.iot.agent.activities;

import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.nfc.Tag;
import android.os.Build;
import android.os.Handler;
import android.service.trust.TrustAgentService;
import android.util.Log;
import android.util.TimedRemoteCaller;
import android.view.View;
import android.widget.Button;
import android.widget.Toast;
import androidx.annotation.RequiresApi;
import androidx.appcompat.app.AppCompatActivity;
import android.os.Bundle;
import com.android.internal.telephony.SmsHeader;
import org.wso2.iot.agent.BuildConfig;
import org.wso2.iot.agent.R;
import org.wso2.iot.agent.services.AgentDeviceAdminReceiver;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;

import java.util.Timer;
import java.util.TimerTask;

public class AdminEnableInfo extends AppCompatActivity {
    private static final String DISALLOW_SAFE_BOOT = "no_safe_boot";
    private static final String TAG = AdminEnableInfo.class.getSimpleName();
    private Handler handler = new Handler();
    private DevicePolicyManager devicePolicyManager;
    private ComponentName cdmDeviceAdmin;
    private Timer timer = null;
    // this will run when timer elapses
    final TimerTask ownerCheckTimer = new TimerTask() {
        @Override
        public void run() {
            // post a runnable to the handler
            handler.post(new Runnable() {
                @Override
                public void run() {
                    timer = null;
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.JELLY_BEAN_MR2) {
                        if (devicePolicyManager.isDeviceOwnerApp(cdmDeviceAdmin.getPackageName())) {
                            enableActivity();
                            Intent intent = new Intent();
                            intent.putExtra(Constants.IS_DEVICE_OWNER_ENABLED, true);
                            setResult(RESULT_OK, intent);
                            finish();
                        }
                    }
                }
            });
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_admin_enable_info);
        devicePolicyManager =
                (DevicePolicyManager) this.getSystemService(Context.DEVICE_POLICY_SERVICE);
        cdmDeviceAdmin = AgentDeviceAdminReceiver.getComponentName(this);

        timer = new Timer();
        timer.schedule(ownerCheckTimer, 0, 1000);

    }

    public void enableActivity() {

        if (Preference.getString(this, Constants.PreferenceFlag.SHARED_DEFAULT_OWNERSHIP).equals(Constants.OWNERSHIP_COSU)) {

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                // Setting Agent App to Lock Task mode
                devicePolicyManager.setLockTaskPackages(cdmDeviceAdmin, new String[]{Constants.AGENT_PACKAGE});

                // Disallowing Safe Boot
                setUserRestriction(devicePolicyManager, cdmDeviceAdmin, DISALLOW_SAFE_BOOT, true);
            }
            //Setting permissions
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                for (String permission : Constants.ANDROID_COSU_PERMISSIONS) {
                    devicePolicyManager.setPermissionGrantState(cdmDeviceAdmin,
                                                                Constants.AGENT_PACKAGE, permission,
                                                                DevicePolicyManager.PERMISSION_GRANT_STATE_GRANTED);
                }
            }
        }
    }

    @RequiresApi(api = Build.VERSION_CODES.LOLLIPOP)
    private void setUserRestriction(DevicePolicyManager devicePolicyManager,
                                    ComponentName adminComponentName, String restriction, boolean disallow) {
        if (disallow) {
            devicePolicyManager.addUserRestriction(adminComponentName, restriction);
        } else {
            devicePolicyManager.clearUserRestriction(adminComponentName, restriction);
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (timer != null) {
            timer.cancel();
        }
    }
}
