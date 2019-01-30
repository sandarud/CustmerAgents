/*
 * Copyright (c) 2019, Entgra Pvt Ltd. (http://www.wso2.org) All Rights Reserved.
 *
 * Entgra Pvt Ltd. licenses this file to you under the Apache License,
 * Version 2.0 (the "License"); you may not use this file except
 * in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied. See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */
package org.wso2.iot.agent.activities;

import android.annotation.TargetApi;
import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Build;
import android.support.v7.app.AppCompatActivity;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.view.WindowManager;
import android.webkit.WebResourceRequest;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import org.wso2.iot.agent.R;
import org.wso2.iot.agent.beans.BrowserProperties;
import org.wso2.iot.agent.utils.Constants;

import java.io.IOException;
import java.io.InputStream;
import java.net.MalformedURLException;
import java.net.URL;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * This activity is used to create a secure browser instance.
 * TODO: Register the activity to accept URLS,(intent-filter to act as a standalone browser)
 */
public class SecureBrowserActivity extends AppCompatActivity {
    TextView secretExit;
    private int kioskExit;
    WebView wwBrowser;
    ProgressBar pbPageLoadProgress;
    BrowserProperties browserProperties;
    private final String TAG = SecureBrowserActivity.class.getSimpleName();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_secure_browser);
        secretExit =  findViewById(R.id.ttSecreatExit);
        wwBrowser = findViewById(R.id.wwBrowser);
        pbPageLoadProgress = findViewById(R.id.pbPageLoadProgress);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        Intent passedData = getIntent();
        browserProperties = (BrowserProperties) passedData
                .getSerializableExtra(Constants.KIOSK.KIOSK_BROWSER_DATA);
        initializeWebView((BrowserProperties) passedData
                .getSerializableExtra(Constants.KIOSK.KIOSK_BROWSER_DATA));
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            startLockTask();
        }
        setSecretExitVisibility();
    }

    /**
     * Setting up the webview and its initial configurations
     *
     * @param browserProperties configurations of the webview.
     */
    private void initializeWebView(final BrowserProperties browserProperties) {
        if (browserProperties != null) {
            wwBrowser.getSettings().setJavaScriptEnabled(browserProperties.isJavascriptEnabled());
            wwBrowser.getSettings().setLoadWithOverviewMode(true);
            wwBrowser.getSettings().setUseWideViewPort(true);
            wwBrowser.setWebViewClient(new WebViewClient() {

                @TargetApi(Build.VERSION_CODES.LOLLIPOP)
                @Override
                public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                    String primaryURL = null;
                    try {
                        primaryURL = new URL(browserProperties.getPrimaryURL()).getHost();
                    } catch (MalformedURLException e) {
                        Log.i(TAG, "Could not parse the primary URL :"
                                + browserProperties.getPrimaryURL());
                    }

                    // The only URL that is allowed is the primary URL.
                    // This is equal to primary URL being the only whitelistedURL.
                    if (browserProperties.isLockToPrimaryURL()) {
                        browserProperties.setWhiteListedUrls(Arrays.asList(primaryURL));
                    }

                    // Checking if the URL requested is a whitelisted one.
                    // There can only be whitelisted or blacklisted URLs; Not both.
                    if (browserProperties.getWhiteListedUrls() != null
                            && browserProperties.getWhiteListedUrls().size() > 0) {
                        boolean isNewURLWhitelisted = false;
                        List<String> whitelistedURLs = new ArrayList<>(browserProperties.getWhiteListedUrls());
                        whitelistedURLs.add(primaryURL);
                        for (String whitelistedURL : whitelistedURLs) {
                            if (Uri.parse(request.getUrl().toString()).getHost()
                                    .endsWith(whitelistedURL)) {
                                isNewURLWhitelisted = true;
                                break;
                            }
                        }

                        // If the URL being loaded is not a whitelisted one, show the error screen.
                        if (!isNewURLWhitelisted) {
                            wwBrowser.loadData(getErrorPage(), "text/html", null);
                        }
                    } else if (browserProperties.getBlacklistedUrls() != null) {
                        // Checking if the URL requested is a blacklisted one.
                        for (String blacklistedURL : browserProperties.getBlacklistedUrls()) {
                            if (Uri.parse(request.getUrl().toString()).getHost()
                                    .endsWith(blacklistedURL)) {
                                wwBrowser.loadData(getErrorPage(), "text/html", null);
                            }
                        }
                    }

//                TODO: To be used for handling downloads
//                if(Uri.parse(request.getUrl().toString()).getScheme().equals("file")) {
//                    //The current WebView handles the url.
//                    return false;
//                }

                    Log.i(TAG, "Loading url :" + request.getUrl().toString());
                    return false;
                }

                @Override
                public void onPageStarted(WebView view, String url, Bitmap favicon) {
                    pbPageLoadProgress.setVisibility(View.VISIBLE);
                    super.onPageStarted(view, url, favicon);
                }

                @Override
                public void onPageFinished(WebView view, final String url) {
                    pbPageLoadProgress.setVisibility(View.GONE);
                    Log.i(TAG, "Loading url :" + url + " is complete!");
                }
            });
            wwBrowser.loadUrl(browserProperties.getPrimaryURL());
        }
    }

    /**
     * @return Error page HTML to be displayed for policy violations related to
     * whitelisting and blacklisting on the URLs
     */
    private String getErrorPage() {
        try {
            InputStream is = getAssets().open("error.html");
            int size = is.available();

            byte[] buffer = new byte[size];
            is.read(buffer);
            is.close();

            String str = new String(buffer);
            return str.replace("PlaceHolderURL", browserProperties.getPrimaryURL());
        } catch (IOException e) {
            Log.e(TAG, "error while reading error html file");
        }
        return null;
    }

    /**
     *  Under debug mode, user can click on the exit button on top for 6 times to exit the browser.
     */
    private void setSecretExitVisibility() {
        if (Constants.COSU_SECRET_EXIT) {
            secretExit.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    kioskExit++;
                    if (kioskExit == 6) {
                        Toast.makeText(SecureBrowserActivity.this, getString(R.string.secret_exit_warning),
                                Toast.LENGTH_LONG).show();

                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                            stopLockTask();
                        }
                        finish();
                    }
                }
            });
        }
    }
}
