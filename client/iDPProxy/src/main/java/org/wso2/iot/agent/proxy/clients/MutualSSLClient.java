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

package org.wso2.iot.agent.proxy.clients;

import android.util.Log;

import com.android.volley.RequestQueue;
import com.android.volley.toolbox.HurlStack;
import com.android.volley.toolbox.Volley;

import org.wso2.iot.agent.proxy.IDPTokenManagerException;
import org.wso2.iot.agent.proxy.IdentityProxy;
import org.wso2.iot.agent.proxy.R;
import org.wso2.iot.agent.proxy.authenticators.AuthenticatorFactory;
import org.wso2.iot.agent.proxy.authenticators.MutualSSLAuthenticator;
import org.wso2.iot.agent.proxy.utils.Constants;
import org.wso2.iot.agent.proxy.utils.Keystore;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.KeyManagementException;
import java.security.KeyStore;
import java.security.KeyStoreException;
import java.security.NoSuchAlgorithmException;
import java.security.UnrecoverableKeyException;
import java.security.cert.CertificateException;
import java.security.cert.X509Certificate;
import java.util.Enumeration;
import java.util.Map;

import javax.net.ssl.HostnameVerifier;
import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSession;
import javax.net.ssl.SSLSocketFactory;
import javax.net.ssl.TrustManagerFactory;

/**
 *  This client provides capability to use mutual authentication.
 */
public class MutualSSLClient implements CommunicationClient {

    private static final String TAG = MutualSSLClient.class.getName();
    private static KeyStore localTrustStore;
    private static KeyStore keyStore;
    private static boolean scepKeystoreLoaded = false;

    private static void init() {
        IdentityProxy.getInstance().getContext();
        try {
            keyStore = KeyStore.getInstance("BKS");
            keyStore.load(new BufferedInputStream(IdentityProxy.getInstance().getContext()
                    .openFileInput(Constants.DEVICE_CERTIFICATE_NAME)), Constants.KEYSTORE_PASSWORD.toCharArray());
            scepKeystoreLoaded = true;
        } catch (FileNotFoundException e) {
            Log.e(TAG, "Error occurred while loading certificate for scep." + e);
        } catch (NoSuchAlgorithmException e) {
            Log.e(TAG, "Error occurred due to mismatch of defined algorithm for scep." + e);
        } catch (CertificateException e) {
            Log.e(TAG, "Error occurred while loading certificate for scep." + e);
        } catch (KeyStoreException e) {
            Log.e(TAG, "Key store error occurred while loading trust store for scep." + e);
        } catch (IOException e) {
            Log.e(TAG, "Error occurred while loading trust store for scep." + e);
        }
    }

    static {
        if (Constants.TRUSTSTORE_WITH_SCEP && !scepKeystoreLoaded) {
            init();
        }

        if (Constants.TRUSTSTORE_LOCATION != null) {
            try {
                localTrustStore = KeyStore.getInstance("BKS");
                localTrustStore.load(new FileInputStream(new File(Constants.TRUSTSTORE_LOCATION)),
                                     Constants.TRUSTSTORE_PASSWORD.toCharArray());
            } catch (IOException e) {
                Log.e(TAG, "Error occurred while loading trust store." + e);
            } catch (NoSuchAlgorithmException e) {
                Log.e(TAG, "Error occurred due to mismatch of defined algorithm." + e);
            } catch (CertificateException e) {
                Log.e(TAG, "Error occurred while loading certificate." + e);
            } catch (KeyStoreException e) {
                Log.e(TAG, "Key store error occurred while loading trust store." + e);
            }
        } else {
            localTrustStore = Keystore.getKeystore(R.raw.truststore,
                                                   Constants.TRUSTSTORE_PASSWORD);
        }
    }

