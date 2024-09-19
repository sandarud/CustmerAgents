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

import android.annotation.SuppressLint;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.FileObserver;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.util.Log;

import androidx.annotation.Nullable;

import com.google.gson.Gson;

import org.wso2.iot.agent.R;
import org.wso2.iot.agent.file.browser.FileBrowserActivity;
import org.wso2.iot.agent.file.browser.FileBrowserRules;
import org.wso2.iot.agent.file.browser.FileBrowserUtils;
import org.wso2.iot.agent.utils.CommonUtils;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * The FileMonitorService class is responsible for monitoring decrypted files
 * and automatically encrypting them after a specified interval.
 * It extends the Android Service class to run in the background.
 */
public class FileMonitorService extends Service {

    private static final String TAG = FileMonitorService.class.getSimpleName();
    private static boolean IS_AUTO_ENCRYPTION_NEEDED = false;
    private static final long DEFAULT_AUTO_ENCRYPT_INTERVAL = 1440; // One day
    private static long AUTO_ENCRYPT_INTERVAL_IN_MINUTES = DEFAULT_AUTO_ENCRYPT_INTERVAL; // Auto-encryption interval in minutes
    private static long AUTO_ENCRYPT_INTERVAL = AUTO_ENCRYPT_INTERVAL_IN_MINUTES * 60 * 1000; // Auto-encryption interval in milliseconds (1 min)
    private static long WARNING_TIME = (long) (AUTO_ENCRYPT_INTERVAL * 0.1); // Warning time in milliseconds
    private static final long FILE_MONITOR_FREQUENCY = 30000; // Frequency to monitor files in milliseconds
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Map<String, Long> decryptedFilesTimestamps = new HashMap<>(); // Tracks timestamps of decrypted files
    private SecureFolderManager secureFolderManager;
    private FileObserver fileObserver;
    FileBrowserRules rules;

    /**
     * Called when the service is created. Initializes the SecureFolderManager,
     * clears old notifications, deletes broken files, and starts monitoring files.
     */
    @Override
    public void onCreate() {
        super.onCreate();
        Log.d(TAG, "Starting monitoring service");
        try {
            // Initialize SecureFolderManager with the specified folder name
            secureFolderManager = new SecureFolderManager(this, Constants.SecureFolder.FOLDER_NAME);
            // Clear any old notifications for decrypted files
            clearOldNotifications();
            // Delete any broken files from the specified folder
            secureFolderManager.deleteBrokenFiles(StorageHelper.getAppPrivateFolder(this, Constants.SecureFolder.FOLDER_NAME));
            // Start monitoring decrypted files for auto-encryption
            monitorFiles();
            // Check if there are any previously decrypted files and add them to the monitoring list
            if (Preference.hasPreferenceKey(this, Constants.PreferenceFlag.SECURE_FOLDER_DECRYPTED_FILES)) {
                Set<String> files = Preference.getStringSet(this, Constants.PreferenceFlag.SECURE_FOLDER_DECRYPTED_FILES);
                if (files != null) {
                    addDecryptedFiles(files);
                }
            }
            String payload = Preference.getString(this, Constants.PreferenceFlag.SECURE_FOLDER_POLICY);
            if (payload != null) {
                rules = new Gson().fromJson(payload, FileBrowserRules.class);
            }

            registerObserver();
        } catch (KeyStoreManagerException e) {
            Log.e(TAG, "Could not create a secure folder: " + e.getMessage());
        }
    }

    private void registerObserver() {
        File directoryToWatch = StorageHelper.getFolderInExternalStorage(Constants.SecureFolder.SYNC_FOLDER_NAME);
        fileObserver = new FileObserver(directoryToWatch.getPath(), FileObserver.DELETE_SELF | FileObserver.MOVE_SELF | FileObserver.CREATE) {
            @Override
            public void onEvent(int event, String path) {
                Set<String> downloadingFile = Preference.getStringSet(FileMonitorService.this, Constants.PreferenceFlag.SECURE_FOLDER_DOWNLOADING_FILES);
                if (event == FileObserver.CREATE && downloadingFile != null && !downloadingFile.contains(path)) {
                    Uri fileUri = Uri.fromFile(new File(directoryToWatch, path));
                    ExecutorService executor = Executors.newSingleThreadExecutor();
                    executor.execute(() -> {
                        FileBrowserUtils.moveFile(fileUri, FileMonitorService.this);
                    });
                    //runOnUiThread(() -> Toast.makeText(MainActivity.this, "New file created: " + path, Toast.LENGTH_SHORT).show());
                } else if (event == FileObserver.DELETE_SELF || event == FileObserver.MOVE_SELF) {
                    StorageHelper.createFolderInExternalStorage(Constants.SecureFolder.SYNC_FOLDER_NAME);
                    fileObserver.stopWatching();
                    registerObserver();
                }
            }
        };

        // Start watching the directory
        fileObserver.startWatching();
    }

