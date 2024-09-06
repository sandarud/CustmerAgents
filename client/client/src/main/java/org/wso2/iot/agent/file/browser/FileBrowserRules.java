/*
 * Copyright (c) 2019, Entgra (Pvt) Ltd. (http://www.entgra.io) All Rights Reserved.
 *
 * Entgra (Pvt) Ltd. licenses this file to you under the Apache License,
 * Version 2.0 (the "License"); you may not use this file except
 * in compliance with the License.
 * You may obtain a copy of the License at
 *
 *    http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied. See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */
package org.wso2.iot.agent.file.browser;

import java.io.Serializable;
import java.util.Map;

public class FileBrowserRules implements Serializable {

    private static final long serialVersionUID = 7937802566452532182L;

    // defines which package should be used to open a given file extension.
    // Example key pdf and value adobe package name
    private Map<String, String> fileExtensionOpeningPackages;
    // Disallow/Allow the ability to take screenshots of the encrypted folder screen
    private boolean disallowFolderScreenshots;
    // User cannot delete files if set
    private boolean disallowFileDelete;
    // User cannot rename files if set
    private boolean disallowFileRename;
    // The PIN code used to access the folder will have maximum number of days to expire
    private int maximumPINCodeAge;
    // Minimum characters in the PIN
    private int minimumPINLength;
    // Maximum attempts before the folder is wiped
    private int maximumAttemptsBeforeWipe;
    // Is biometric authentication allowed to be used
    private boolean isBiometricAllowed;
    // requirement to have auto encryption
    private boolean isAutoEncryptionNeeded;
    // Number of minutes till the files which are decrypted becomes automatically encrypted
    private long autoEncryptTime;
    // Allowed time to start accessing the folder (example office start time)
    private String folderAllowedTimeStart;
    // End of allowed time to start accessing the folder (example office start time)
    private String folderAllowedTimeEnd;
    // Allowed time to start accessing the folder (example office start time)
    private String folderAllowedDaysOfWeek;
    // Maximum attempts before the folder is wiped

    public boolean isDisallowFolderScreenshots() {
        return disallowFolderScreenshots;
    }

    public void setDisallowFolderScreenshots(boolean disallowFolderScreenshots) {
        this.disallowFolderScreenshots = disallowFolderScreenshots;
    }

    public boolean isDisallowFileDelete() {
        return disallowFileDelete;
    }

    public void setDisallowFileDelete(boolean disallowFileDelete) {
        this.disallowFileDelete = disallowFileDelete;
    }

    public boolean isDisallowFileRename() {
        return disallowFileRename;
    }

    public void setDisallowFileRename(boolean disallowFileRename) {
        this.disallowFileRename = disallowFileRename;
    }

    public int getMaximumPINCodeAge() {
        return maximumPINCodeAge;
    }

    public void setMaximumPINCodeAge(int maximumPINCodeAge) {
        this.maximumPINCodeAge = maximumPINCodeAge;
    }

    public int getMinimumPINLength() {
        return minimumPINLength;
    }

    public void setMinimumPINLength(int minimumPINLength) {
        this.minimumPINLength = minimumPINLength;
    }

    public int getMaximumAttemptsBeforeWipe() {
        return maximumAttemptsBeforeWipe;
    }

    public void setMaximumAttemptsBeforeWipe(int maximumAttemptsBeforeWipe) {
        this.maximumAttemptsBeforeWipe = maximumAttemptsBeforeWipe;
    }

    public boolean isBiometricAllowed() {
        return isBiometricAllowed;
    }

    public void setBiometricAllowed(boolean biometricAllowed) {
        isBiometricAllowed = biometricAllowed;
    }

    public long getAutoEncryptTime() {
        return autoEncryptTime;
    }

    public void setAutoEncryptTime(long autoEncryptTime) {
        this.autoEncryptTime = autoEncryptTime;
    }

    public String getFolderAllowedTimeStart() {
        return folderAllowedTimeStart;
    }

    public void setFolderAllowedTimeStart(String folderAllowedTimeStart) {
        this.folderAllowedTimeStart = folderAllowedTimeStart;
    }

    public String getFolderAllowedTimeEnd() {
        return folderAllowedTimeEnd;
    }

    public void setFolderAllowedTimeEnd(String folderAllowedTimeEnd) {
        this.folderAllowedTimeEnd = folderAllowedTimeEnd;
    }

    public String getFolderAllowedDaysOfWeek() {
        return folderAllowedDaysOfWeek;
    }

    public void setFolderAllowedDaysOfWeek(String folderAllowedDaysOfWeek) {
        this.folderAllowedDaysOfWeek = folderAllowedDaysOfWeek;
    }

    public Map<String, String> getFileExtensionOpeningPackages() {
        return fileExtensionOpeningPackages;
    }

    public void setFileExtensionOpeningPackages(Map<String, String> fileExtensionOpeningPackages) {
        this.fileExtensionOpeningPackages = fileExtensionOpeningPackages;
    }

    public boolean isAutoEncryptionNeeded() {
        return isAutoEncryptionNeeded;
    }

    public void setAutoEncryptionNeeded(boolean autoEncryptionNeeded) {
        isAutoEncryptionNeeded = autoEncryptionNeeded;
    }
}
