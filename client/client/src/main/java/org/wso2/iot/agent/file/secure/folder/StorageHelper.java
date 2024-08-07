/*
 * Copyright (C) 2024. Entgra (Pvt) Ltd, https://entgra.io
 * All Rights Reserved.
 *
 * Unauthorized copying/redistribution of this file, via any medium
 * is strictly prohibited.
 * Proprietary and confidential.
 *
 * Licensed under the Entgra Commercial License,
 * Version 1.0 (the "License");
 * you may not use this file except in compliance with the License.
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied.  See the License for the
 * specific language governing permissions and limitations
 * under the License.
 *
 * You may obtain a copy of the License at
 * https://entgra.io/licenses/entgra-commercial/1.0
 */
package org.wso2.iot.agent.file.secure.folder;

import android.content.Context;
import android.os.Environment;

import org.apache.commons.io.FileUtils;

import java.io.File;
import java.io.IOException;

/**
 * A utility class that provides methods for managing app-specific private storage directories.
 * This class allows you to get, create, and delete folders within the app's internal storage.
 */
public class StorageHelper {

    /**
     * Retrieves a reference to a private folder within the app's internal storage.
     * If the folder does not exist, this method returns null.
     *
     * @param context   The context of the calling component.
     * @param folderName The name of the folder to retrieve.
     * @return A File object representing the folder, or null if the folder does not exist.
     */
    public static File getAppPrivateFolder(Context context, String folderName) {
        // Get the root directory of the app's internal storage
        File rootDir = context.getFilesDir();

        // Create a directory within the root directory
        File folder = new File(rootDir, folderName);
        if (!folder.exists()) {
            return null; // Return null if the folder does not exist
        }
        return folder; // Return the File object representing the folder
    }

    /**
     * Creates a private folder within the app's internal storage.
     * If the folder already exists, it simply returns the folder.
     *
     * @param context   The context of the calling component.
     * @param folderName The name of the folder to create.
     * @return A File object representing the created or existing folder.
     */
    public static File createAppPrivateFolder(Context context, String folderName) {
        // Get the root directory of the app's internal storage
        File rootDir = context.getFilesDir();

        // Create a directory within the root directory
        File folder = new File(rootDir, folderName);

        // Create the directory if it doesn't exist
        if (!folder.exists()) {
            folder.mkdirs(); // Create the directory
        }
        return getAppPrivateFolder(context, folderName); // Return the folder
    }

    /**
     * Deletes a private folder within the app's internal storage.
     * This method only deletes empty directories.
     *
     * @param context   The context of the calling component.
     * @param folderName The name of the folder to delete.
     * @return true if the folder was successfully deleted, false otherwise.
     */
    public static void deleteAppPrivateFolder(Context context, String folderName) throws IOException {
        // Get the root directory of the app's internal storage
        File rootDir = context.getFilesDir();

        // Create a directory within the root directory
        File folder = new File(rootDir, folderName);

        // Delete the directory if it exists
        if (folder.exists()) {
            FileUtils.deleteDirectory(folder);; // Return true if the folder is deleted
        }
    }

    public static void createFolderInExternalStorage(String folderName) {
        // Get the public directory of the external storage
        File externalStoragePublicDir = Environment.getExternalStorageDirectory();

        // Create a new folder at the same level as the Downloads folder
        File newFolder = new File(externalStoragePublicDir, folderName);

        // Check if the directory does not exist, then create it
        if (!newFolder.exists()) {
            boolean isCreated = newFolder.mkdir(); // Use mkdirs() if you need to create parent directories as well
            if (isCreated) {
                // Folder was successfully created
                System.out.println("Folder created: " + newFolder.getAbsolutePath());
            } else {
                // Folder creation failed
                System.out.println("Failed to create folder: " + newFolder.getAbsolutePath());
            }
        } else {
            // Folder already exists
            System.out.println("Folder already exists: " + newFolder.getAbsolutePath());
        }
    }

    public static File getFolderInExternalStorage(String folderName) {
        // Get the public directory of the external storage
        File externalStoragePublicDir = Environment.getExternalStorageDirectory();

        // Create a new folder at the same level as the Downloads folder
        return new File(externalStoragePublicDir, folderName);
    }
}