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
package org.wso2.iot.agent.file.browser;

import java.util.ArrayList;

public class FileListItem {

    private String fileName;
    private String type;
    private String size;
    private String lastModified;
    private ArrayList<FileListItem> subfiles;
    private String filePath;

    public FileListItem(String fileName, String type, String size, String filePath) {
        this.fileName = fileName;
        this.type = type;
        this.size = size;
        this.filePath = filePath;
    }

    public FileListItem(String fileName, String type, String size, String lastModified, String filePath) {
        this.fileName = fileName;
        this.type = type;
        this.size = size;
        this.lastModified = lastModified;
        this.filePath = filePath;
    }



    public FileListItem(String fileName, String type, String size, ArrayList<FileListItem> subfiles,String filePath) {
        this.fileName = fileName;
        this.type = type;
        this.size = size;
        this.subfiles = subfiles;
        this.filePath=filePath;
    }

    public FileListItem(String fileName, String type, String size, String lastModified, ArrayList<FileListItem> subfiles, String filePath) {
        this.fileName = fileName;
        this.type = type;
        this.size = size;
        this.lastModified = lastModified;
        this.subfiles = subfiles;
        this.filePath=filePath;
    }

    public String getFilePath() {
        return filePath;
    }

    public void setFilePath(String filePath) {
        this.filePath = filePath;
    }

    public ArrayList<FileListItem> getSubfiles() {
        return subfiles;
    }

    public void setSubfiles(ArrayList<FileListItem> subfiles) {
        this.subfiles = subfiles;
    }

    public String getFileName() {
        return fileName;
    }

    public void setFileName(String fileName) {
        this.fileName = fileName;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public String getSize() {
        return size;
    }

    public void setSize(String size) {
        this.size = size;
    }

    public String getLastModified() {
        return lastModified;
    }

    public void setLastModified(String lastModified) {
        this.lastModified = lastModified;
    }
}
