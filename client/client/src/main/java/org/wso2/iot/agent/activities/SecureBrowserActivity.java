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
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.support.v4.content.FileProvider;
import android.support.v7.app.AppCompatActivity;
import android.os.Bundle;
import android.util.Log;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;

import android.webkit.CookieManager;
import android.webkit.DownloadListener;
import android.webkit.URLUtil;
import android.webkit.WebResourceRequest;
import android.webkit.WebStorage;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.webkit.WebViewDatabase;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.RelativeLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.android.volley.DefaultRetryPolicy;
import com.android.volley.NetworkResponse;
import com.android.volley.Request;
import com.android.volley.RequestQueue;
import com.android.volley.Response;
import com.android.volley.VolleyError;
import com.android.volley.toolbox.HttpHeaderParser;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.google.gson.Gson;

import org.wso2.iot.agent.R;
import org.wso2.iot.agent.api.InputStreamVolleyRequest;
import org.wso2.iot.agent.beans.BrowserProperties;
import org.wso2.iot.agent.beans.KioskProfile;
import org.wso2.iot.agent.beans.Operation;
import org.wso2.iot.agent.file.browser.FileBrowserActivity;
import org.wso2.iot.agent.file.browser.FileBrowserRules;
import org.wso2.iot.agent.file.browser.FileBrowserUtils;
import org.wso2.iot.agent.proxy.IDPTokenManagerException;
import org.wso2.iot.agent.proxy.utils.ServerUtilities;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;
import org.wso2.iot.agent.utils.StreamHandler;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.MalformedURLException;
import java.net.URL;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static com.android.volley.DefaultRetryPolicy.DEFAULT_BACKOFF_MULT;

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
    Context context;
    private final String TAG = SecureBrowserActivity.class.getSimpleName();

    private static final int BUFFER_SIZE = 1024;
    private static final int READ_FAILED = -1;
    private static final int BUFFER_OFFSET = 0;
    private static InputStreamVolleyRequest volleyDownloadRequest;
    BroadcastReceiver receiver;
    Handler idleTimerHandler;
    Runnable idleTimer;
    KioskProfile kioskProfile;
    private float idleTime = 30;
    private boolean isIdleGraphicsEnabled = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_secure_browser);
        context = this.getApplicationContext();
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
        setSecretExitVisibility();

        idleTimerHandler = new Handler();
        idleTimer = new Runnable() {
            @Override
            public void run() {
                if (isIdleGraphicsEnabled) {
                    Intent kioskVideoAct = new Intent(SecureBrowserActivity.this,
                            KioskVideoActivity.class);
                    startActivity(kioskVideoAct);
                    stopHandler();
                }
            }
        };
    }

    /**
     * Setting up the webview and its initial configurations
     *
     * @param browserProperties configurations of the webview.
     */
    private void initializeWebView(final BrowserProperties browserProperties) {
        receiver = new ResponseReceiver();
        IntentFilter filter = new IntentFilter();
        filter.addAction(Constants.PreferenceCOSUProfile.COSU_PROFILE_UPDATED_INTENT);
        registerReceiver(receiver, filter);
        initializeBrowserProperties();
    }

    private void initializeBrowserProperties() {
        if (browserProperties != null) {
            wwBrowser.getSettings().setAllowContentAccess(browserProperties.isContentAccessEnabled());
            wwBrowser.getSettings().setAllowFileAccess(browserProperties.isFileAccessAllowed());
            wwBrowser.getSettings().setAllowFileAccessFromFileURLs(browserProperties.
                    isAllowedFileAccessFromFileURLs());
            wwBrowser.getSettings().setAppCacheEnabled(browserProperties.isAppCacheEnabled());
            if (browserProperties.isAppCacheEnabled()) {
                if (browserProperties.getAppCachePath() == null
                        || browserProperties.getAppCachePath().isEmpty()) {
                    Log.e(TAG, "App cache is enabled but the cache path is not defined.");
                } else {
                    wwBrowser.getSettings().setAppCachePath(browserProperties.getAppCachePath());
                }
            }

            if (browserProperties.getCacheMode() == -1 || (browserProperties.getCacheMode() > 0
                    && browserProperties.getCacheMode() < 4)) {
                wwBrowser.getSettings().setCacheMode(browserProperties.getCacheMode());
            }

            wwBrowser.getSettings().setLoadsImagesAutomatically(browserProperties
                    .isLoadsImagesAutomatically());
            if (browserProperties.isLoadsImagesAutomatically()) {
                wwBrowser.getSettings().setBlockNetworkImage(browserProperties.isBlockNetworkImage());
            }
            wwBrowser.getSettings().setBlockNetworkLoads(browserProperties.isBlockNetworkLoads());
            wwBrowser.getSettings().setSupportZoom(browserProperties.isSupportZoomEnabled());

            if (browserProperties.isSupportZoomEnabled()) {
                wwBrowser.getSettings().setDisplayZoomControls(browserProperties
                        .isDisplayZoomControls());
                if (browserProperties.isDisplayZoomControls()) {
                    wwBrowser.getSettings().setBuiltInZoomControls(browserProperties
                            .isBuiltInZoomControlsEnabled());
                }
            }

            if (browserProperties.getTextZoom() == 0) {
                browserProperties.setTextZoom(100); //default is 100
            }
            wwBrowser.getSettings().setTextZoom(browserProperties.getTextZoom());

            if (browserProperties.getDefaultFontSize() < 1
                    || browserProperties.getDefaultFontSize() > 72) {
                browserProperties.setDefaultFontSize(16);
            }
            wwBrowser.getSettings().setDefaultFontSize(browserProperties.getDefaultFontSize());

            if (browserProperties.getDefaultTextEncodingName() != null
                    && !browserProperties.getDefaultTextEncodingName().isEmpty()) {
                wwBrowser.getSettings().setDefaultTextEncodingName(browserProperties
                        .getDefaultTextEncodingName());
            }

            wwBrowser.getSettings().setDatabaseEnabled(browserProperties.isDatabaseEnabled());
            wwBrowser.getSettings().setDomStorageEnabled(browserProperties.isDomStorageEnabled());
            wwBrowser.getSettings().setGeolocationEnabled(browserProperties.isGeolocationEnabled());
            wwBrowser.getSettings().setJavaScriptCanOpenWindowsAutomatically(browserProperties
                    .isJavaScriptCanOpenWindowsAutomatically());
            wwBrowser.getSettings().setMediaPlaybackRequiresUserGesture(browserProperties
                    .isMediaPlaybackRequiresUserGesture());
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                wwBrowser.getSettings().setSafeBrowsingEnabled(browserProperties
                        .isSafeBrowsingEnabled());
            }
            wwBrowser.getSettings().setUseWideViewPort(browserProperties.isUseWideViewPort());

            if ((browserProperties.getUserAgentString() != null
                    && !browserProperties.getUserAgentString().isEmpty())) {
                wwBrowser.getSettings().setUserAgentString(browserProperties.getUserAgentString());
            }

            // Valid 0,1,2
            if(browserProperties.getMixedContentMode() >= 0
                    && browserProperties.getMixedContentMode() < 3) {
                wwBrowser.getSettings().setMixedContentMode(browserProperties.getMixedContentMode());
            }

            if (browserProperties.isTopBarEnabled() || Constants.COSU_SECRET_EXIT) {
                rlTopBar.setVisibility(View.VISIBLE);
                if (!browserProperties.isHomeButtonEnabled()) {
                    ivHome.setVisibility(View.GONE);
                } else {
                    ivHome.setVisibility(View.VISIBLE);
                }
                if (!browserProperties.isAddressBarEnabled()) {
                    etAddress.setVisibility(View.GONE);
                } else {
                    etAddress.setVisibility(View.VISIBLE);
                }
                if (!browserProperties.isForwardControllerEnabled()) {
                    ivForward.setVisibility(View.GONE);
                } else {
                    ivForward.setVisibility(View.VISIBLE);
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
                        List<String> whitelistedURLs = new ArrayList<>(browserProperties
                                .getWhiteListedUrls());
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

            wwBrowser.setDownloadListener(new DownloadListener() {
                @Override
                public void onDownloadStart(String url, String userAgent, String contentDisposition, String mimeType, long contentLength) {
                    if (browserProperties.isDownloadsEnabled()) {
                        download(url, URLUtil.guessFileName(url, contentDisposition, mimeType), userAgent);
                        Toast.makeText(getApplicationContext(), "Downloading File",
                                Toast.LENGTH_SHORT).show();
                    }
                }

            });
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
                if (browserProperties.isHomeButtonEnabled()) {
                    wwBrowser.loadUrl(browserProperties.getPrimaryURL());
                }
            }
        });

        kioskProfile = getSavedCOSUPolicyOperation();
        if (kioskProfile != null) {
            if (kioskProfile.getDeviceGlobalConfigurations() != null) {
                idleTime = kioskProfile.getDeviceGlobalConfigurations().getIdleTimeout();
                isIdleGraphicsEnabled = kioskProfile.getDeviceGlobalConfigurations().getIsIdleGraphicsEnabled();
            }
        }
    }

    private KioskProfile getSavedCOSUPolicyOperation() {
        String payload = Preference.getString(context, Constants.PreferenceFlag.APPLIED_POLICY);
        ObjectMapper mapper = new ObjectMapper();
        mapper.configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
        mapper.configure(SerializationFeature.FAIL_ON_EMPTY_BEANS, false);

        try {
            if (payload != null) {
                List<Operation> operations = mapper.readValue(
                        payload,
                        mapper.getTypeFactory().constructCollectionType(List.class,
                                org.wso2.iot.agent.beans.Operation.class));
                for (org.wso2.iot.agent.beans.Operation operation : operations) {
                    if ((operation.getCode().equals(Constants.Operation.COSU_PROFILE_POLICY))) {
                        Gson operationPayload = new Gson();
                        return operationPayload.fromJson(operation.getPayLoad().toString(),
                                KioskProfile.class);
                    }
                }
            }

        } catch (IOException e) {
            Log.e(TAG, "Error occurred while parsing the saved policy operation.", e);
        }
        return null;
    }

    @Override
    public void onUserInteraction() {
        super.onUserInteraction();
        stopHandler();
        startHandler();
    }

    public void stopHandler() {
        idleTimerHandler.removeCallbacks(idleTimer);
    }

    public void startHandler() {
        idleTimerHandler.postDelayed(idleTimer, (long) idleTime * 1000);
    }

    private void download(final String url, final String fileName, final String userAgent) {
        // Cannot user download manager as it doesn't allow to save file to app internal storage.

        final String dirPath = FileBrowserUtils.getBaseSecureFolderPath(this);

        final String savePath = dirPath + File.separator + fileName;
        Log.e(TAG, savePath);
        RequestQueue queue = null;
        try {
            queue = ServerUtilities.getCertifiedHttpClient();
        } catch (IDPTokenManagerException e) {
            Log.e(TAG, "Failed to retrieve HTTP client", e);
        }

        volleyDownloadRequest = new InputStreamVolleyRequest(Request.Method.GET, url,
                new Response.Listener<byte[]>() {
                    @Override
                    public void onResponse(byte[] response) {
                        if (response != null) {
                            FileOutputStream outStream = null;
                            InputStream inStream = null;
                            try {
                                final File outputFile = new File(savePath);
                                outStream = new FileOutputStream(outputFile);
                                inStream = new ByteArrayInputStream(response);

                                byte[] buffer = new byte[BUFFER_SIZE];
                                int lengthFile;

                                while ((lengthFile = inStream.read(buffer)) != READ_FAILED) {
                                    outStream.write(buffer, BUFFER_OFFSET, lengthFile);
                                }
                                Log.i(TAG, "download complete");
//                                showFileBrowser();
                            } catch (IOException e) {
                                Log.e(TAG, "File download/save failure.", e);
                            } finally {
                                StreamHandler.closeOutputStream(outStream, TAG);
                                StreamHandler.closeInputStream(inStream, TAG);
                            }
                        } else {
                            Log.i(TAG, "download failed");
                        }
                        volleyDownloadRequest = null;
                    }
                },
                new Response.ErrorListener() {
                    @Override
                    public void onErrorResponse(VolleyError error) {
                        Log.e(TAG, error.toString());
                        volleyDownloadRequest = null;
                    }
                }, null)
        {
            @Override
            public Map<String, String> getHeaders() {
                Map<String, String> headers = new HashMap<>();
                headers.put("Accept", "*/*");
                String cookies = CookieManager.getInstance().getCookie(url +
                        File.separator + fileName);
                headers.put("cookie", cookies);
                headers.put("User-Agent", userAgent);
                return headers;
            }

            @Override
            protected Response<byte[]> parseNetworkResponse(NetworkResponse response) {
                //Pass the response data here
                if (response.statusCode == 200) {
                    return Response.success(response.data, HttpHeaderParser.parseCacheHeaders(response));
                } else {
                    VolleyError error = new VolleyError("Invalid application file URL.");
                    return Response.error(error);
                }
            }
        };

        volleyDownloadRequest.setRetryPolicy(new DefaultRetryPolicy(10000, 5, DEFAULT_BACKOFF_MULT) {
            public void retry(VolleyError error) throws VolleyError {
                String message = "Download failed due to '" + error.toString() +
                        "'. Retrying to download again. Attempt: " + getCurrentRetryCount();
                Log.w(TAG, message);
                super.retry(error);
            }
        });

        if (queue != null) {
            queue.add(volleyDownloadRequest);
        } else {
            Log.e(TAG, "Volly queue unavailable");
        }
    }

    private void displayFile(File outputFile) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            Intent intent = new Intent();
            intent.setAction(Intent.ACTION_VIEW);
            Uri apkURI = FileProvider.getUriForFile(context,
                    Constants.AGENT_PACKAGE + ".provider", outputFile);
            intent.setData(apkURI);
            intent.setFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                    | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
            startActivity(intent);
        } else {
            Intent intent = new Intent(Intent.ACTION_VIEW);
            Uri fileUri = Uri.fromFile(outputFile);
            intent.setDataAndType(fileUri, "application/pdf");
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(intent);
        }
    }

    private void showFileBrowser() {
        Intent intent = new Intent(this, FileBrowserActivity.class);
        FileBrowserRules fileBrowserRules = new FileBrowserRules();
        Map<String,String> fileExtensionOpeningPackages = new HashMap<>();
        fileExtensionOpeningPackages.put("pdf", "com.google.android.apps.docs");
        fileBrowserRules.setFileExtensionOpeningPackages(fileExtensionOpeningPackages);
        fileBrowserRules.setFileExtensionOpeningPackages(fileExtensionOpeningPackages);
        intent.putExtra(Constants.FILE_BROWSER.FILE_BROWSER_DATA, fileBrowserRules);
        startActivity(intent);
    }

    @Override
    public void onBackPressed() {
        if (browserProperties.isShowBackController()) {
            if (wwBrowser.canGoBack()) {
                wwBrowser.goBack();
            } else if (!browserProperties.isLockedToBrowser()) {
                super.onBackPressed();
            }
        } else if (!browserProperties.isLockedToBrowser()) {
            super.onBackPressed();
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP
                && browserProperties.isLockedToBrowser()) {
            startLockTask();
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

    public class ResponseReceiver extends BroadcastReceiver {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (intent.getAction()
                    .equals(Constants.PreferenceCOSUProfile.COSU_PROFILE_UPDATED_INTENT)) {
                KioskProfile kioskProfile = (KioskProfile) intent
                        .getSerializableExtra(Constants.PreferenceCOSUProfile.KIOSK_PROFILE_DATA);
                if (kioskProfile != null) {
                    browserProperties = kioskProfile
                            .getEffectiveBrowserProperties(browserProperties.getPrimaryURL());
                    initializeBrowserProperties();
                }
            }
        }
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        if (browserProperties.isPrivateBrowsingEnabled()) {
            wwBrowser.clearCache(true);
            wwBrowser.clearFormData();
            wwBrowser.clearHistory();
            wwBrowser.clearSslPreferences();
            CookieManager.getInstance().removeAllCookies(null);
            WebViewDatabase.getInstance(context).clearFormData();
            WebViewDatabase.getInstance(context).clearHttpAuthUsernamePassword();
            WebStorage.getInstance().deleteAllData();
        }

        if (receiver != null) {
            unregisterReceiver(receiver);
        }
    }
}
