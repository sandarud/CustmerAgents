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

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.RelativeLayout;
import android.widget.TextView;

import com.android.volley.Request;
import com.google.android.material.snackbar.Snackbar;
import com.squareup.picasso.Picasso;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import io.entgra.appcatalog.beans.Application;
import io.entgra.appcatalog.utils.CommonUtils;
import io.entgra.appcatalog.utils.Constants;
import io.entgra.appcatalog.utils.Preference;
import io.entgra.appcatalog.utils.VolleyResponseListener;

public class SingleApplicationActivity extends AppCompatActivity {

    ImageView appIcon, screenshot_one, screenshot_two;
    TextView appName, appDescription, appType, appRating, appVersion;
    Button installButton;
    List<String> installedAppPackageNames = new ArrayList<>();
    Application application;
    RelativeLayout relativeLayout;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_single_application);

        application = (Application) getIntent().getSerializableExtra(Constants.APPLICATION_DATA);
        relativeLayout = (RelativeLayout) findViewById(R.id.single_app_relative_layout);

        List<String> screenshotsArray = application.getApplicationReleases().get(0).getScreenshots();

        appIcon = (ImageView) findViewById(R.id.app_icon_single_view);

        String serverUrl = Preference
                .getString(this, Constants.SERVER_URL).replace("8280", "9763");

        Picasso.get()
                .load(Uri.parse(
                        application.getApplicationReleases().get(0).getIconPath()
                                .replace("http://localhost:9763", serverUrl))).into(appIcon);

        screenshot_one = (ImageView) findViewById(R.id.screenshot_1);
        screenshot_two = (ImageView) findViewById(R.id.screenshot_2);
        Picasso.get()
                .load(Uri.parse(
                        application.getApplicationReleases().get(0).getScreenshots().get(0)
                                .replace("http://localhost:9763", serverUrl))).into(screenshot_one);
        Picasso.get()
                .load(Uri.parse(
                        application.getApplicationReleases().get(0).getScreenshots().get(1)
                                .replace("http://localhost:9763", serverUrl))).into(screenshot_two);

        appName = (TextView) findViewById(R.id.app_name);
        appDescription = (TextView) findViewById(R.id.app_description);
        appType = (TextView) findViewById(R.id.app_type);
        appRating = (TextView) findViewById(R.id.app_rating);
        appVersion = (TextView) findViewById(R.id.app_version);
        installButton = (Button) findViewById(R.id.app_install_button_single_view);

        appName.setText(application.getName());
        appDescription.setText(application.getDescription());
        appType.setText(application.getType());
        appRating.setText(String.valueOf(application.getRating()));
        appVersion.setText(application.getApplicationReleases().get(0).getVersion());

        //get a list of installed apps.
        PackageManager pm = getPackageManager();
        for (ApplicationInfo packageInfo : pm.getInstalledApplications(PackageManager.GET_META_DATA)) {
            installedAppPackageNames.add(packageInfo.packageName);
        }

        if (installedAppPackageNames.contains(application.getPackageName())) {
            installButton.setText(Constants.UNINSTALL);
            installButton.setBackgroundColor(Color.RED);
        } else {
            installButton.setText(Constants.INSTALL);
        }

        installApp();
    }

    private void installApp() {

        if (installedAppPackageNames.contains(application.getPackageName())) {
            installButton.setText(Constants.UNINSTALL);
            installButton.setBackgroundColor(Color.RED);

            installButton.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View view) {

                    installButton.setText(Constants.PENDING);
                    installButton.setBackgroundColor(Color.BLUE);
                    Map<String, String> payload = new HashMap<String, String>();
                    payload.put("id", Preference.getString(view.getContext(), Constants.DEVICE_ID));
                    payload.put("type", "android");
                    List<Map<String, String>> payloadArray = new ArrayList<>();
                    payloadArray.add(payload);

                    try {
                        CommonUtils.makeAPIRequest(
                                view.getContext(),
                                Request.Method.POST,
                                Preference.getString(
                                        view.getContext(),
                                        Constants.SERVER_URL) + Constants.API_PATH + "/subscription/" +
                                        application.getApplicationReleases().get(0).getUuid() + "/devices/uninstall",
                                Preference.getString(view.getContext(), Constants.API_TOKEN),
                                payloadArray,
                                new VolleyResponseListener() {
                                    @Override
                                    public void onError(String message) {
                                        Snackbar snackbar = Snackbar.make(
                                                relativeLayout,
                                                "App uninstallation request failed, please retry",
                                                Snackbar.LENGTH_LONG
                                        );
                                        snackbar.show();
                                    }

                                    @Override
                                    public void onResponse(JSONObject response) {
                                        installButton.setText(Constants.UNINSTALL);
                                        installButton.setBackgroundColor(Color.RED);
                                        Snackbar snackbar = Snackbar.make(
                                                relativeLayout,
                                                "App uninstallation request sent, please wait for" +
                                                        " the notification from server",
                                                Snackbar.LENGTH_LONG
                                        );
                                        snackbar.show();
                                    }
                                });
                    } catch (Exception e) {
                        e.printStackTrace();
                    }
                }
            });
        } else {
            installButton.setText(Constants.INSTALL);
            installButton.setBackgroundColor(ContextCompat.getColor(this, R.color.installButtonColor));
            installButton.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View view) {

                    installButton.setText(Constants.PENDING);
                    installButton.setBackgroundColor(Color.BLUE);
                    Map<String, String> payload = new HashMap<String, String>();
                    payload.put("id", Preference.getString(view.getContext(), Constants.DEVICE_ID));
                    // volley will escape this for you
                    payload.put("type", "android");
                    List<Map<String, String>> payloadArray = new ArrayList<>();
                    payloadArray.add(payload);
                    try {
                        CommonUtils.makeAPIRequest(
                                view.getContext(),
                                Request.Method.POST,
                                Preference.getString(
                                        view.getContext(),
                                        Constants.SERVER_URL) +
                                        Constants.API_PATH + "/subscription/" +
                                        application.getApplicationReleases().get(0).getUuid() + "/devices/install",
                                Preference.getString(view.getContext(), Constants.API_TOKEN),
                                payloadArray,
                                new VolleyResponseListener() {
                                    @Override
                                    public void onError(String message) {
                                        installButton.setText(Constants.INSTALL);
                                        installButton
                                                .setBackgroundColor(
                                                        ContextCompat.getColor(getApplicationContext(),
                                                                R.color.installButtonColor
                                                        ));
                                        Snackbar snackbar = Snackbar.make(
                                                relativeLayout,
                                                "App installation request failed, please retry",
                                                Snackbar.LENGTH_LONG
                                        );
                                        snackbar.show();
                                    }

                                    @Override
                                    public void onResponse(JSONObject response) {
                                        installButton.setText(Constants.INSTALL);
                                        installButton
                                                .setBackgroundColor(
                                                        ContextCompat.getColor(getApplicationContext(),
                                                                R.color.installButtonColor
                                                        ));
                                        Snackbar snackbar = Snackbar.make(
                                                relativeLayout,
                                                "App installation request sent, " +
                                                        "please wait for the notification from server",
                                                Snackbar.LENGTH_LONG
                                        );
                                        snackbar.show();
                                    }
                                });
                    } catch (Exception e) {
                        e.printStackTrace();
                    }
                }
            });
        }
    }

}
