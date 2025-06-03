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
package org.wso2.iot.agent.utils;

import android.Manifest;
import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.accounts.Account;
import android.accounts.AccountManager;
import android.accounts.AuthenticatorException;
import android.accounts.OperationCanceledException;
import android.annotation.SuppressLint;
import android.app.ActivityManager;
import android.app.AppOpsManager;
import android.app.KeyguardManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.admin.DevicePolicyManager;
import android.app.usage.NetworkStats;
import android.app.usage.NetworkStatsManager;
import android.app.usage.UsageEvents;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.pm.ServiceInfo;
import android.content.res.Resources;
import android.location.Location;
import android.location.LocationManager;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkInfo;
import android.os.Build;
import android.os.Bundle;
import android.os.RemoteException;
import android.os.UserManager;
import android.provider.Settings;
import android.telephony.TelephonyManager;
import android.util.Base64;
import android.util.Log;
import android.view.accessibility.AccessibilityManager;

import androidx.annotation.RequiresApi;
import androidx.core.app.ActivityCompat;
import androidx.core.app.NotificationCompat;

import com.android.internal.org.bouncycastle.asn1.x509.ExtensionsGenerator;
import com.fasterxml.jackson.core.JsonGenerationException;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonMappingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.google.android.gms.common.ConnectionResult;
import com.google.android.gms.common.GoogleApiAvailability;
import com.google.gson.Gson;
import com.jakewharton.processphoenix.ProcessPhoenix;

import org.apache.commons.lang3.StringUtils;
import org.bouncycastle.asn1.ASN1Encodable;
import org.bouncycastle.asn1.ASN1ObjectIdentifier;
import org.bouncycastle.asn1.DERInteger;
import org.bouncycastle.asn1.DEROctetString;
import org.bouncycastle.jce.PKCS10CertificationRequest;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.bouncycastle.jce.provider.asymmetric.ec.KeyPairGenerator;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.wso2.iot.agent.AndroidAgentException;
import org.wso2.iot.agent.R;
import org.wso2.iot.agent.activities.BackgroundActivity;
import org.wso2.iot.agent.activities.LockActivity;
import org.wso2.iot.agent.api.ApplicationManager;
import org.wso2.iot.agent.api.DeviceInfo;
import org.wso2.iot.agent.api.DeviceState;
import org.wso2.iot.agent.api.ResultCallBack;
import org.wso2.iot.agent.beans.AccountRestriction;
import org.wso2.iot.agent.beans.AppRestriction;
import org.wso2.iot.agent.beans.CertificateDetails;
import org.wso2.iot.agent.beans.GeofenceData;
import org.wso2.iot.agent.beans.LatLngBound;
import org.wso2.iot.agent.beans.Operation;
import org.wso2.iot.agent.beans.UnregisterProfile;
import org.wso2.iot.agent.events.listeners.DeviceCertCreationListener;
import org.wso2.iot.agent.proxy.APIController;
import org.wso2.iot.agent.proxy.OTPAPIController;
import org.wso2.iot.agent.proxy.beans.CredentialTypeWrapper;
import org.wso2.iot.agent.proxy.beans.EndPointInfo;
import org.wso2.iot.agent.proxy.interfaces.APIResultCallBack;
import org.wso2.iot.agent.proxy.interfaces.TokenCallBack;
import org.wso2.iot.agent.proxy.utils.Constants.HTTP_METHODS;
import org.wso2.iot.agent.services.AgentDeviceAdminReceiver;
import org.wso2.iot.agent.services.DynamicClientManager;
import org.wso2.iot.agent.services.EnrollmentService;
import org.wso2.iot.agent.services.EventRevokeHandler;
import org.wso2.iot.agent.services.LocationUpdateReceiver;
import org.wso2.iot.agent.services.PolicyOperationsMapper;
import org.wso2.iot.agent.services.PolicyRevokeHandler;
import org.wso2.iot.agent.services.ResultPayload;
import org.wso2.iot.agent.services.SystemServiceResponseReceiver;
import org.wso2.iot.agent.services.location.LocationService;

import java.io.BufferedInputStream;
import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.security.InvalidAlgorithmParameterException;
import java.security.InvalidKeyException;
import java.security.KeyPair;
import java.security.KeyStore;
import java.security.KeyStoreException;
import java.security.NoSuchAlgorithmException;
import java.security.NoSuchProviderException;
import java.security.SecureRandom;
import java.security.Security;
import java.security.SignatureException;
import java.security.cert.CertificateException;
import java.security.cert.CertificateFactory;
import java.security.cert.Extension;
import java.security.cert.X509Certificate;
import java.security.spec.RSAKeyGenParameterSpec;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.security.auth.x500.X500Principal;


import static android.content.Context.ACCOUNT_SERVICE;

/**
 * This class represents all the common functions used throughout the application.
 */
public class CommonUtils {

    private static final String TAG = CommonUtils.class.getSimpleName();
    private static final String PROTOCOL_HTTPS = "https://";
    private static final String PROTOCOL_HTTP = "http://";
    private static final String PORT_HTTPS = "443";
    private static final String PORT_HTTP = "80";
    private static final String COLON = ":";
    private static final String DEVICE_ID = "DEVICE_ID";

    private static String serverUrl = null;

    /**
     * Calls the secured API.
     *
     * @param context           -The Activity which calls an API..
     * @param endpoint          -The API endpoint.
     * @param methodType        -The method type.
     * @param apiResultCallBack -The API result call back object.
     * @param requestCode       -The request code.
     */
    public static void callSecuredAPI(Context context, String endpoint, HTTP_METHODS methodType,
                                      String requestParams,
                                      APIResultCallBack apiResultCallBack, int requestCode) {

        EndPointInfo endPointInfo = new EndPointInfo();
        endPointInfo.setEndPoint(endpoint);
        Log.d("PUBLISH_LOCATION", endpoint);
        endPointInfo.setHttpMethod(methodType);
        if (requestParams != null) {
            endPointInfo.setRequestParams(requestParams);
        }

        APIController apiController;

        //noinspection ConstantConditions
        if (org.wso2.iot.agent.proxy.utils.Constants.Authenticator.AUTHENTICATOR_IN_USE.
                equals(org.wso2.iot.agent.proxy.utils.Constants.Authenticator.
                        MUTUAL_SSL_AUTHENTICATOR)
                || org.wso2.iot.agent.proxy.utils.Constants.Authenticator.AUTHENTICATOR_IN_USE.
                equals(org.wso2.iot.agent.proxy.utils.Constants.Authenticator.
                        BASIC_AUTH_AUTHENTICATOR)) {
            apiController = new APIController();
            apiController.securedNetworkCall(apiResultCallBack, requestCode, endPointInfo, context);
        } else {
            String clientKey = Preference.getString(context, Constants.CLIENT_ID);
            String clientSecret = Preference.getString(context, Constants.CLIENT_SECRET);
            if (clientKey != null && !clientKey.isEmpty() && !clientSecret.isEmpty()) {
                apiController = new APIController(clientKey, clientSecret);
                apiController.invokeAPI(endPointInfo, apiResultCallBack, requestCode,
                        context.getApplicationContext());
            }
        }

    }

    /**
     * Generates keys, CSR and certificates for the devices.
     *
     * @param context  - Application context.
     * @param listener - DeviceCertCreationListener which provide device .
     */
    public static void generateDeviceCertificate(final Context context,
                                                 final DeviceCertCreationListener listener,
                                                 CredentialTypeWrapper credentialTypeWrapper) {

        if (context.getFileStreamPath(Constants.DEVICE_CERTIFCATE_NAME).exists()) {
            try {
                listener.onDeviceCertCreated(new BufferedInputStream(context.openFileInput(Constants.DEVICE_CERTIFCATE_NAME)), null);
            } catch (FileNotFoundException e) {
                Log.e(TAG, e.getMessage());
                listener.onDeviceCertCreated(null,
                        new HashMap<String, String>(){{ put(Constants.STATUS, Constants.CertificateResponse.ERROR_1000);}});
            }
            return;
        } else {
            try {
                // Older Android versions(bellow SDK18) comes with a a bouncy castle by default and
                // this will conflict with out library version. Hence, removing this in the runtime
                Security.removeProvider("BC");
                BouncyCastleProvider bc = new BouncyCastleProvider();
                Security.insertProviderAt(bc, 1);

                java.security.KeyPairGenerator keyGen = java.security.KeyPairGenerator.getInstance("RSA", "BC");
                RSAKeyGenParameterSpec spec = new RSAKeyGenParameterSpec(4096, RSAKeyGenParameterSpec.F4);
                keyGen.initialize(spec);
                KeyPair deviceKeyPair = keyGen.generateKeyPair();
                X500Principal subject = new X500Principal("CN=" + getDeviceId(context));
                PKCS10CertificationRequest csr = new PKCS10CertificationRequest(Constants
                        .DEVICE_KEY_ALGO, subject, deviceKeyPair.getPublic(), null, deviceKeyPair.getPrivate());

                EndPointInfo endPointInfo = new EndPointInfo();
                endPointInfo.setHttpMethod(org.wso2.iot.agent.proxy.utils.Constants.HTTP_METHODS.POST);

                endPointInfo.setEndPoint(CommonUtils.getServerURL(context) + CommonUtils.getSCEPEndpoint(context));
                CertificateDetails certificateDetails = new CertificateDetails();
                certificateDetails.setCsr(Base64.encodeToString(csr.getEncoded(), Base64.DEFAULT));
                endPointInfo.setRequestParams(new Gson().toJson(certificateDetails));

                TokenCallBack tokenCallBack;
                // Fresh enrollment based on SCEP
                if (!Preference.getBoolean(context, Constants.PreferenceFlag.REGISTERED)
                        && credentialTypeWrapper != null) {
                    // Handling download with IDP proxy as token authentication is not needed
                    tokenCallBack = new OTPAPIController(credentialTypeWrapper);
                } else {
                    tokenCallBack = new APIController();
                }
                tokenCallBack.invokeAPI(endPointInfo, (result, requestCode) -> {
                    try {
                        if (Constants.Code.SUCCESS.equals(result.get(Constants.STATUS))) {
                            CertificateFactory certFactory = CertificateFactory.getInstance("X.509");
                            InputStream in = new ByteArrayInputStream(Base64.decode(result.get("response"), Base64.DEFAULT));
                            X509Certificate cert = (X509Certificate) certFactory.generateCertificate(in);
                            ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();
                            KeyStore keyStore = KeyStore.getInstance("bks");
                            keyStore.load(null);
                            keyStore.setKeyEntry(Constants.DEVICE_CERTIFCATE_ALIAS, deviceKeyPair.getPrivate(),
                                    Constants.DEVICE_CERTIFCATE_PASSWORD.toCharArray(),
                                    new java.security.cert.Certificate[]{cert});
                            keyStore.store(byteArrayOutputStream, Constants.DEVICE_CERTIFCATE_PASSWORD.toCharArray());
                            FileOutputStream outputStream = context.openFileOutput(Constants.DEVICE_CERTIFCATE_NAME, Context.MODE_PRIVATE);
                            outputStream.write(byteArrayOutputStream.toByteArray());
                            byteArrayOutputStream.close();
                            outputStream.close();
                            listener.onDeviceCertCreated(new BufferedInputStream(context.openFileInput(Constants.DEVICE_CERTIFCATE_NAME)), result);
                        } else {
                            listener.onDeviceCertCreated(null, result);
                        }
                        return;
                    } catch (CertificateException e) {
                        Log.e(TAG, e.getMessage(), e);
                        listener.onDeviceCertCreated(null,
                                new HashMap<String, String>(){{ put(Constants.STATUS, Constants.CertificateResponse.ERROR_1006);}});
                    }  catch (KeyStoreException e) {
                        Log.e(TAG, e.getMessage(), e);
                        listener.onDeviceCertCreated(null,
                                new HashMap<String, String>(){{ put(Constants.STATUS, Constants.CertificateResponse.ERROR_1007);}});
                    } catch (NoSuchAlgorithmException e) {
                        Log.e(TAG, e.getMessage(), e);
                        listener.onDeviceCertCreated(null,
                                new HashMap<String, String>(){{ put(Constants.STATUS, Constants.CertificateResponse.ERROR_1008);}});
                    } catch (IOException e) {
                        Log.e(TAG, e.getMessage(), e);
                        listener.onDeviceCertCreated(null,
                                new HashMap<String, String>(){{ put(Constants.STATUS, Constants.CertificateResponse.ERROR_1009);}});
                    }
                }, Constants.SCEP_REQUEST_CODE, context);

            } catch (NoSuchAlgorithmException e) {
                Log.e(TAG, "No algorithm for key generation", e);
                listener.onDeviceCertCreated(null,
                        new HashMap<String, String>(){{ put(Constants.STATUS, Constants.CertificateResponse.ERROR_1001);}});
            } catch (SignatureException e) {
                Log.e(TAG, "Invalid Signature", e);
                listener.onDeviceCertCreated(null,
                        new HashMap<String, String>(){{ put(Constants.STATUS, Constants.CertificateResponse.ERROR_1002);}});
            } catch (NoSuchProviderException e) {
                Log.e(TAG, "Invalid provider", e);
                listener.onDeviceCertCreated(null,
                        new HashMap<String, String>(){{ put(Constants.STATUS, Constants.CertificateResponse.ERROR_1003);}});
            } catch (InvalidKeyException e) {
                Log.e(TAG, "Invalid key", e);
                listener.onDeviceCertCreated(null,
                        new HashMap<String, String>(){{ put(Constants.STATUS, Constants.CertificateResponse.ERROR_1004);}});
            } catch (InvalidAlgorithmParameterException e) {
                Log.e(TAG, "Invalid Algorithm", e);
                listener.onDeviceCertCreated(null,
                        new HashMap<String, String>(){{ put(Constants.STATUS, Constants.CertificateResponse.ERROR_1005);}});
            }
        }
    }

