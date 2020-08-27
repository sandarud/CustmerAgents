/*
 *  Copyright (c) 2020, Entgra (pvt) Ltd. (http://entgra.io)
 *
 *  All Rights Reserved.
 *
 *  Unauthorized copying of this file, via any medium is strictly prohibited.
 *  Proprietary and confidential.
 */

package io.entgra.emm.android.cliprovisioner;

import net.lingala.zip4j.core.ZipFile;
import net.lingala.zip4j.exception.ZipException;
import org.apache.axis2.AxisFault;
import org.apache.axis2.client.Options;
import org.apache.axis2.client.ServiceClient;
import org.apache.axis2.java.security.TrustAllTrustManager;
import org.apache.axis2.transport.http.HTTPConstants;
import org.apache.axis2.transport.http.impl.httpclient4.HttpTransportPropertiesImpl;
import org.apache.axis2.transport.http.security.SSLProtocolSocketFactory;
import org.apache.commons.httpclient.protocol.Protocol;
import org.apache.commons.httpclient.protocol.ProtocolSocketFactory;
import org.apache.commons.io.filefilter.WildcardFileFilter;
import org.json.JSONObject;

import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManager;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileFilter;
import java.io.FileOutputStream;
import java.io.FileReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.URL;
import java.nio.channels.Channels;
import java.nio.channels.FileChannel;
import java.nio.channels.ReadableByteChannel;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.nio.file.attribute.PosixFilePermission;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.KeyManagementException;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Set;

public class Main {

    private static final String ALPHA_NUMERIC_STRING = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";
    private static final String COMMA_DELIMITER = ",";
    private static final String TOOLS_DISTRIBUTION = "platform-tools.zip";
    private static final String OS = System.getProperty("os.name").toLowerCase();
    private static String kmUrl = null;
    private static String ADB_TOOL = "adb";
    private static String JRE = null;

