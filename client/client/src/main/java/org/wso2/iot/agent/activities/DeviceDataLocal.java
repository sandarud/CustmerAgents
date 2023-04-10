package org.wso2.iot.agent.activities;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.widget.NestedScrollView;
import androidx.recyclerview.widget.DividerItemDecoration;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import android.Manifest;
import android.app.NotificationManager;
import android.app.ProgressDialog;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.ServiceConnection;
import android.content.pm.PackageManager;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkInfo;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.PowerManager;
import android.os.RemoteException;
import android.provider.Settings;
import android.telephony.CellInfo;
import android.telephony.CellInfoCdma;
import android.telephony.CellInfoGsm;
import android.telephony.CellInfoLte;
import android.telephony.CellSignalStrengthCdma;
import android.telephony.CellSignalStrengthGsm;
import android.telephony.CellSignalStrengthLte;
import android.telephony.PhoneStateListener;
import android.telephony.SignalStrength;
import android.telephony.TelephonyManager;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.Animation;
import android.view.animation.AnimationUtils;
import android.widget.ImageView;
import android.widget.RelativeLayout;
import android.widget.TextView;

import org.wso2.iot.agent.AgentLogSender;
import org.wso2.iot.agent.AndroidAgentException;
import org.wso2.iot.agent.IAgentServiceInterface;
import org.wso2.iot.agent.R;
import org.wso2.iot.agent.adapters.DeviceInfoRecycleViewAdapter;
import org.wso2.iot.agent.api.DeviceInfo;
import org.wso2.iot.agent.api.DeviceState;
import org.wso2.iot.agent.beans.DeviceInfoHolder;
import org.wso2.iot.agent.services.AgentForegroundService;
import org.wso2.iot.agent.services.NetworkInfoService;
import org.wso2.iot.agent.services.OptimizedLocationService;
import org.wso2.iot.agent.utils.CommonUtils;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;

import java.util.ArrayList;
import java.util.List;
import java.util.Timer;
import java.util.TimerTask;

public class DeviceDataLocal extends AppCompatActivity {

    private static final String TAG = DeviceDataLocal.class.getSimpleName();
    private List<DeviceInfoHolder> itemList;
    private DeviceState deviceState;
    private static NetworkInfo info;
    private TelephonyManager telephonyManager;
    private TextView mobileType,mobileStrength,mobileRate,mobileClass;
    private TextView wifiStrength,wifiRate;
    private TextView powerMode;
    private static final int DELAY_TIME = 0;
    private static final int PERIOD_TIME = 60 * 1000;
    private Handler mHandler;
    private Timer mTimer;
    private long lastSyncMillis = -1;
    private RelativeLayout relativeLayoutSync;
    private TextView textViewLastSync;
    private ImageView imageViewRefresh;
    private ProgressDialog progressDialog;
    private Intent agentServiceIntent;
    private volatile IAgentServiceInterface agentForegroundService;
    private volatile boolean mAgentForegroundServiceBound = false;

    private final ServiceConnection mAgentForegroundServiceConnection = new ServiceConnection() {

        @Override
        public void onServiceDisconnected(ComponentName name) {
            mAgentForegroundServiceBound = false;
        }

        @Override
        public void onServiceConnected(ComponentName name, IBinder service) {
            agentForegroundService = IAgentServiceInterface.Stub.asInterface((IBinder) service);
            mAgentForegroundServiceBound = true;
        }
    };

