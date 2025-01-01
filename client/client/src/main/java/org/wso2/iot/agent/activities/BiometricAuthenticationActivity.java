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

package org.wso2.iot.agent.activities;

import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.Settings;
import android.util.Log;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.RelativeLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.biometric.BiometricManager;
import androidx.biometric.BiometricPrompt;
import androidx.core.content.ContextCompat;

import com.google.gson.Gson;

import org.wso2.iot.agent.R;
import org.wso2.iot.agent.file.browser.FileBrowserActivity;
import org.wso2.iot.agent.file.browser.FileBrowserRules;
import org.wso2.iot.agent.file.secure.folder.KeyStoreManagerException;
import org.wso2.iot.agent.file.secure.folder.SecureFolderManager;
import org.wso2.iot.agent.file.secure.folder.StorageHelper;
import org.wso2.iot.agent.utils.CommonDialogUtils;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.DateUtils;
import org.wso2.iot.agent.utils.Preference;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.Executor;

public class BiometricAuthenticationActivity extends AppCompatActivity {

    private EditText editTextPin;
    private Button buttonValidatePin;
    private Button buttonBiometric;
    private String savedPin;
    private int incorrectCount;
    FileBrowserRules rules;
    private static final String TAG = BiometricAuthenticationActivity.class.getSimpleName();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_pin_biomatric_authentication);

        editTextPin = findViewById(R.id.editTextPin);
        buttonValidatePin = findViewById(R.id.buttonValidatePin);
        buttonBiometric = findViewById(R.id.buttonBiometric);

        savedPin = Preference.getString(this, Constants.PreferenceFlag.SHARED_PREF_PIN);

        if (savedPin == null || savedPin.isEmpty()) {
            loadPinCodeActivity();
        }

        String payload = Preference.getString(this, Constants.PreferenceFlag.SECURE_FOLDER_POLICY);
        if (payload != null) {
            rules = new Gson().fromJson(payload, FileBrowserRules.class);
        }

        // Check biometric support
        BiometricManager biometricManager = BiometricManager.from(this);
        if (biometricManager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG | BiometricManager.Authenticators.DEVICE_CREDENTIAL)
                == BiometricManager.BIOMETRIC_SUCCESS && (rules == null || rules.isBiometricAllowed())) {
            buttonBiometric.setVisibility(View.VISIBLE); // Show button only if biometric is supported
        } else {
            buttonBiometric.setVisibility(View.GONE); // Hide button if biometric is not supported
            findViewById(R.id.devider).setVisibility(View.GONE);
            findViewById(R.id.deviderText).setVisibility(View.GONE);
            findViewById(R.id.buttonBiometric).setVisibility(View.GONE);

            // Make the pin view center in parent
            RelativeLayout pinRL = findViewById(R.id.pinRL);
            RelativeLayout.LayoutParams buttonParams = new RelativeLayout.LayoutParams(
                    RelativeLayout.LayoutParams.MATCH_PARENT,
                    RelativeLayout.LayoutParams.WRAP_CONTENT
            );
            buttonParams.addRule(RelativeLayout.CENTER_IN_PARENT, RelativeLayout.TRUE);
            pinRL.setLayoutParams(buttonParams);
            pinRL.setGravity(Gravity.CENTER);

            // To make easier to login, auto open the keyboard
            editTextPin.requestFocus();
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            imm.toggleSoftInput(InputMethodManager.SHOW_FORCED, InputMethodManager.HIDE_IMPLICIT_ONLY);
        }

        //  For faster PIN validation, make the done button behave the same as validate button
        editTextPin.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override
            public boolean onEditorAction(TextView v, int actionId, KeyEvent event) {
                if (actionId == EditorInfo.IME_ACTION_DONE) {
                    // Handle the action for "Done" button
                    String enteredPin = editTextPin.getText().toString();
                    validatePin(enteredPin);
                    return true; // Return true to consume the event
                }
                return false; // Return false to let other handlers process the event
            }
        });

        buttonValidatePin.setOnClickListener(v -> {
            String enteredPin = editTextPin.getText().toString();
            validatePin(enteredPin);
        });

        buttonBiometric.setOnClickListener(v -> {
            authenticateWithBiometrics();
        });
    }

    private void loadPinCodeActivity() {
        Intent intent =
                new Intent(this, PinCodeActivity.class);
        intent.putExtra(Constants.FROM_ACTIVITY_NAME, BiometricAuthenticationActivity.class.getSimpleName());
        intent.putExtra(Constants.INTENT_EXTRA_ACTION, Constants.INTENT_EXTRA_ACTION_NEW_PIN);
        startActivity(intent);
        finish();
    }

    private void validatePin(String enteredPin) {
        if (enteredPin.equals(savedPin)) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && !Environment.isExternalStorageManager()) {
                CommonDialogUtils.getAlertDialogWithOneButtonAndTitle(this,
                        getResources().getString(R.string.dialog_all_fill_title),
                        getResources().getString(R.string.dialog_all_fill_message),
                        getResources().getString(R.string.button_ok),
                        (dialog, which) -> {
                            Intent intent = new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION);
                            startActivityForResult(intent, Constants.ALL_FILE_ACCESS_REQUEST_CODE);
                        });
            } else {
                Log.i(TAG, "Already has file access or bellow Android 11");
                onActivityResult(Constants.ALL_FILE_ACCESS_REQUEST_CODE, -1, null);
            }
            Toast.makeText(this, getString(R.string.pin_is_correct), Toast.LENGTH_SHORT).show();
        } else {
            incorrectCount++;
            String msg = getString(R.string.incorrect_pin);
            if (rules != null) {
                if (rules.getMaximumAttemptsBeforeWipe() > incorrectCount) {
                    int remainingAttempts = rules.getMaximumAttemptsBeforeWipe() - incorrectCount;
                    msg = getString(R.string.incorrect_pin_with_attemps, remainingAttempts);
                } else if (rules.getMaximumAttemptsBeforeWipe() <= incorrectCount) {
                    SecureFolderManager secureFolderManager = null;
                    try {
                        secureFolderManager = new SecureFolderManager(this, Constants.SecureFolder.FOLDER_NAME);
                        secureFolderManager.deleteAllFiles();
                        Toast.makeText(this, getString(R.string.folder_wiped), Toast.LENGTH_SHORT).show();
                        finish();
                    } catch (KeyStoreManagerException | IOException e) {
                        Log.e(TAG, "Could not delete files: " + e.getMessage());
                    }
                }
            }
            Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == Constants.ALL_FILE_ACCESS_REQUEST_CODE) {
            StorageHelper.createFolderInExternalStorage(Constants.SecureFolder.SYNC_FOLDER_NAME);
            openFileBrowser();
            // Proceed with authenticated actions
        }
    }

    private void authenticateWithBiometrics() {
        Executor executor = ContextCompat.getMainExecutor(this);
        BiometricPrompt biometricPrompt = new BiometricPrompt(BiometricAuthenticationActivity.this,
                executor, new BiometricPrompt.AuthenticationCallback() {
            @Override
            public void onAuthenticationError(int errorCode, @NonNull CharSequence errString) {
                super.onAuthenticationError(errorCode, errString);
                Toast.makeText(getApplicationContext(), getString(R.string.authentication_error) + errString, Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onAuthenticationSucceeded(@NonNull BiometricPrompt.AuthenticationResult result) {
                super.onAuthenticationSucceeded(result);
                Toast.makeText(getApplicationContext(), getString(R.string.authentication_succeeded), Toast.LENGTH_SHORT).show();
                openFileBrowser();
                // Proceed with authenticated actions
            }

            @Override
            public void onAuthenticationFailed() {
                super.onAuthenticationFailed();
                Toast.makeText(getApplicationContext(), getString(R.string.authentication_failed_toast), Toast.LENGTH_SHORT).show();
            }
        });

        BiometricPrompt.PromptInfo promptInfo = new BiometricPrompt.PromptInfo.Builder()
                .setTitle(getString(R.string.biometric_authentication))
                .setSubtitle(getString(R.string.log_in_using_your_biometric_credential))
                .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG | BiometricManager.Authenticators.DEVICE_CREDENTIAL)
                .build();

        biometricPrompt.authenticate(promptInfo);
    }

    private void openFileBrowser() {
        Intent intent = new Intent(this, FileBrowserActivity.class);
        FileBrowserRules fileBrowserRules = new FileBrowserRules();
        Map<String, String> fileExtensionOpeningPackages = new HashMap<>();
        fileExtensionOpeningPackages.put("pdf", "com.google.android.apps.docs");
        fileBrowserRules.setFileExtensionOpeningPackages(fileExtensionOpeningPackages);
        fileBrowserRules.setFileExtensionOpeningPackages(fileExtensionOpeningPackages);
        intent.putExtra(Constants.FILE_BROWSER.FILE_BROWSER_DATA, fileBrowserRules);
        startActivity(intent);
        finish();
    }
}