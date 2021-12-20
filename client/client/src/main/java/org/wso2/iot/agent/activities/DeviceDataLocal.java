package org.wso2.iot.agent.activities;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.recyclerview.widget.DividerItemDecoration;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkInfo;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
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
import android.widget.TextView;

import org.wso2.iot.agent.AndroidAgentException;
import org.wso2.iot.agent.R;
import org.wso2.iot.agent.adapters.DeviceInfoRecycleViewAdapter;
import org.wso2.iot.agent.api.DeviceInfo;
import org.wso2.iot.agent.api.DeviceState;
import org.wso2.iot.agent.beans.DeviceInfoHolder;
import org.wso2.iot.agent.services.NetworkInfoService;

import java.util.ArrayList;
import java.util.List;

public class DeviceDataLocal extends AppCompatActivity {

    private List<DeviceInfoHolder> itemList;
    private DeviceState deviceState;
    private static NetworkInfo info;
    private TelephonyManager telephonyManager;
    private TextView mobileType,mobileStrength,mobileRate,mobileClass;
    private TextView wifiStrength,wifiRate;
    private TextView powerMode;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_device_data_loal);
        mobileStrength = findViewById(R.id.text_strength);
        mobileType = findViewById(R.id.signal_type);
        mobileRate = findViewById(R.id.text_rate);
        mobileClass = findViewById(R.id.text_class);
        wifiStrength = findViewById(R.id.text_strength_wifi);
        wifiRate = findViewById(R.id.text_rate_wifi);
        powerMode = findViewById(R.id.text_power_sarver);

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
            if (getConnectionType()!= getResources().getString(R.string.txt_wifi)){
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
        String type = null;
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
            ConnectivityManager connectivityManager = getSystemService(ConnectivityManager.class);
//            Network currentNetwork = connectivityManager.getActiveNetwork();
            if(connectivityManager.getActiveNetworkInfo().getType() == ConnectivityManager.TYPE_WIFI){
                type = getResources().getString(R.string.txt_wifi);
            } else if (connectivityManager.getActiveNetworkInfo().getType() == ConnectivityManager.TYPE_MOBILE){
                type = getResources().getString(R.string.txt_mobile_data);
            } else{
                type = getResources().getString(R.string.txt_none);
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
    protected void onDestroy() {
        super.onDestroy();
        telephonyManager.listen(deviceNetworkStatusListener, PhoneStateListener.LISTEN_NONE);
    }
}