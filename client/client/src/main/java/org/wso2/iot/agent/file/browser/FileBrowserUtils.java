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

import android.content.Context;
import android.os.Environment;
import android.util.Log;

import java.io.File;
import java.text.DecimalFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.List;

public final class FileBrowserUtils {

    public static ArrayList<FileListItem> getFileAndFolders(String path) {
        ArrayList<FileListItem> fileListItems = new ArrayList<>();
        String folderSize;
        Date lastModDate;
        String lastModifiedDate;
        String[] dates;
        String lastMod;
        File folder = new File(path);
        if (folder.isDirectory()) {
            File[] filesInFolder = folder.listFiles();
            if (filesInFolder != null && filesInFolder.length != 0) {
                for (File file : filesInFolder) { //For each of the entries do:
                    lastModDate = new Date(file.lastModified());
                    lastModifiedDate = lastModDate.toString();
                    dates = lastModifiedDate.split(" ");
                    lastMod = dates[1] + " " + dates[2] + " " + dates[5];
                    if (file.isDirectory()) { //check that it's not a dir
                        ArrayList<FileListItem> filesInSubFolder = new ArrayList<>();
                        filesInSubFolder = FileBrowserUtils.getFileAndFolders(file.getPath());
                        folderSize = folderSizeConversion(folderSize(file));
                        fileListItems.add(new FileListItem(file.getName(), "Folder", folderSize, lastMod, filesInSubFolder, file.getAbsolutePath()));
                    } else {
                        fileListItems.add(new FileListItem(file.getName(), "File", getFileSize(file), lastMod, file.getAbsolutePath()));
                    }
                }
            }
        } else {
            lastModDate = new Date(folder.lastModified());
            lastModifiedDate = lastModDate.toString();
            dates = lastModifiedDate.split(" ");
            lastMod = dates[0] + " " + dates[1] + " " + dates[2] + " " + dates[5];
            fileListItems.add(new FileListItem(folder.getName(), "File", getFileSize(folder), lastMod, folder.getAbsolutePath()));
        }
        return fileListItems;
    }

    private static String getFileSize(File file) {
        DecimalFormat format = new DecimalFormat("#.##");
        long MiB = 1024 * 1024;
        final long KiB = 1024;
        if (!file.isFile()) {
            throw new IllegalArgumentException("Expected a file");
        }
        final double length = file.length();

        if (length > MiB) {
            return format.format(length / MiB) + " MiB";
        }
        if (length > KiB) {
            return format.format(length / KiB) + " KiB";
        }
        return format.format(length) + " B";
    }

    public static long folderSize(File directory) {
        long length = 0;
        File[] filesInFolder = directory.listFiles();
        if (filesInFolder != null && filesInFolder.length != 0) {
            for (File file : directory.listFiles()) {
                if (file.isFile())
                    length += file.length();
                else
                    length += folderSize(file);
            }
        }
        return length;
    }

    public static String folderSizeConversion(long length) {
        DecimalFormat format = new DecimalFormat("#.##");
        long MiB = 1024 * 1024;
        final long KiB = 1024;
        if (length > MiB) {
            return format.format(length / MiB) + " MiB";
        }
        if (length > KiB) {
            return format.format(length / KiB) + " KiB";
        }
        return format.format(length) + " B";
    }

    public static String getBaseSecureFolderPath(Context context) {
        String folder = context.getFilesDir().getAbsolutePath() + File.separator + "SecureFolder";
        File secureFolder = new File(folder);
        if (!secureFolder.exists()) {
            //noinspection ResultOfMethodCallIgnored
            secureFolder.mkdirs();
        }
        return folder;
    }
}
