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
    private Map<String, String> fileExtensionOpeningPackages;

    public Map<String, String> getFileExtensionOpeningPackages() {
        return fileExtensionOpeningPackages;
    }

    public void setFileExtensionOpeningPackages(Map<String, String> fileExtensionOpeningPackages) {
        this.fileExtensionOpeningPackages = fileExtensionOpeningPackages;
    }
}