    public RequestQueue getHttpClient(String protocol) throws IDPTokenManagerException {
        RequestQueue client;
        try {
            if (Constants.PROTOCOL_HTTPS.equalsIgnoreCase(protocol)) {
                if (!scepKeystoreLoaded) {
                    init();
                }
                AuthenticatorFactory authenticatorFactory = new AuthenticatorFactory();
                MutualSSLAuthenticator mutualSSLAuthenticator = (MutualSSLAuthenticator)
                        authenticatorFactory.getClient(Constants.Authenticator.MUTUAL_SSL_AUTHENTICATOR, null,
                                                       Constants.ADD_HEADER_CALLBACK);
                TrustManagerFactory tmf = TrustManagerFactory.getInstance(
                        TrustManagerFactory.getDefaultAlgorithm());
                tmf.init((KeyStore) null);

                KeyManagerFactory kmf;
                if (Constants.TRUSTSTORE_WITH_SCEP) {
                    kmf = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
                    kmf.init(keyStore, Constants.KEYSTORE_PASSWORD.toCharArray());
                } else {
                    kmf = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
                    kmf.init(mutualSSLAuthenticator.
                            getCredentialCertificate(), Constants.KEYSTORE_PASSWORD.toCharArray());
                }

                if (Constants.DEBUG_ENABLED) {
                    if (Constants.TRUSTSTORE_WITH_SCEP) {
                        Enumeration<String> aliases = keyStore.aliases();
                        while (aliases.hasMoreElements()) {
                            String alias = aliases.nextElement();
                            Log.d(TAG, "alias: " + alias);
                            X509Certificate cert = (X509Certificate) keyStore.getCertificate(alias);
                            Log.d(TAG, cert.toString());
                        }
                    }
                }

                SSLContext context = SSLContext.getInstance("TLS");
                context.init(kmf.getKeyManagers(), tmf.getTrustManagers(), null);
                final SSLSocketFactory socketFactory = context.getSocketFactory();
                HurlStack hurlStack = new HurlStack() {
                    @Override
                    protected HttpURLConnection createConnection(URL url) throws IOException {
                        HttpURLConnection connection = super.createConnection(url);
                        if (connection instanceof HttpsURLConnection) {
                            HttpsURLConnection httpsURLConnection = (HttpsURLConnection) connection;
                            httpsURLConnection.setSSLSocketFactory(socketFactory);
                            httpsURLConnection.setHostnameVerifier(getHostnameVerifier());
                        }
                        return connection;
                    }
                };
                client = Volley.newRequestQueue(IdentityProxy.getInstance().getContext(), hurlStack);
            } else {
                client = Volley.newRequestQueue(IdentityProxy.getInstance().getContext());
            }
        } catch (KeyStoreException e) {
            String errorMsg = "Error occurred while accessing keystore.";
            Log.e(TAG, errorMsg);
            throw new IDPTokenManagerException(errorMsg, e);
        } catch (NoSuchAlgorithmException e) {
            String errorMsg = "Error occurred while due to mismatch of defined algorithm.";
            Log.e(TAG, errorMsg);
            throw new IDPTokenManagerException(errorMsg, e);
        } catch (UnrecoverableKeyException e) {
            String errorMsg = "Unrecoverable Key error occurred while accessing keystore.";
            Log.e(TAG, errorMsg);
            throw new IDPTokenManagerException(errorMsg, e);
        } catch (KeyManagementException e) {
            String errorMsg = "Key Management Error occurred while accessing keystore.";
            Log.e(TAG, errorMsg);
            throw new IDPTokenManagerException(errorMsg, e);
        }
        return client;
    }

    private HostnameVerifier getHostnameVerifier() {
        return new HostnameVerifier() {
            @Override
            public boolean verify(String hostname, SSLSession session) {
                HostnameVerifier hv = HttpsURLConnection.getDefaultHostnameVerifier();
                boolean isVerified = hv.verify(hostname, session);
                Log.i(TAG, "Certificate " + (isVerified ? "" : "not ") + "acceptable for " + hostname);
                return isVerified;
            }
        };
    }

    @Override
    public void addAdditionalHeader(Map<String, String> headers) {
            headers.put(Constants.Authenticator.MUTUAL_AUTH_HEADER,
                        Constants.Authenticator.MUTUAL_AUTH_HEADER_VALUE);
    }
}
