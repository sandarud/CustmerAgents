package org.wso2.iot.agent.activities;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.app.ProgressDialog;
import android.app.admin.DevicePolicyManager;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.ServiceConnection;
import android.os.Build;
import android.os.Bundle;
import android.os.IBinder;
import android.os.PersistableBundle;
import android.os.RemoteException;
import android.util.Log;
import android.view.KeyEvent;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.webkit.WebView;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.TabHost;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.Nullable;
import androidx.annotation.RequiresApi;
import androidx.appcompat.app.AppCompatActivity;
import com.google.zxing.integration.android.IntentIntegrator;
import com.google.zxing.integration.android.IntentResult;
import io.entgra.iot.agent.api.IEnrollmentService;
import io.entgra.iot.agent.api.ILicenseCallback;
import io.entgra.iot.agent.api.IResultCallback;
import io.entgra.iot.agent.sample.SampleBackgroundEnrollment;
import org.json.JSONException;
import org.json.JSONObject;
import org.wso2.iot.agent.R;
import org.wso2.iot.agent.WorkProfileManager;
import org.wso2.iot.agent.api.DeviceState;
import org.wso2.iot.agent.services.AgentDeviceAdminReceiver;
import org.wso2.iot.agent.services.AgentForegroundService;
import org.wso2.iot.agent.services.EnrollmentService;
import org.wso2.iot.agent.utils.CommonDialogUtils;
import org.wso2.iot.agent.utils.CommonUtils;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;
import org.wso2.iot.agent.utils.Response;

import java.util.Timer;

public class QrScanActivity extends AppCompatActivity {

