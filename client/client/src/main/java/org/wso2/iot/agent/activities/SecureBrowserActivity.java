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
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Build;
import android.support.v7.app.AppCompatActivity;
import android.os.Bundle;
import android.util.Log;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.webkit.WebResourceRequest;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.RelativeLayout;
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
    ImageView secretExit;
    private int kioskExit;
    WebView wwBrowser;
    ProgressBar pbPageLoadProgress;
    BrowserProperties browserProperties;
    RelativeLayout rlTopBar;
    ImageView ivHome;
    EditText etAddress;
    ImageView ivForward;
    private final String TAG = SecureBrowserActivity.class.getSimpleName();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_secure_browser);
        secretExit = findViewById(R.id.ivSecreatExit);
        wwBrowser = findViewById(R.id.wwBrowser);
        rlTopBar = findViewById(R.id.rlTopBar);
        ivHome = findViewById(R.id.ivHome);
        etAddress = findViewById(R.id.etAddress);
        ivForward = findViewById(R.id.ivForward);
        pbPageLoadProgress = findViewById(R.id.pbPageLoadProgress);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        Intent passedData = getIntent();
        browserProperties = (BrowserProperties) passedData
                .getSerializableExtra(Constants.KIOSK.KIOSK_BROWSER_DATA);
        initializeWebView((BrowserProperties) passedData
                .getSerializableExtra(Constants.KIOSK.KIOSK_BROWSER_DATA));
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP
                && browserProperties.isLockedToBrowser()) {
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
            if (browserProperties.isTopBarEnabled() || Constants.COSU_SECRET_EXIT) {
                rlTopBar.setVisibility(View.VISIBLE);
                if (!browserProperties.isHomeButtonEnabled()) {
                    ivHome.setVisibility(View.GONE);
                }
                if (!browserProperties.isAddressBarEnabled()) {
                    etAddress.setVisibility(View.GONE);
                }
                if (!browserProperties.isForwardControllerEnabled()) {
                    ivForward.setVisibility(View.GONE);
                }
            } else {
                rlTopBar.setVisibility(View.GONE);
            }
            wwBrowser.getSettings().setJavaScriptEnabled(browserProperties.isJavascriptEnabled());
            wwBrowser.getSettings().setSaveFormData(browserProperties.isFormAutoFillEnabled());
            if (!browserProperties.isTextCopyEnabled()) {
                wwBrowser.setOnLongClickListener(new View.OnLongClickListener() {
                    @Override
                    public boolean onLongClick(View v) {
                        return true; // no more action is needed. Event is consumed.
                    }
                });
                wwBrowser.setLongClickable(false);
            }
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
                    etAddress.setText(url);
                    super.onPageStarted(view, url, favicon);
                }

                @Override
                public void onPageFinished(WebView view, final String url) {
                    pbPageLoadProgress.setVisibility(View.GONE);
                    Log.i(TAG, "Loading url :" + url + " is complete!");
                }
            });

            etAddress.setOnEditorActionListener(new TextView.OnEditorActionListener() {
                @Override
                public boolean onEditorAction(TextView v, int actionId, KeyEvent event) {
                    if (((event != null && (event.getKeyCode() == KeyEvent.KEYCODE_ENTER)) ||
                            (actionId == EditorInfo.IME_ACTION_DONE)) &&
                            etAddress.getText() != null
                            && !etAddress.getText().toString().isEmpty()) {
                        String url = etAddress.getText().toString();
                        //WebView cannot work without protocol.
                        if (!url.contains("://")) {
                            url = "https://" + url;
                        }

                        if (wwBrowser.getUrl().equalsIgnoreCase(url)) {
                            // Trying to reload.
                            if (browserProperties.isReloadEnabled()) {

                                wwBrowser.loadUrl(url);
                            } else {
                                Toast.makeText(getApplicationContext(), getApplicationContext()
                                                .getResources().
                                                        getString(R.string.toast_message_disabled_reload),
                                        Toast.LENGTH_LONG).show();
                            }
                        } else {

                            wwBrowser.loadUrl(url);
                        }
                        etAddress.setText(url);
                        // Hiding keyboard on enter press.
                        InputMethodManager in = (InputMethodManager) getSystemService(Context
                                .INPUT_METHOD_SERVICE);
                        if (v.hasFocus()) {
                            in.hideSoftInputFromWindow(v.getWindowToken(),
                                    InputMethodManager.HIDE_NOT_ALWAYS);
                        }
                        return true;
                    }
                    return false;
                }
            });
            etAddress.setText(browserProperties.getPrimaryURL());
            wwBrowser.loadUrl(browserProperties.getPrimaryURL());
        }

        ivForward.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                if (wwBrowser.canGoForward()) {
                    wwBrowser.goForward();
                }

            }
        });

        ivHome.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                wwBrowser.loadUrl(browserProperties.getPrimaryURL());
            }
        });
    }

    @Override
    public void onBackPressed() {
        if (browserProperties.isShowBackController()) {
            if (wwBrowser.canGoBack()) {
                wwBrowser.goBack();
            } else if (Constants.ALLOW_MULTIPLE_APPS_IN_COSU_MODE) {
                super.onBackPressed();
            }
        } else if (Constants.ALLOW_MULTIPLE_APPS_IN_COSU_MODE) {
            super.onBackPressed();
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
     * Under debug mode, user can click on the exit button on top for 6 times to exit the browser.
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
