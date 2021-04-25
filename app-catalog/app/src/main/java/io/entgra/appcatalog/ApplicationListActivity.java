/*
 * Copyright (C) 2021. Entgra (Pvt) Ltd, https://entgra.io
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

package io.entgra.appcatalog;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.widget.NestedScrollView;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import android.annotation.SuppressLint;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.ServiceConnection;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.os.IBinder;
import android.os.RemoteException;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;

import com.android.volley.Request;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonMappingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.android.material.chip.Chip;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.android.material.snackbar.Snackbar;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.MultiFormatWriter;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.journeyapps.barcodescanner.BarcodeEncoder;
import com.mancj.materialsearchbar.MaterialSearchBar;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import io.entgra.appcatalog.adapters.ApplicationListAdapter;
import io.entgra.appcatalog.beans.Application;
import io.entgra.appcatalog.exceptions.AppCatalogException;
import io.entgra.appcatalog.utils.CommonUtils;
import io.entgra.appcatalog.utils.Constants;
import io.entgra.appcatalog.utils.Preference;
import io.entgra.appcatalog.utils.VolleyResponseListener;
import io.entgra.appcatalog.utils.VolleySingleton;
import io.entgra.iot.agent.api.ITokenService;
import io.entgra.iot.agent.api.IResultCallback;

public class ApplicationListActivity extends AppCompatActivity implements MaterialSearchBar.OnSearchActionListener {

    Context context;
    RecyclerView recyclerView;
    List<Application> applications = new ArrayList<>();
    ApplicationListAdapter adapter;
    NestedScrollView nestedScrollView;
    ProgressBar progressBar;
    MaterialSearchBar searchBar;
    String applicationName = "all";
    String applicationType = Constants.ALL;
    private static final String TAG = ApplicationListActivity.class.getSimpleName();
    LinearLayout linearLayout, QRLinearLayout;
    Chip allChip, publicChip, enterpriseChip, webclipChip;
    ImageView imageView, QRImage;
    FloatingActionButton registerFab;
    Bitmap QRBitmap;
    AlertDialog.Builder builder;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_application_list);

        imageView = new ImageView(getApplicationContext());
        linearLayout = (LinearLayout) findViewById(R.id.application_list_linearlayout);
        initializeChips();

        searchBar = (MaterialSearchBar) findViewById(R.id.searchBar);
        searchBar.setOnSearchActionListener(this);
        nestedScrollView = (NestedScrollView) findViewById(R.id.nested_scroll_view);
        progressBar = (ProgressBar) findViewById(R.id.progress_bar);

        registerFab = (FloatingActionButton) findViewById(R.id.register_fab);


        //get a list of installed apps.
        PackageManager pm = getPackageManager();
        List<String> installedAppPackageNames = new ArrayList<>();
        for (ApplicationInfo packageInfo : pm.getInstalledApplications(PackageManager.GET_META_DATA)) {
            installedAppPackageNames.add(packageInfo.packageName);
        }

        //Initialize Application Adapter
        recyclerView = (RecyclerView) findViewById(R.id.application_list_recycler);
        adapter = new ApplicationListAdapter(applications, installedAppPackageNames);
        recyclerView.setHasFixedSize(true);
        recyclerView.setLayoutManager(new LinearLayoutManager(context));
        recyclerView.setAdapter(adapter);

        //Initialize nested scroll listener
        nestedScroll();

        //Broadcast receiver to catch realtime app installations/uninstallations
        IntentFilter filter = new IntentFilter();
        filter.addAction(Intent.ACTION_PACKAGE_ADDED);
        filter.addAction(Intent.ACTION_PACKAGE_CHANGED);
        filter.addAction(Intent.ACTION_PACKAGE_DATA_CLEARED);
        filter.addAction(Intent.ACTION_PACKAGE_REMOVED);
        filter.addAction(Intent.ACTION_PACKAGE_REPLACED);
        filter.addAction(Intent.ACTION_PACKAGE_RESTARTED);
        filter.addDataScheme("package");
        newPackageReceiver receiver = new newPackageReceiver();
        registerReceiver(receiver, filter);

        //Bind remote aidl service
        try {
            bindToAidlService();
        } catch (AppCatalogException e) {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    progressBar.setVisibility(View.GONE);
                }
            });
            linearLayout.removeView(imageView);
            imageView.setImageResource(R.drawable.agent_not_running);
            imageView.setLayoutParams(new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT));
            linearLayout.addView(imageView);
            Log.e(TAG, "Agent is not running", e);
        }

        if (Preference.getString(this, Constants.SERVER_URL) != null) {
            registerFab.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    try {
                        QRBitmap = generateQRCode();
                    } catch (WriterException e) {
                        Log.e(TAG, "Error occurred while generation QR code", e);
                    }
                    LayoutInflater inflater = getLayoutInflater();
                    View dialogLayout = inflater.inflate(R.layout.qr_dialog_box, null);
                    QRImage = (ImageView) dialogLayout.findViewById(R.id.qr_image);
                    QRImage.setImageBitmap(QRBitmap);
                    AlertDialog.Builder builder = new AlertDialog.Builder(ApplicationListActivity.this);
                    builder.setTitle("Scan QR code to register vehicle");
                    builder.setPositiveButton("OK", null);
                    builder.setView(dialogLayout);
                    builder.show();
                }
            });
        }
    }

    private Bitmap generateQRCode() throws WriterException {
        int width = Resources.getSystem().getDisplayMetrics().widthPixels;
        MultiFormatWriter multiFormatWriter = new MultiFormatWriter();
        String validatorURL = Preference.getString(this, Constants.SERVER_URL)
                .replace("8280", "443").replace("gw","mgt");
        BitMatrix bitMatrix = multiFormatWriter.encode(
                validatorURL + "/validator/validation/" +
                        Preference.getString(this, Constants.DEVICE_ID) + "/" +
                        Preference.getString(this, Constants.API_TOKEN) + "/" +
                        Preference.getString(this, Constants.USERNAME),
                BarcodeFormat.QR_CODE, (int) (width * 0.8), (int) (width * 0.8));
        BarcodeEncoder barcodeEncoder = new BarcodeEncoder();
        return barcodeEncoder.createBitmap(bitMatrix);
    }

    private void initializeChips() {
        allChip = (Chip) findViewById(R.id.all_chip);
        publicChip = (Chip) findViewById(R.id.public_chip);
        enterpriseChip = (Chip) findViewById(R.id.enterprise_chip);
        webclipChip = (Chip) findViewById(R.id.webclip_chip);

        allChip.setChecked(true);
        allChip.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                applicationType = Constants.ALL;
                applications.clear();
                linearLayout.removeView(imageView);
                getApplicationList("0", "all", Constants.ALL);
            }
        });
        publicChip.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                applicationType = Constants.PUBLIC;
                applications.clear();
                linearLayout.removeView(imageView);
                getApplicationList("0", "all", Constants.PUBLIC);
            }
        });
        enterpriseChip.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                applicationType = Constants.ENTERPRISE;
                applications.clear();
                linearLayout.removeView(imageView);
                getApplicationList("0", "all", Constants.ENTERPRISE);
            }
        });
        webclipChip.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                applicationType = Constants.WEB_CLIP;
                applications.clear();
                linearLayout.removeView(imageView);
                getApplicationList("0", "all", Constants.WEB_CLIP);
            }
        });
    }

    @SuppressLint("ResourceType")
    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        return super.onCreateOptionsMenu(menu);
    }

    public class newPackageReceiver extends BroadcastReceiver {
        @Override
        public void onReceive(Context context, Intent intent) {
            // Check if the application is install or uninstall and display the message accordingly
            if (intent.getAction().equals(Constants.PACKAGE_ADDED)) {
                // Application Install
                applications.clear();
                PackageManager pm = getPackageManager();
                //get a list of installed apps.
                List<String> installedAppPackageNames = new ArrayList<>();
                for (ApplicationInfo packageInfo : pm.getInstalledApplications(PackageManager.GET_META_DATA)) {
                    installedAppPackageNames.add(packageInfo.packageName);
                }
                adapter.setInstalledApplications(installedAppPackageNames);
                getApplicationList("0", "all", Constants.ALL);

            } else if (intent.getAction().equals(Constants.PACKAGE_REMOVED)) {
                applications.clear();
                PackageManager pm = getPackageManager();
                //get a list of installed apps.
                List<String> installedAppPackageNames = new ArrayList<>();
                for (ApplicationInfo packageInfo : pm.getInstalledApplications(PackageManager.GET_META_DATA)) {
                    installedAppPackageNames.add(packageInfo.packageName);
                }
                adapter.setInstalledApplications(installedAppPackageNames);
                getApplicationList("0", "all", Constants.ALL);
            }
        }
    }

    private void getApplicationList(final String offset, String appName, String appType) {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                progressBar.setVisibility(View.VISIBLE);
            }
        });
        try {
            VolleySingleton.getInstance(this);
            Map<String, String> payload = new HashMap<String, String>();
            payload.put(Constants.OFFSET, offset);
            payload.put(Constants.LIMIT, Constants.LIMIT_COUNT);
            payload.put(Constants.DEVICE_TYPE, Constants.ANDROID);
            if (!appType.equals(Constants.ALL)) {
                payload.put(Constants.APP_TYPE, appType);
            }
            if (!appName.equals("all")) {
                payload.put(Constants.APP_NAME, appName);
                applications.clear();
            }
            CommonUtils.makeAPIRequest(
                    this,
                    Request.Method.POST,
                    Preference.getString(this, Constants.SERVER_URL) + Constants.API_PATH +
                            "/applications",
                    Preference.getString(this, Constants.API_TOKEN), payload, new VolleyResponseListener() {
                        @Override
                        public void onError(String message) {
                            Log.e(TAG, message);
                        }

                        @Override
                        public void onResponse(JSONObject response) {
                            try {
                                JSONObject myJson = new JSONObject(response.toString());
                                String jsonArray = myJson.getString("applications");
                                ObjectMapper objectMapper = new ObjectMapper();

                                //Convert JSON array to List of objects
                                List<Application> applicationList = Arrays
                                        .asList(objectMapper.readValue(jsonArray, Application[].class));
                                applications.addAll(applicationList);
                                runOnUiThread(new Runnable() {
                                    @Override
                                    public void run() {
                                        progressBar.setVisibility(View.GONE);
                                    }
                                });
                                adapter.notifyDataSetChanged();

                                if (applicationList.size() == 0) {
                                    imageView.setImageResource(R.drawable.apps_not_found);
                                    imageView.setLayoutParams(new LinearLayout
                                            .LayoutParams(
                                            LinearLayout.LayoutParams.MATCH_PARENT,
                                            LinearLayout.LayoutParams.WRAP_CONTENT
                                    ));
                                    applications.clear();
                                    linearLayout.addView(imageView);
                                }
                            } catch (JSONException e) {
                                Log.e(TAG, "Error occurred while fetching json response", e);
                            } catch (JsonMappingException e) {
                                Log.e(TAG, "Error occurred while mapping json object", e);
                            } catch (JsonProcessingException e) {
                                Log.e(TAG, "Error occurred while processing json object", e);
                            }
                        }
                    });
        } catch (AppCatalogException e) {
            Log.e(TAG, "Error occurred while fetching application list from store", e);
        }
    }

    @Override
    public void onSearchStateChanged(boolean enabled) {

    }

    @Override
    public void onSearchConfirmed(CharSequence text) {
        applicationName = text.toString();
        getApplicationList("0", applicationName, applicationType);
    }

    @Override
    public void onButtonClicked(int buttonCode) {
        if (buttonCode == MaterialSearchBar.BUTTON_NAVIGATION) {
            getApplicationList("0", "all", Constants.ALL);
        }
    }

    private void nestedScroll() {
        nestedScrollView.setOnScrollChangeListener(new NestedScrollView.OnScrollChangeListener() {
            @Override
            public void onScrollChange(NestedScrollView v, int scrollX, int scrollY, int oldScrollX, int oldScrollY) {
                if (scrollY == v.getChildAt(0).getMeasuredHeight() - v.getMeasuredHeight()) {
                    getApplicationList(String.valueOf(applications.size()), applicationName, applicationType);
                }
            }
        });
    }

    Boolean isServiceBound;

    private void bindToAidlService() throws AppCatalogException {
        Intent intent = new Intent(Constants.REMOTE_SERVICE_ACTION);
        intent.setPackage(Constants.REMOTE_PACKAGE_NAME);
        try {
            startService(intent);
        } catch (RuntimeException e) {
            Log.e(TAG, "Error occured while starting remote aidl service", e);
            throw new AppCatalogException();
        }
        isServiceBound = bindService(intent, tokenServiceConnection, BIND_AUTO_CREATE);
        if (!isServiceBound) {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    progressBar.setVisibility(View.GONE);
                }
            });
            linearLayout.removeView(imageView);
            imageView.setImageResource(R.drawable.device_not_enrolled);
            imageView.setLayoutParams(new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT));
            linearLayout.addView(imageView);
        }
    }

    ITokenService tokenService;

    private final ServiceConnection tokenServiceConnection = new ServiceConnection() {
        @Override
        public void onServiceConnected(ComponentName componentName, IBinder iBinder) {
            tokenService = ITokenService.Stub.asInterface((IBinder) iBinder);
            callRemoteService();
        }

        @Override
        public void onServiceDisconnected(ComponentName componentName) {
            tokenService = null;
        }
    };

    private void callRemoteService() {
        try {
            String serverUrl = tokenService.getServerUrl();
            String deviceId = tokenService.getDeviceId();
            String username = tokenService.getUsername();
            
            if (username != null) {
                Preference.putString(this, Constants.USERNAME, username);
            }

            if (serverUrl == null || deviceId == null) {
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        progressBar.setVisibility(View.GONE);
                    }
                });
                linearLayout.removeView(imageView);
                imageView.setImageResource(R.drawable.device_not_enrolled);
                imageView.setLayoutParams(new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT));
                linearLayout.addView(imageView);
            } else {
                Preference.putString(this, Constants.SERVER_URL, serverUrl);
                Preference.putString(this, Constants.DEVICE_ID, deviceId);
            }
            tokenService.getToken(new IResultCallback.Stub() {
                @Override
                public void onSuccess(final String msg) {
                    if (msg == null) {
                        Snackbar snackbar = Snackbar.make(recyclerView, "Token not received", Snackbar.LENGTH_LONG);
                        snackbar.show();
                    } else {
                        Preference.putString(getApplicationContext(), Constants.API_TOKEN, msg);
                        applications.clear();
                        getApplicationList("0", applicationName, Constants.ALL);
                    }
                }

                @Override
                public void onFail(final String msg) {
                    Log.e(TAG, "Failed to fetch token from remote service");
                }
            });
        } catch (RemoteException e) {
            Log.e(TAG, "Error occured while fetching data from remote aidl service", e);
        }
    }

    @Override
    public void onBackPressed() {
        super.onBackPressed();
        unbindService(tokenServiceConnection);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        unbindService(tokenServiceConnection);
    }

    @Override
    protected void onPause() {
        super.onPause();
        unbindService(tokenServiceConnection);
    }

    @Override
    protected void onResume() {
        super.onResume();
        //Bind remote aidl service
        try {
            bindToAidlService();
        } catch (AppCatalogException e) {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    progressBar.setVisibility(View.GONE);
                }
            });
            linearLayout.removeView(imageView);
            imageView.setImageResource(R.drawable.agent_not_running);
            imageView.setLayoutParams(new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT));
            linearLayout.addView(imageView);
            Log.e(TAG, "Agent is not running", e);
        }
    }
}
