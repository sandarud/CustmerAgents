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

package org.wso2.iot.agent.beans;

import java.io.Serializable;
import java.nio.charset.Charset;
import java.util.List;

/**
 *  This is used to store details about the settings of the secure browser behaviour.
 */
public class BrowserProperties implements Serializable {

    private static final long serialVersionUID = 7927802716452532182L;
    private static final int DEFAULT_APP_CACHE_MODE = 1;
    private static final int DEFAULT_TEXT_ZOOM = 100;
    private static final int DEFAULT_FONT_SIZE = 16;
    private static final String DEFAULT_TEXT_ENCODING = Charset.defaultCharset().name();

    boolean isBrowserPropertyEnabled;
    private String primaryURL;
    private boolean isTopBarEnabled;
    private boolean isAddressBarEnabled;
    private boolean showBackController;
    private boolean isForwardControllerEnabled;
    private boolean isHomeButtonEnabled;
    private boolean isReloadEnabled;
    private boolean lockToPrimaryURL;
    private boolean isJavascriptEnabled;
    private boolean isTextCopyEnabled;
    private boolean isDownloadsEnabled;
    private boolean isDownloadToSafeFolderEnabled;//TODO: Will need to be implement with file browser
    private boolean isDownloadToExternalSDcard;//TODO: Will need to be implement with file browser
    private boolean isLockedToBrowser;
    private boolean isFormAutoFillEnabled;

    // Enables or disables content URL access within WebView.  Content URL
    // access allows WebView to load content from a content provider installed
    // in the system. The default is enabled.
    private boolean isContentAccessEnabled;

    // Enables or disables file access within WebView.
    // Note that this enables or disables file system access only.
    // Assets and resources are still accessible using file:///android_asset and file:///android_res.
    // File access is enabled by default.
    private boolean isFileAccessAllowed;
    //  Whether JavaScript running in the context of a file scheme URL should be allowed to
    // access content from any origin
    private boolean isAllowedUniversalAccessFromFileURLs;
    // Whether JavaScript running in the context of a file scheme URL should be allowed to
    // access content from other file scheme URLs. if isAllowedUniversalAccessFromFileURLs is true,
    // this value is ignored.
    private boolean isAllowedFileAccessFromFileURLs;
    // true if the WebView should enable Application Caches
    // Note that in order for the Application Caches API to be enabled,
    // a valid database path must also be supplied to setAppCachePath(String).

    private boolean isAppCacheEnabled;
    // A String path to the directory containing Application Caches files.
    // example "/data/data/com.your.package.appname/cache" or Context.getCacheDir()
    private String appCachePath;
    private int cacheMode;

    // whether the WebView should load image resources
    private boolean isLoadsImagesAutomatically;
    // whether the WebView should not load image resources from the network
    private boolean isBlockNetworkImage;
    // true means block network loads by the WebView
    private boolean isBlockNetworkLoads;

    //  if the WebView supports zoom
    private boolean isSupportZoomEnabled;
    //Sets whether the WebView should use its built-in zoom mechanisms
    private boolean isBuiltInZoomControlsEnabled;
    // Sets whether the WebView should display on-screen zoom controls when using
    // the built-in zoom mechanisms.
    private boolean isDisplayZoomControls;

    // Sets the text zoom of the page in percent. The default is 100.
    private int textZoom;

    // 	A non-negative integer between 1 and 72. Any number outside the specified range will be pinned.
    private int defaultFixedFontSize; // Will not be added
    // a non-negative integer between 1 and 72. Any number outside the specified range will be pinned.
    private int defaultFontSize;
    // Sets the default text encoding name to use when decoding html pages. The default is "UTF-8".
    private String defaultTextEncodingName;

    // Not Adding as the web app developer can set it.
    // Sets the fantasy font family name. The default is "fantasy".
    private String fantasyFontFamily;
    // Sets the fixed font family name. The default is "monospace".
    private String fixedFontFamily;
    private String sansSerifFontFamily;
    private String serifFontFamily;
    private String standardFontFamily;