    /**
     * Clear application data.
     *
     * @param context - Application context.
     */
    public static void clearAppData(Context context) throws AndroidAgentException {
        try {
            revokePolicy(context);
        } catch (SecurityException e) {
            throw new AndroidAgentException("Error occurred while revoking policy", e);
        } finally {
            Preference.clearPreferences(context);
            context.deleteDatabase(Constants.EMM_DB);
            if (context.getFileStreamPath(Constants.DEVICE_CERTIFCATE_NAME).exists()) {
                context.getFileStreamPath(Constants.DEVICE_CERTIFCATE_NAME).delete();
            }
        }
    }

    /**
     * Returns network availability status.
     *
     * @param context - Application context.
     * @return - Network availability status.
     */
    public static boolean isNetworkAvailable(Context context) {
        ConnectivityManager connectivityManager =
                (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
        NetworkInfo info = null;
        if (connectivityManager != null) {
            info = connectivityManager.getActiveNetworkInfo();
        }
        return (info != null && info.isConnected());
    }

    /**
     * Convert given object to json formatted string.
     *
     * @param obj Object to be converted.
     * @return Json formatted string.
     * @throws AndroidAgentException Error while working with JSON conversion.
     */
    public static String toJSON(Object obj) throws AndroidAgentException {
        try {
            ObjectMapper mapper = new ObjectMapper();
            return mapper.writeValueAsString(obj);
        } catch (JsonMappingException e) {
            throw new AndroidAgentException("Error occurred while mapping class to json", e);
        } catch (JsonGenerationException e) {
            throw new AndroidAgentException("Error occurred while generating json", e);
        } catch (IOException e) {
            throw new AndroidAgentException("Error occurred while reading the stream", e);
        }
    }

    /**
     * This method is used to initiate the oauth client app unregister process.
     *
     * @param context Application context
     */
    public static void unRegisterClientApp(Context context, ResultCallBack callback) {
        String applicationName = Preference.getString(context, Constants.CLIENT_NAME);
        String consumerKey = Preference.getString(context, Constants.CLIENT_ID);
        String userId = Preference.getString(context, Constants.USERNAME);

        if (applicationName != null && !applicationName.isEmpty() &&
                consumerKey != null && !consumerKey.isEmpty() &&
                userId != null && !userId.isEmpty()) {

            UnregisterProfile profile = new UnregisterProfile();
            profile.setApplicationName(applicationName);
            profile.setConsumerKey(consumerKey);
            profile.setUserId(userId);
            DynamicClientManager dynamicClientManager = new DynamicClientManager(context, callback);
            boolean isUnregistered = dynamicClientManager.unregisterClient(profile);

            if (!isUnregistered) {
                Log.e(TAG, "Error occurred while removing the OAuth client app");
            }
        } else {
            Log.e(TAG, "Client credential is not available");
        }
    }

    /**
     * Disable admin privileges.
     *
     * @param context - Application context.
     */
    public static void disableAdmin(Context context) {
        DevicePolicyManager devicePolicyManager;
        ComponentName demoDeviceAdmin;
        devicePolicyManager = (DevicePolicyManager) context.getSystemService(Context.DEVICE_POLICY_SERVICE);
        demoDeviceAdmin = new ComponentName(context, AgentDeviceAdminReceiver.class);
        if (devicePolicyManager != null) {
            devicePolicyManager.removeActiveAdmin(demoDeviceAdmin);
        } else {
            Log.e(TAG, "Device policy manager unavailable");
        }
    }

    /**
     * Revoke currently enforced policy.
     *
     * @param context - Application context.
     */
    public static void revokePolicy(Context context) throws AndroidAgentException {
        String payload = Preference.getString(context, Constants.PreferenceFlag.APPLIED_POLICY);
        String correctivePolicyPayload = Preference.getString(context,
                Constants.PreferenceFlag.APPLIED_CORRECTIVE_POLICY);
        PolicyOperationsMapper operationsMapper = new PolicyOperationsMapper();
        ObjectMapper mapper = new ObjectMapper();
        mapper.configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
        mapper.configure(SerializationFeature.FAIL_ON_EMPTY_BEANS, false);

        PolicyRevokeHandler revokeHandler = new PolicyRevokeHandler(context);

        try {
            if (payload != null) {
                List<org.wso2.iot.agent.beans.Operation> operations = mapper.readValue(
                        payload,
                        mapper.getTypeFactory().constructCollectionType(List.class,
                                org.wso2.iot.agent.beans.Operation.class));
                for (org.wso2.iot.agent.beans.Operation op : operations) {
                    if (!Constants.Operation.ENROLLMENT_APP_INSTALL.equals(op.getCode())) {
                        op = operationsMapper.getOperation(op);
                        revokeHandler.revokeExistingPolicy(op);
                    }
                }
                Preference.putString(context, Constants.PreferenceFlag.APPLIED_POLICY, null);
                Intent intent = new Intent(Constants.PreferenceCOSUProfile.COSU_PROFILE_UPDATED_INTENT);
                context.sendBroadcast(intent);
            }
            if (correctivePolicyPayload != null) {
                revokeCorrectivePolicy(context, correctivePolicyPayload);
            }
        } catch (IOException e) {
            throw new AndroidAgentException("Error occurred while parsing stream", e);
        }
    }

    /**
     * Revoke any corrective policy bundle when policy becomes complaint
     * @param context application context
     * @param appliedCorrectivePolicy applied corrective policy bundle to be revoked
     * @throws AndroidAgentException is thrown when there is an error while revoking applied
     * corrective policy bundle
     */
    public static void revokeCorrectivePolicy(Context context, String appliedCorrectivePolicy)
            throws AndroidAgentException {
        revokePolicy(context, appliedCorrectivePolicy);
        Preference.removePreference(context, Constants.PreferenceFlag.APPLIED_CORRECTIVE_POLICY);
        Preference.putString(context, Constants.Operation.CORRECTIVE_POLICY,
                appliedCorrectivePolicy);
    }

    /**
     * Revoke corrective policies attached with operation
     * @param context application context
     * @param appliedCorrectivePolicy applied corrective policy bundle to be revoked
     * @param key preference key of the specific corrective policy bundle to be revoked
     * @throws AndroidAgentException is thrown when there is an error while revoking applied
     * corrective policy bundle
     */
    public static void revokeCorrectivePolicy(Context context, String appliedCorrectivePolicy,
                                              String key)
            throws AndroidAgentException {
        revokePolicy(context, appliedCorrectivePolicy);
        Set<String> policyIds = Preference
                .getStringSet(context, Constants.APPLIED_CORRECTIVE_POLICY_IDS);
        if (policyIds.contains(key)) {
            policyIds.remove(key);
            Preference.putStringSet(context, Constants.APPLIED_CORRECTIVE_POLICY_IDS, policyIds);
        }
        Preference.removePreference(context, key);
    }

    /**
     * Handle revoke of any corrective policy
     * @param context application context
     * @param appliedCorrectivePolicy applied corrective policy bundle to be revoked
     * @throws AndroidAgentException is thrown when there is an error while revoking applied
     * corrective policy bundle
     */
    private static void revokePolicy (Context context, String appliedCorrectivePolicy)
            throws AndroidAgentException {
        PolicyRevokeHandler revokeHandler = new PolicyRevokeHandler(context);
        PolicyOperationsMapper operationsMapper = new PolicyOperationsMapper();
        ObjectMapper mapper = new ObjectMapper();
        mapper.configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
        mapper.configure(SerializationFeature.FAIL_ON_EMPTY_BEANS, false);
        try {
            List<Operation> appliedCorrectivePolicyOperations = mapper.
                    readValue(appliedCorrectivePolicy, mapper.getTypeFactory().
                            constructCollectionType(List.class, Operation.class));
            for (Operation op : appliedCorrectivePolicyOperations) {
                if (!Constants.Operation.ENROLLMENT_APP_INSTALL.equals(op.getCode())
                    && !Constants.Operation.CORRECTIVE_POLICY.equals(op.getCode())) {
                    op = operationsMapper.getOperation(op);
                    revokeHandler.revokeExistingPolicy(op);
                }
            }
        } catch (IOException e) {
            String msg = "Error occurred while parsing corrective policy bundle stream to " +
                         "revoke corrective policy.";
            Log.e(TAG, msg);
            throw new AndroidAgentException(msg, e);
        }
    }
    /**
     * Clear client credentials.
     *
     * @param context - Application context.
     */
    public static void clearClientCredentials(Context context) {
        Preference.removePreference(context, Constants.CLIENT_ID);
        Preference.removePreference(context, Constants.CLIENT_SECRET);
    }

    public static void messageFirewallService(Context context, String operation, String payload) {
        Intent intent = new Intent(operation);
        Intent explicitIntent = createExplicitFromImplicitIntent(context, intent);
        if (explicitIntent != null) {
            intent = explicitIntent;
        }
        if (payload != null) {
            intent.putExtra(Constants.INTENT_EXTRA_OPERATION_PAYLOAD, payload);
        }
        intent.setPackage(Constants.FIREWALL.FIREWALL_PACKAGE);
        context.startService(intent);
    }

    /**
     * Call EMM system app in COPE mode.
     *
     * @param context   - Application context.
     * @param operation - Operation code.
     * @param command   - Shell command to be executed.
     * @param appUri    - App package/APK URI when an app operation executed.
     */
    public static void callSystemApp(Context context, String operation, String command, String appUri) {
        if (Constants.SYSTEM_APP_ENABLED) {
            Intent intent = new Intent(Constants.SYSTEM_APP_SERVICE_START_ACTION);
            Intent explicitIntent = createExplicitFromImplicitIntent(context, intent);
            if (explicitIntent != null) {
                intent = explicitIntent;
            }
            intent.putExtra(Constants.OPERATION_CODE, operation);
            intent.setPackage(Constants.AGENT_PACKAGE);

            if (appUri != null) {
                intent.putExtra("appUri", appUri);
            }

            if (command != null) {
                if (Constants.Operation.UPGRADE_FIRMWARE.equals(operation)) {
                    try {
                        JSONObject upgradeData = new JSONObject(command);
                        if (upgradeData.isNull(Constants.PreferenceFlag.FIRMWARE_UPGRADE_AUTOMATIC_RETRY)
                                && Preference.hasPreferenceKey(context,
                                Constants.PreferenceFlag.FIRMWARE_UPGRADE_IS_AUTOMATIC)) {
                            boolean isFirmwareUpgradeAutoRetry = Preference.getBoolean(context,
                                    Constants.PreferenceFlag.FIRMWARE_UPGRADE_IS_AUTOMATIC);
                            upgradeData.put(Constants.PreferenceFlag.FIRMWARE_UPGRADE_AUTOMATIC_RETRY,
                                    isFirmwareUpgradeAutoRetry);
                            command = upgradeData.toString();
                            Log.d(TAG, "Updated payload: " + command);
                        } else if (!upgradeData.isNull(Constants.PreferenceFlag.FIRMWARE_UPGRADE_AUTOMATIC_RETRY)) {
                            Preference.putBoolean(context, Constants.PreferenceFlag.FIRMWARE_UPGRADE_IS_AUTOMATIC,
                                    upgradeData.getBoolean(Constants.PreferenceFlag.FIRMWARE_UPGRADE_AUTOMATIC_RETRY));
                        } else {
                            upgradeData.put(Constants.PreferenceFlag.FIRMWARE_UPGRADE_AUTOMATIC_RETRY, false);
                            Preference.putBoolean(context, Constants.PreferenceFlag.FIRMWARE_UPGRADE_IS_AUTOMATIC, false);
                            Log.d(TAG, "Updated payload: " + command);
                        }
                    } catch (JSONException e) {
                        Log.e(TAG, "Could not parse Firmware upgrade operation", e);
                    }
                    if (Constants.DEBUG_MODE_ENABLED) {
                        Log.d(TAG, "Firmware Upgrade Operation Id that is sent to the system app : " + Preference.getInt
                                (context, "firmwareOperationId"));
                    }
                    intent.putExtra("operationId", Preference.getInt(context, "firmwareOperationId"));
                }
                intent.putExtra("command", command);
            }
            context.startServiceAsUser(intent, android.os.Process.myUserHandle());
        } else {
            Log.e(TAG, "System app not enabled.");
        }
    }

    public static void callSystemAppInit(Context context) {
        if (Constants.SYSTEM_APP_ENABLED) {
            Intent intent = new Intent(Constants.SYSTEM_APP_SERVICE_START_ACTION);
            Intent explicitIntent = createExplicitFromImplicitIntent(context, intent);
            if (explicitIntent != null) {
                intent = explicitIntent;
            }
            context.startServiceAsUser(intent, android.os.Process.myUserHandle());
        } else {
            Log.e(TAG, "System app not enabled.");
        }
    }

    public static boolean isSystemAppInstalled(Context context) {
        PackageManager packageManager = context.getPackageManager();
        boolean systemAppInstalled;
        try {
            packageManager.getPackageInfo(Constants.SYSTEM_SERVICE_PACKAGE, PackageManager.GET_ACTIVITIES);
            systemAppInstalled = true;
        } catch (PackageManager.NameNotFoundException e) {
            systemAppInstalled = false;
        }
        return systemAppInstalled;
    }

    public static List<String> getAllLaunchableApplications(Context context) {
        PackageManager packageManager = context.getPackageManager();
        List<ApplicationInfo> installedApps = packageManager
                .getInstalledApplications(PackageManager.GET_META_DATA);
        List<String> launchableInstalledApps = new ArrayList<>();
        for (ApplicationInfo app : installedApps) {
            if(packageManager.getLaunchIntentForPackage(app.packageName) != null){
                launchableInstalledApps.add(app.packageName);
            }
        }
        return launchableInstalledApps;
    }

    private static Intent createExplicitFromImplicitIntent(Context context, Intent implicitIntent) {
        //Retrieve all services that can match the given intent
        PackageManager pm = context.getPackageManager();
        List<ResolveInfo> resolveInfo = pm.queryIntentServices(implicitIntent, 0);

        //Make sure only one match was found
        if (resolveInfo == null || resolveInfo.size() != 1) {
            return null;
        }

        //Get component info and create ComponentName
        ResolveInfo serviceInfo = resolveInfo.get(0);
        String packageName = serviceInfo.serviceInfo.packageName;
        String className = serviceInfo.serviceInfo.name;
        ComponentName component = new ComponentName(packageName, className);

        //Create a new intent. Use the old one for extras and such reuse
        Intent explicitIntent = new Intent(implicitIntent);

        //Set the component to be explicit
        explicitIntent.setComponent(component);

        return explicitIntent;
    }

    public static void registerSystemAppReceiver(Context context) {
        IntentFilter filter = new IntentFilter(Constants.SYSTEM_APP_BROADCAST_ACTION);
        filter.addCategory(Intent.CATEGORY_DEFAULT);
        SystemServiceResponseReceiver receiver = new SystemServiceResponseReceiver();
        context.registerReceiver(receiver, filter);
    }

    /**
     * Get installed package list of applications in device
     *
     * @param context Context object
     * @return list of installed app packages
     */
    public static List<String> getInstalledAppPackages(Context context) {
        ApplicationManager applicationManager = new ApplicationManager(context.getApplicationContext());
        List<ApplicationInfo> installedApplications = applicationManager.getInstalledApplications();
        List<String> installedAppPackages = new ArrayList<>();
        for (ApplicationInfo appInfo : installedApplications) {
            installedAppPackages.add(appInfo.packageName);
        }
        return installedAppPackages;
    }

    /**
     * Get type list of accounts in device
     *
     * @param context Context object
     * @return list of account types
     */
    public static List<String> getAccountTypes(Context context) {
        List<String> accountTypes = new ArrayList<>();
        AccountManager accountManager = (AccountManager) context.getSystemService(ACCOUNT_SERVICE);
        if (accountManager != null) {
            Account[] accounts = accountManager.getAccounts();
            for (Account accInfo : accounts) {
                accountTypes.add(accInfo.type);
            }
        }
        return accountTypes;
    }

    /**
     * Get installed package list of applications in device by user
     *
     * @param context Context object
     * @return list of installed app packages
     */
    public static List<String> getInstalledAppPackagesByUser(Context context) {
        return new ApplicationManager(context.getApplicationContext()).getInstalledAppsByUser();
    }

    public static AppRestriction getAppRestrictionTypeAndList(Operation operation,
                                                              ResultPayload resultBuilder,
                                                              Resources resources)
            throws AndroidAgentException {
        AppRestriction appRestriction = new AppRestriction();
        JSONArray permittedApps = null;
        try {
            JSONObject payload = new JSONObject(operation.getPayLoad().toString());
            appRestriction.setRestrictionType(
                    (String) payload.get(Constants.AppRestriction.RESTRICTION_TYPE));
            if (payload.has(Constants.AppRestriction.DEVICE_APP_LIST)) {
                appRestriction.setDeviceAppLIst((String) payload.get(Constants.AppRestriction.DEVICE_APP_LIST));
            }
            if (!payload.isNull(Constants.AppRestriction.RESTRICTED_APPLICATIONS)) {
                permittedApps = payload.getJSONArray(Constants.AppRestriction.RESTRICTED_APPLICATIONS);
            }
        } catch (JSONException e) {
            if (resources != null && resultBuilder != null) {
                operation.setStatus(Constants.OPERATION_VALUE_ERROR);
                resultBuilder.build(operation);
            }
            throw new AndroidAgentException("Invalid JSON format.", e);
        }

        List<String> restrictedPackages = new ArrayList<>();

        if (permittedApps != null) {
            for (int i = 0; i < permittedApps.length(); i++) {
                try {
                    restrictedPackages.add((String) ((JSONObject) permittedApps.get(i))
                            .get(Constants.AppRuntimePermission.PACKAGE_NAME));
                } catch (JSONException e) {
                    if (resources != null && resultBuilder != null) {
                        operation.setStatus(Constants.OPERATION_VALUE_ERROR);
                        resultBuilder.build(operation);
                    }
                    throw new AndroidAgentException("Invalid JSON format", e);
                }
            }
        }

        appRestriction.setRestrictedList(restrictedPackages);
        return appRestriction;
    }

    public static AccountRestriction getAccountRestrictedConditionList(Context context, Operation operation,
                                                                       ResultPayload resultBuilder,
                                                                       Resources resources)
            throws AndroidAgentException {
        AccountRestriction accountRestriction = new AccountRestriction();
        JSONArray restrictedConditions = null;
        try {
            JSONObject payload = new JSONObject(operation.getPayLoad().toString());
            if (!payload.isNull(Constants.AccountRestriction.RESTRICTED_ACCOUNTS)) {
                restrictedConditions = payload.getJSONArray(Constants.AccountRestriction.RESTRICTED_ACCOUNTS);
            }
        } catch (JSONException e) {
            if (resources != null && resultBuilder != null) {
                operation.setStatus(Constants.OPERATION_VALUE_ERROR);
                operation.setOperationResponse("Error in parsing account restriction payload.");
                resultBuilder.build(operation);
            }
            throw new AndroidAgentException("Invalid JSON format.", e);
        }

        AccountManager accountManager = (AccountManager) context.getSystemService(ACCOUNT_SERVICE);
        int restrictedConditionCount = restrictedConditions.length();
        // find allowed account given pattern and limit and add those to list
        List<Account> allowedAccounts = new ArrayList<>();
        List<Account> disallowedAccounts = new ArrayList<>();
        if (accountManager != null) {
            if (restrictedConditionCount > 0) {
                for (int i = 0; i < restrictedConditionCount; i++) {
                    try {
                        JSONObject restriction = restrictedConditions.getJSONObject(i);
                        String resAccType = restriction.getString(Constants.DEVICE_ACCOUNT_TYPE);
                        int foundCount = 0;
                        // list given restriction type match accounts
                        Account[] accountsByType = accountManager.getAccountsByType(resAccType);
                        if (accountsByType.length > 0) {
                            for (Account account : accountsByType) {
                                Pattern pattern = Pattern.compile(restriction.getString(Constants.AccountRestriction.ACCOUNT_DOMAIN));
                                Matcher matcher = pattern.matcher(account.name);
                                // check given account name(domain) are exist in device or not
                                if (matcher.find() && (foundCount < restriction.getInt(Constants.AccountRestriction.ACCOUNT_LIMIT))) {
                                    foundCount++;
                                    boolean accountAlreadyAdded = false;
                                    for (Account allowAcc : allowedAccounts) {
                                        // when have multiple restriction for same domain
                                        // check whether already added this account to allowedAccounts list or not
                                        if (account.name.equals(allowAcc.name)) {
                                            accountAlreadyAdded = true;
                                        }
                                    }
                                    if (!accountAlreadyAdded)
                                        allowedAccounts.add(account);
                                }
                            }
                        }
                    } catch (JSONException e) {
                        operation.setStatus(Constants.OPERATION_VALUE_ERROR);
                        operation.setOperationResponse("Error in parsing account restriction child object of account restriction array.");
                        resultBuilder.build(operation);
                        throw new AndroidAgentException("Invalid JSON format for account restriction child object.", e);
                    }
                }

                // filter disallowed accounts using allowed accounts
                Account[] allAccounts = accountManager.getAccounts();
                for (Account accCheck : allAccounts) {
                    boolean isFound = false;
                    for (Account allowedAccCheck : allowedAccounts) {
                        if (accCheck.name.equals(allowedAccCheck.name)) {
                            isFound = true;
                        }
                    }
                    if (!isFound) {
                        disallowedAccounts.add(accCheck);
                    }
                }
            }
        } else {
            operation.setStatus(Constants.OPERATION_VALUE_ERROR);
            operation.setOperationResponse("This device AccountManager is null.");
            resultBuilder.build(operation);
        }

        accountRestriction.setRestrictedConditionList(restrictedConditions);
        if (allowedAccounts.size() > 0) {
            accountRestriction.setAllowAccountList(allowedAccounts);
        }
        if (disallowedAccounts.size() > 0) {
            accountRestriction.setDisallowAccountList(disallowedAccounts);
        }
        return accountRestriction;
    }

    // aware of when accountsForRemove.size == 0 also return true, that's mean no accounts to remove
    public static boolean removeAccounts(Context context, List<Account> accountsForRemove) throws AndroidAgentException {
        AccountManager accountManager = (AccountManager) context.getSystemService(ACCOUNT_SERVICE);
        Boolean isAllRemoved = true;
        if (accountsForRemove != null) {
            for (Account disallowedAcc : accountsForRemove) {
                try {
                    Boolean isRemoved;
                    if (Build.VERSION.SDK_INT > Build.VERSION_CODES.LOLLIPOP_MR1) {
                        Bundle bundle = accountManager.removeAccount(disallowedAcc, null, null, null).getResult();
                        accountManager.removeAccount(disallowedAcc, null, null, null);
                        isRemoved = bundle.getBoolean(AccountManager.KEY_BOOLEAN_RESULT);
                    } else {
                        isRemoved = accountManager.removeAccount(disallowedAcc, null, null).getResult();
                    }
                    // check at least one account failed to remove
                    if (!isRemoved) {
                        isAllRemoved = false;
                    }
                } catch (OperationCanceledException e) {
                    throw new AndroidAgentException("Operation Canceled Exception.", e);
                } catch (AuthenticatorException e) {
                    throw new AndroidAgentException("Invalid authenticator data.", e);
                } catch (IOException e) {
                    throw new AndroidAgentException("IOException.", e);
                }
            }
        } else {
            Log.i(TAG, "All disallowed account are removed & accountsForRemove=null");
        }
        return isAllRemoved;
    }

    public static String getServerURL(Context context) {
        if (serverUrl != null) {
            return serverUrl;
        }
        String protocol = Preference.getString(context, Constants.PreferenceFlag.PROTOCOL);
        String host = Preference.getString(context, Constants.PreferenceFlag.IP);
        String port = Preference.getString(context, Constants.PreferenceFlag.SERVER_PORT);
        // Setting protocol and port if older agent versions doesn't have them
        if (!StringUtils.isNoneEmpty(protocol) && StringUtils.isNoneEmpty(host)) {
            protocol = PROTOCOL_HTTP;
            Preference.putString(context.getApplicationContext(), Constants.PreferenceFlag.PROTOCOL, protocol);
        }
        if (!StringUtils.isNoneEmpty(port) && StringUtils.isNoneEmpty(host)) {
            port = PORT_HTTP;
            Preference.putString(context.getApplicationContext(), Constants.PreferenceFlag.PROTOCOL, port);
        }
        if (StringUtils.isNoneEmpty(protocol) && StringUtils.isNoneEmpty(host) && StringUtils.isNoneEmpty(port)) {
            serverUrl = protocol + host + COLON + port;
        } else {
            serverUrl = Constants.DEFAULT_HOSTNAME;
        }
        return serverUrl;
    }

    public static void saveHostDetails(Context context, String host) {
        Log.i(TAG, "Setting server url from host: " + host);
        String protocol;
        if (host.contains(PROTOCOL_HTTPS)) {
            protocol = PROTOCOL_HTTPS;
        } else {
            protocol = PROTOCOL_HTTP;
        }
        Preference.putString(context.getApplicationContext(), Constants.PreferenceFlag.PROTOCOL, protocol);
        Preference.putString(context.getApplicationContext(), Constants.PreferenceFlag.IP,
                getHostFromUrl(host));
        Preference.putString(context.getApplicationContext(), Constants.PreferenceFlag.SERVER_PORT,
                getPortFromUrl(host, protocol));
        serverUrl = null;
        String storedURL = getServerURL(context);
        org.wso2.iot.agent.proxy.utils.Constants.SCEP_URL = storedURL + CommonUtils.getSCEPEndpoint(context);
        Log.i(TAG, "Server url is set to: " + storedURL);
    }

    private static String getHostFromUrl(String url) {
        String hostWithPort;
        if (url.contains(PROTOCOL_HTTPS)) {
            hostWithPort = url.substring(PROTOCOL_HTTPS.length());
        } else if (url.contains(PROTOCOL_HTTP)) {
            hostWithPort = url.substring(PROTOCOL_HTTP.length());
        } else {
            hostWithPort = url;
        }
        if (hostWithPort.contains(COLON)) {
            return hostWithPort.substring(0, hostWithPort.indexOf(COLON));
        } else {
            return hostWithPort;
        }
    }

    private static String getPortFromUrl(String url, String protocol) {
        if (url.contains(COLON)) {
            return url.substring((url.lastIndexOf(COLON) + 1));
        } else if (PROTOCOL_HTTPS.equals(protocol)) {
            return PORT_HTTPS;
        } else {
            return PORT_HTTP;
        }
    }

    public static boolean isServiceNotRunning(Context context, Class<?> serviceClass) {
        ActivityManager manager = (ActivityManager) context.getSystemService(Context.ACTIVITY_SERVICE);
        if (manager != null) {
            for (ActivityManager.RunningServiceInfo service : manager.getRunningServices(Integer.MAX_VALUE)) {
                if (serviceClass.getName().equals(service.service.getClassName())) {
                    return false; //Service is running
                }
            }
        } else {
            Log.e(TAG, "Activity manager unavailable");
        }
        return true;
    }

    public static Location getLocation(Context context) {
        Intent serviceIntent = new Intent(context, LocationService.class);
        context.startServiceAsUser(serviceIntent, android.os.Process.myUserHandle());
        return LocationUpdateReceiver.getLocation();
    }

    public static void displayNotification(Context context, int icon, String title, String content, Intent resultIntent,
                                           String tag, int id) {
        NotificationManager notificationManager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (notificationManager == null) {
            Log.w(TAG, "Unable to retrieve notification manager.");
            return;
        }

        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, Constants.NOTIFICATION_CHANNEL_ID)
                .setSmallIcon(icon)
                .setContentTitle(title)
                .setContentText(content)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(content))
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setAutoCancel(true);
        if (resultIntent != null) {
            PendingIntent pendingIntent;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                pendingIntent = PendingIntent.getActivity(context, id, resultIntent, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_ONE_SHOT);
            } else {
                pendingIntent = PendingIntent.getActivity(context, id, resultIntent, 0);
            }
            builder.setContentIntent(pendingIntent);
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(Constants.NOTIFICATION_CHANNEL_ID, title,
                    NotificationManager.IMPORTANCE_DEFAULT);
            channel.setDescription(content);
            notificationManager.createNotificationChannel(channel);
        }
        notificationManager.notify(tag, id, builder.build());
    }

    public static Date currentDate() {
        Calendar calendar = Calendar.getInstance();
        return calendar.getTime();
    }

    public static String getTimeAgo(long time, Context ctx) {

        Date curDate = currentDate();
        long now = curDate.getTime();
        if (time > now || time <= 0) {
            return null;
        }

        long dim = getTimeDistanceInMinutes(time);

        String timeAgo;

        if (dim == 0) {
            timeAgo = ctx.getResources().getString(R.string.date_util_term_less) + " " + ctx.getResources().getString(R.string.date_util_term_a) + " " + ctx.getResources().getString(R.string.date_util_unit_minute);
        } else if (dim == 1) {
            timeAgo = dim + " " + ctx.getResources().getString(R.string.date_util_unit_minute);
        } else if (dim >= 2 && dim <= 44) {
            timeAgo = dim + " " + ctx.getResources().getString(R.string.date_util_unit_minutes);
        } else if (dim >= 45 && dim <= 89) {
            timeAgo = ctx.getResources().getString(R.string.date_util_prefix_about) + " " + ctx.getResources().getString(R.string.date_util_term_an) + " " + ctx.getResources().getString(R.string.date_util_unit_hour);
        } else if (dim >= 90 && dim <= 1439) {
            timeAgo = ctx.getResources().getString(R.string.date_util_prefix_about) + " " + (Math.round((double) dim / 60)) + " " + ctx.getResources().getString(R.string.date_util_unit_hours);
        } else if (dim >= 1440 && dim <= 2519) {
            timeAgo = "1 " + ctx.getResources().getString(R.string.date_util_unit_day);
        } else if (dim >= 2520 && dim <= 43199) {
            timeAgo = (Math.round((double) dim / 1440)) + " " + ctx.getResources().getString(R.string.date_util_unit_days);
        } else if (dim >= 43200 && dim <= 86399) {
            timeAgo = ctx.getResources().getString(R.string.date_util_prefix_about) + " " + ctx.getResources().getString(R.string.date_util_term_a) + " " + ctx.getResources().getString(R.string.date_util_unit_month);
        } else if (dim >= 86400 && dim <= 525599) {
            timeAgo = (Math.round((double) dim / 43200)) + " " + ctx.getResources().getString(R.string.date_util_unit_months);
        } else if (dim >= 525600 && dim <= 655199) {
            timeAgo = ctx.getResources().getString(R.string.date_util_prefix_about) + " " + ctx.getResources().getString(R.string.date_util_term_a) + " " + ctx.getResources().getString(R.string.date_util_unit_year);
        } else if (dim >= 655200 && dim <= 914399) {
            timeAgo = ctx.getResources().getString(R.string.date_util_prefix_over) + " " + ctx.getResources().getString(R.string.date_util_term_a) + " " + ctx.getResources().getString(R.string.date_util_unit_year);
        } else if (dim >= 914400 && dim <= 1051199) {
            timeAgo = ctx.getResources().getString(R.string.date_util_prefix_almost) + " 2 " + ctx.getResources().getString(R.string.date_util_unit_years);
        } else {
            timeAgo = ctx.getResources().getString(R.string.date_util_prefix_about) + " " + (Math.round((double) dim / 525600)) + " " + ctx.getResources().getString(R.string.date_util_unit_years);
        }

        return timeAgo + " " + ctx.getResources().getString(R.string.date_util_suffix);
    }

    private static long getTimeDistanceInMinutes(long time) {
        double timeDistance = currentDate().getTime() - time;
        return Math.round((Math.abs(timeDistance) / 1000) / 60);
    }

    @RequiresApi(api = Build.VERSION_CODES.LOLLIPOP)
    public static void allowUnknownSourcesForProfile(final Context context, final boolean isEnabled) {
        final DevicePolicyManager manager = (DevicePolicyManager) context
                .getSystemService(Context.DEVICE_POLICY_SERVICE);
        if (Constants.DEBUG_MODE_ENABLED) {
            Log.d(TAG, "Set allow unknown sources: " + isEnabled);
        }
        if (manager != null) {
            if (manager.isDeviceOwnerApp(Constants.AGENT_PACKAGE)
                    || manager.isProfileOwnerApp(Constants.AGENT_PACKAGE)) {
                final ComponentName cdmAdmin = new ComponentName(context, AgentDeviceAdminReceiver.class);
                if (!isEnabled) {
                    manager.addUserRestriction(cdmAdmin, UserManager.DISALLOW_INSTALL_UNKNOWN_SOURCES);
                } else {
                    manager.clearUserRestriction(cdmAdmin, UserManager.DISALLOW_INSTALL_UNKNOWN_SOURCES);
                }
            } else {
                Log.e(TAG, "Unable to set unknown sources [" + isEnabled +
                        "] Device policy manager does not have Device Owner or Profile Owner privileges.");
            }
        } else {
            Log.e(TAG, "Unable to set unknown sources [" + isEnabled +
                    "Device policy manager unavailable");
        }
    }

    public static long getDataUsageSummery(Context context, int networkType, String subscriberId, long start, long end) {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
            NetworkStatsManager networkStatsManager = (NetworkStatsManager)
                    context.getSystemService(Context.NETWORK_STATS_SERVICE);
            if (networkStatsManager != null) {
                AppOpsManager appOps = (AppOpsManager) context.getSystemService(Context.APP_OPS_SERVICE);
                if (appOps != null) {
                    int mode = appOps.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS,
                            android.os.Process.myUid(), Constants.AGENT_PACKAGE);
                    if (mode == AppOpsManager.MODE_ALLOWED) {
                        try {
                            NetworkStats.Bucket bucket = networkStatsManager.querySummaryForDevice(
                                    networkType,
                                    subscriberId,
                                    start,
                                    end);
                            return bucket.getRxBytes() + bucket.getTxBytes();
                        } catch (RemoteException e) {
                            Log.e(TAG, "Error occurred while retrieving data usage summery for type: " + networkType, e);
                        }
                    } else {
                        Log.w(TAG, "Data usage monitoring does not enabled for Agent.");
                    }
                } else {
                    Log.w(TAG, "AppOpsManager unavailable.");
                }
            }
        }
        return 0;
    }

    public static long getAppsDataUsage(Context context, int networkType, String subscriberId,
                                        String appPackageName, long start, long end) {
        long usage = 0;
        if (appPackageName != null) {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
                NetworkStatsManager networkStatsManager = (NetworkStatsManager)
                        context.getSystemService(Context.NETWORK_STATS_SERVICE);
                if (networkStatsManager != null) {
                    networkStatsManager = (NetworkStatsManager) context.getApplicationContext().
                            getSystemService(Context.NETWORK_STATS_SERVICE);
                    try {
                        int uid = context.getPackageManager().getApplicationInfo(appPackageName,
                                                                                 0).uid;
                        NetworkStats networkStats = networkStatsManager.
                                queryDetailsForUid(networkType, subscriberId, start, end, uid);
                        NetworkStats.Bucket bucket = new NetworkStats.Bucket();

                        long rxBytes = 0, txBytes = 0;
                        while (networkStats.hasNextBucket()) {
                            networkStats.getNextBucket(bucket);

                            rxBytes += bucket.getRxBytes();
                            txBytes += bucket.getTxBytes();
                        }
                        return rxBytes + txBytes;
                    } catch (PackageManager.NameNotFoundException e) {
                        String msg = "Error in parsing package name.";
                        Log.e(TAG, msg, e);
                    }
                }
            }
        }
        return usage;
    }

    /**
     * Get relevant policy key for the operation
     *
     * @param code operation code
     * @return - relevant policy key for the operation code
     */
    public static String getPolicyKey(String code) {
        String key = null;

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            switch (code) {
                case Constants.Operation.DISALLOW_REMOVE_MANAGEMENT_PROFILE:
                    key = UserManager.DISALLOW_REMOVE_MANAGED_PROFILE;
                    break;
                case Constants.Operation.DISALLOW_AUTOFILL:
                    key = UserManager.DISALLOW_AUTOFILL;
                    break;
                case Constants.Operation.DISALLOW_BLUETOOTH:
                    key = UserManager.DISALLOW_BLUETOOTH;
                    break;
                case Constants.Operation.DISALLOW_BLUETOOTH_SHARING:
                    key = UserManager.DISALLOW_BLUETOOTH_SHARING;
                    break;
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            switch (code) {
                case Constants.Operation.DISALLOW_SET_WALLPAPER:
                    key = UserManager.DISALLOW_SET_WALLPAPER;
                    break;
                case Constants.Operation.DISALLOW_SET_USER_ICON:
                    key = UserManager.DISALLOW_SET_USER_ICON;
                    break;
                case Constants.Operation.DISALLOW_DATA_ROAMING:
                    key = UserManager.DISALLOW_DATA_ROAMING;
                    break;
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            switch (code) {
                case Constants.Operation.ALLOW_PARENT_PROFILE_APP_LINKING:
                    key = UserManager.ALLOW_PARENT_PROFILE_APP_LINKING;
                    break;
                case Constants.Operation.DISALLOW_SAFE_BOOT:
                    key = UserManager.DISALLOW_SAFE_BOOT;
                    break;
                case Constants.Operation.DISALLOW_NETWORK_RESET:
                    key = UserManager.DISALLOW_NETWORK_RESET;
                    break;
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP_MR1) {
            if (Constants.Operation.DISALLOW_OUTGOING_BEAM.equals(code)) {
                key = UserManager.DISALLOW_OUTGOING_BEAM;
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            switch (code) {
            case Constants.Operation.DISALLOW_AIRPLANE_MODE:
                key = UserManager.DISALLOW_AIRPLANE_MODE;
                break;
            case Constants.Operation.DISALLOW_CONFIG_LOCATION:
                key = UserManager.DISALLOW_CONFIG_LOCATION;
                break;
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            switch (code) {
                case Constants.Operation.DISALLOW_CONFIG_VPN:
                    key = UserManager.DISALLOW_CONFIG_VPN;
                    break;
                case Constants.Operation.DISALLOW_ADJUST_VOLUME:
                    key = UserManager.DISALLOW_ADJUST_VOLUME;
                    break;
                case Constants.Operation.DISALLOW_CONFIG_CELL_BROADCASTS:
                    key = UserManager.DISALLOW_CONFIG_CELL_BROADCASTS;
                    break;
                case Constants.Operation.DISALLOW_SMS:
                    key = UserManager.DISALLOW_SMS;
                    break;
                case Constants.Operation.DISALLOW_CONFIG_MOBILE_NETWORKS:
                    key = UserManager.DISALLOW_CONFIG_MOBILE_NETWORKS;
                    break;
                case Constants.Operation.DISALLOW_CONFIG_TETHERING:
                    key = UserManager.DISALLOW_CONFIG_TETHERING;
                    break;
                case Constants.Operation.DISALLOW_OUTGOING_CALLS:
                    key = UserManager.DISALLOW_OUTGOING_CALLS;
                    break;
                case Constants.Operation.DISALLOW_MOUNT_PHYSICAL_MEDIA:
                    key = UserManager.DISALLOW_MOUNT_PHYSICAL_MEDIA;
                    break;
                case Constants.Operation.DISALLOW_CREATE_WINDOWS:
                    key = UserManager.DISALLOW_CREATE_WINDOWS;
                    break;
                case Constants.Operation.DISALLOW_FACTORY_RESET:
                    key = UserManager.DISALLOW_FACTORY_RESET;
                    break;
                case Constants.Operation.DISALLOW_ADD_USER:
                    key = UserManager.DISALLOW_ADD_USER;
                    break;
                case Constants.Operation.DISALLOW_UNMUTE_MICROPHONE:
                    key = UserManager.DISALLOW_UNMUTE_MICROPHONE;
                    break;
                case Constants.Operation.DISALLOW_APPS_CONTROL:
                    key = UserManager.DISALLOW_APPS_CONTROL;
                    break;
                case Constants.Operation.DISALLOW_CROSS_PROFILE_COPY_PASTE:
                    key = UserManager.DISALLOW_CROSS_PROFILE_COPY_PASTE;
                    break;
                case Constants.Operation.DISALLOW_DEBUGGING_FEATURES:
                    key = UserManager.DISALLOW_DEBUGGING_FEATURES;
                    break;
                case Constants.Operation.ENSURE_VERIFY_APPS:
                    key = UserManager.ENSURE_VERIFY_APPS;
                    break;
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.JELLY_BEAN_MR2) {
            switch (code) {
                case Constants.Operation.DISALLOW_INSTALL_APPS:
                    key = UserManager.DISALLOW_INSTALL_APPS;
                    break;
                case Constants.Operation.DISALLOW_CONFIG_BLUETOOTH:
                    key = UserManager.DISALLOW_CONFIG_BLUETOOTH;
                    break;
                case Constants.Operation.DISALLOW_CONFIG_WIFI:
                    key = UserManager.DISALLOW_CONFIG_WIFI;
                    break;
                case Constants.Operation.DISALLOW_REMOVE_USER:
                    key = UserManager.DISALLOW_REMOVE_USER;
                    break;
                case Constants.Operation.DISALLOW_USB_FILE_TRANSFER:
                    key = UserManager.DISALLOW_USB_FILE_TRANSFER;
                    break;
                case Constants.Operation.DISALLOW_CONFIG_CREDENTIALS:
                    key = UserManager.DISALLOW_CONFIG_CREDENTIALS;
                    break;
                case Constants.Operation.DISALLOW_INSTALL_UNKNOWN_SOURCES:
                    key = UserManager.DISALLOW_INSTALL_UNKNOWN_SOURCES;
                    break;
                case Constants.Operation.DISALLOW_MODIFY_ACCOUNTS:
                    key = UserManager.DISALLOW_MODIFY_ACCOUNTS;
                    break;
                case Constants.Operation.DISALLOW_SHARE_LOCATION:
                    key = UserManager.DISALLOW_SHARE_LOCATION;
                    break;
                case Constants.Operation.DISALLOW_UNINSTALL_APPS:
                    key = UserManager.DISALLOW_UNINSTALL_APPS;
                    break;
            }
        }

        if (key == null) {
            Log.w(TAG, "Device SDK version " + Build.VERSION.SDK_INT + " is not supporting for policy " + code);
        }
        return key;
    }

    @SuppressLint({"HardwareIds", "MissingPermission"})
    //We need to identify device profile uniquely
    public static String getDeviceId(Context context) {
        String deviceId = Preference.getString(context, DEVICE_ID);
        if (StringUtils.isBlank(deviceId)) {
            try {
                deviceId = getDeviceIdProperty(context, Constants.DEVICE_ID_SOURCE);
            } catch (AndroidAgentException e) {
                Log.e(TAG, e.getMessage() +" Hence using ANDROID_ID instead of " + Constants.DEVICE_ID_SOURCE);
            }
            if (StringUtils.isBlank(deviceId)) {
                deviceId = Settings.Secure.getString(context.getContentResolver(),
                        Settings.Secure.ANDROID_ID);
            }
            Preference.putString(context, DEVICE_ID, deviceId);
        }
        return deviceId;
    }

    public static String getDeviceIdProperty(Context context, String propName) throws AndroidAgentException {
        if (propName == null) {
            throw new AndroidAgentException("PropName is null");
        }
        String propValue = null;
        propName = propName.toUpperCase();
        switch (propName) {
            case Constants.Device.ANDROID_ID:
                propValue = Settings.Secure.getString(context.getContentResolver(),
                        Settings.Secure.ANDROID_ID);
                break;
            case Constants.Device.SERIAL:
                propValue = new DeviceInfo(context).getDeviceSerialNumber();
                break;
            case Constants.Device.IMEI:
                propValue = new DeviceInfo(context).getIMEI();
                if (propValue == null) {
                    throw new AndroidAgentException("IMEI is not available on this device.");
                }
                break;
            case Constants.Device.IMSI:
                propValue = new DeviceInfo(context).getIMSINumber();
                if (propValue == null) {
                    throw new AndroidAgentException("IMSI is not available on this device.");
                }
                break;
            case Constants.Device.WIFI_MAC:
                propValue = new DeviceInfo(context).getMACAddress();
                break;
            case Constants.Device.BLUETOOTH_MAC:
                propValue = new DeviceInfo(context).getBluetoothMacAddress();
                break;
        }
        return propValue;
    }

    public static boolean hasPermission(Context context, String permission) {
        return ActivityCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED;
    }

    /**
     * Check if an App is signed by system or not.
     */
    public static boolean isSignedBySystem(PackageManager pm, String packageName) {
        return pm.checkSignatures(packageName, "android") == PackageManager.SIGNATURE_MATCH;
    }

    /**
     * Checks if the app is already installed on the device.
     *
     * @param context     - Context of the caller.
     * @param packageName - App package name.
     * @return appInstalled - App installed status.
     */
    public static boolean isAppInstalled(Context context, String packageName) {
        Intent mIntent = context.getPackageManager().getLaunchIntentForPackage(packageName);
        return mIntent != null;
    }

    public static boolean isHiddenApplication(Context context, String packageName) {
        DevicePolicyManager devicePolicyManager = getDevicePolicyManager(context);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP &&
                (devicePolicyManager.isProfileOwnerApp(Constants.AGENT_PACKAGE)
                        || devicePolicyManager.isDeviceOwnerApp(Constants.AGENT_PACKAGE))) {
            return devicePolicyManager.isApplicationHidden(AgentDeviceAdminReceiver
                    .getComponentName(context),packageName);
        }
        return false;
    }

    public static DevicePolicyManager getDevicePolicyManager(Context context) {
        return (DevicePolicyManager) context.getSystemService(Context.DEVICE_POLICY_SERVICE);
    }

    /**
     * Generates a {@link ComponentName} that is used throughout the app.
     *
     * @return a {@link ComponentName}
     */
    public static ComponentName getComponentName(Context context) {
        return new ComponentName(context.getApplicationContext(), AgentDeviceAdminReceiver.class);
    }

    /**
     * Check if a particular restriction(with a previously stored shared pref) exit via a policy
     * and add it again. Example: when an app install needs to happen and an user restriction is
     * added to block app install, the restriction is temporally disabled to install the app and
     * this method is called to enabled the restriction again.
     * @param context app context.
     * @param preferenceName Name of the shared preference key that holds the value if
     *                       it was enabled or not.
     * @param operationCode Operation Code of the user restriction.
     */
    public static void addRestrictionWithPreference(Context context, String preferenceName, String operationCode) {
        boolean isRestrictionSet = Preference.isValueInStringSet(context, preferenceName, operationCode);
        if (isRestrictionSet && Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP
                && CommonUtils.isDeviceOrProfileOwner(context)) {
            Log.i(TAG, "Adding back the temporally disabled restriction " + operationCode);
            CommonUtils.getDevicePolicyManager(context)
                    .addUserRestriction(CommonUtils
                            .getComponentName(context), CommonUtils
                            .getPolicyKey(operationCode));
        }
    }

    public static void removeAppInstallBlock(Context context) {
        boolean disallowInstall = Preference
                .isValueInStringSet(context, Constants.PreferenceFlag.USER_RESTRICTIONS_LIST,
                        Constants.Operation.DISALLOW_INSTALL_APPS);
        if (disallowInstall) {
            Log.i(TAG, "Temporarily disabling all install restrictions.");
            CommonUtils.getDevicePolicyManager(context).clearUserRestriction(CommonUtils
                    .getComponentName(context), CommonUtils.getPolicyKey(Constants
                    .Operation.DISALLOW_INSTALL_APPS));
        }
    }

    /**
     * Get server version code
     *
     * @param versionName - Server version name.
     * @return appInstalled - App installed status.
     */
    public static int getServerVersionCode(String versionName) {
        try {
            return Integer.parseInt(versionName.replace(".", "")
                    .replace("-SNAPSHOT", ""));
        } catch (Exception e) {
            Log.e(TAG, "Error occurred while getting version code from string '" + versionName + "'", e);
            return 0;
        }
    }

    /**
     * Check validity of the json
     *
     * @param jsonString - JSON String to be validated
     * @return - valid JSON or not
     */
    public static boolean isValidJson(String jsonString) {
        try {
            new JSONObject(jsonString);
            return true;
        } catch (JSONException e) {
            Log.i(TAG, "JSON string " + jsonString + " is not a valid JSON");
            return false;
        }
    }

    public static boolean isDeviceAdminActive(Context context) {
        DevicePolicyManager devicePolicyManager =
                (DevicePolicyManager) context.getSystemService(Context.DEVICE_POLICY_SERVICE);
        ComponentName cdmDeviceAdmin = new ComponentName(context, AgentDeviceAdminReceiver.class);
        if (devicePolicyManager != null) {
            return devicePolicyManager.isAdminActive(cdmDeviceAdmin);
        } else {
            Log.w(TAG, "Device policy manager unavailable.");
            return false;
        }
    }

    /**
     * Check capability to have a separate managed profile.
     *
     * @param context - Context of the caller.
     * @return - has work profile capability or not
     */
    public static boolean hasWorkProfileCapability(Context context) {
        DeviceState state = new DeviceState(context);
        Response androidForWorkCompatibility = state.evaluateAndroidForWorkCompatibility();
        return androidForWorkCompatibility.getCode();
    }

    public static void generateLockResetToken(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Log.i(TAG, "Generating secured token for lock reset operation");
            DevicePolicyManager devicePolicyManager =
                    (DevicePolicyManager) context.getSystemService(Context.DEVICE_POLICY_SERVICE);
            if (devicePolicyManager.isProfileOwnerApp(Constants.AGENT_PACKAGE)
                    || devicePolicyManager.isDeviceOwnerApp(Constants.AGENT_PACKAGE)) {
                ComponentName cdmDeviceAdmin = AgentDeviceAdminReceiver.getComponentName(context);
                try {
                    byte[] token = SecureRandom.getInstance("SHA1PRNG").generateSeed(32);
                    boolean isTokenRegistered = devicePolicyManager.setResetPasswordToken(cdmDeviceAdmin, token);
                    if (isTokenRegistered) {
                        KeyguardManager keyguardManager =
                                (KeyguardManager) context.getSystemService(Context.KEYGUARD_SERVICE);
                        Intent promptPwdIntent = keyguardManager.createConfirmDeviceCredentialIntent(
                                context.getString(R.string.txt_pswd_reset_authorization_title),
                                context.getString(R.string.txt_pswd_reset_authorization_msg));
                        if (promptPwdIntent != null) {
                            Intent wrapper = new Intent(context, BackgroundActivity.class);
                            wrapper.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                            wrapper.putExtra(Constants.CONFIRM_INTENT, promptPwdIntent);
                            context.startActivity(wrapper);
                        } else {
                            Log.i(TAG, "Device is not password protected, token " +
                                    "activated successfully!");
                            String tokenString = Base64.encodeToString(token, Base64.DEFAULT);
                            Preference.putString(context, Constants.LOCK_TOKEN, tokenString);
                        }
                    } else {
                        Log.w(TAG, "Token registration failed");
                    }
                } catch (NoSuchAlgorithmException e) {
                    Log.e(TAG, "Error occurred when generating secure random", e);
                }
            } else {
                Log.w(TAG, "Agent is not device owner or profile owner");
            }
        } else {
            Log.w(TAG, "No token is generated since the current SDK version (" +
                    Build.VERSION.SDK_INT + ") is below to target SDK version : " +
                    Build.VERSION_CODES.O);
        }
    }

    /**
     * Check if a given accessibility service has enabled
     * @param context Context of the caller.
     * @param service Service class which needs to check
     * @return true if service is enabled, false if service is not enabled
     */
    public static boolean checkAccessibilityServiceEnabled(
            Context context, Class<? extends AccessibilityService> service) {
        AccessibilityManager am = (AccessibilityManager) context
                .getSystemService(Context.ACCESSIBILITY_SERVICE);
        List<AccessibilityServiceInfo> enabledServices = am
                .getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK);
        for (AccessibilityServiceInfo enabledService : enabledServices) {
            ServiceInfo enabledServiceInfo = enabledService.getResolveInfo().serviceInfo;
            if (enabledServiceInfo.packageName.equals(context.getPackageName())
                    && enabledServiceInfo.name.equals(service.getName()))
                return true;
        }
        return false;
    }

    public static long calculateAppUsageTime(Context context, List<Integer> events,
                                             long currentTime, long usageStartTime,
                                             long eventUsageTime, String packageName) {
        long totalAppUsage = 0;
        if (events.size() != 0) {
            Preference.putString(context, Constants.PreferenceFlag.DETECT_FOREGROUND_EVENT, null);
            // Bellow condition for calculate the app usage when user use the app continuously.
            if (events.get((events.size() - 1)) == UsageEvents.Event.MOVE_TO_FOREGROUND) {
                if (events.get(0) != UsageEvents.Event.MOVE_TO_BACKGROUND) {
                    totalAppUsage = currentTime + eventUsageTime;
                } else {
                    totalAppUsage = currentTime - usageStartTime + eventUsageTime;
                }
                Preference.putString(context, Constants.PreferenceFlag.DETECT_FOREGROUND_EVENT,
                                     packageName);
            /*
            Bellow condition for calculate the app usage when there is no foreground event at the
            beginning of the period set.
            */
            } else if (events.get(0) == UsageEvents.Event.MOVE_TO_BACKGROUND) {
                totalAppUsage = eventUsageTime - usageStartTime;
            } else {
                totalAppUsage = eventUsageTime;
            }
            //When new period set begin at the same time user use the app continuously.
            //So tht kind of a situation below condition will calculate the app usage
        } else if (Preference.getString(context, Constants.PreferenceFlag.DETECT_FOREGROUND_EVENT) != null) {
            if (Preference.getString(context, Constants.PreferenceFlag.DETECT_FOREGROUND_EVENT).equals(packageName)) {
                totalAppUsage = currentTime - usageStartTime;
            }
        }
        return totalAppUsage;
    }
    public static boolean isLocationEnabled(Context context){
        LocationManager locationManager = (LocationManager) context.getSystemService(Context.LOCATION_SERVICE);
        boolean gpsEnabled = false;
        boolean networkEnabled = false;
        try {
            gpsEnabled = locationManager.isProviderEnabled(LocationManager. GPS_PROVIDER ) ;
        } catch (Exception e) {
            Log.e(TAG, "fail to get GPS listeners", e);
        }
        try {
            networkEnabled = locationManager.isProviderEnabled(LocationManager. NETWORK_PROVIDER ) ;
        } catch (Exception e) {
            Log.e(TAG, "fail to get network listeners", e);
        }
        return gpsEnabled && networkEnabled;
    }
    public static boolean isSimAvailable(Context context) {
        TelephonyManager telephonyManager = (TelephonyManager) context.getSystemService(Context.TELEPHONY_SERVICE);
        if (telephonyManager != null
                && telephonyManager.getSimState() == TelephonyManager.SIM_STATE_ABSENT) {
            return false;
        } else {
            return true;
        }
    }

    public static boolean isMobileDataEnabled(Context context){
        ConnectivityManager connectivitymanager = (ConnectivityManager)context.getSystemService(Context.CONNECTIVITY_SERVICE);
        NetworkInfo[] networkInfo = connectivitymanager.getAllNetworkInfo();
        for (NetworkInfo netInfo : networkInfo) {
            if ("MOBILE".equalsIgnoreCase(netInfo.getTypeName()) && netInfo.isConnected()){
                return true;
            }
        }
        return false;
    }

    public static boolean isMobileSettingEnabled(Context context) {
        boolean isMobileDataEnabled = false;
        TelephonyManager telephonyManager = (TelephonyManager) context.getSystemService(Context.TELEPHONY_SERVICE);
        if (telephonyManager != null
                && telephonyManager.getSimState() == TelephonyManager.SIM_STATE_READY) {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.JELLY_BEAN_MR1) {
                isMobileDataEnabled = Settings.Global.getInt(context.getContentResolver(), "mobile_data", 1) == 1;
            } else {
                isMobileDataEnabled = Settings.Secure.getInt(context.getContentResolver(), "mobile_data", 1) == 1;
            }
        }
        return isMobileDataEnabled;
    }


    public static boolean isAirplaneModeOn(Context context) {
        return Settings.System.getInt(context.getContentResolver(), Settings.Global.AIRPLANE_MODE_ON, 0) != 0;
    }

    /**
     * Check the device to make sure it has the Google Play Services.
     * @param context Context of the caller
     * @return true if play service is available, else false
     */
    public static boolean isPlayServicesAvailable(Context context) {
        GoogleApiAvailability apiAvailability = GoogleApiAvailability.getInstance();
        int resultCode = apiAvailability.isGooglePlayServicesAvailable(context);
        return (resultCode == ConnectionResult.SUCCESS);
    }

    public static boolean isDeviceOrProfileOwner(Context context) {
        DevicePolicyManager devicePolicyManager = getDevicePolicyManager(context);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP
                && (devicePolicyManager.isProfileOwnerApp(Constants.AGENT_PACKAGE)
                || devicePolicyManager.isDeviceOwnerApp(Constants.AGENT_PACKAGE))) {
            return true;
        }
        return false;
    }

    public static boolean isProfileOwner(Context context) {
        DevicePolicyManager devicePolicyManager = getDevicePolicyManager(context);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP
                && devicePolicyManager.isProfileOwnerApp(Constants.AGENT_PACKAGE)) {
            return true;
        }
        return false;
    }

    public static void storeGeoFenceActions(Operation operation, Context context,
                                            List<String> geoFenceList) {
        Set<String> geoFenceDataSet;
        Map<String, String> eventMap;
        if (geoFenceList != null && !geoFenceList.isEmpty()) {
            geoFenceDataSet = new HashSet<>();
            eventMap = new HashMap<>();
            for (String geoFenceData : geoFenceList) {
                try {
                    JSONObject geoFenceJson = new JSONObject(geoFenceData);
                    int fenceId = geoFenceJson.getJSONObject(Constants.Event.EVENT_DEFINITION)
                            .getInt(Constants.Event.DEFINITION_ID);
                    geoFenceDataSet.add(geoFenceJson.getString(Constants.Event.EVENT_DEFINITION));
                    eventMap.put(Constants.GeoFence.FENCE_ID_PREFIX.concat(Integer.toString(fenceId)),
                                 geoFenceJson.getString(Constants.Event.EVENT_TRIGGERS)); //FENCE_1
                } catch (JSONException e) {
                    Log.e(TAG, "Error when storing geo fence action " + e.getMessage());
                }
            }
            Preference.putStringSet(context, Constants.GeoFence.FENCE_DATA, geoFenceDataSet);
            Preference.putStringMap(context, Constants.GeoFence.FENCE_EVENTS, eventMap);
        }
    }

    public static void revokeEvents(Operation operation, Context context)
            throws AndroidAgentException {
        Map<String, List<String>> revokeEventMap = new HashMap<>();
        try {
            JSONArray payload = new JSONArray(operation.getPayLoad().toString());
            if (Constants.DEBUG_MODE_ENABLED) {
                Log.d(TAG, "Event payload: " + payload);
            }

            if (payload != null && payload.length() > 0) {
                for (int i = 0; i < payload.length(); i++) {
                    JSONObject revokeObject = payload.getJSONObject(i);
                    String eventSource = revokeObject.getString(Constants.Event.SOURCE);
                    List<String> revokeEventList = revokeEventMap.get(eventSource.toUpperCase());
                    if (revokeEventList == null) {
                        revokeEventList = new ArrayList<>();
                    }
                    revokeEventList.add(revokeObject.toString());
                    revokeEventMap.put(eventSource.toUpperCase(), revokeEventList);
                }
                EventRevokeHandler eventRevokeHandler = new EventRevokeHandler(context);
                eventRevokeHandler.revokeExistingEvents(revokeEventMap);
            }
        } catch (JSONException e) {
            throw new AndroidAgentException("Failed to parse event revoke operation payload " + operation.getPayLoad(), e);
        }
    }

    public static int checkGeoFenceState(JSONArray previousLocationsList, ObjectMapper mapper,
                                   GeofenceData geoFenceData)
            throws JSONException, JsonProcessingException {
        List<LatLngBound> latLngBounds = new ArrayList<>();
        if (geoFenceData.getGeoJson() != null) {
            String geoJson = new JSONArray(geoFenceData.getGeoJson())
                    .getJSONArray(0).toString();
            geoFenceData.setGeoJson(geoJson);
            latLngBounds = mapper.readValue(geoFenceData.getGeoJson(),
                                            new TypeReference<List<LatLngBound>>() {});
        }
        int count = 0;
        for (int i = (previousLocationsList.length() - 1); i >= (previousLocationsList.length() - 5); i--) {
            JSONObject previousLocation = new JSONObject(previousLocationsList.getString(i));
            if ("polygon".equalsIgnoreCase(geoFenceData.getFenceShape())) {
                if (!pointInPolygon(previousLocation.getDouble(Constants.LocationInfo.LATITUDE),
                                    previousLocation.getDouble(Constants.LocationInfo.LONGITUDE),
                                    latLngBounds)) {
                    count++;
                } else {
                    count--;
                }
            } else {
                float[] distance = new float[2];
                Location.distanceBetween(geoFenceData.getLatitude(),
                                         geoFenceData.getLongitude(),
                                         previousLocation.getDouble(Constants.LocationInfo.LATITUDE),
                                         previousLocation.getDouble(Constants.LocationInfo.LONGITUDE),
                                         distance);
                if(distance[0] > geoFenceData.getRadius()) {
                    count++;
                } else {
                    count--;
                }
            }
        }
        return count;
    }

    private static boolean pointInPolygon(double pointLat, double pointLng,
                                        List<LatLngBound> bounds) {
        int i, j, nVerticles = bounds.size();
        boolean c = false;
        for(i = 0, j = nVerticles - 1; i < nVerticles; j   = i++) {
            if( ( (bounds.get(i).getLat() >= pointLat ) != (bounds.get(j).getLat() >= pointLat) ) &&
                (pointLng <= (bounds.get(j).getLng() - bounds.get(i).getLng()) * (pointLat - bounds.get(i).getLat()) /
                             (bounds.get(j).getLat() - bounds.get(i).getLat()) + bounds.get(i).getLng())
            ) c = !c;
        }
        return c;
    }

    public static boolean isConnectedToVPN(Context context) {
        ConnectivityManager cm = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
        Network[] networks;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            networks = cm.getAllNetworks();
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                networks = new Network[] {cm.getActiveNetwork()};
            }

            for(int i = 0; i < networks.length; i++) {
                NetworkCapabilities capabilities = cm.getNetworkCapabilities(networks[i]);
                if (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) {
                    Log.i(TAG, "Device is connected to VPN " + networks[i].toString());
                    return true;
                }
            }
        }
        Log.i(TAG, "Device is not connected to a VPN ");
        return false;
    }

    public static void checkFirewallRequirement(Context context) {
        if (!Preference.getBoolean(context, Constants.PreferenceFlag
                .FIREWALL_INSTALLATION_STARTED) && isDeviceOwner(context)
            && Preference.getBoolean(context, Constants.PreferenceFlag
                .FIREWALL_INSTALLATION_REQUIRED)) {
            ApplicationManager applicationManager = new ApplicationManager(context);
            applicationManager.installAppFromAsset();
            Preference.putBoolean(context, Constants.PreferenceFlag.FIREWALL_INSTALLATION_STARTED, true);
        }
    }

    // Set all COPE based permissions
    public static void setPermissions(Context context) {
        //Setting permissions
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            for (String permission : Constants.ANDROID_COSU_PERMISSIONS) {
                getDevicePolicyManager(context).setPermissionGrantState(getComponentName(context),
                        Constants.AGENT_PACKAGE, permission,
                        DevicePolicyManager.PERMISSION_GRANT_STATE_GRANTED);
            }
        }
    }

    public static boolean isDeviceOwner(Context context) {
        final DevicePolicyManager manager = (DevicePolicyManager) context
                .getSystemService(Context.DEVICE_POLICY_SERVICE);
        if (manager != null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.JELLY_BEAN_MR2) {
                return manager.isDeviceOwnerApp(Constants.AGENT_PACKAGE);
            }
        }
        return false;
    }

    public static boolean isVPNActive(Context context) {
        boolean isVPNActive = false;
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.LOLLIPOP) {
            ConnectivityManager cm = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
            Network[] networks = cm.getAllNetworks();

            Log.i(TAG, "Network count: " + networks.length);
            for(int i = 0; i < networks.length; i++) {

                NetworkCapabilities caps = cm.getNetworkCapabilities(networks[i]);
                Log.i(TAG, "Network " + i + ": " + networks[i].toString());
                Log.d(TAG, "VPN transport is: " + caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN));
                Log.d(TAG, "NOT_VPN capability is: " + caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN));
                if (caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
                        && !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)) {
                    isVPNActive = true;
                }

            }
        }
        return isVPNActive;
    }

    /**
     * Add all COPE permissions
     * @param context Context of the caller.
     * @return true if service is enabled, false if service is not enabled
     */
    public static void grantCOPEPermissions(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M
                && CommonUtils.isDeviceOrProfileOwner(context)) {
            Log.i(TAG, "checking enabled yes");
            DevicePolicyManager devicePolicyManager = getDevicePolicyManager(context);
            ComponentName componentName = getComponentName(context);
            for (String permission : Constants.ANDROID_COSU_PERMISSIONS) {
                devicePolicyManager.setPermissionGrantState(componentName, Constants.AGENT_PACKAGE, permission,
                        DevicePolicyManager.PERMISSION_GRANT_STATE_GRANTED);
            }
        }
    }

    public static boolean setAppRemovableStatus(Context context, String packageName, boolean isNotRemovable) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            getDevicePolicyManager(context).setUninstallBlocked(getComponentName(context),
                    packageName, isNotRemovable);
            return true;
        }
        return false;
    }

    public static boolean isAppRemoveBlocked(Context context, String packageName) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            return getDevicePolicyManager(context).isUninstallBlocked(getComponentName(context), packageName);
        }
        return false;
    }

    @SuppressLint("HardwareIds")
    public static void checkSimViolation(Context context) {
        String imsiNumber = null;
        DeviceInfo deviceInfo = new DeviceInfo(context);
        TelephonyManager telephonyManager = (TelephonyManager) context.getSystemService(Context.TELEPHONY_SERVICE);
        if (CommonUtils.isProfileOwner(context) && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            return;
        }
        if (telephonyManager != null &&
                CommonUtils.hasPermission(context, Manifest.permission.READ_PHONE_STATE)) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q || CommonUtils.isDeviceOrProfileOwner(context)) {
                imsiNumber = telephonyManager.getSubscriberId();
            } else {
                Log.e(TAG, "Could not fetch IMSI due to enrollment type or OS version");
            }
        }

        @SuppressLint("SimpleDateFormat")
        SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
        String dateTime = dateFormat.format(new Date());
        if (CommonUtils.isSimAvailable(context)) {
            if (imsiNumber != null) {
                if (Preference.getString(context, Constants.Device.IMSI) == null) {
                    Preference.putString(context, Constants.Device.IMSI, imsiNumber);
                } else if (!Preference.getString(context, Constants.Device.IMSI).equals(imsiNumber)) {
                    JSONObject newSimData = new JSONObject();
                    try {
                        newSimData.put(Constants.Device.NEW_SIM_IMSI, deviceInfo.getIMSINumber());
                        newSimData.put(Constants.Device.NEW_SIM_NUMBER, deviceInfo.getPhoneNumber());
                        newSimData.put(Constants.Device.NETWORK_OPERATOR, deviceInfo.getNetworkOperatorName());
                        newSimData.put(Constants.Device.SIM_CHANGE_DATE, dateTime);
                    } catch (JSONException e) {
                        Log.e(TAG, "Error occurred while building payload" + e);
                    } catch (AndroidAgentException e) {
                        Log.e(TAG, e.getMessage(), e);
                    }
                    Set<String> simData = new HashSet<>();
                    if (!Preference.hasPreferenceKey(context, Constants.Device.SIM_CHANGE_HISTORY)) {
                        simData.add(newSimData.toString());
                        Preference.putStringSet(context, Constants.Device.SIM_CHANGE_HISTORY, simData);

                    } else if (Preference.hasPreferenceKey(context, Constants.Device.SIM_CHANGE_HISTORY) &&
                            Preference.getStringSet(context, Constants.Device.SIM_CHANGE_HISTORY) != null) {
                        Set<String> existingData = Preference.getStringSet(context, Constants.Device.SIM_CHANGE_HISTORY);
                        existingData.add(newSimData.toString());
                        Preference.putStringSet(context, Constants.Device.SIM_CHANGE_HISTORY, existingData);
                    }
                    if (Preference.hasPreferenceKey(context, Constants.PreferenceFlag.DISALLOW_CHANGE_DEFAULT_SIM_CARD) &&
                            Preference.getBoolean(context, Constants.PreferenceFlag.DISALLOW_CHANGE_DEFAULT_SIM_CARD)) {

                        Preference.upsertStringSet(context.getApplicationContext(), Constants.PreferenceFlag.DEVICE_LOCK_SET,
                                Constants.Operation.DISALLOW_CHANGE_DEFAULT_SIM);
                        Preference.putBoolean(context, Constants.Device.IS_SIM_CHANGE_VIOLATED, true);
                        if (!Preference.getBoolean(context, Constants.POLICY_PASSWORD_IS_DEVICE_LOCKED)) {
                            enableDeviceLock(Constants.DISALLOW_RESTRICTED_SIM, context);
                            Preference.putString(context, Constants.PreferenceFlag.DEVICE_LOCK_TYPE, Constants.DISALLOW_RESTRICTED_SIM);
                        } else {
                            Intent changeLockTask = new Intent(Constants.PreferenceCOSUProfile.DEVICE_LOCK_UPDATE);
                            context.getApplicationContext().sendBroadcast(changeLockTask);
                        }
                    }
                } else if (Preference.getBoolean(context, Constants.POLICY_PASSWORD_IS_DEVICE_LOCKED) &&
                        Preference.getBoolean(context, Constants.Device.IS_SIM_CHANGE_VIOLATED)) {

                    Preference.putBoolean(context, Constants.Device.IS_SIM_CHANGE_VIOLATED,false);
                    Preference.removeFromStringSet(context,Constants.PreferenceFlag.DEVICE_LOCK_SET,
                            Constants.Operation.DISALLOW_CHANGE_DEFAULT_SIM);
                    Intent changeLockTask = new Intent(Constants.PreferenceCOSUProfile.DEVICE_LOCK_UPDATE);
                    Log.e(TAG,"DEVICE_LOCK_UPDATE2");
                    context.getApplicationContext().sendBroadcast(changeLockTask);
                }
            }
        }
    }
    private static void enableDeviceLock(String type, Context context){
        DevicePolicyManager devicePolicyManager = (DevicePolicyManager) context.getApplicationContext()
                .getSystemService(Context.DEVICE_POLICY_SERVICE);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            // Setting Agent App to Lock Task mode
            devicePolicyManager.setLockTaskPackages(AgentDeviceAdminReceiver.getComponentName(context.getApplicationContext()),
                    new String[] { Constants.AGENT_PACKAGE });
        }
        Preference.putBoolean(context.getApplicationContext(), Constants.POLICY_PASSWORD_IS_DEVICE_LOCKED, true);
        Intent lockIntent = new Intent(context.getApplicationContext(), LockActivity.class);
        lockIntent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP |
                Intent.FLAG_ACTIVITY_CLEAR_TASK |
                Intent.FLAG_ACTIVITY_NEW_TASK);
        lockIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        lockIntent.putExtra(Constants.PreferenceFlag.DEVICE_LOCK_TYPE, type);
        context.getApplicationContext().startActivity(lockIntent);
    }

    public static boolean isSynchronousAuthLaunch(Intent launchIntent) {
        return launchIntent != null
                && (launchIntent.getExtras() != null)
                && (launchIntent.getExtras().get(Constants.EXTRA_IS_SETUP_WIZARD) != null);
    }

    public static Account getAddedAccount(Intent intent) {
        return intent != null ? intent.<Account>getParcelableExtra(Constants.EXTRA_ACCOUNT) : null;
    }

    public static String getAppNameFromPackage(String packageName, Context context) {
        Intent mainIntent = new Intent(Intent.ACTION_MAIN, null);
        mainIntent.addCategory(Intent.CATEGORY_LAUNCHER);

        List<ResolveInfo> appPkgList = context.getPackageManager()
                .queryIntentActivities(mainIntent, 0);

        for (ResolveInfo app : appPkgList) {
            if (app.activityInfo.packageName.equals(packageName)) {
                return app.activityInfo.loadLabel(context.getPackageManager()).toString();
            }
        }
        return "Not Available";
    }

    public static void switchToMutualTLS(Context context) {
        if (org.wso2.iot.agent.proxy.utils.Constants.HttpClient.HTTP_CLIENT_IN_USE
                .equals(org.wso2.iot.agent.proxy.utils.Constants.HttpClient.OAUTH_HTTP_CLIENT)
                && Preference.getBoolean(context.getApplicationContext(), Constants.PreferenceFlag.REGISTERED)) {
            if (context.getFileStreamPath(Constants.DEVICE_CERTIFCATE_NAME).exists()) {
                org.wso2.iot.agent.proxy.utils.Constants.HttpClient.HTTP_CLIENT_IN_USE =
                        org.wso2.iot.agent.proxy.utils.Constants.HttpClient.MUTUAL_HTTP_CLIENT;
                org.wso2.iot.agent.proxy.utils.Constants.Authenticator.AUTHENTICATOR_IN_USE =
                        org.wso2.iot.agent.proxy.utils.Constants.Authenticator.MUTUAL_SSL_AUTHENTICATOR;
            }
        }
    }

    public static void startSCEP(Context context) {
        // Register for SCEP if the bks is not available
        if (!context.getFileStreamPath(Constants.DEVICE_CERTIFCATE_NAME).exists()
                && Preference.getBoolean(context, Constants.PreferenceFlag.REGISTERED)
                && org.wso2.iot.agent.proxy.utils.Constants.TRUSTSTORE_WITH_SCEP) {
            CommonUtils.generateDeviceCertificate(context, (certificate, result) -> {
                Log.i(TAG, "SCEP registration completed successfully");
            }, null);
        }
    }

    public static String getSCEPEndpoint(Context context) {
        if (Preference.getBoolean(context, Constants.PreferenceFlag.REGISTERED)
                && !context.getFileStreamPath(Constants.DEVICE_CERTIFCATE_NAME).exists()) {
            return Constants.SCEP_ENDPOINT;
        } else {
            return Constants.MSSL_SCEP_ENDPOINT;
        }
    }

    public static String readTextFile(String filePath) {
        StringBuilder text = new StringBuilder();

        try {
            FileInputStream inputStream = new FileInputStream(new File(filePath));
            BufferedReader reader = new BufferedReader(new InputStreamReader(inputStream));
            String line;

            while ((line = reader.readLine()) != null) {
                text.append(line);
                text.append('\n');
            }

            inputStream.close();
        } catch (IOException e) {
            e.printStackTrace();
        }

        return text.toString();
    }
    public static String generateLockToken(Context context) {
        byte[] token;
        DevicePolicyManager devicePolicyManager = (DevicePolicyManager) context.getApplicationContext()
                .getSystemService(Context.DEVICE_POLICY_SERVICE);
        ComponentName admin = AgentDeviceAdminReceiver.getComponentName(context);
        try {
            token = SecureRandom.getInstance("SHA1PRNG").generateSeed(32);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                boolean isTokenRegistered = devicePolicyManager.setResetPasswordToken(admin, token);
            }
            String tokenString = Base64.encodeToString(token, Base64.DEFAULT);
            Preference.putString(context, Constants.LOCK_TOKEN, tokenString);
            return tokenString;

        } catch (NoSuchAlgorithmException e) {
            String msg = "Error while generating secured token";
            Log.e(TAG, msg, e);
            return null;
        }
    }
}