    public static void main(String[] args) throws Exception {
        String recordsFile = null;
        String gwUrl = null;
        String ownership = null;
        String adminUserName = null;
        String adminPassword = null;
        String appIdentifier = "io.entgra.iot.agent";
        HashMap<String, Enrollment> records = null;

        for ( int i = 0; i < args.length; i++ ) {
            switch (args[i]) {
                case "-sl":
                    i++;
                    recordsFile = args[i];
                    break;
                case "-km":
                    i++;
                    kmUrl = args[i];
                    break;
                case "-gw":
                    i++;
                    gwUrl = args[i];
                    break;
                case "-u":
                    i++;
                    adminUserName = args[i];
                    break;
                case "-p":
                    i++;
                    adminPassword = args[i];
                    break;
                case "-o":
                    i++;
                    ownership = args[i];
                    break;
                case "-a":
                    i++;
                    appIdentifier = args[i];
                    break;
                case "-j":
                    i++;
                    JRE = args[i];
                    break;
                default:
                    System.out.println("Error, un recognized argument " + args[i]);
            }

        }

        if (recordsFile != null) {
            File dir = new File(".");
            FileFilter fileFilter = new WildcardFileFilter("*.csv");
            File[] files = dir.listFiles(fileFilter);
            if (files != null && files.length > 0) {
                recordsFile = files[0].getName();
                records = getRecords(recordsFile);
                System.out.println("\nLoading enrollments...");
            }
            if (records == null || records.isEmpty()) {
                System.err.println("No valid set of records available to enroll.");
                return;
            }
        }

        System.out.println("Selected OS: " + OS);
        File toolsDistribution = new File(TOOLS_DISTRIBUTION);
        if (!toolsDistribution.exists()) {
            downloadTools();
            unzip();
        }

        if (OS.contains("win")) {
            ADB_TOOL += ".exe";
        }

        if (gwUrl == null) {
            System.out.print("\nEnter gateway url: ");
            gwUrl = System.console().readLine();
        }

        if (kmUrl == null) {
            System.out.print("\nEnter keymanager url: ");
            kmUrl = System.console().readLine();
        }

        while (ownership == null) {
            System.out.println("\nEnter ownership mode: ");
            System.out.println("\t1: BYOD");
            System.out.println("\t2: COPE");
            System.out.println("\t3: COSU (KIOSK)");
            System.out.println("\t4: WORK PROFILE");
            System.out.println("\t5: GOOGLE ENTERPRISE");
            String option = System.console().readLine();
            switch (option) {
                case "1":
                    ownership = "BYOD";
                    break;
                case "2":
                    ownership = "COPE";
                    break;
                case "3":
                    ownership = "COSU";
                    break;
                case "4":
                    ownership = "WORK_PROFILE";
                    break;
                case "5":
                    ownership = "GOOGLE_ENTERPRISE";
                    break;
                default:
                    ownership = null;
                    System.out.println("Invalid selection\n");
            }
        }

        if (adminUserName == null) {
            System.out.print("\nEnter admin username: ");
            adminUserName = System.console().readLine();
        }

        if (adminPassword == null) {
            System.out.print("\nEnter admin password: ");
            adminPassword = System.console().readLine();
        }

        String apkName = "agent.apk";
        File dir = new File(".");
        FileFilter fileFilter = new WildcardFileFilter("*.apk");
        File[] files = dir.listFiles(fileFilter);
        if (files != null && files.length > 0) {
            apkName = files[0].getName();
        } else {
            System.out.println("\nAgent apk not found. Downloading from server");
            SSLContext sslCtx = SSLContext.getInstance("TLS");
            sslCtx.init(null, new TrustManager[]{new TrustAllTrustManager()}, null);
            HttpsURLConnection.setDefaultSSLSocketFactory(sslCtx.getSocketFactory());
            HttpsURLConnection.setDefaultHostnameVerifier((s, sslSession) -> true);
            URL url = new URL(kmUrl + "/devicemgt/public/cdmf.unit.device.type.android.type-view/assets/android-agent.apk");
            ReadableByteChannel readableByteChannel = Channels.newChannel(url.openStream());
            FileOutputStream fileOutputStream = new FileOutputStream(apkName);
            fileOutputStream.getChannel().transferFrom(readableByteChannel, 0, Long.MAX_VALUE);
        }

        System.out.print("\nPlease enter app identifier? (Press [enter] to continue with default '" + appIdentifier + "')?: ");
        String newAppId = System.console().readLine();
        if (!newAppId.isEmpty()) {
            appIdentifier = newAppId;
        }

        UserAdminStub userAdminStub = getInitializedStub(adminUserName, adminPassword);

        while (true) {
            System.out.println("\n\n=======================================");
            System.out.println("* Allow unknown sources.");
            System.out.println("* Enable USB debugging in the device.");
            System.out.println("* Connect device via USB");
            System.out.println("* Allow fingerprint for debugging");
            System.out.println("=======================================");
            System.out.print(">> Press enter key to continue...");
            System.console().readLine();
            System.out.println();
            String selectedDeviceId;
            String[] respLines;
            while (true) {
                respLines = executeCommand("platform-tools" + File.separator + ADB_TOOL, "devices").split("\n");
                if (respLines.length >= 2) {
                    selectedDeviceId = respLines[1].split("\t")[0].trim();
                    break;
                }
                Thread.sleep(1000);
            }

            System.out.println("Agent installing...");
            respLines = executeCommand("platform-tools" + File.separator + ADB_TOOL, "-s",
                    selectedDeviceId, "install", "-r", apkName).split("\n");
            if (respLines.length == 0 || !"Success".equals(respLines[respLines.length - 1])) {
                System.err.println("Agent installation failed");
                continue;
            }
            executeCommand("platform-tools" + File.separator + ADB_TOOL, "-s", selectedDeviceId, "shell", "am",
                    "start", "-n", appIdentifier + "/io.entgra.iot.agent.CLIProvisioningActivity");

            System.out.print("\n>>> Allow runtime permission in the device screen and Press enter key to continue");
            System.console().readLine();
            System.out.println();

            respLines = executeCommand("platform-tools" + File.separator + ADB_TOOL, "-s", selectedDeviceId, "shell", "am",
                    "broadcast", "-a", "io.entgra.iot.agent.cliprovision.GET_IMEI").split("\n");
            boolean noIMEI = false;
            if (respLines.length != 2 || !respLines[1].contains("Broadcast completed: result=0, data=")) {
                System.out.print("IMEI retrieval failed! Do you want to enroll manually? (Y/[n]): ");
                String option = System.console().readLine();
                if ("Y".equalsIgnoreCase(option)) {
                    noIMEI = true;
                } else {
                    continue;
                }
            }
            JSONObject result = new JSONObject();
            if (!noIMEI) {
                result = new JSONObject(respLines[1].substring(37, respLines[1].length() - 1));
                if (!result.has("success")) {
                    System.out.print("IMEI retrieval failed! Do you want to enroll manually? (Y/[n]) : ");
                    String option = System.console().readLine();
                    if ("Y".equalsIgnoreCase(option)) {
                        noIMEI = true;
                    } else {
                        continue;
                    }
                }
            }

            Enrollment enrollment;
            if (noIMEI) {
                enrollment = manualEnrollment();
            } else {
                String imei = result.getString("success");
                if (records != null) {
                    enrollment = records.get(imei);
                } else {
                    enrollment = null;
                }
                if (enrollment == null) {
                    System.err.print("This device is not in the enrollment list. Do you want to enroll manually? ([Y]/n): ");
                    String option = System.console().readLine();
                    if ("n".equalsIgnoreCase(option)) {
                        System.out.println("\nUninstalling agent...");
                        executeCommand("platform-tools" + File.separator + ADB_TOOL, "-s",
                                selectedDeviceId, "uninstall", appIdentifier);
                        continue;
                    } else {
                        enrollment = manualEnrollment();
                    }
                }
            }
            System.out.println("\nChecking existence of user: " + enrollment.getUserName());
            UserAdminStub.ListUsers listUsers = new UserAdminStub.ListUsers();
            String localUsername = enrollment.getUserName().split("@")[0];
            listUsers.setFilter(localUsername);
            listUsers.setLimit(100);
            UserAdminStub.ListUsersResponse listUsersResponse = userAdminStub.listUsers(listUsers);
            boolean isUserExists = false;
            if (listUsersResponse != null) {
                String[] matchingUsers = listUsersResponse.get_return();
                if (matchingUsers != null) {
                    for (String user : matchingUsers) {
                        if (localUsername.equals(user)) {
                            isUserExists = true;
                            break;
                        }
                    }
                }
            }
            String password;
            if (isUserExists) {
                System.out.print("\nUser '" + enrollment.getUserName() + "' already exists. " +
                        "Do you want to [E]nter password or [R]eset? ");
                String option = System.console().readLine();
                if ("R".equalsIgnoreCase(option)) {
                    password = randomAlphaNumeric(8);
                    UserAdminStub.ChangePassword changePassword = new UserAdminStub.ChangePassword();
                    changePassword.setUserName(enrollment.getUserName().split("@")[0]);
                    changePassword.setNewPassword(password);
                    userAdminStub.changePassword(changePassword);
                } else {
                    System.out.print("\nEnter password: ");
                    password = System.console().readLine();
                }
            } else {
                password = addUser(userAdminStub, enrollment);
            }

            if ("COPE".equalsIgnoreCase(ownership)) {
                System.out.print("\nDo you want to configure app as a system app? (Y/[n]): ");
                String option = System.console().readLine();
                if ("Y".equalsIgnoreCase(option)) {
                    executeCommand("platform-tools" + File.separator + ADB_TOOL, "-s",
                            selectedDeviceId, "uninstall", appIdentifier);
                    executeCommand("platform-tools" + File.separator + ADB_TOOL, "-s",
                            selectedDeviceId, "remount");
                    executeCommand("platform-tools" + File.separator + ADB_TOOL, "-s",
                            selectedDeviceId, "push", apkName, "/system/app/");
                    executeCommand("platform-tools" + File.separator + ADB_TOOL, "-s",
                            selectedDeviceId, "shell", "chmod", "644", "/system/app/" + apkName);
                    executeCommand("platform-tools" + File.separator + ADB_TOOL, "-s",
                            selectedDeviceId, "reboot");
                    System.out.print("\n>>> Press enter key to continue once device is rebooted...");
                    System.console().readLine();
                    executeCommand("platform-tools" + File.separator + ADB_TOOL, "-s", selectedDeviceId, "shell", "am",
                            "start", "-n", appIdentifier + "/io.entgra.iot.agent.CLIProvisioningActivity");
                    System.out.print("\n>>> Allow runtime permission in the device screen and Press enter key to continue...");
                    System.console().readLine();
                }
            }

            if ("COSU".equalsIgnoreCase(ownership) || "COPE".equalsIgnoreCase(ownership)) {
                System.out.println("\nEnabling device owner...");
                executeCommand("platform-tools" + File.separator + ADB_TOOL, "-s", selectedDeviceId,
                        "shell", "dpm", "set-device-owner",
                        appIdentifier + "/org.wso2.iot.agent.services.AgentDeviceAdminReceiver");
            }

            System.out.print("\nDo you want to provide a name for the device? " +
                    "Press [enter] to use default: ");
            String customDeviceName = System.console().readLine();

            String apiCredentials = OauthUtil.createApiApplication(gwUrl + "/api-application-registration/register", enrollment.getUserName(), password);
            Token token = OauthUtil.generateToken(gwUrl + "/token", apiCredentials, enrollment.getUserName(), password, "");
            System.out.println("\nEnrolling agent...");

            executeCommand("platform-tools" + File.separator + ADB_TOOL, "-s", selectedDeviceId, "shell", "am",
                    "broadcast", "-a", "io.entgra.iot.agent.cliprovision.START_ENROLLMENT",
                    "--es", "serverUrl", "\"" + gwUrl + "\"",
                    "--es", "serverUrl", "\"" + gwUrl + "\"",
                    "--es", "customDeviceName", "\"" + customDeviceName + "\"",
                    "--es", "adminToken", "\"" + token.getAccessToken() + "\"",
                    "--es", "ownership", "\"" + ownership.toUpperCase() + "\"");
            System.out.println("------------------------------\n\n");
        }
    }