    // true if the WebView should use the database storage API
    private boolean isDatabaseEnabled;
    // Sets whether the DOM storage API is enabled. The default value is false.
    private boolean isDomStorageEnabled;
    // Sets whether Geolocation is enabled. The default is true.
    private boolean geolocationEnabled;
    // Tells JavaScript to open windows automatically. This applies to the JavaScript
    // function window.open(). The default is false.
    private boolean isJavaScriptCanOpenWindowsAutomatically;
    // Sets whether the WebView requires a user gesture to play media. The default is true.
    private boolean isMediaPlaybackRequiresUserGesture;
    // Sets whether Safe Browsing is enabled. Safe Browsing allows WebView to protect against
    // malware and phishing attacks by verifying the links.
    private boolean isSafeBrowsingEnabled;

    // whether to enable support for the viewport meta tag
    private boolean isUseWideViewPort;
    // Sets the WebView's user-agent string. If the string is null or empty,
    // the system default value will be used.
    private String userAgentString;

    private int minimumFontSize; // Will not be adding
    private int minimumLogicalFontSize;// Will not be adding

    private int mixedContentMode;

    private List<String> blacklistedUrls;
    private List<String> whiteListedUrls;
    private boolean isPrivateBrowsingEnabled;

    public static BrowserProperties getDefaultBrowserProperties() {

        BrowserProperties browserProperties = new BrowserProperties();

        browserProperties.setBrowserPropertyEnabled(true);
        //browserProperties.setPrimaryURL("https://www.google.com");
        //everything is listed under top bar
        browserProperties.setTopBarEnabled(false);
        browserProperties.setAddressBarEnabled(false);
        browserProperties.setShowBackController(true);
        browserProperties.setForwardControllerEnabled(true);
        browserProperties.setHomeButtonEnabled(true);
        browserProperties.setReloadEnabled(false);

        browserProperties.setLockToPrimaryURL(true);
        browserProperties.setJavascriptEnabled(true);
        browserProperties.setTextCopyEnabled(false);
        browserProperties.setDownloadsEnabled(false);
        //browserProperties.setDownloadToSafeFolderEnabled(true);
        //browserProperties.setDownloadToExternalSDcard(false);
        browserProperties.setLockedToBrowser(false);
        browserProperties.setFormAutoFillEnabled(false);
        browserProperties.setContentAccessEnabled(false);
        browserProperties.setFileAccessAllowed(false);

        browserProperties.setAllowedUniversalAccessFromFileURLs(false);
        browserProperties.setAllowedFileAccessFromFileURLs(false);


        browserProperties.setAppCacheEnabled(false);
        browserProperties.setAppCachePath("");// only if setAppCacheEnabled true Do not add by default.
        /*
         * LOAD_DEFAULT = -1
         * LOAD_CACHE_ELSE_NETWORK = 1
         * LOAD_NO_CACHE = 2
         * LOAD_CACHE_ONLY = 3
         */
        browserProperties.setCacheMode(DEFAULT_APP_CACHE_MODE);

        browserProperties.setLoadsImagesAutomatically(true);
        browserProperties.setBlockNetworkImage(false);// only if setLoadsImagesAutomatically is true

        browserProperties.setBlockNetworkLoads(false);

        browserProperties.setSupportZoomEnabled(true);
        browserProperties.setDisplayZoomControls(true);

        browserProperties.setTextZoom(DEFAULT_TEXT_ZOOM);
        browserProperties.setDefaultFontSize(DEFAULT_FONT_SIZE);
        browserProperties.setDefaultTextEncodingName(DEFAULT_TEXT_ENCODING);
        browserProperties.setDatabaseEnabled(false);
        browserProperties.setDomStorageEnabled(false);
        browserProperties.setGeolocationEnabled(true);
        browserProperties.setJavaScriptCanOpenWindowsAutomatically(false);
        browserProperties.setMediaPlaybackRequiresUserGesture(true);
        browserProperties.setSafeBrowsingEnabled(true);
        browserProperties.setUseWideViewPort(true);
        browserProperties.setUserAgentString(null);
        /*
         * MIXED_CONTENT_ALWAYS_ALLOW = 0
         * MIXED_CONTENT_NEVER_ALLOW = 1
         * MIXED_CONTENT_COMPATIBILITY_MODE = 2
         */
        browserProperties.setMixedContentMode(1);
        //browserProperties.setBlacklistedUrls(Arrays.asList("facebook.com"));
        //Only one of the 2 is allowed. setBlacklistedUrls or setWhitelistedUrls
        //browserProperties.setWhitelistedUrls(Arrays.asList("facebook.com"));


        return browserProperties;
    }

