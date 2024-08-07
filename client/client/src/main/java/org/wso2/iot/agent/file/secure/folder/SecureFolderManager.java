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
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.util.Log;

import androidx.core.content.FileProvider;
import androidx.localbroadcastmanager.content.LocalBroadcastManager;

import javax.crypto.Cipher;
import javax.crypto.CipherInputStream;
import javax.crypto.CipherOutputStream;
import javax.crypto.NoSuchPaddingException;
import javax.crypto.SecretKey;
import javax.crypto.spec.IvParameterSpec;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;

import org.wso2.iot.agent.file.browser.FileBrowserUtils;
import org.wso2.iot.agent.services.location.LocationService;
import org.wso2.iot.agent.utils.CommonUtils;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;

import java.security.InvalidAlgorithmParameterException;
import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * The SecureFolderManager class handles encryption and decryption
 * of files within a specified folder using AES/CBC/PKCS7Padding encryption.
 */
public class SecureFolderManager {

    private static final String TAG = SecureFolderManager.class.getSimpleName();
    public static final String TRANSFORMATION = "AES/CBC/PKCS7Padding";
    private Context context;
    private String folder;
    private SecretKey key;

    /**
     * Constructs a SecureFolderManager with a specified context and folder.
     *
     * @param c      The context in which the manager is operating.
     * @param folder The folder to manage for secure file operations.
     * @throws KeyStoreManagerException If an error occurs while retrieving the encryption key.
     */
    public SecureFolderManager(Context c, String folder) throws KeyStoreManagerException {
        context = c;
        this.folder = folder;
        File appPrivateFolder = StorageHelper.getAppPrivateFolder(context, folder);
        if (appPrivateFolder == null) {
            StorageHelper.createAppPrivateFolder(context, folder);
        }
        StorageHelper.createFolderInExternalStorage(Constants.SecureFolder.SYNC_FOLDER_NAME);
        key = KeyStoreHelper.getKey(context);
    }

    /**
     * Private constructor to prevent default instantiation.
     */
    private SecureFolderManager() {
    }

    /**
     * Revokes file permissions for a specified file.
     *
     * @param file The file for which permissions are to be revoked.
     */
    private void revokeFilePermissions(File file) {
        Uri fileUri;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            // Use FileProvider to get URI for Android N and above
            fileUri = FileProvider.getUriForFile(context,
                    Constants.AGENT_PACKAGE + ".provider", file);
        } else {
            fileUri = Uri.fromFile(file);
        }

