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
import java.util.List;

/**
 *  This is used to store details about the settings of the secure browser behaviour.
 */
public class BrowserProperties implements Serializable {

    private static final long serialVersionUID = 7927802716452532182L;
    String primaryURL;
    boolean isTopBarEnabled;
    boolean isAddressBarEnabled;
    boolean showBackController;
    boolean isForwardControllerEnabled;
    boolean isReloadEnabled;
    boolean isHomeButtonEnabled;
    boolean lockToPrimaryURL;
    boolean isJavascriptEnabled;
    boolean isTextCopyEnabled;
    boolean isDownloadsEnabled;// TODO
    boolean isDownloadToSafeFolderEnabled;
    boolean isDownloadToExternalSDcard;
    boolean isLockedToBrowser;
    boolean isFormAutoFillEnabled;
    //Enables or disables content URL access within WebView.  Content URL
    //access allows WebView to load content from a content provider installed
    //in the system. The default is enabled.
    boolean isContentAccessEnabled;//TODO

    List<String> blacklistedUrls;
    List<String> whiteListedUrls;

    public boolean isReloadEnabled() {
        return isReloadEnabled;
    }

    public void setReloadEnabled(boolean reloadEnabled) {
        isReloadEnabled = reloadEnabled;
    }

    public boolean isHomeButtonEnabled() {
        return isHomeButtonEnabled;
    }

    public void setHomeButtonEnabled(boolean homeButtonEnabled) {
        isHomeButtonEnabled = homeButtonEnabled;
    }

    public boolean isTopBarEnabled() {
        return isTopBarEnabled;
    }

    public void setTopBarEnabled(boolean topBarEnabled) {
        isTopBarEnabled = topBarEnabled;
    }

    public boolean isLockedToBrowser() {
        return isLockedToBrowser;
    }

    public void setLockedToBrowser(boolean lockedToBrowser) {
        isLockedToBrowser = lockedToBrowser;
    }

    public boolean isFormAutoFillEnabled() {
        return isFormAutoFillEnabled;
    }

    public void setFormAutoFillEnabled(boolean formAutoFillEnabled) {
        isFormAutoFillEnabled = formAutoFillEnabled;
    }

    public boolean isDownloadsEnabled() {
        return isDownloadsEnabled;
    }

    public void setDownloadsEnabled(boolean downloadsEnabled) {
        isDownloadsEnabled = downloadsEnabled;
    }

    public boolean isTextCopyEnabled() {
        return isTextCopyEnabled;
    }

    public void setTextCopyEnabled(boolean textCopyEnabled) {
        isTextCopyEnabled = textCopyEnabled;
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

}