    public boolean isBrowserPropertyEnabled() {
        return isBrowserPropertyEnabled;
    }

    public void setBrowserPropertyEnabled(boolean browserPropertyEnabled) {
        this.isBrowserPropertyEnabled = browserPropertyEnabled;
    }

    public boolean isPrivateBrowsingEnabled() {
        return isPrivateBrowsingEnabled;
    }

    public void setPrivateBrowsingEnabled(boolean privateBrowsingEnabled) {
        isPrivateBrowsingEnabled = privateBrowsingEnabled;
    }

    public boolean isDownloadToSafeFolderEnabled() {
        return isDownloadToSafeFolderEnabled;
    }

    public void setDownloadToSafeFolderEnabled(boolean downloadToSafeFolderEnabled) {
        isDownloadToSafeFolderEnabled = downloadToSafeFolderEnabled;
    }

    public boolean isDownloadToExternalSDcard() {
        return isDownloadToExternalSDcard;
    }

    public void setDownloadToExternalSDcard(boolean downloadToExternalSDcard) {
        isDownloadToExternalSDcard = downloadToExternalSDcard;
    }

    public boolean isContentAccessEnabled() {
        return isContentAccessEnabled;
    }

    public void setContentAccessEnabled(boolean contentAccessEnabled) {
        this.isContentAccessEnabled = contentAccessEnabled;
    }

    public boolean isFileAccessAllowed() {
        return isFileAccessAllowed;
    }

    public void setFileAccessAllowed(boolean fileAccessAllowed) {
        this.isFileAccessAllowed = fileAccessAllowed;
    }

    public boolean isAllowedFileAccessFromFileURLs() {
        return isAllowedFileAccessFromFileURLs;
    }

    public void setAllowedFileAccessFromFileURLs(boolean allowedFileAccessFromFileURLs) {
        this.isAllowedFileAccessFromFileURLs = allowedFileAccessFromFileURLs;
    }

    public boolean isAllowedUniversalAccessFromFileURLs() {
        return isAllowedUniversalAccessFromFileURLs;
    }

    public void setAllowedUniversalAccessFromFileURLs(boolean allowedUniversalAccessFromFileURLs) {
        this.isAllowedUniversalAccessFromFileURLs = allowedUniversalAccessFromFileURLs;
    }

    public boolean isAppCacheEnabled() {
        return isAppCacheEnabled;
    }

    public void setAppCacheEnabled(boolean appCacheEnabled) {
        this.isAppCacheEnabled = appCacheEnabled;
    }

    public String getAppCachePath() {
        return appCachePath;
    }

    public void setAppCachePath(String appCachePath) {
        this.appCachePath = appCachePath;
    }

    public boolean isBlockNetworkImage() {
        return isBlockNetworkImage;
    }

    public void setBlockNetworkImage(boolean blockNetworkImage) {
        this.isBlockNetworkImage = blockNetworkImage;
    }

    public boolean isBlockNetworkLoads() {
        return isBlockNetworkLoads;
    }

    public void setBlockNetworkLoads(boolean blockNetworkLoads) {
        this.isBlockNetworkLoads = blockNetworkLoads;
    }

    public boolean isLoadsImagesAutomatically() {
        return isLoadsImagesAutomatically;
    }

    public void setLoadsImagesAutomatically(boolean loadsImagesAutomatically) {
        this.isLoadsImagesAutomatically = loadsImagesAutomatically;
    }

    public boolean isBuiltInZoomControlsEnabled() {
        return isBuiltInZoomControlsEnabled;
    }

    public void setBuiltInZoomControlsEnabled(boolean builtInZoomControlsEnabled) {
        this.isBuiltInZoomControlsEnabled = builtInZoomControlsEnabled;
    }

    public boolean isDisplayZoomControls() {
        return isDisplayZoomControls;
    }

    public void setDisplayZoomControls(boolean displayZoomControls) {
        this.isDisplayZoomControls = displayZoomControls;
    }