    private final BroadcastReceiver syncUpdateReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            lastSyncMillis = CommonUtils.currentDate().getTime();
            updateSyncText();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_device_data_loal);
        AgentLogSender.log(this, "on create");
        mobileStrength = findViewById(R.id.text_strength);
        mobileType = findViewById(R.id.signal_type);
        mobileRate = findViewById(R.id.text_rate);
        mobileClass = findViewById(R.id.text_class);
        wifiStrength = findViewById(R.id.text_strength_wifi);
        wifiRate = findViewById(R.id.text_rate_wifi);
        powerMode = findViewById(R.id.text_power_sarver);
        textViewLastSync = findViewById(R.id.textViewLastSync);
        imageViewRefresh = findViewById(R.id.imageViewRefresh);
        Bundle extras = getIntent().getExtras();

        NestedScrollView scrollView = findViewById(R.id.deviceDataLoalScrollView);
        scrollView.setFocusableInTouchMode(true);
        scrollView.setDescendantFocusability(ViewGroup.FOCUS_BEFORE_DESCENDANTS);

        getWifiStrength();
        wifiStrength.setText(Integer.toString(getWifiStrength()));
        wifiRate.setText(getWifiRange(getWifiStrength()));
                if(isPowerServerOn()){
                    powerMode.setText("ON");
                }else {
                    powerMode.setText("OFF");
                }

        telephonyManager = (TelephonyManager) getSystemService(Context.TELEPHONY_SERVICE);
        if (telephonyManager != null) {
            telephonyManager.listen(deviceNetworkStatusListener, PhoneStateListener.LISTEN_SIGNAL_STRENGTHS);
        }

        agentServiceIntent = new Intent(this, AgentForegroundService.class);
        if (Preference.getBoolean(this, Constants.PreferenceFlag.REGISTERED)) {
            bindService(agentServiceIntent, mAgentForegroundServiceConnection, BIND_AUTO_CREATE);
        }

        relativeLayoutSync = findViewById(R.id.layoutSync);
        if(extras!= null) {
            String intentData = extras.getString(Constants.COSUProfilePolicy.KIOSK_DEVICE_INFO);
            if (intentData!=null && intentData.equals(DeviceDataLocal.class.getSimpleName())) {
                relativeLayoutSync.setVisibility(View.VISIBLE);
                relativeLayoutSync.setOnClickListener(v -> {
                    if (Preference.getBoolean(DeviceDataLocal.this,
                            Constants.PreferenceFlag.REGISTERED)) {
                        syncWithServer();
                    }
                });
            } else {
                relativeLayoutSync.setVisibility(View.GONE);
            }
        } else {
            relativeLayoutSync.setVisibility(View.GONE);
        }
    }

    private final PhoneStateListener deviceNetworkStatusListener = new PhoneStateListener() {
        @Override
        public void onSignalStrengthsChanged(SignalStrength signalStrength) {
            super.onSignalStrengthsChanged(signalStrength);
            if (cellGsmStrength() != 115){
                mobileStrength.setText(Integer.toString(cellGsmStrength()));
            }else {
                mobileStrength.setText("-");
            }
            mobileRate.setText(calculateRate(cellGsmStrength()));
            mobileClass.setText(getNetworkClass());
            mobileType.setText(getConnectionType());
            if (!getConnectionType().equals(getResources().getString(R.string.txt_wifi))){
                wifiStrength.setText("-");
                wifiRate.setText("-");
            }
        }
    };

    private boolean isPowerServerOn(){
        final PowerManager pm = (PowerManager) this.getSystemService(this.POWER_SERVICE);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            return pm.isPowerSaveMode();
        }return false;
    }

    private String getConnectionType(){
        String type = "-";
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
            ConnectivityManager connectivityManager = getSystemService(ConnectivityManager.class);
            NetworkInfo networkInfo = connectivityManager.getActiveNetworkInfo();
            if (connectivityManager != null
                    && networkInfo != null
                    && connectivityManager.getActiveNetworkInfo().isAvailable()
                    && connectivityManager.getActiveNetworkInfo().isConnected()) {
                if(connectivityManager.getActiveNetworkInfo().getType() == ConnectivityManager.TYPE_WIFI){
                    type = getResources().getString(R.string.txt_wifi);
                } else if (connectivityManager.getActiveNetworkInfo().getType() == ConnectivityManager.TYPE_MOBILE){
                    type = getResources().getString(R.string.txt_mobile_data);
                } else{
                    type = getResources().getString(R.string.txt_none);
                }
            }
        }
        return type;
    }

    public int cellGsmStrength() {
        int signalStrength = 115;
        TelephonyManager telephonyManager = (TelephonyManager) this.getSystemService(Context.TELEPHONY_SERVICE);
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            // TODO: Consider calling
            //    ActivityCompat#requestPermissions
            // here to request the missing permissions, and then overriding
            //   public void onRequestPermissionsResult(int requestCode, String[] permissions,
            //                                          int[] grantResults)
            // to handle the case where the user grants the permission. See the documentation
            // for ActivityCompat#requestPermissions for more details.
            return signalStrength;
        }

        List<CellInfo> cellInfo = telephonyManager.getAllCellInfo();
        if(cellInfo != null) {
            for (int i = 0 ; i < cellInfo.size() ; i++) {
                if (cellInfo.get(i).isRegistered()) {

                    if (cellInfo.get(i) instanceof CellInfoGsm) {
                        CellInfoGsm cellInfogsm = (CellInfoGsm) cellInfo.get(i);
                        CellSignalStrengthGsm cellSignalStrengthGsm = cellInfogsm.getCellSignalStrength();
                        signalStrength = cellSignalStrengthGsm.getDbm();
                    } else if (cellInfo.get(i) instanceof CellInfoLte) {
                        CellInfoLte cellInfoLte = (CellInfoLte) cellInfo.get(i);
                        CellSignalStrengthLte cellSignalStrengthLte = cellInfoLte.getCellSignalStrength();
                        signalStrength = cellSignalStrengthLte.getDbm();
                    } else if (cellInfo.get(i) instanceof CellInfoCdma) {
                        CellInfoCdma cellInfoCdma = (CellInfoCdma) cellInfo.get(i);
                        CellSignalStrengthCdma cellSignalStrengthCdma = cellInfoCdma.getCellSignalStrength();
                        signalStrength = cellSignalStrengthCdma.getDbm();
                    }
                }
            }
        }
        return signalStrength;
    }
    public String getNetworkClass() {
        TelephonyManager mTelephonyManager = (TelephonyManager)
                this.getSystemService(Context.TELEPHONY_SERVICE);
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission
                .READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED) {
            int networkType = mTelephonyManager.getNetworkType();
            switch (networkType) {
                case TelephonyManager.NETWORK_TYPE_GPRS:
                case TelephonyManager.NETWORK_TYPE_EDGE:
                case TelephonyManager.NETWORK_TYPE_CDMA:
                case TelephonyManager.NETWORK_TYPE_1xRTT:
                case TelephonyManager.NETWORK_TYPE_IDEN:
                    return "2G";
                case TelephonyManager.NETWORK_TYPE_UMTS:
                case TelephonyManager.NETWORK_TYPE_EVDO_0:
                case TelephonyManager.NETWORK_TYPE_EVDO_A:
                case TelephonyManager.NETWORK_TYPE_HSDPA:
                case TelephonyManager.NETWORK_TYPE_HSUPA:
                case TelephonyManager.NETWORK_TYPE_HSPA:
                case TelephonyManager.NETWORK_TYPE_EVDO_B:
                case TelephonyManager.NETWORK_TYPE_EHRPD:
                case TelephonyManager.NETWORK_TYPE_HSPAP:
                    return "3G";
                case TelephonyManager.NETWORK_TYPE_LTE:
                    return "4G";
                case TelephonyManager.NETWORK_TYPE_NR:
                    return "5G";
            }
        }
        return getResources().getString(R.string.device_status_unknown);
    }
    private String calculateRate(int strength){
        if (strength == 115) {
            return getResources().getString(R.string.no_signal);
        } else if (strength >= -70) {
            return getResources().getString(R.string.exelent);
        } else if (strength >= -85) {
            return getResources().getString(R.string.good);
        } else if (strength >= -100) {
            return getResources().getString(R.string.fair);
        } else if (strength >= -113) {
            return getResources().getString(R.string.poor);
        } else {
            return getResources().getString(R.string.no_signal);
        }
    }

    private String getWifiRange(int strength){
        if (strength >= -30) {
            return getResources().getString(R.string.exelent);
        } else if (strength >= -67) {
            return getResources().getString(R.string.good);
        } else if (strength >= -70) {
            return getResources().getString(R.string.fair);
        } else if (strength >= -80) {
            return getResources().getString(R.string.poor);
        } else if (strength < -80) {
            return getResources().getString(R.string.unusable);
        }
        return getResources().getString(R.string.no_signal);
    }

    private int getWifiStrength(){
        int level = 1;
        WifiManager wifiManager = (WifiManager) getApplicationContext().getSystemService(Context.WIFI_SERVICE);
        WifiInfo wifiInfo = wifiManager.getConnectionInfo();
        level = wifiInfo.getRssi();
        return level;
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (Constants.DEBUG_MODE_ENABLED) {
            Log.d(TAG, "Calling onResume");
        }

        try {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.KITKAT) {
                int locationSetting = Settings.Secure.getInt(this.getContentResolver(), Settings.Secure.LOCATION_MODE);
                if (locationSetting != 0) {
                    NotificationManager mNotificationManager = (NotificationManager) this.getSystemService(NOTIFICATION_SERVICE);
                    if (mNotificationManager != null) {
                        mNotificationManager.cancel(Constants.LOCATION_DISABLED, Constants.LOCATION_DISABLED_NOTIFICATION_ID);
                    } else {
                        Log.e(TAG, "Notification manager unavailable");
                    }
                }
            }
        } catch (Settings.SettingNotFoundException e) {
            Log.w(TAG, "Location setting is not available on this device");
        }
        if (Preference.hasPreferenceKey(this, Constants.PreferenceFlag.LAST_SERVER_CALL)) {
            lastSyncMillis = Preference.getLong(this, Constants.PreferenceFlag.LAST_SERVER_CALL);
        }
        updateSyncText();
        IntentFilter filter = new IntentFilter(Constants.SYNC_BROADCAST_ACTION);
        registerReceiver(syncUpdateReceiver, filter);

        mHandler = new Handler();
        mTimer = new Timer();
        mTimer.schedule(new TimerTask() {
            @Override
            public void run() {
                mHandler.post(() -> updateSyncText());
            }
        }, DELAY_TIME, PERIOD_TIME);
    }

    @Override
    protected void onPause() {
        super.onPause();
        unregisterReceiver(syncUpdateReceiver);
        mTimer.cancel();
    }

    private void updateSyncText() {
        String syncText = CommonUtils.getTimeAgo(lastSyncMillis, this);
        if (syncText == null) {
            syncText = getResources().getString(R.string.txt_never);
        }
        imageViewRefresh.clearAnimation();
        textViewLastSync.setText(syncText);
        textViewLastSync.invalidate();
    }

    private void syncWithServer() {
        Animation rotate = AnimationUtils.loadAnimation(this, R.anim.clockwise_refresh);
        imageViewRefresh.startAnimation(rotate);
        textViewLastSync.setText(R.string.txt_sync);
        textViewLastSync.invalidate();
        if (mAgentForegroundServiceBound) {
            try {
                agentForegroundService.requestImmediateSync();
            } catch (RemoteException e) {
                Log.e(TAG, "Remote exception thrown for agentForegroundService.requestImmediateSync", e);
            }
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        telephonyManager.listen(deviceNetworkStatusListener, PhoneStateListener.LISTEN_NONE);
        if (progressDialog != null && progressDialog.isShowing()) {
            progressDialog.dismiss();
            progressDialog = null;
        }
        if (mAgentForegroundServiceBound) {
            unbindService(mAgentForegroundServiceConnection);
            mAgentForegroundServiceBound = false;
        }
    }
}