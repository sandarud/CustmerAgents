/*
 *  Copyright (c) 2019, Entgra (pvt) Ltd. (http://entgra.io)
 *
 *  All Rights Reserved.
 *
 *  Unauthorized copying of this file, via any medium is strictly prohibited.
 *  Proprietary and confidential.
 */

package io.entgra.emm.android.cliprovisioner;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.apache.http.HttpResponse;
import org.apache.http.client.methods.HttpPost;
import org.apache.http.entity.ContentType;
import org.apache.http.entity.StringEntity;
import org.apache.http.impl.client.CloseableHttpClient;
import org.json.JSONArray;
import org.json.simple.JSONObject;
import org.json.simple.parser.JSONParser;
import org.json.simple.parser.ParseException;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

public final class OauthUtil {

    private static final Log log = LogFactory.getLog(OauthUtil.class);

    public static String createApiApplication(String apiRegistrationEndpoint, String username, String password)
            throws Exception {
        //Generate client App to get client ID and client secret
        HttpPost apiRegEndpoint = new HttpPost(apiRegistrationEndpoint);
        apiRegEndpoint.setHeader("Authorization",
                "Basic " + Base64.getEncoder().encodeToString((username + ":" + password).getBytes(StandardCharsets.UTF_8)));
        apiRegEndpoint.setHeader("Content-Type", ContentType.APPLICATION_JSON.toString());
        org.json.JSONObject apiAppRegistration = new org.json.JSONObject();
        String applicationName = "cli-provisioner" + username.replace("@", "-AT-");
        apiAppRegistration.put("applicationName", applicationName);
        apiAppRegistration.put("isAllowedToAllDomains", false);
        apiAppRegistration.put("isMappingAnExistingOAuthApp", false);
        JSONArray tags = new JSONArray();
        tags.put("device_management");
        tags.put("device_agent");
        apiAppRegistration.put("tags", tags);
        StringEntity apiRegPayload = new StringEntity(apiAppRegistration.toString(), ContentType.APPLICATION_JSON);
        apiRegEndpoint.setEntity(apiRegPayload);

        CloseableHttpClient client = ControllerUtility.getHTTPClient();
        HttpResponse response = client.execute(apiRegEndpoint);
        BufferedReader rd = new BufferedReader(new InputStreamReader(response.getEntity().getContent(), StandardCharsets.UTF_8));
        StringBuilder resultBuffer = new StringBuilder();
        String line;
        while ((line = rd.readLine()) != null) {
            resultBuffer.append(line);
        }
        String clientAppResult = resultBuffer.toString();
        //Generate a token
        int statusCode = response.getStatusLine().getStatusCode();
        if (statusCode == 200 || statusCode == 201) {
            log.debug("Client app created");
            JSONParser jsonParser = new JSONParser();
            JSONObject jClientAppResult = (JSONObject) jsonParser.parse(clientAppResult);
            String clientId = jClientAppResult.get("client_id").toString();
            String clientSecret = jClientAppResult.get("client_secret").toString();
            return Base64.getEncoder().encodeToString((clientId + ":" + clientSecret).getBytes(StandardCharsets.UTF_8));
        }
        throw new Exception("API Application creation failed for user '" + username +
                "'. Result Code: " + response.getStatusLine().getStatusCode() + ". Message: " + apiRegPayload);
    }

    public static Token generateToken(String tokenEndpointUrl, String clientCredentials, String username, String password,
                                      String scopes) throws Exception {

        HttpPost tokenEndpoint = new HttpPost(tokenEndpointUrl);
        tokenEndpoint.setHeader("Authorization",
                "Basic " + clientCredentials);
        tokenEndpoint.setHeader("Content-Type", ContentType.APPLICATION_FORM_URLENCODED.toString());

        StringEntity tokenEPPayload = new StringEntity(
                "grant_type=password&username=" + username + "&password=" + password + "&scope=" + scopes,
                ContentType.APPLICATION_FORM_URLENCODED);

        tokenEndpoint.setEntity(tokenEPPayload);
        String tokenResult = ControllerUtility.executePost(tokenEndpoint);
        JSONParser jsonParser = new JSONParser();
        JSONObject jTokenResult = (JSONObject) jsonParser.parse(tokenResult);
        String refreshToken = jTokenResult.get("refresh_token").toString();
        String accessToken = jTokenResult.get("access_token").toString();
        long expiresOn = System.currentTimeMillis() + (Long) jTokenResult.get("expires_in") * 1000;
        Token token = new Token();
        token.setAccessToken(accessToken);
        token.setRefreshToken(refreshToken);
        token.setExpiresOn(expiresOn);
        token.setClientCredentials(clientCredentials);
        log.debug("Access Token retrieved with scopes: " + jTokenResult.get("scope").toString());
        return token;
    }

    public static void refreshToken(String tokenEndpointUrl, Token token) throws Exception {
        log.debug("refreshing the token");
        HttpPost tokenEndpoint = new HttpPost(tokenEndpointUrl);
        StringEntity tokenEndpointPayload = new StringEntity(
                "grant_type=refresh_token&refresh_token=" + token.getRefreshToken()
                        + "&scope=PRODUCTION",
                ContentType.APPLICATION_FORM_URLENCODED);

        tokenEndpoint.setEntity(tokenEndpointPayload);
        tokenEndpoint.setHeader("Authorization", "Basic " + token.getClientCredentials());
        tokenEndpoint.setHeader("Content-Type", ContentType.APPLICATION_FORM_URLENCODED.toString());

        CloseableHttpClient client = ControllerUtility.getHTTPClient();
        HttpResponse response = client.execute(tokenEndpoint);
        BufferedReader rd = new BufferedReader(new InputStreamReader(response.getEntity().getContent(), StandardCharsets.UTF_8));
        StringBuilder resultBuffer = new StringBuilder();
        String line;
        while ((line = rd.readLine()) != null) {
            resultBuffer.append(line);
        }
        String tokenResult = resultBuffer.toString();
        if (response.getStatusLine().getStatusCode() == 200) {
            try {
                JSONParser jsonParser = new JSONParser();
                JSONObject jTokenResult = (JSONObject) jsonParser.parse(tokenResult);
                String refreshToken = jTokenResult.get("refresh_token").toString();
                String accessToken = jTokenResult.get("access_token").toString();
                long expiresOn = System.currentTimeMillis() + (Long) jTokenResult.get("expires_in") * 1000;
                token.setAccessToken(accessToken);
                token.setRefreshToken(refreshToken);
                token.setExpiresOn(expiresOn);
            } catch (ParseException e) {
                log.error("Error while parsing refresh token response", e);
            }
        } else {
            log.error("Error while parsing refresh token response, Token EP response : " +
                    response.getStatusLine().getStatusCode());
        }
        rd.close();
    }
}