        // Revoke read and write URI permissions
        context.revokeUriPermission(fileUri, Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
        context.revokeUriPermission(fileUri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
    }

    /**
     * Encrypts a specified file.
     *
     * @param context   The context in which the encryption is performed.
     * @param inputFile The file to be encrypted.
     * @throws IOException If an error occurs during file encryption.
     */
    public void encryptFile(Context context, File inputFile) throws IOException {
        if (key == null) {
            throw new IOException("Encryption key is null");
        }
        ExecutorService executor = Executors.newSingleThreadExecutor();

        executor.execute(() -> {
            revokeFilePermissions(inputFile);
            File encryptedFile = new File(inputFile.getAbsolutePath() + "." + Constants.SecureFolder.ENCRYPTED_FILE_EXTENSION);
            long totalBytes = inputFile.length();
            long bytesProcessed = 0;

            try (FileInputStream fis = new FileInputStream(inputFile);
                 FileOutputStream fos = new FileOutputStream(encryptedFile)) {

                // Initialize cipher with encryption mode, key, and IV
                Cipher cipher = Cipher.getInstance(TRANSFORMATION);
                SecureRandom random = new SecureRandom();
                byte[] iv = new byte[16];
                random.nextBytes(iv);
                fos.write(iv); // Write IV to the file first
                IvParameterSpec ivParams = new IvParameterSpec(iv);
                cipher.init(Cipher.ENCRYPT_MODE, key, ivParams);

                try (CipherOutputStream cos = new CipherOutputStream(fos, cipher)) {
                    byte[] buffer = new byte[1024];
                    int bytesRead;
                    while ((bytesRead = fis.read(buffer)) != -1) {
                        cos.write(buffer, 0, bytesRead);
                        bytesProcessed += bytesRead;
                        int progress = (int) ((bytesProcessed * 100) / totalBytes);
                        // Log progress if needed
                        //Log.d(TAG, "progress " + progress);
                        FileBrowserUtils.sendProgressUpdate(context, inputFile.getAbsolutePath(), progress, Constants.SecureFolder.EXTRA_OPERATION_ENCRYPT);
                    }
                }
            } catch (InvalidAlgorithmParameterException e) {
                Log.e(TAG, "Invalid algorithm parameter: " + e.getMessage());
            } catch (NoSuchPaddingException e) {
                Log.e(TAG, "Defined padding not found: " + e.getMessage());
            } catch (IOException e) {
                Log.e(TAG, "I/O error: " + e.getMessage());
            } catch (NoSuchAlgorithmException e) {
                Log.e(TAG, "Required algorithm not found: " + e.getMessage());
            } catch (InvalidKeyException e) {
                Log.e(TAG, "Invalid key: " + e.getMessage());
            }

            // Rename encrypted file back to original file name
            if (inputFile.delete() && encryptedFile.renameTo(inputFile)) {
                logFilesRecursive(StorageHelper.getAppPrivateFolder(context, folder));
                Preference.removeFromStringSet(context, Constants.PreferenceFlag.SECURE_FOLDER_DECRYPTED_FILES, inputFile.getAbsolutePath());
            }
            FileBrowserUtils.sendProgressUpdate(context, inputFile.getAbsolutePath(), 100, Constants.SecureFolder.EXTRA_OPERATION_ENCRYPT);
        });
    }

    /**
     * Decrypts a specified file.
     *
     * @param context   The context in which the decryption is performed.
     * @param inputFile The file to be decrypted.
     * @throws IOException If an error occurs during file decryption.
     */
    public void decryptFile(Context context, File inputFile) throws IOException {
        if (key == null) {
            throw new IOException("Decryption key is null");
        }

        ExecutorService executor = Executors.newSingleThreadExecutor();

        executor.execute(() -> {
            revokeFilePermissions(inputFile);
            File decryptedFile = new File(inputFile.getAbsolutePath() + "." + Constants.SecureFolder.DECRYPTED_FILE_EXTENSION);
            long totalBytes = inputFile.length();
            long bytesProcessed = 0;

            try (FileInputStream fis = new FileInputStream(inputFile);
                 FileOutputStream fos = new FileOutputStream(decryptedFile)) {

                // Read IV from the beginning of the file
                byte[] iv = new byte[16];
                if (fis.read(iv) != iv.length) {
                    throw new IOException("Invalid IV length");
                }
                IvParameterSpec ivParams = new IvParameterSpec(iv);
                Cipher cipher = Cipher.getInstance(TRANSFORMATION);
                cipher.init(Cipher.DECRYPT_MODE, key, ivParams);

                try (CipherInputStream cis = new CipherInputStream(fis, cipher)) {
                    byte[] buffer = new byte[1024];
                    int bytesRead;
                    while ((bytesRead = cis.read(buffer)) != -1) {
                        fos.write(buffer, 0, bytesRead);
                        bytesProcessed += bytesRead;
                        int progress = (int) ((bytesProcessed * 100) / totalBytes);
                        FileBrowserUtils.sendProgressUpdate(context, inputFile.getAbsolutePath(), progress, Constants.SecureFolder.EXTRA_OPERATION_DECRYPT);
                    }
                }
            } catch (InvalidAlgorithmParameterException e) {
                Log.e(TAG, "Invalid algorithm parameter: " + e.getMessage());
            } catch (NoSuchPaddingException e) {
                Log.e(TAG, "Defined padding not found: " + e.getMessage());
            } catch (IOException e) {
                Log.e(TAG, "I/O error: " + e.getMessage());
            } catch (NoSuchAlgorithmException e) {
                Log.e(TAG, "Required algorithm not found: " + e.getMessage());
            } catch (InvalidKeyException e) {
                Log.e(TAG, "Invalid key: " + e.getMessage());
            }

            // Rename decrypted file back to original file name
            if (inputFile.delete() && decryptedFile.renameTo(inputFile)) {
                logFilesRecursive(StorageHelper.getAppPrivateFolder(context, folder));
                Preference.upsertStringSet(context, Constants.PreferenceFlag.SECURE_FOLDER_DECRYPTED_FILES, inputFile.getAbsolutePath());
            }
            FileBrowserUtils.sendProgressUpdate(context, inputFile.getAbsolutePath(), 100, Constants.SecureFolder.EXTRA_OPERATION_DECRYPT);
        });
    }

    /**
     * Recursively logs file details in the specified directory.
     *
     * @param dir The directory to log file details from.
     */
    public static void logFilesRecursive(File dir) {
        if (dir != null && dir.isDirectory()) {
            File[] files = dir.listFiles();
            if (files != null) {
                for (File file : files) {
                    if (file.isDirectory()) {
                        logFilesRecursive(file); // Recurse into subdirectory
                    } else {
                        Log.d(TAG, file.length() + " File: " + file.getAbsolutePath());
                    }
                }
            }
        } else if (dir != null) {
            Log.d(TAG, "File: " + dir.getAbsolutePath());
        }
    }

    /**
     * Deletes broken files with specific extensions in a directory.
     *
     * @param dir The directory to search for and delete broken files.
     */
    public void deleteBrokenFiles(File dir) {
        if (dir != null && dir.isDirectory()) {
            File[] files = dir.listFiles();
            if (files != null) {
                for (File file : files) {
                    if (!file.isDirectory()) {
                        Log.d(TAG, file.length() + " File: " + file.getAbsolutePath());
                        String extension = FileBrowserUtils.getExtension(file.getAbsolutePath());
                        if (extension != null
                                && (Constants.SecureFolder.ENCRYPTED_FILE_EXTENSION.equals(extension)
                                || Constants.SecureFolder.DECRYPTED_FILE_EXTENSION.equals(extension))) {
                            file.delete(); // Delete files with matching extensions
                        }
                    }
                }
            }
        } else if (dir != null) {
            Log.d(TAG, "File: " + dir.getAbsolutePath());
        }
    }

    public void deleteAllFiles(Context context) throws IOException {
        // Stop the file monitoring service
        if (!CommonUtils.isServiceNotRunning(context, FileMonitorService.class)) {
            Intent serviceIntent = new Intent(context, FileMonitorService.class);
            context.stopService(serviceIntent);

        }
        // Delete the folder and recreate an empty one
        StorageHelper.deleteAppPrivateFolder(context, Constants.SecureFolder.FOLDER_NAME);
        StorageHelper.createAppPrivateFolder(context, Constants.SecureFolder.FOLDER_NAME);

        Preference.removePreference(context, Constants.PreferenceFlag.SECURE_FOLDER_DISPLAYED_NOTIFICATIONS);
        Preference.removePreference(context, Constants.PreferenceFlag.SECURE_FOLDER_DECRYPTED_FILES);
        Preference.removePreference(context, Constants.PreferenceFlag.SECURE_FOLDER_DOWNLOADING_FILES);

        // Start the file monitoring service
        Intent serviceIntent = new Intent(context, FileMonitorService.class);
        context.startService(serviceIntent);

        Intent broadcastIntent = new Intent(Constants.SecureFolder.ACTION_FILE_COMMAND);
        LocalBroadcastManager.getInstance(context).sendBroadcast(broadcastIntent);
    }
}

