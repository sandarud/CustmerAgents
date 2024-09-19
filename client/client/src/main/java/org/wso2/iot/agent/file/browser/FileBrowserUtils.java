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

import android.annotation.SuppressLint;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Environment;
import android.provider.OpenableColumns;
import android.util.Log;

import androidx.documentfile.provider.DocumentFile;
import androidx.localbroadcastmanager.content.LocalBroadcastManager;

import org.wso2.iot.agent.file.secure.folder.FileMonitorService;
import org.wso2.iot.agent.file.secure.folder.StorageHelper;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;

public final class FileBrowserUtils {
    private static final HashMap<String, String> extensionToDrawableMap = new HashMap<>();
    private static final String TAG = FileBrowserUtils.class.getSimpleName();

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
                    lastMod = getLastModified(file.lastModified());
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
            lastMod = getLastModified(folder.lastModified());
            fileListItems.add(new FileListItem(folder.getName(), "File", getFileSize(folder), lastMod, folder.getAbsolutePath()));
        }
        return fileListItems;
    }

    public static String getLastModified(long lastModifiedTime) {
        Date lastModDate = new Date(lastModifiedTime);
        String lastModifiedDate = lastModDate.toString();
        String[] dates = lastModifiedDate.split(" ");
        return dates[0] + " " + dates[1] + " " + dates[2] + " " + dates[5];
    }

    public static String getFileSize(File file) {
        DecimalFormat format = new DecimalFormat("#.##");
        long MiB = 1024 * 1024;
        final long KiB = 1024;
        if (!file.isFile()) {
            Log.e(TAG, "Not a file : " + file.getAbsolutePath());
            return "0B";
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

    public static boolean moveFile(Uri uri, Context context) {
        Log.i(TAG, "Moving file started");
        ContentResolver contentResolver = context.getContentResolver();

        // Define the directory and file name for the destination
        File targetDir = new File(getBaseSecureFolderPath(context));
        if (!targetDir.exists()) {
            if (!targetDir.mkdirs()) {
                Log.e(TAG, "Failed to create target directory");
                return false;
            }
        }

        // Retrieve file name from Uri
        String fileName = getFileName(uri, context);
        File targetFile = new File(targetDir, fileName);

        try (InputStream inputStream = contentResolver.openInputStream(uri);
             OutputStream outputStream = new FileOutputStream(targetFile)) {

            if (inputStream == null) {
                Log.e(TAG, "Failed to open InputStream for the Uri");
                return false;
            }

            // Get the size of the file
            long totalSize = getFileSize(uri, context);
            if (totalSize == 0) {
                Log.e(TAG, "Unable to determine file size");
                return false;
            }

            // Copy the file and update progress
            byte[] buffer = new byte[1024];
            int bytesRead;
            long totalBytesRead = 0;
            while ((bytesRead = inputStream.read(buffer)) != -1) {
                outputStream.write(buffer, 0, bytesRead);
                totalBytesRead += bytesRead;

                // Calculate and update the progress
                final int progress = (int) ((totalBytesRead * 100) / totalSize);
                FileBrowserUtils.sendProgressUpdate(context, null, progress, Constants.SecureFolder.EXTRA_OPERATION_MOVING);
            }

            // Delete the original file
            boolean deleted = deleteOriginalFile(uri, context);
            if (!deleted) {
                Log.e(TAG, "Failed to delete original file");
                return false;
            }

            updateFileMonitoringService(context, targetFile.getAbsolutePath());
            Preference.upsertStringSet(context, Constants.PreferenceFlag.SECURE_FOLDER_DECRYPTED_FILES, targetFile.getAbsolutePath());
            FileBrowserUtils.sendProgressUpdate(context, null, 100, Constants.SecureFolder.EXTRA_OPERATION_MOVING);
            Log.i(TAG, "Moving file completed");
            // Successfully moved the file
            return true;
        } catch (IOException e) {
            Log.e(TAG, "Failed to move file: " + e.getMessage());
            return false;
        }
    }

    public static String getFileNameWithoutExtension(String fileName) {
        int lastIndexOfDot = fileName.lastIndexOf(".");
        if (lastIndexOfDot == -1) {
            return fileName; // No extension
        }
        return fileName.substring(0, lastIndexOfDot);
    }

    public static String formatMinutes(long minutes) {
        final int MINUTES_IN_AN_HOUR = 60;
        final int MINUTES_IN_A_DAY = 24 * MINUTES_IN_AN_HOUR;

        long days = minutes / MINUTES_IN_A_DAY;
        minutes %= MINUTES_IN_A_DAY;

        long hours = minutes / MINUTES_IN_AN_HOUR;
        minutes %= MINUTES_IN_AN_HOUR;

        StringBuilder result = new StringBuilder();
        if (days > 0) {
            result.append(days).append("d, ");
        }
        if (hours > 0) {
            result.append(hours).append("h, ");
        }
        result.append(minutes).append("m");

        return result.toString();
    }


    @SuppressLint("Range")
    private static String getFileName(Uri uri, Context context) {
        String result = null;
        if (uri.getScheme().equals("content")) {
            try (Cursor cursor = context.getContentResolver().query(uri, null, null, null, null)) {
                if (cursor != null && cursor.moveToFirst()) {
                    result = cursor.getString(cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME));
                }
            }
        }
        if (result == null) {
            result = uri.getPath();
            int cut = result.lastIndexOf('/');
            if (cut != -1) {
                result = result.substring(cut + 1);
            }
        }
        return result;
    }

    public static long getFileSize(Uri uri, Context context) {
        long size = 0;

        if (uri == null) {
            return size;
        }

        String scheme = uri.getScheme();

        if (scheme == null) {
            return size;
        }

        switch (scheme) {
            case "content":
                // Handle content:// URIs
                size = getContentUriFileSize(uri, context);
                break;

            case "file":
                // Handle file:// URIs
                size = getFileUriFileSize(uri);
                break;

            default:
                // Other schemes can be handled here
                break;
        }

        return size;
    }

    private static long getContentUriFileSize(Uri uri, Context context) {
        long size = 0;

        // Query the content resolver to get the file size
        try (Cursor cursor = context.getContentResolver().query(uri, null, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                int sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE);
                if (sizeIndex != -1) {
                    size = cursor.getLong(sizeIndex);
                }
            }
        }

        return size;
    }

    private static long getFileUriFileSize(Uri uri) {
        long size = 0;

        // Get the file path from the URI and retrieve the file size
        File file = new File(uri.getPath());
        if (file.exists()) {
            size = file.length();
        }

        return size;
    }

    /**
     * Delete the original file represented by the Uri.
     *
     * @param uri     The Uri of the file to delete.
     * @param context The context for accessing the content resolver.
     * @return true if the file was successfully deleted, false otherwise.
     */
    public static boolean deleteOriginalFile(Uri uri, Context context) {
        if (uri == null) {
            return false;
        }

        String scheme = uri.getScheme();
        if (scheme == null) {
            return false;
        }

        switch (scheme) {
            case "content":
                return deleteContentUriFile(uri, context);
            case "file":
                return deleteFileUriFile(uri);
            default:
                Log.w(TAG, "Unsupported URI scheme: " + scheme);
                return false;
        }
    }

    /**
     * Delete a file represented by a content URI.
     *
     * @param uri     The Uri with the content:// scheme.
     * @param context The context for accessing the content resolver.
     * @return true if the file was successfully deleted, false otherwise.
     */
    private static boolean deleteContentUriFile(Uri uri, Context context) {
        try {
            DocumentFile documentFile = DocumentFile.fromSingleUri(context, uri);
            if (documentFile != null && documentFile.exists() && documentFile.isFile()) {
                return documentFile.delete();
            }
            Log.w(TAG, "File does not exist or is not a regular file: " + uri.toString());
            return false;
        } catch (Exception e) {
            Log.e(TAG, "Failed to delete original file: " + e.getMessage());
            return false;
        }
    }

    /**
     * Delete a file represented by a file URI.
     *
     * @param uri The Uri with the file:// scheme.
     * @return true if the file was successfully deleted, false otherwise.
     */
    private static boolean deleteFileUriFile(Uri uri) {
        try {
            File file = new File(uri.getPath());
            if (file.exists() && file.isFile()) {
                return file.delete();
            }
            Log.w(TAG, "File does not exist or is not a regular file: " + uri.toString());
            return false;
        } catch (Exception e) {
            Log.e(TAG, "Failed to delete file URI: " + e.getMessage());
            return false;
        }
    }


    /**
     * Sends a progress update broadcast for encryption/decryption.
     *
     * @param context  The context to send the broadcast.
     * @param filePath The path of the file being processed.
     * @param progress The progress percentage of the operation.
     * @param action   Flag indicating the operation being done
     */
    public static void sendProgressUpdate(Context context, String filePath, int progress, String action) {
        Intent broadcastIntent = new Intent(Constants.SecureFolder.ACTION_MESSAGE);
        broadcastIntent.putExtra(Constants.SecureFolder.EXTRA_MESSAGE_FILE, filePath);
        broadcastIntent.putExtra(Constants.SecureFolder.EXTRA_PROGRESS, progress);
        broadcastIntent.putExtra(Constants.SecureFolder.EXTRA_OPERATION, action);
        LocalBroadcastManager.getInstance(context).sendBroadcast(broadcastIntent);
    }

    public static void updateFileMonitoringService(Context context, String filePath) {
        Intent intent = new Intent(context, FileMonitorService.class);
        intent.setAction(Constants.SecureFolder.NEW_FILE);
        intent.putExtra(Constants.SecureFolder.FILE_PATH, filePath);
        context.startService(intent);
    }

}