    /**
     * Clears old notifications for decrypted files.
     */
    private void clearOldNotifications() {
        Preference.removePreference(this, Constants.PreferenceFlag.SECURE_FOLDER_DISPLAYED_NOTIFICATIONS);
        if (Preference.hasPreferenceKey(this, Constants.PreferenceFlag.SECURE_FOLDER_DECRYPTED_FILES)) {
            NotificationManager notificationManager = (NotificationManager) this.getSystemService(Context.NOTIFICATION_SERVICE);
            // Cancel notifications for all decrypted files
            Set<String> decryptedFiles = Preference.getStringSet(this, Constants.PreferenceFlag.SECURE_FOLDER_DECRYPTED_FILES);
            for (String decryptedFile : decryptedFiles) {
                notificationManager.cancel(decryptedFile, Constants.SecureFolder.EXPIRED_NOTIFICATION_ID);
            }
        }
    }

    /**
     * Called when the service is started. Handles different actions
     * like extending time, decrypting, and encrypting files.
     *
     * @param intent  The Intent supplied to startService(Intent), as given.
     * @param flags   Additional data about this start request.
     * @param startId A unique integer representing this specific request to start.
     * @return The return value indicates what semantics the system should use for the service's current started state.
     */
    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null) {
            String action = intent.getAction();
            // Check for specific actions and perform the corresponding operation
            if (Constants.SecureFolder.DECRYPT_NOW.equals(action)) {
                // Decrypt a specific file immediately
                String filePath = intent.getStringExtra(Constants.SecureFolder.FILE_PATH);
                decryptNow(filePath);
            } else if (Constants.SecureFolder.ENCRYPT_NOW.equals(action)) {
                // Encrypt a specific file immediately
                String filePath = intent.getStringExtra(Constants.SecureFolder.FILE_PATH);
                encryptNow(filePath);
            } else if (Constants.SecureFolder.NEW_FILE.equals(action)) {
                // Encrypt a specific file immediately
                String filePath = intent.getStringExtra(Constants.SecureFolder.FILE_PATH);
                updateNewFileCopying(filePath);
            } else if (Constants.SecureFolder.CHANGE_FOLDER_POLICY.equals(action)) {
                String payload = Preference.getString(this, Constants.PreferenceFlag.SECURE_FOLDER_POLICY);
                if (payload != null) {
                    rules = new Gson().fromJson(payload, FileBrowserRules.class);
                    // Encrypt a specific file immediately
                    IS_AUTO_ENCRYPTION_NEEDED = rules.isAutoEncryptionNeeded();
                    AUTO_ENCRYPT_INTERVAL_IN_MINUTES = rules.getAutoEncryptTime();
                    AUTO_ENCRYPT_INTERVAL = AUTO_ENCRYPT_INTERVAL_IN_MINUTES * 60 * 1000;
                    WARNING_TIME = (long) (AUTO_ENCRYPT_INTERVAL * 0.1);
                } else {
                    IS_AUTO_ENCRYPTION_NEEDED = true;
                    AUTO_ENCRYPT_INTERVAL_IN_MINUTES = DEFAULT_AUTO_ENCRYPT_INTERVAL;
                }
            }
        }
        return START_STICKY; // Ensure the service is restarted if it gets terminated
    }

    /**
     * Encrypts the specified file immediately.
     *
     * @param filePath The path of the file to be encrypted.
     */
    public void encryptNow(String filePath) {
        // Remove the file from decrypted files tracking map if present
        if (decryptedFilesTimestamps.containsKey(filePath)) {
            decryptedFilesTimestamps.remove(filePath);
        }
        try {
            // Encrypt the specified file using SecureFolderManager
            secureFolderManager.encryptFile(this, new File(filePath));
        } catch (IOException e) {
            Log.e(TAG, "Error performing encryption: " + e.getMessage());
        }
    }

    /**
     * When a new file is added to the folder, it is in decrypted state. This is updated to the  service
     */
    public void updateNewFileCopying(String filePath) {
        // Add the file to decrypted files tracking map if not already present
        if (!decryptedFilesTimestamps.containsKey(filePath)) {
            decryptedFilesTimestamps.put(filePath, System.currentTimeMillis());
        }
    }

    /**
     * Decrypts the specified file immediately and tracks it for auto-encryption.
     *
     * @param filePath The path of the file to be decrypted.
     */
    public void decryptNow(String filePath) {
        // Add the file to decrypted files tracking map if not already present
        if (!decryptedFilesTimestamps.containsKey(filePath)) {
            decryptedFilesTimestamps.put(filePath, System.currentTimeMillis());
        }
        try {
            // Decrypt the specified file using SecureFolderManager
            secureFolderManager.decryptFile(this, new File(filePath));
        } catch (IOException e) {
            Log.e(TAG, "Error performing decryption: " + e.getMessage());
        }
    }

    /**
     * Extends the time for auto-encryption of the specified file.
     *
     * @param filePath The path of the file for which time is to be extended.
     */
    public void extendTime(String filePath) {
        // Update the last modified time for the specified file in the tracking map
        if (decryptedFilesTimestamps.containsKey(filePath)) {
            long currentTime = System.currentTimeMillis();
            decryptedFilesTimestamps.remove(filePath);
            decryptedFilesTimestamps.put(filePath, currentTime);
        }
    }

    /**
     * Called when a client binds to the service. Not used in this service.
     *
     * @param intent The Intent that was used to bind to this service.
     * @return null as binding is not supported.
     */
    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null; // Return null as binding is not supported for this service
    }

    /**
     * Adds decrypted files to the monitoring list for auto-encryption.
     *
     * @param decryptedFiles A set of decrypted file paths to be monitored.
     */
    public void addDecryptedFiles(Set<String> decryptedFiles) {
        long currentTime = System.currentTimeMillis();
        decryptedFilesTimestamps.clear();
        // Add each decrypted file to the tracking map with the current timestamp
        for (String filePath : decryptedFiles) {
            decryptedFilesTimestamps.put(filePath, currentTime);
        }
    }

    /**
     * Monitors decrypted files and automatically encrypts them after a specified interval.
     * Notifies the user if a file is close to being auto-encrypted.
     */
    private void monitorFiles() {
        handler.postDelayed(new Runnable() {
            @Override
            public void run() {
                Log.d(TAG, "Monitor files Running");
                if (IS_AUTO_ENCRYPTION_NEEDED) {
                    long currentTime = System.currentTimeMillis();
                    // Iterate through the tracking map of decrypted files
                    for (Map.Entry<String, Long> entry : new HashMap<>(decryptedFilesTimestamps).entrySet()) {
                        String filePath = entry.getKey();
                        Long lastModified = entry.getValue();
                        // Check if the file has exceeded the auto-encrypt interval
                        if (lastModified != null && (currentTime - lastModified) >= AUTO_ENCRYPT_INTERVAL) {
                            Log.d(TAG, "Monitor files exceeded auto encrypt limit: " + filePath);
                            // Check if the file is fully decrypted and proceed with auto-encryption
                            if (Preference.hasPreferenceKey(FileMonitorService.this,
                                    Constants.PreferenceFlag.SECURE_FOLDER_DECRYPTED_FILES)) {
                                Set<String> fullyDecryptedFiles = Preference.getStringSet(FileMonitorService.this,
                                        Constants.PreferenceFlag.SECURE_FOLDER_DECRYPTED_FILES);
                                if (fullyDecryptedFiles.contains(filePath)) {
                                    Log.d(TAG, "Monitor files exceeded auto encrypting now: " + filePath);
                                    autoEncryptFile(filePath);
                                } else {
                                    Log.d(TAG, "Monitor files exceeded but file is still being decrypted: " + filePath);
                                    // Extend time if the file is still being decrypted
                                    extendTime(filePath);
                                }
                            }
                        } else if (lastModified != null && (currentTime - lastModified) >= (AUTO_ENCRYPT_INTERVAL - WARNING_TIME)) {
                            Log.d(TAG, "Monitor files exceeded warning limit: " + filePath);
                            // Notify the user if the file is close to being auto-encrypted
                            if (!isNotificationAlreadyVisible(filePath)) {
                                notifyUser(filePath);
                            }
                        }
                    }
                }
                // Re-run the monitor after a specified frequency interval
                handler.postDelayed(this, FILE_MONITOR_FREQUENCY);
            }
        }, FILE_MONITOR_FREQUENCY);
    }

    /**
     * Checks if a notification for a specific file is already visible.
     *
     * @param filePath The path of the file to check.
     * @return true if the notification is visible, false otherwise.
     */
    private boolean isNotificationAlreadyVisible(String filePath) {
        // Retrieve the set of decrypted files that have displayed notifications
        Set<String> decryptedFiles = Preference.getStringSet(this, Constants.PreferenceFlag.SECURE_FOLDER_DISPLAYED_NOTIFICATIONS);
        return (decryptedFiles != null && decryptedFiles.contains(filePath));
    }

    /**
     * Notifies the user that a specific file is close to being auto-encrypted.
     *
     * @param filePath The path of the file to notify the user about.
     */
    private void notifyUser(String filePath) {
        // Prepare an Intent to launch an activity when the notification is tapped
        Intent intent = new Intent(this, FileBrowserActivity.class);
        intent.putExtra(Constants.FROM_ACTIVITY_NAME, Constants.FROM_ACTIVITY_NAME_NOTIFICATION);
        intent.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);

        String timeToAutoEncrypt = FileBrowserUtils.formatMinutes(AUTO_ENCRYPT_INTERVAL_IN_MINUTES);
        // Construct the notification message
        @SuppressLint("StringFormatMatches")
        String descriptionText = String.format(
                getResources().getString(R.string.notification_auto_encrypt_warn_message),
                new File(filePath).getName(),
                timeToAutoEncrypt
        );
        // Display the notification with the specified icon, title, message, and intent
        CommonUtils.displayNotification(this, R.drawable.ic_warning_white_24dp,
                getString(R.string.notification_auto_encrypt_warn_title), descriptionText, intent,
                filePath, Constants.SecureFolder.EXPIRED_NOTIFICATION_ID);
        // Update preferences to indicate that the notification is displayed for the file
        Preference.upsertStringSet(this, Constants.PreferenceFlag.SECURE_FOLDER_DISPLAYED_NOTIFICATIONS, filePath);
    }

    /**
     * Automatically encrypts the specified file if it is fully decrypted.
     * Cancels the notification for the file if one is visible.
     *
     * @param filePath The path of the file to be auto-encrypted.
     */
    public void autoEncryptFile(String filePath) {
        // Retrieve the set of decrypted files from preferences
        Set<String> decryptedFiles = Preference.getStringSet(this, Constants.PreferenceFlag.SECURE_FOLDER_DECRYPTED_FILES);
        // Remove the file from the tracking map if it exists
        if (decryptedFilesTimestamps.containsKey(filePath)) {
            decryptedFilesTimestamps.remove(filePath);
        }
        // Check if the file is in the list of decrypted files
        if (decryptedFiles.contains(filePath)) {
            NotificationManager notificationManager = (NotificationManager) this.getSystemService(Context.NOTIFICATION_SERVICE);
            // Cancel the notification for the file
            notificationManager.cancel(filePath, Constants.SecureFolder.EXPIRED_NOTIFICATION_ID);
            // Remove the file from displayed notifications preference if it is already visible
            if (isNotificationAlreadyVisible(filePath)) {
                Preference.removeFromStringSet(this, Constants.PreferenceFlag.SECURE_FOLDER_DISPLAYED_NOTIFICATIONS, filePath);
            }

            // Encrypt the file using SecureFolderManager
            try {
                secureFolderManager.encryptFile(this, new File(filePath));
            } catch (IOException e) {
                Log.e(TAG, "Error performing auto encryption: " + e.getMessage());
            }
        }
    }

    @Override
    public void onDestroy() {
        super.onDestroy();

        // Stop watching the directory when the service is destroyed
        if (fileObserver != null) {
            fileObserver.stopWatching();
        }
    }

}