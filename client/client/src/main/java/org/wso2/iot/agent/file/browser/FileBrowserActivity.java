/*
 * Copyright (C) 2020. Entgra (Pvt) Ltd, https://entgra.io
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
package org.wso2.iot.agent.file.browser;

import android.annotation.SuppressLint;
import android.app.AlertDialog;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.IntentFilter;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Log;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.Filter;
import android.widget.Filterable;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.PopupMenu;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.constraintlayout.widget.ConstraintLayout;
import androidx.core.content.FileProvider;
import androidx.fragment.app.FragmentManager;
import androidx.localbroadcastmanager.content.LocalBroadcastManager;

import com.google.gson.Gson;
import com.leinardi.android.speeddial.SpeedDialView;

import org.wso2.iot.agent.R;
import org.wso2.iot.agent.activities.BiometricAuthenticationActivity;
import org.wso2.iot.agent.activities.PinCodeActivity;
import org.wso2.iot.agent.file.secure.folder.FileMonitorService;
import org.wso2.iot.agent.file.secure.folder.ProgressDialogFragment;
import org.wso2.iot.agent.utils.CommonDialogUtils;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.DateUtils;
import org.wso2.iot.agent.utils.Preference;

import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class FileBrowserActivity extends AppCompatActivity {

    private MyAdapter adapter;
    private FileBrowserRules browserRules;
    private ProgressDialogFragment progressDialogFragment;
    private static final String TAG = FileBrowserActivity.class.getSimpleName();
    private static final int PICK_FILE_REQUEST_CODE = 1000;
    private static boolean wasActivityPaused = false;

    private BroadcastReceiver messageReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (Constants.SecureFolder.ACTION_MESSAGE.equals(intent.getAction())) {
                int progress = intent.getIntExtra(Constants.SecureFolder.EXTRA_PROGRESS, 0);
                Log.e(TAG, "Progress " + progress);
                if (progressDialogFragment == null) {
                    Log.e(TAG, "Progress visible" + progress);
                    progressDialogFragment = ProgressDialogFragment.newInstance();
                    progressDialogFragment.setCancelable(false);
                    FragmentManager supportFragmentManager = getSupportFragmentManager();
                    progressDialogFragment.show(supportFragmentManager, "progress_dialog");
                }
                String action = "Action";
                String operation = intent.getStringExtra(Constants.SecureFolder.EXTRA_OPERATION);
                switch (operation) {
                    case Constants.SecureFolder.EXTRA_OPERATION_ENCRYPT:
                        action = getResources().getString(R.string.lable_encrypting);
                        break;
                    case Constants.SecureFolder.EXTRA_OPERATION_DECRYPT:
                        action = getResources().getString(R.string.lable_decrypting);
                        break;
                    case Constants.SecureFolder.EXTRA_OPERATION_MOVING:
                        action = getResources().getString(R.string.lable_moving_file);
                        break;
                }
                progressDialogFragment.updateProgress(progress, action + " " + progress + "%");

                if (progress == 100) {
                    progressDialogFragment.dismiss();
                    progressDialogFragment = null;
                    initialize();
                    adapter.notifyDataSetChanged();
                }
            } else if (Constants.SecureFolder.ACTION_FILE_COMMAND.equals(intent.getAction())) {
                initialize();
                adapter.notifyDataSetChanged();
            } else if (Constants.SecureFolder.CHANGE_FOLDER_POLICY.equals(intent.getAction())) {
                Toast.makeText(FileBrowserActivity.this,
                        getString(R.string.toast_secure_file_policy_change), Toast.LENGTH_LONG).show();
                finish();
            }
        }
    };

    @Override
    public void onBackPressed() {
        // Do nothing to disable back button while progress is ongoing
        if (progressDialogFragment == null) {
            super.onBackPressed();
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_file_browser);
        Intent passedData = getIntent();
        String fromActivity = passedData.getStringExtra(Constants.FROM_ACTIVITY_NAME);
        // This is to handle unauthenticated openings from notifications
        if (fromActivity != null && fromActivity.equals(Constants.FROM_ACTIVITY_NAME_NOTIFICATION)) {
            Intent intent = new Intent(this, BiometricAuthenticationActivity.class);
            startActivity(intent);
            finish();
        }

        initializePolicy();
        initialize();
    }

    private void loadPinCodeActivity(boolean changePIN) {
        Intent intent =
                new Intent(FileBrowserActivity.this, PinCodeActivity.class);
        intent.putExtra(Constants.FROM_ACTIVITY_NAME, FileBrowserActivity.class.getSimpleName());
        if (changePIN) {
            intent.putExtra(Constants.INTENT_EXTRA_ACTION, Constants.INTENT_EXTRA_ACTION_CHANGE_PIN);
        } else {
            intent.putExtra(Constants.INTENT_EXTRA_ACTION, Constants.INTENT_EXTRA_ACTION_NEW_PIN);
        }
        startActivity(intent);
        finish();
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Register receiver
        IntentFilter intentFilter = new IntentFilter();
        intentFilter.addAction(Constants.SecureFolder.ACTION_MESSAGE);
        intentFilter.addAction(Constants.SecureFolder.ACTION_FILE_COMMAND);
        intentFilter.addAction(Constants.SecureFolder.CHANGE_FOLDER_POLICY);
        LocalBroadcastManager.getInstance(this).registerReceiver(messageReceiver, intentFilter);
        if (wasActivityPaused) {
            wasActivityPaused = false;
            initialize();
            adapter.notifyDataSetChanged();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        wasActivityPaused = true;
        // Unregister receiver
        LocalBroadcastManager.getInstance(this).unregisterReceiver(messageReceiver);
    }

    private void displayFile(File outputFile) {
        String packageName = null;
        if (browserRules != null && browserRules.getFileExtensionOpeningPackages() != null
                && !browserRules.getFileExtensionOpeningPackages().isEmpty()) {
            String extension = outputFile.getName()
                    .substring(outputFile.getName().lastIndexOf(".") + 1);
            packageName = browserRules.getFileExtensionOpeningPackages().get(extension);
        }
        Intent intent = new Intent();
//        packageName = "com.google.android.apps.docs";
        if (packageName != null) {
            intent.setPackage(packageName);
        } else {
            intent.setAction(Intent.ACTION_VIEW);
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            Uri apkURI = FileProvider.getUriForFile(this,
                    Constants.AGENT_PACKAGE + ".provider", outputFile);
            intent.setData(apkURI);
            intent.setFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                    | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
            startActivity(intent);
        } else {
            Uri fileUri = Uri.fromFile(outputFile);
            intent.setData(fileUri);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
        }
    }


    private void initialize() {
        EditText etSearch = findViewById(R.id.etSearch);
        ListView lvProducts = findViewById(R.id.lvProducts);

        ArrayList<FileListItem> mFileListItemArrayList = FileBrowserUtils
                .getFileAndFolders(FileBrowserUtils.getBaseSecureFolderPath(this));
        adapter = new MyAdapter(FileBrowserActivity.this, mFileListItemArrayList);
        lvProducts.setAdapter(adapter);

        // Add Text Change Listener to EditText
        etSearch.addTextChangedListener(new TextWatcher() {

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                // Call back the Adapter with current character to Filter
                adapter.getFilter().filter(s.toString());
            }

            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        SpeedDialView speedDialView = findViewById(R.id.speedDial);
        speedDialView.inflate(R.menu.file_browser_fab);
        speedDialView.setOnActionSelectedListener(actionItem -> {
            switch (actionItem.getId()) {
                case R.id.move:
                    Toast.makeText(FileBrowserActivity.this,
                            getString(R.string.toast_select_file_to_move), Toast.LENGTH_LONG).show();
                    openFilePicker();
                    speedDialView.close(); // To close the Speed Dial with animation
                    return true; // false will close it without animation
                case R.id.changePin:
                    loadPinCodeActivity(true);
                    return true;
            }
            return false;
        });
    }

    private void initializePolicy() {
        String pin = Preference.getString(this, Constants.PreferenceFlag.SHARED_PREF_PIN);
        if (pin == null || pin.isBlank()) {
            loadPinCodeActivity(false);
        } else {
            // Validate the policy
            String payload = Preference.getString(this, Constants.PreferenceFlag.SECURE_FOLDER_POLICY);
            if (payload != null) {
                browserRules = new Gson().fromJson(payload, FileBrowserRules.class);
                if (browserRules.isDisallowFolderScreenshots()) {
                    getWindow().setFlags(WindowManager.LayoutParams.FLAG_SECURE,
                            WindowManager.LayoutParams.FLAG_SECURE);
                } else {
                    getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SECURE);
                }

                int maximumPINCodeAge = browserRules.getMaximumPINCodeAge();
                long addedDate = Preference.getLong(this, Constants.PreferenceFlag.SECURE_FOLDER_PIN_DATE);
                if (DateUtils.getDaysSince(addedDate) > maximumPINCodeAge) { // could go missing in a migration
                    loadPinCodeActivity(true);
                    Toast.makeText(FileBrowserActivity.this,
                            getString(R.string.toast_secure_file_pin_expired), Toast.LENGTH_LONG).show();
                } else if (pin.length() < browserRules.getMinimumPINLength()) {
                    loadPinCodeActivity(true);
                    Toast.makeText(FileBrowserActivity.this,
                            getString(R.string.toast_secure_file_pin_length), Toast.LENGTH_LONG).show();
                }
            } else {
                getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SECURE);
            }
        }
    }

    class MyAdapter extends BaseAdapter implements Filterable {

        private ArrayList<FileListItem> originalValues; // Original Values
        private ArrayList<FileListItem> displayedValues; // Values to be displayed
        final LayoutInflater inflater;
        final Context context;

        private MyAdapter(Context context, ArrayList<FileListItem> mFileListItemArrayList) {
            this.originalValues = mFileListItemArrayList;
            this.displayedValues = mFileListItemArrayList;
            inflater = LayoutInflater.from(context);
            this.context = context;
        }

        @Override
        public int getCount() {
            return displayedValues.size();
        }

        @Override
        public Object getItem(int position) {
            return position;
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        private class ViewHolder {
            ConstraintLayout llContainer;
            LinearLayout actionContainer;
            TextView tvName, tvDetails;
            ImageView ivExtension;
            ImageView paddle;
        }

        private void showMenu(View v, boolean isDecryptedFile, String fileBasePath, String fileName) {
            Context context = v.getContext();
            PopupMenu popup = new PopupMenu(context, v);
            String filePath = fileBasePath + fileName;

            // Inflate the menu
            popup.getMenuInflater().inflate(R.menu.file_browser_row_actions, popup.getMenu());

            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                try {
                    Field popupField = popup.getClass().getDeclaredField("mPopup");
                    popupField.setAccessible(true);
                    Object menuPopupHelper = popupField.get(popup);

                    if (menuPopupHelper != null) {
                        Method setForceIcons = menuPopupHelper.getClass().getDeclaredMethod("setForceShowIcon", boolean.class);
                        setForceIcons.invoke(menuPopupHelper, true);
                    }
                } catch (NoSuchFieldException | NoSuchMethodException | IllegalAccessException |
                         InvocationTargetException e) {
                    Log.e(TAG, "Error forcing menu icons", e);
                }
            } else {
                popup.setForceShowIcon(true);
            }

            // Set gravity to end (right side)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                popup.setGravity(Gravity.END);
            }

            // Remove the opposite menu item
            int menuItemIdToRemove = isDecryptedFile ? R.id.decrypt_menu_option : R.id.encrypt_menu_option;
            popup.getMenu().removeItem(menuItemIdToRemove);

            if (isDecryptedFile) {
                popup.getMenu().removeItem(R.id.rename_menu_option);
                popup.getMenu().removeItem(R.id.delete_menu_option);
            }

            popup.setOnMenuItemClickListener(item -> {
                // Handle menu item click here
                Intent intent;
                switch (item.getItemId()) {
                    case R.id.encrypt_menu_option:
                        Log.i(TAG, "Encrypting file " + filePath);
                        intent = new Intent(FileBrowserActivity.this, FileMonitorService.class);
                        intent.setAction(Constants.SecureFolder.ENCRYPT_NOW);
                        intent.putExtra(Constants.SecureFolder.FILE_PATH, filePath);
                        startService(intent);
                        break;
                    case R.id.decrypt_menu_option:
                        Log.i(TAG, "Decrypting file " + filePath);
                        intent = new Intent(FileBrowserActivity.this, FileMonitorService.class);
                        intent.setAction(Constants.SecureFolder.DECRYPT_NOW);
                        intent.putExtra(Constants.SecureFolder.FILE_PATH, filePath);
                        startService(intent);
                        break;
                    case R.id.rename_menu_option:
                        renameFile(fileBasePath, fileName);
                        break;
                    case R.id.delete_menu_option:
                        deleteFile(fileBasePath, fileName);
                        break;
                    case R.id.info_menu_option:
                        viewFileInfo(fileBasePath, fileName);
                        break;
                }
                return true;
            });
            popup.show();
        }

        private void viewFileInfo(String basePath, String fileName) {
            File file = new File(basePath, fileName);

            // Check if the file exists
            if (file.exists()) {
                String fileSize = FileBrowserUtils.getFileSize(file);
                // Get the last modified date
                long lastModifiedTimestamp = file.lastModified();
                // Format the timestamp to a readable date format
                String lastModifiedDate = FileBrowserUtils.getLastModified(lastModifiedTimestamp);
                Map<String, String> placeholders = new HashMap<>();
                placeholders.put("[FileName]", fileName);
                placeholders.put("[FileSize]", fileSize);
                placeholders.put("[LastMod]", lastModifiedDate);
                placeholders.put("[FileNameLabel]", getString(R.string.file_name_label));
                placeholders.put("[FileSizeLabel]", getString(R.string.file_size_label));
                placeholders.put("[LastModLabel]", getString(R.string.last_mod_label));
                placeholders.put("[FileDetails]", getString(R.string.file_detail_dialog_title));
                final AlertDialog.Builder builder =
                        CommonDialogUtils.getAlertWebViewWithOneButton(context, R.raw.file_dialog,
                                placeholders, context.getResources().getString(R.string.button_ok),
                                null
                        );
                builder.show();
            }
        }

        private void deleteFile(String basePath, String fileName) {
            if (browserRules != null && browserRules.isDisallowFileDelete()) {
                Toast.makeText(FileBrowserActivity.this,
                        getString(R.string.toast_secure_file_disalllow_delete), Toast.LENGTH_LONG).show();
                return;
            }
            String oldFilePath = basePath + fileName;
            File toDelete = new File(oldFilePath);
            if (toDelete.exists()) {
                toDelete.delete();
                initialize();
                adapter.notifyDataSetChanged();
            }
        }

        private void renameFile(String basePath, String fileName) {
            if (browserRules != null && browserRules.isDisallowFileRename()) {
                Toast.makeText(FileBrowserActivity.this,
                        getString(R.string.toast_secure_file_disalllow_rename), Toast.LENGTH_LONG).show();
                return;
            }
            String fileNamePattern = "^(?!\\.)[A-Za-z0-9 _-]+(?:\\.[A-Za-z0-9 _-]+)*(?<!\\.)$";
            EditText etFilename = new EditText(FileBrowserActivity.this);
            String oldFilePath = basePath + fileName;
            etFilename.addTextChangedListener(new TextWatcher() {
                @Override
                public void beforeTextChanged(CharSequence s, int start, int count, int after) {
                }

                @Override
                public void onTextChanged(CharSequence s, int start, int before, int count) {
                }

                @Override
                public void afterTextChanged(Editable s) {
                    if (!s.toString().matches(fileNamePattern)) {
                        etFilename.setError(getResources().getString(R.string.error_invalid_file));
                    } else {
                        etFilename.setError(null); // Clear the error
                    }
                }
            });

            DialogInterface.OnClickListener cancelClickListener = (dialog, which) -> {
                dialog.dismiss();
            };

            DialogInterface.OnClickListener okClickListener = (dialog, which) -> {
                if (etFilename.getText() != null && !etFilename.getText().toString().isEmpty()) {
                    String extension = FileBrowserUtils.getExtension(fileName);
                    String newFilePath;
                    if (extension != null && !extension.isBlank()) {
                        newFilePath = basePath + etFilename.getText() + "." + FileBrowserUtils.getExtension(fileName);
                    } else {
                        newFilePath = basePath + etFilename.getText();
                    }
                    if (FileBrowserUtils.renameFile(oldFilePath, newFilePath)) {
                        initialize();
                        adapter.notifyDataSetChanged();
                    }
                    dialog.dismiss();
                } else {
                    etFilename.setError(getResources().getString(R.string.error_invalid_file));
                }
            };

            AlertDialog dialog =
                    CommonDialogUtils.getAlertDialogWithTwoButtonAndEditView(FileBrowserActivity.this,
                            getString(R.string.dialog_secure_file_rename_title),
                            getString(R.string.button_ok), getString(R.string.button_cancel),
                            okClickListener, cancelClickListener, etFilename).create();
            etFilename.setText(FileBrowserUtils.getFileNameWithoutExtension(fileName));
            etFilename.setHint(getString(R.string.dialog_secure_file_rename_hint));
            dialog.show();
        }

        @Override
        public View getView(final int position, View convertView, ViewGroup parent) {

            ViewHolder holder;
            String fileName = displayedValues.get(position).getFileName();
            String drawableName = FileBrowserUtils.getDrawableNameForExtension(fileName);
            String filePathEnc = FileBrowserUtils.getBaseSecureFolderPath(context)
                    + File.separator + fileName;

            int resID = getResources().getIdentifier(drawableName, "drawable", getPackageName());
            if (convertView == null) {
                holder = new ViewHolder();
                convertView = inflater.inflate(R.layout.file_browser_row, null);
                holder.llContainer = convertView.findViewById(R.id.llContainer);
                holder.actionContainer = convertView.findViewById(R.id.actionContainer);
                holder.tvName = convertView.findViewById(R.id.tvName);
                holder.ivExtension = convertView.findViewById(R.id.ivExtention);
                holder.tvDetails = convertView.findViewById(R.id.tvDetails);
                holder.paddle = convertView.findViewById(R.id.paddle);
                convertView.setTag(holder);
            } else {
                holder = (ViewHolder) convertView.getTag();
            }
            if (resID != 0) {
                holder.ivExtension.setBackgroundResource(resID);
            }
            holder.tvName.setText(displayedValues.get(position).getFileName());
            @SuppressLint({"StringFormatMatches", "StringFormatInvalid", "LocalSuppress"})
            String descriptionText = String.format(
                    getResources().getString(R.string.txt_file_info),
                    displayedValues.get(position).getSize(),
                    displayedValues.get(position).getLastModified()
            );
            holder.tvDetails.setText(descriptionText);

            Set<String> files = Preference.getStringSet(context, Constants.PreferenceFlag.SECURE_FOLDER_DECRYPTED_FILES);
            if (files != null && files.contains(filePathEnc)) {
                holder.paddle.setBackground(getDrawable(R.drawable.unlock));
            } else {
                holder.paddle.setBackground(getDrawable(R.drawable.icons_lock));
            }

            holder.actionContainer.setOnClickListener(v -> {
                String filePath = FileBrowserUtils.getBaseSecureFolderPath(context)
                        + File.separator + displayedValues.get(position).getFileName();
                File targetFile = new File(filePath);
                boolean isDecryptedFile = false;
                if (Preference.hasPreferenceKey(context, Constants.PreferenceFlag.SECURE_FOLDER_DECRYPTED_FILES)
                        && Preference.getStringSet(context, Constants.PreferenceFlag.SECURE_FOLDER_DECRYPTED_FILES)
                        .contains(targetFile.getAbsolutePath())) {
                    isDecryptedFile = true;
                }
                showMenu(v, isDecryptedFile, FileBrowserUtils.getBaseSecureFolderPath(context)
                        + File.separator, fileName);


            });

            holder.llContainer.setOnClickListener(v -> {
                String filePath = FileBrowserUtils.getBaseSecureFolderPath(context)
                        + File.separator + displayedValues.get(position).getFileName();
                if (Preference.hasPreferenceKey(context, Constants.PreferenceFlag.SECURE_FOLDER_DECRYPTED_FILES)
                        && Preference.getStringSet(context, Constants.PreferenceFlag.SECURE_FOLDER_DECRYPTED_FILES)
                        .contains(filePath)) {
                    displayFile(new File(filePath));
                } else {
                    Toast.makeText(FileBrowserActivity.this,
                            getString(R.string.toast_secure_file_decrypt_first), Toast.LENGTH_LONG).show();
                }
            });

            return convertView;
        }

        @Override
        public Filter getFilter() {
            return new Filter() {

                @SuppressWarnings("unchecked")
                @Override
                protected void publishResults(CharSequence constraint, FilterResults results) {

                    displayedValues = (ArrayList<FileListItem>) results.values; // has the filtered values
                    notifyDataSetChanged();  // notifies the data with new filtered values
                }

                @Override
                protected FilterResults performFiltering(CharSequence constraint) {
                    FilterResults results = new FilterResults();        // Holds the results of a filtering operation in values
                    ArrayList<FileListItem> FilteredArrList = new ArrayList<>();

                    if (originalValues == null) {
                        originalValues = new ArrayList<>(displayedValues); // saves the original data in originalValues
                    }

                    //If constraint(CharSequence that is received) is null returns the
                    // originalValues(Original) values else does the Filtering and
                    // returns FilteredArrList(Filtered)
                    if (constraint == null || constraint.length() == 0) {
                        // set the Original result to return
                        results.count = originalValues.size();
                        results.values = originalValues;
                    } else {
                        constraint = constraint.toString().toLowerCase();
                        for (int i = 0; i < originalValues.size(); i++) {
                            FileListItem fileListItem = originalValues.get(i);
                            String data = fileListItem.getFileName();
                            if (data.toLowerCase().startsWith(constraint.toString())) {
                                FilteredArrList.add(new FileListItem(fileListItem.getFileName(),
                                        fileListItem.getType(),
                                        fileListItem.getSize(),
                                        fileListItem.getLastModified()));
                            }
                        }
                        // set the Filtered result to return
                        results.count = FilteredArrList.size();
                        results.values = FilteredArrList;
                    }
                    return results;
                }
            };
        }
    }

    private void openFilePicker() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        startActivityForResult(intent, PICK_FILE_REQUEST_CODE);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        if (requestCode == PICK_FILE_REQUEST_CODE && resultCode == RESULT_OK && data != null) {
            Uri fileUri = data.getData();
            Log.d(TAG, "Selected fileUri: " + fileUri.toString());

            ExecutorService executor = Executors.newSingleThreadExecutor();
            executor.execute(() -> {
                // Move the file to a predefined directory
                boolean moved = FileBrowserUtils.moveFile(fileUri, this);
                Log.d(TAG, "File successfully moved: " + moved);
            });
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        // Unregister the receiver
        LocalBroadcastManager.getInstance(this).unregisterReceiver(messageReceiver);
    }
}