    public boolean isDatabaseEnabled() {
        return isDatabaseEnabled;
    }

    public void setDatabaseEnabled(boolean databaseEnabled) {
        this.isDatabaseEnabled = databaseEnabled;
    }

    public int getDefaultFixedFontSize() {
        return defaultFixedFontSize;
    }

    public void setDefaultFixedFontSize(int defaultFixedFontSize) {
        this.defaultFixedFontSize = defaultFixedFontSize;
    }

    public int getDefaultFontSize() {
        return defaultFontSize;
    }

    public void setDefaultFontSize(int defaultFontSize) {
        this.defaultFontSize = defaultFontSize;
    }

    public String getDefaultTextEncodingName() {
        return defaultTextEncodingName;
    }

    public void setDefaultTextEncodingName(String defaultTextEncodingName) {
        this.defaultTextEncodingName = defaultTextEncodingName;
    }

    public boolean isDomStorageEnabled() {
        return isDomStorageEnabled;
    }

    public void setDomStorageEnabled(boolean domStorageEnabled) {
        this.isDomStorageEnabled = domStorageEnabled;
    }

    public String getFantasyFontFamily() {
        return fantasyFontFamily;
    }

    public void setFantasyFontFamily(String fantasyFontFamily) {
        this.fantasyFontFamily = fantasyFontFamily;
    }

    public String getFixedFontFamily() {
        return fixedFontFamily;
    }

    public void setFixedFontFamily(String fixedFontFamily) {
        this.fixedFontFamily = fixedFontFamily;
    }

    public boolean isGeolocationEnabled() {
        return geolocationEnabled;
    }

    public void setGeolocationEnabled(boolean geolocationEnabled) {
        this.geolocationEnabled = geolocationEnabled;
    }

    public boolean isJavaScriptCanOpenWindowsAutomatically() {
        return isJavaScriptCanOpenWindowsAutomatically;
    }

    public void setJavaScriptCanOpenWindowsAutomatically(boolean javaScriptCanOpenWindowsAutomatically) {
        this.isJavaScriptCanOpenWindowsAutomatically = javaScriptCanOpenWindowsAutomatically;
    }

    public boolean isMediaPlaybackRequiresUserGesture() {
        return isMediaPlaybackRequiresUserGesture;
    }

    public void setMediaPlaybackRequiresUserGesture(boolean mediaPlaybackRequiresUserGesture) {
        this.isMediaPlaybackRequiresUserGesture = mediaPlaybackRequiresUserGesture;
    }

    public boolean isSafeBrowsingEnabled() {
        return isSafeBrowsingEnabled;
    }

    public void setSafeBrowsingEnabled(boolean safeBrowsingEnabled) {
        this.isSafeBrowsingEnabled = safeBrowsingEnabled;
    }

    public String getSansSerifFontFamily() {
        return sansSerifFontFamily;
    }

    public void setSansSerifFontFamily(String sansSerifFontFamily) {
        this.sansSerifFontFamily = sansSerifFontFamily;
    }

    public String getSerifFontFamily() {
        return serifFontFamily;
    }

    public void setSerifFontFamily(String serifFontFamily) {
        this.serifFontFamily = serifFontFamily;
    }

    public String getStandardFontFamily() {
        return standardFontFamily;
    }

    public void setStandardFontFamily(String standardFontFamily) {
        this.standardFontFamily = standardFontFamily;
    }

    public int getTextZoom() {
        return textZoom;
    }

    public void setTextZoom(int textZoom) {
        this.textZoom = textZoom;
    }

    public boolean isUseWideViewPort() {
        return isUseWideViewPort;
    }

    public void setUseWideViewPort(boolean useWideViewPort) {
        this.isUseWideViewPort = useWideViewPort;
    }

    public String getUserAgentString() {
        return userAgentString;
    }

    public void setUserAgentString(String userAgentString) {
        this.userAgentString = userAgentString;
    }

    public boolean isSupportZoomEnabled() {
        return isSupportZoomEnabled;
    }

    public void setSupportZoomEnabled(boolean supportZoomEnabled) {
        this.isSupportZoomEnabled = supportZoomEnabled;
    }

    public int getMinimumFontSize() {
        return minimumFontSize;
    }

