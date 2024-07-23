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

import org.wso2.iot.agent.file.secure.folder.StorageHelper;
import org.wso2.iot.agent.utils.Constants;

import java.io.File;
import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;

public final class FileBrowserUtils {
    private static final HashMap<String, String> extensionToDrawableMap = new HashMap<>();

    static {
        extensionToDrawableMap.put("pdf", "pdf");
        extensionToDrawableMap.put("txt", "txt");
        extensionToDrawableMap.put("mp3", "mp3");
        extensionToDrawableMap.put("mov", "mov");
        extensionToDrawableMap.put("mpg", "mpg");
        extensionToDrawableMap.put("avi", "avi");
        extensionToDrawableMap.put("flv", "flv");
        extensionToDrawableMap.put("doc", "doc");
        extensionToDrawableMap.put("docx", "doc");
        extensionToDrawableMap.put("ppt", "ppt");
        extensionToDrawableMap.put("pptx", "ppt");
        extensionToDrawableMap.put("xls", "xls");
        extensionToDrawableMap.put("xlsx", "xls");
        extensionToDrawableMap.put("gif", "gif");
        extensionToDrawableMap.put("jpg", "jpg");
        extensionToDrawableMap.put("jpeg", "jpg");
        extensionToDrawableMap.put("png", "png");
        extensionToDrawableMap.put("psd", "psd");
        extensionToDrawableMap.put("eps", "eps");
        extensionToDrawableMap.put("csv", "csv");

        // Add other mappings as needed
    }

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
        File folder = StorageHelper.getAppPrivateFolder(context, Constants.SecureFolder.FOLDER_NAME);
        return folder.getAbsoluteFile().getAbsolutePath();
    }

    public static String getDrawableNameForExtension(String fileName) {
        String ext = getExtension(fileName);
        String drawableName;

        switch (ext) {
            case "mp4":
            case "mkv":
            case "webm":
            case "vob":
            case "ogv":
            case "ogg":
            case "drc":
            case "mng":
            case "avi":
            case "mov":
            case "qt":
            case "wmv":
            case "yuv":
            case "rm":
            case "asf":
            case "amv":
            case "mpg":
            case "mpeg":
            case "mp2":
            case "mpe":
            case "mpv":
            case "m2v":
            case "svi":
            case "3gp":
            case "mxf":
            case "roq":
            case "nsv":
                drawableName = "video";
                break;

            case "bmp":
            case "tif":
            case "tiff":
            case "ico":
                drawableName = "image";
                break;

            default:
                drawableName = extensionToDrawableMap.get(ext);
                if (drawableName == null) {
                    drawableName = "fileextention_blank";
                }
                break;
        }

        return drawableName;
    }

    public static String getExtension(String fileName) {
        int lastIndexOfDot = fileName.lastIndexOf(".");
        if (lastIndexOfDot == -1) {
            return ""; // No extension
        }
        return fileName.substring(lastIndexOfDot + 1).toLowerCase();
    }

    public static boolean renameFile(String oldFilePath, String newFilePath) {
        File oldFile = new File(oldFilePath);
        if (!oldFile.exists()) {
            return false;
        }
        File newFile = new File(newFilePath);

        // Attempt to rename the file
        return oldFile.renameTo(newFile);
    }
}
