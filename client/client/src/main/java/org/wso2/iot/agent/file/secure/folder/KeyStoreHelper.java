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
import android.os.Build;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import android.util.Log;

import androidx.annotation.RequiresApi;

import org.apache.commons.io.IOUtils;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;

import javax.crypto.Cipher;
import javax.crypto.CipherInputStream;
import javax.crypto.CipherOutputStream;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.security.InvalidAlgorithmParameterException;
import java.security.KeyStore;
import java.security.KeyStoreException;
import java.security.NoSuchAlgorithmException;
import java.security.NoSuchProviderException;
import java.security.UnrecoverableKeyException;
import java.security.cert.CertificateException;
public class KeyStoreHelper {
    private static final String KEY_ALIAS = "my_secret_key14";
    private static final String ANDROID_KEYSTORE = "AndroidKeyStore";
    private static volatile SecretKey secretKey;
    private static final String TAG = KeyStoreHelper.class.getSimpleName();

    /**
     * Saves the SecretKey to shared preferences by encoding it in Base64.
     * @param context Application context.
     * @param secretKey The SecretKey to be saved.
     */
    private static void saveSecretKey(Context context, SecretKey secretKey) {
        String encodedKey = Base64.encodeToString(secretKey.getEncoded(), Base64.DEFAULT);
        Preference.putString(context, Constants.PreferenceFlag.SECURE_FOLDER_KEY, encodedKey);
    }

    /**
     * Loads the SecretKey from shared preferences by decoding it from Base64.
     * @param context Application context.
     * @return The decoded SecretKey, or null if not found.
     */
    private static SecretKey loadFallbackSecretKey(Context context) {
        String encodedKey = Preference.getString(context, Constants.PreferenceFlag.SECURE_FOLDER_KEY);
        if (encodedKey != null) {
            byte[] decodedKey = Base64.decode(encodedKey, Base64.DEFAULT);
            return new SecretKeySpec(decodedKey, 0, decodedKey.length, Constants.SecureFolder.ENCRYPTION_PROTOCOL);
        }
        return null;
    }

    /**
     * Generates a key in the Android Keystore (API level 23 and above).
     * @return The generated SecretKey.
     * @throws KeyStoreManagerException if an error occurs during key generation.
     */
    @RequiresApi(api = Build.VERSION_CODES.M)
    private static SecretKey generateKeyInKeystore() throws KeyStoreManagerException {
        try {
            KeyStore keyStore = KeyStore.getInstance(ANDROID_KEYSTORE);
            keyStore.load(null);

            // Check if the key already exists in the Keystore
            if (!keyStore.containsAlias(KEY_ALIAS)) {
                Log.i(TAG, "Creating new key");
                KeyGenerator keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE);
                keyGenerator.init(
                        new KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                                .setBlockModes(KeyProperties.BLOCK_MODE_CBC)
                                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_PKCS7)
                                .setKeySize(256)
                                .setRandomizedEncryptionRequired(false)
                                .build()
                );
                return keyGenerator.generateKey();
            } else {
                // This will save in Android keystore
                return (SecretKey) keyStore.getKey(KEY_ALIAS, null);
            }
        } catch (KeyStoreException e) {
            String msg = "Could not open java keystore: " + e.getMessage();
            Log.e(TAG, msg);
            throw new KeyStoreManagerException(msg, e);
        } catch (InvalidAlgorithmParameterException e) {
            String msg = "Invalid algorithm parameter: " + e.getMessage();
            Log.e(TAG, msg);
            throw new KeyStoreManagerException(msg, e);
        } catch (CertificateException e) {
            String msg = "Certificate error: " + e.getMessage();
            Log.e(TAG, msg);
            throw new KeyStoreManagerException(msg, e);
        } catch (IOException e) {
            String msg = "I/O error: " + e.getMessage();
            Log.e(TAG, msg);
            throw new KeyStoreManagerException(msg, e);
        } catch (NoSuchAlgorithmException e) {
            String msg = "No such algorithm: " + e.getMessage();
            Log.e(TAG, msg);
            throw new KeyStoreManagerException(msg, e);
        } catch (NoSuchProviderException e) {
            String msg = "No such provider: " + e.getMessage();
            Log.e(TAG, msg);
            throw new KeyStoreManagerException(msg, e);
        } catch (UnrecoverableKeyException e) {
            String msg = "Unrecoverable key: " + e.getMessage();
            Log.e(TAG, msg);
            throw new KeyStoreManagerException(msg, e);
        }
    }

    /**
     * Generates a key and saves it in shared preferences (fallback for older devices).
     * @param context Application context.
     * @return The generated SecretKey.
     * @throws KeyStoreManagerException if an error occurs during key generation.
     */
    private static SecretKey generateKeyFallback(Context context) throws KeyStoreManagerException {
        try {
            KeyGenerator keyGen = KeyGenerator.getInstance(Constants.SecureFolder.ENCRYPTION_PROTOCOL);
            keyGen.init(256); // for AES-256 encryption
            SecretKey secretKey = keyGen.generateKey();
            saveSecretKey(context, secretKey);
            return secretKey;
        } catch (NoSuchAlgorithmException e) {
            String msg = "AES Algorithm not found: " + e.getMessage();
            Log.e(TAG, msg);
            throw new KeyStoreManagerException(msg, e);
        }
    }

    /**
     * Retrieves the SecretKey, generating it if necessary.
     * @param context Application context.
     * @return The retrieved or generated SecretKey.
     * @throws KeyStoreManagerException if an error occurs during key retrieval or generation.
     */
    public static SecretKey getKey(Context context) throws KeyStoreManagerException {
        if (secretKey == null) {
            synchronized (KeyStoreHelper.class) {
                if (secretKey == null) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        secretKey = generateKeyInKeystore();
                        Log.i(TAG, "Encryption key obtained with keystore");
                    } else {
                        secretKey = loadFallbackSecretKey(context);
                        if (secretKey == null) {
                            secretKey = generateKeyFallback(context);
                            Log.i(TAG, "Encryption key obtained with fallback mode");
                        }
                    }
                }
            }
        }
        return secretKey;
    }
}