    public void setMinimumFontSize(int minimumFontSize) {
        this.minimumFontSize = minimumFontSize;
    }

    public int getMinimumLogicalFontSize() {
        return minimumLogicalFontSize;
    }

    public void setMinimumLogicalFontSize(int minimumLogicalFontSize) {
        this.minimumLogicalFontSize = minimumLogicalFontSize;
    }

    public int getMixedContentMode() {
        return mixedContentMode;
    }

    public void setMixedContentMode(int mixedContentMode) {
        this.mixedContentMode = mixedContentMode;
    }

    public int getCacheMode() {
        return cacheMode;
    }

    public void setCacheMode(int cacheMode) {
        this.cacheMode = cacheMode;
    }

    public boolean isReloadEnabled() {
        return isReloadEnabled;
    }

    public void setReloadEnabled(boolean reloadEnabled) {
        this.isReloadEnabled = reloadEnabled;
    }

    public boolean isHomeButtonEnabled() {
        return isHomeButtonEnabled;
    }

    public void setHomeButtonEnabled(boolean homeButtonEnabled) {
        this.isHomeButtonEnabled = homeButtonEnabled;
    }

    public boolean isTopBarEnabled() {
        return isTopBarEnabled;
    }

    public void setTopBarEnabled(boolean topBarEnabled) {
        this.isTopBarEnabled = topBarEnabled;
    }

    public boolean isLockedToBrowser() {
        return isLockedToBrowser;
    }

    public void setLockedToBrowser(boolean lockedToBrowser) {
        this.isLockedToBrowser = lockedToBrowser;
    }

    public boolean isFormAutoFillEnabled() {
        return isFormAutoFillEnabled;
    }

    public void setFormAutoFillEnabled(boolean formAutoFillEnabled) {
        this.isFormAutoFillEnabled = formAutoFillEnabled;
    }

    public boolean isDownloadsEnabled() {
        return isDownloadsEnabled;
    }

    public void setDownloadsEnabled(boolean downloadsEnabled) {
        this.isDownloadsEnabled = downloadsEnabled;
    }

    public boolean isTextCopyEnabled() {
        return isTextCopyEnabled;
    }

    public void setTextCopyEnabled(boolean textCopyEnabled) {
        this.isTextCopyEnabled = textCopyEnabled;
    }

    public boolean isJavascriptEnabled() {
        return isJavascriptEnabled;
    }

    public void setJavascriptEnabled(boolean javascriptEnabled) {
        this.isJavascriptEnabled = javascriptEnabled;
    }

    public String getPrimaryURL() {
        return primaryURL;
    }

    public void setPrimaryURL(String primaryURL) {
        this.primaryURL = primaryURL;
    }

    public boolean isAddressBarEnabled() {
        return isAddressBarEnabled;
    }

    public void setAddressBarEnabled(boolean addressBarEnabled) {
        this.isAddressBarEnabled = addressBarEnabled;
    }

    public boolean isShowBackController() {
        return showBackController;
    }

    public void setShowBackController(boolean showBackController) {
        this.showBackController = showBackController;
    }

    public boolean isForwardControllerEnabled() {
        return isForwardControllerEnabled;
    }

    public void setForwardControllerEnabled(boolean forwardControllerEnabled) {
        this.isForwardControllerEnabled = forwardControllerEnabled;
    }

    public boolean isLockToPrimaryURL() {
        return lockToPrimaryURL;
    }

    public void setLockToPrimaryURL(boolean lockToPrimaryURL) {
        this.lockToPrimaryURL = lockToPrimaryURL;
    }

    public List<String> getBlacklistedUrls() {
        return blacklistedUrls;
    }

    public void setBlacklistedUrls(List<String> blacklistedUrls) {
        this.blacklistedUrls = blacklistedUrls;
    }

    public List<String> getWhiteListedUrls() {
        return whiteListedUrls;
    }

    public void setWhiteListedUrls(List<String> whiteListedUrls) {
        this.whiteListedUrls = whiteListedUrls;
    }

    public enum MixedContentMode {
        MIXED_CONTENT_NEVER_ALLOW, MIXED_CONTENT_ALWAYS_ALLOW, MIXED_CONTENT_COMPATIBILITY_MODE
    }

}