    static final int ACTIVATION_REQUEST = 47; //Request ID for Device Administrator
    private static final String TAG = QrScanActivity.class.getSimpleName();
    private static final String DISALLOW_SAFE_BOOT = "no_safe_boot";
    private static Class<?> instantiatedActivityClass = null;
    private final BroadcastReceiver syncReciver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {

        }
    };
    String content;
    Context context;
    private String token;
    private String serverIp;
    private String enrollmentType;
    private boolean mServiceBound = false;
    private IEnrollmentService enrollmentService;
    private boolean isEnrolled = false;
    private final ServiceConnection mServiceConnection = new ServiceConnection() {

        @Override
        public void onServiceDisconnected(ComponentName name) {
            mServiceBound = false;
            Log.i(TAG, "Service disconnected");
        }

        @Override
        public void onServiceConnected(ComponentName name, IBinder service) {
            Log.i(TAG, "Service connected");
            mServiceBound = true;
            enrollmentService = IEnrollmentService.Stub.asInterface(service);

            try {
                enrollmentService.enrollmentStatus(new IResultCallback.Stub() {
                    @Override
                    public void onSuccess(String msg) {
                        if (msg.contains("REMOVED")) {
                            isEnrolled = false;
                        } else {
                            isEnrolled = true;
                        }
                    }

                    @Override
                    public void onFail(final String msg) {
                        Log.e(TAG, msg);
                        runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                AlertDialog.Builder alertDialog = CommonDialogUtils.getAlertDialogWithOneButtonAndTitle(
                                        QrScanActivity.this,
                                        getResources().getString(R.string.error_registration_failed),
                                        msg,
                                        getResources().getString(R.string.button_ok),
                                        null);
                                alertDialog.show();
                            }
                        });
                    }
                });
            } catch (Exception e) {
                Log.e(TAG, "Exception when registering IResultCallback", e);
                AlertDialog.Builder alertDialog = CommonDialogUtils.getAlertDialogWithOneButtonAndTitle(
                        QrScanActivity.this,
                        getResources().getString(R.string.error_registration_failed),
                        e.getMessage(),
                        getResources().getString(R.string.button_ok),
                        null);
                alertDialog.show();
            }
        }
    };
    private ProgressDialog progressDialog;
    private boolean isInitializing = false;
    private final BroadcastReceiver syncUpdateReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(final Context context, Intent intent) {
            if (isInitializing) {
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (progressDialog != null && progressDialog.isShowing()) {
                            progressDialog.dismiss();
                        }
                        Toast.makeText(QrScanActivity.this, "Device synced", Toast.LENGTH_LONG).show();
                        isEnrolled = true;
                        if (Constants.OWNERSHIP_COSU.equals(enrollmentType)) {
                            enableKioskActivity();
                            finish();
                        }
                        if (Constants.OWNERSHIP_COPE.equals(enrollmentType)) {
                            Intent intent = new Intent(getApplicationContext(), AlreadyRegisteredActivity.class);
                            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                            startActivity(intent);
                            finish();
                        } else {
                            Intent intent = new Intent(getApplicationContext(), PinCodeActivity.class);
                            intent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
                            startActivity(intent);
                            finish();
                        }
                    }
                });
                isInitializing = false;
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_qr_scan);

        final Button btn_manual = findViewById(R.id.qr_manual);
        btn_manual.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {

                PopupMenu popup = new PopupMenu(QrScanActivity.this, btn_manual);
                popup.getMenu().add(Menu.NONE, 2, Menu.NONE, "BYOD Enrollment ");
                popup.getMenu().add(Menu.NONE, 1, Menu.NONE, "COPE Enrollment ");

                popup.setOnMenuItemClickListener(new PopupMenu.OnMenuItemClickListener() {
                    @Override
                    public boolean onMenuItemClick(MenuItem item) {
                        if (item.getItemId() == 1) {
                            Preference.putString(getApplicationContext(), Constants.PreferenceFlag.SHARED_DEFAULT_OWNERSHIP,
                                                 Constants.OWNERSHIP_COPE);
                            startActivity(Constants.OWNERSHIP_COPE);
                        } else {
                            Preference.putString(getApplicationContext(), Constants.PreferenceFlag.SHARED_DEFAULT_OWNERSHIP,
                                                 Constants.OWNERSHIP_BYOD);
                            startActivity(Constants.OWNERSHIP_BYOD);
                        }
                        return true;
                    }
                });
                popup.show();
            }
        });
        Button buttonScn = findViewById(R.id.qr_search);
        buttonScn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                LinearLayout layout = findViewById(R.id.scn);
                IntentIntegrator scanIntegrator = new IntentIntegrator(QrScanActivity.this);
                scanIntegrator.setPrompt("Scan");
                scanIntegrator.setBeepEnabled(true);
                scanIntegrator.setCameraId(0);
                scanIntegrator.setDesiredBarcodeFormats(IntentIntegrator.QR_CODE_TYPES);
                scanIntegrator.setOrientationLocked(false);
                scanIntegrator.setBarcodeImageEnabled(true);
                scanIntegrator.initiateScan();
            }
        });
       startService();
    }

    private void bckEnrollAgent(String host, String type, String token) {
        if (!mServiceBound) {
            Log.e(TAG, "Enrollment service not running");
            return;
        }
        progressDialog = ProgressDialog.show(QrScanActivity.this,
                                             getResources().getString(R.string.dialog_authenticate),
                                             getResources().getString(R.string.dialog_message_please_wait), true);
        try {
            enrollmentService.enrollWithToken(host, type, token, new ILicenseCallback.Stub() {
                @Override
                public void onLicensePrompt(final String licenseText) {
                    Log.i(TAG, "Prompting accept licence");
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            if (progressDialog != null && progressDialog.isShowing()) {
                                progressDialog.dismiss();

                            }
                            showAgreement(licenseText, getString(R.string.txt_policy_agreement));
                        }
                    });

                }
            }, new IResultCallback.Stub() {
                @Override
                public void onSuccess(String msg) {
                    Log.i(TAG, "Enrollment success: " + msg);
                    isInitializing = true;

                }

                @Override
                public void onFail(String msg) {
                    Log.i(TAG, "Enrollment failed: " + msg);

                }
            });
        } catch (Exception e) {
            Log.i(TAG, "IResultCallback registering failed " + e);
        }
    }

    private void startActivity(String ownership) {
        //noinspection ConstantConditions
        if (ownership.equals(Constants.OWNERSHIP_COPE)) {
            instantiatedActivityClass = ServerConfigsActivity.class;
        } else if (Preference.getBoolean(this, Constants.PreferenceFlag.REGISTERED)) {
            instantiatedActivityClass = AlreadyRegisteredActivity.class;
        } else if (Preference.hasPreferenceKey(this, Constants.TOKEN_EXPIRED) || Constants.IS_CLOUD) {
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

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        IntentResult scanningResult = IntentIntegrator.parseActivityResult(requestCode, resultCode, data);
        if (requestCode == 123) {
            if (data.getExtras().getBoolean(Constants.IS_DEVICE_OWNER_ENABLED)) {
                bckEnrollAgent(serverIp, enrollmentType, token);
            }
        }
        if (scanningResult != null) {
            if (scanningResult.getContents() != null) {
                content = scanningResult.getContents();
            }
            try {
                JSONObject jsnval = new JSONObject(content);
                JSONObject val = jsnval.getJSONObject("android.app.extra.PROVISIONING_ADMIN_EXTRAS_BUNDLE");
                token = val.getString(Constants.PROVISIONING_TOKEN);
                serverIp = val.getString(Constants.PROVISIONING_SERVER_IP);
                enrollmentType = val.getString(Constants.PROVISIONING_DEFAULT_OWNERSHIP);

                if (enrollmentType.equals(Constants.WORK_PROFILE)) {
                    Preference.putString(this, Constants.PreferenceFlag.SHARED_DEFAULT_OWNERSHIP,
                                         Constants.OWNERSHIP_BYOD);
                } else {
                    Preference.putString(this, Constants.PreferenceFlag.SHARED_DEFAULT_OWNERSHIP,
                                         enrollmentType);
                }

                if (enrollmentType.equals(Constants.WORK_PROFILE) && hasWorkProfileCapability()) {
                    Intent workProfileIntent = new Intent(this, WorkProfileManager.class);
                    workProfileIntent.putExtra(Constants.PROVISIONING_TOKEN, token);
                    workProfileIntent.putExtra(Constants.PROVISIONING_SERVER_IP, serverIp);
                    workProfileIntent.putExtra(Constants.PROVISIONING_DEFAULT_OWNERSHIP, enrollmentType);
                    workProfileIntent.putExtra(Constants.WorkProfile.IS_WORKPROFILE_ENABLED_QR, true);
                    workProfileIntent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
                    startActivity(workProfileIntent);
                    finish();

                } else if (enrollmentType.equals(Constants.OWNERSHIP_COSU) || enrollmentType.equals(Constants.OWNERSHIP_COPE)) {
                    Intent intentCope = new Intent(this, AdminEnableInfo.class);
                    startActivityForResult(intentCope, 123);

                } else {
                    if (isEnrolled) {
                        Log.i(TAG, "The device is already enrolled ");
                    } else {
                        bckEnrollAgent(serverIp, enrollmentType, token);
                    }
                }

            } catch (Exception e) {
                Log.e(TAG, "Get values from QR json ERROR" + e);
            }
        }
    }

    private void startService(){
        //Starting the IEnrollmentService with action io.entgra.iot.agent.enrollment.START_SERVICE
        //and bind with it.
        Intent intent = new Intent("io.entgra.iot.agent.enrollment.START_SERVICE");
        intent.setPackage(Constants.AGENT_PACKAGE);
        startService(intent);
        bindService(intent, mServiceConnection, BIND_AUTO_CREATE);

        // Register for org.wso2.iot.agent.SERVER_SYNC broadcast.
        IntentFilter syncFilter = new IntentFilter(Constants.SYNC_BROADCAST_ACTION);
        registerReceiver(syncUpdateReceiver, syncFilter);
    }

    /**
     * Show the license text retrieved from the server.
     *
     * @param licenseText Message text to be shown as the license.
     * @param title       Title of the license.
     */
    private void showAgreement(final String licenseText, @SuppressWarnings("SameParameterValue") final String title) {

        QrScanActivity.this.runOnUiThread(new Runnable() {
            @Override
            public void run() {
                final Dialog dialog = new Dialog(QrScanActivity.this, R.style.Dialog);
                dialog.setContentView(R.layout.dialog_license);
                dialog.setCancelable(false);

                WebView webView = dialog.findViewById(R.id.webViewLicense);
                webView.loadDataWithBaseURL(null, licenseText, Constants.MIME_TYPE,
                                            Constants.ENCODING_METHOD, null);

                TextView textViewTitle = dialog.findViewById(R.id.textViewDeviceNameTitle);
                textViewTitle.setText(title);

                Button btnAgree = dialog.findViewById(R.id.dialogButtonOK);
                Button btnCancel = dialog.findViewById(R.id.dialogButtonCancel);

                btnAgree.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        Preference.putBoolean(QrScanActivity.this, Constants.PreferenceFlag.IS_AGREED, true);
                        dialog.dismiss();
                        //load the next intent based on ownership type
                        try {
                            enrollmentService.acceptLicense(true);
                        } catch (RemoteException e) {
                            Log.e(TAG, "Licence acceptance error" + e);
                        }
                    }
                });

                btnCancel.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        dialog.dismiss();
                        CommonUtils.clearClientCredentials(QrScanActivity.this);
                        Intent intentSplash = new Intent(QrScanActivity.this, SplashActivity.class);
                        intentSplash.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
                        startActivity(intentSplash);
                        finish();
                        try {
                            enrollmentService.acceptLicense(false);
                        } catch (RemoteException e) {
                            Log.e(TAG, "Licence acceptance error" + e);
                        }
                    }
                });

                dialog.setOnKeyListener(new DialogInterface.OnKeyListener() {
                    @Override
                    public boolean onKey(DialogInterface dialog, int keyCode, KeyEvent event) {
                        if (keyCode == KeyEvent.KEYCODE_SEARCH &&
                            event.getRepeatCount() == Constants.DEFAULT_REPEAT_COUNT) {
                            return true;
                        } else {
                            return keyCode == KeyEvent.KEYCODE_BACK &&
                                   event.getRepeatCount() == Constants.DEFAULT_REPEAT_COUNT;
                        }
                    }
                });
                dialog.show();
            }
        });
    }

    /**
     * Check capability to have a separate managed profile.
     */
    private boolean hasWorkProfileCapability() {
        DeviceState state = new DeviceState(this);
        Response androidForWorkCompatibility = state.evaluateAndroidForWorkCompatibility();
        return androidForWorkCompatibility.getCode();
    }

    public void enableKioskActivity() {

        DevicePolicyManager devicePolicyManager =
                (DevicePolicyManager) this.getSystemService(Context.DEVICE_POLICY_SERVICE);
        ComponentName cdmDeviceAdmin = AgentDeviceAdminReceiver.getComponentName(this);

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
        Intent intent = new Intent(this, KioskActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(intent);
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
        unregisterReceiver(syncUpdateReceiver);
        if (mServiceBound) {
            unbindService(mServiceConnection);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (progressDialog != null) {
            progressDialog.show();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (progressDialog != null && progressDialog.isShowing()) {
            progressDialog.dismiss();
        } else {
            progressDialog = null;
        }
    }
}