    private static Enrollment manualEnrollment() {
        Enrollment enrollment;
        enrollment = new Enrollment();
        System.out.print("\nEnter username: ");
        enrollment.setUserName(System.console().readLine());
        System.out.print("\nEnter role: ");
        enrollment.setRole(System.console().readLine());
        return enrollment;
    }

    private static String executeCommand(String... cmd) {
        ProcessBuilder processBuilder = new ProcessBuilder();
        if (JRE != null) {
            processBuilder.environment().put("JAVA_HOME", JRE);
        }
        processBuilder.command(cmd);
        StringBuilder sb = new StringBuilder();
        try {
            Process process = processBuilder.start();
            BufferedReader reader =
                    new BufferedReader(new InputStreamReader(process.getInputStream()));
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line);
                sb.append("\n");
            }
            int exitCode = process.waitFor();
            if (exitCode != 0) {
                System.err.println("\nExited with error code : " + exitCode);
            }
        } catch (IOException | InterruptedException e) {
            e.printStackTrace();
        }
        return sb.toString();
    }

    private static void downloadTools() throws IOException, ZipException {
        System.out.println("Configuring tools...");
        String url;
        if (OS.contains("win")) {
            url = "https://dl.google.com/android/repository/platform-tools-latest-windows.zip";
        } else if (OS.contains("mac")) {
            url = "https://dl.google.com/android/repository/platform-tools-latest-darwin.zip";
        } else if (OS.contains("nix") || OS.contains("nux") || OS.contains("aix")) {
            url = "https://dl.google.com/android/repository/platform-tools-latest-linux.zip";
        } else {
            System.err.println("Unsupported OS: " + OS);
            System.exit(1);
            return;
        }
        ReadableByteChannel readChannel = Channels.newChannel(new URL(url).openStream());
        FileOutputStream fileOS = new FileOutputStream(TOOLS_DISTRIBUTION);
        FileChannel writeChannel = fileOS.getChannel();
        writeChannel.transferFrom(readChannel, 0, Long.MAX_VALUE);
        System.out.println("Tools downloaded");
    }

    private static void unzip() throws ZipException, IOException {
        ZipFile zipFile = new ZipFile(TOOLS_DISTRIBUTION);
        zipFile.extractAll(Paths.get("").toAbsolutePath().toString());
        System.out.println("Tools extracted");
        if (!OS.contains("win")) {
            Set<PosixFilePermission> permissions = PosixFilePermissions.fromString("rwxr-xr-x");
            Files.setPosixFilePermissions(Paths.get("platform-tools", ADB_TOOL), permissions);
        }
    }

    private static String addUser(UserAdminStub userAdminStub, Enrollment enrollment) throws Exception {
        System.out.println("Adding user: " + enrollment.getUserName());
        UserAdminStub.AddUser addUserRequest = new UserAdminStub.AddUser();
        addUserRequest.setUserName(enrollment.getUserName().split("@")[0]);
        addUserRequest.setPassword(randomAlphaNumeric(8));
        addUserRequest.setRoles(new String[]{enrollment.getRole()});
        userAdminStub.addUser(addUserRequest);
        System.out.println("Added user: " + enrollment.getUserName());
        return addUserRequest.getPassword();
    }

    private static UserAdminStub getInitializedStub(String username, String password)
            throws AxisFault, NoSuchAlgorithmException, KeyManagementException {
        UserAdminStub userAdminStub = new UserAdminStub(kmUrl + "/services/UserAdmin.UserAdminHttpsSoap12Endpoint");
        ServiceClient identityServiceClient = userAdminStub._getServiceClient();
        Options options = identityServiceClient.getOptions();

        if (kmUrl.contains("9443")) {
            SSLContext sslCtx = SSLContext.getInstance("TLS");
            sslCtx.init(null, new TrustManager[]{new TrustAllTrustManager()}, null);
            options.setProperty(
                    HTTPConstants.CUSTOM_PROTOCOL_HANDLER,
                    new Protocol("https", (ProtocolSocketFactory) new SSLProtocolSocketFactory(sslCtx), 9443));
        }
        HttpTransportPropertiesImpl.Authenticator basicAuthenticator = new HttpTransportPropertiesImpl.Authenticator();
        List<String> authSchemes = new ArrayList<>();
        authSchemes.add(HttpTransportPropertiesImpl.Authenticator.BASIC);
        basicAuthenticator.setAuthSchemes(authSchemes);
        basicAuthenticator.setUsername(username);
        basicAuthenticator.setPassword(password);
        basicAuthenticator.setPreemptiveAuthentication(true);
        options.setProperty(org.apache.axis2.transport.http.HTTPConstants.AUTHENTICATE, basicAuthenticator);
        options.setProperty(org.apache.axis2.transport.http.HTTPConstants.CHUNKED, "false");
        return userAdminStub;
    }

    private static HashMap<String, Enrollment> getRecords(String recordCSV) throws Exception {
        HashMap<String, Enrollment> records = new HashMap<>();
        try (BufferedReader br = new BufferedReader(new FileReader(recordCSV))) {
            String line;
            while ((line = br.readLine()) != null) {
                Enrollment enrollment = new Enrollment(line.split(COMMA_DELIMITER));
                records.put(enrollment.getImei(), enrollment);
            }
        }
        return records;
    }

    public static String randomAlphaNumeric(int count) {
        StringBuilder builder = new StringBuilder();
        while (count-- != 0) {
            int character = (int) (Math.random() * ALPHA_NUMERIC_STRING.length());
            builder.append(ALPHA_NUMERIC_STRING.charAt(character));
        }
        return builder.toString();
    }

}
