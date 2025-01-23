/*
 * Copyright (C) 2022. Entgra (Pvt) Ltd, https://entgra.io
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
package org.wso2.iot.agent.services.operation.util;

import android.content.Context;
import android.os.AsyncTask;
import android.os.Build;
import android.os.StrictMode;
import android.util.Log;

import androidx.annotation.NonNull;

import org.wso2.iot.agent.beans.AlternateAppInstall;
import org.wso2.iot.agent.utils.CommonUtils;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.OkHttpSingleton;
import org.wso2.iot.agent.utils.UnitConversionUtil;

import java.io.File;
import java.io.IOException;
import java.lang.ref.WeakReference;
import java.util.Calendar;
import java.util.Date;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.ResponseBody;
import okio.Buffer;
import okio.BufferedSink;
import okio.BufferedSource;
import okio.Okio;

public class FileDownloader extends AsyncTask<String, String, String> {
    private static final String TAG = FileDownloader.class.getSimpleName();
    private WeakReference<Context> contextRef;
    private AlternateAppInstall appInstall;
    private DownloadTaskCallback downloadCallback;
    private static final long UPDATE_THRESHOLD = 20000;
    private static boolean DOWNLOAD_FAILED = false;

    public FileDownloader(Context context, AlternateAppInstall appInstall,
                          DownloadTaskCallback downloadCallback) {
        this.contextRef = new WeakReference<>(context);
        this.appInstall = appInstall;
        this.downloadCallback = downloadCallback;
    }

    public AlternateAppInstall getAppInstall() {
        return appInstall;
    }

    @Override
    protected String doInBackground(String... params) {
        String url = appInstall.getUrl();
        File file = new File(contextRef.get().getCacheDir(), appInstall.getPackageName() + ".apk");
        if (file.exists() && file.length() > 0) {
            file.delete();
        }

        try {
            download(url, file, progress -> {
                Log.i(TAG, "Download Status: " + progress);
                AlternateAppInstaller.updateProgress(contextRef
                        .get(), appInstall.getId(), progress, Constants.AppState.DOWNLOADING);
            });
        } catch (IOException e) {
            DOWNLOAD_FAILED = true;
            AlternateAppInstaller.updateProgress(contextRef.get(), appInstall.getId(), "Error: "
                    + e.getMessage(), Constants.AppState.DOWNLOAD_FAILED);
            Log.e(TAG, e.getMessage());
        } catch (Exception e) {
            // Catching all exceptions due to the fact that any runtime exceptions can cause the app
            // downloader to continuously retry and causing a complete device sync fail
            Log.e(TAG, "Unexpected Error when downloading " + appInstall.getPackageName() + " due to " + e.getMessage());
            AlternateAppInstaller.updateProgress(contextRef.get(), appInstall.getId(),
                    "Unexpected download Failure: " + e.getMessage(),
                    Constants.AppState.DOWNLOAD_FAILED);
        }
        return url;
    }

    @Override
    protected void onPostExecute(String s) {
        if (!DOWNLOAD_FAILED) {
            AlternateAppInstaller.updateProgress(contextRef.get(), appInstall.getId(), Constants
                    .FULL_COMPLETE_PERCENTAGE, Constants.AppState.DOWNLOAD_COMPLETED);

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                File file = new File(contextRef.get().getCacheDir(), appInstall.getPackageName() + ".apk");
                AlternateAppInstaller.triggerAlternateAppInstall(appInstall.getId(), file, appInstall
                        .getPackageName(), contextRef.get());
            }
        }
        super.onPostExecute(s);
    }

    public static boolean download(@NonNull String url, @NonNull File destFile,
                                   DownloadCallback downloadCallback) throws IOException {
        StrictMode.ThreadPolicy policy = new StrictMode.ThreadPolicy.Builder().permitAll().build();
        StrictMode.setThreadPolicy(policy);
        OkHttpClient client = OkHttpSingleton.getInstance().getClient();
        Request request = new Request.Builder().url(url).build();
        okhttp3.Response response = client.newCall(request).execute();
        ResponseBody body = response.body();
        long contentLength = body.contentLength();
        BufferedSource source = body.source();

        BufferedSink sink = Okio.buffer(Okio.sink(destFile));
        Buffer sinkBuffer = sink.buffer();

        long totalBytesRead = 0;
        int bufferSize = 8 * 1024;
        Date startDate = Calendar.getInstance().getTime();
        downloadCallback.callback("Start Time : " + startDate.toString()
                + ", File Size: " + UnitConversionUtil.formatSizeInMbOrGB(contentLength)
                + ", Progress: 0%");

        long startTime = System.currentTimeMillis();
        long totalElapsedTime = 0;
        long bytesOnLastUpdate = 0;
        long lastUpdatedTime = 0;
        boolean firstProgressSent = false;
        for (long bytesRead; (bytesRead = source.read(sinkBuffer, bufferSize)) != -1; ) {
            sink.emit();
            totalBytesRead += bytesRead;
            int progress = (int) ((totalBytesRead * 100) / contentLength);
            if (progress > 0 && !firstProgressSent) {
                totalElapsedTime = System.currentTimeMillis() - startTime;
                lastUpdatedTime = System.currentTimeMillis();
                bytesOnLastUpdate = totalBytesRead;

                double timeInSecs = (totalElapsedTime / 1000.0);
                double speed = totalBytesRead / timeInSecs;
                String message = "Progress: " + progress + "%, Total time: "
                        + UnitConversionUtil.msToSeconds(totalElapsedTime) + "s, Current speed: " + UnitConversionUtil.convertBytesToOther(speed) + "/s";
                firstProgressSent = true;
                downloadCallback.callback(message);

            } else {
                if (firstProgressSent) {
                    totalElapsedTime = System.currentTimeMillis() - startTime;
                    if (progress == 100) {
                        downloadCallback.callback("Progress: " + progress
                                + "%, Total time: " + UnitConversionUtil.msToSeconds(totalElapsedTime) + "s");
                    } else {
                        long timeSinceLastUpdate = System.currentTimeMillis() - lastUpdatedTime;
                        if (timeSinceLastUpdate > UPDATE_THRESHOLD) {
                            long elapsedSinceLastUpdate = System.currentTimeMillis() - lastUpdatedTime;
                            long bytesSinceLastUpdate = totalBytesRead - bytesOnLastUpdate;
                            lastUpdatedTime = System.currentTimeMillis();
                            double timeInSecs = elapsedSinceLastUpdate / 1000.0;
                            double speed = bytesSinceLastUpdate / timeInSecs;
                            String message = "Progress: " + progress + "%, Total time: "
                                    + UnitConversionUtil.msToSeconds(totalElapsedTime) + "s, Current speed: " + UnitConversionUtil.convertBytesToOther(speed) + "/s";
                            bytesOnLastUpdate = totalBytesRead;
                            downloadCallback.callback(message);
                        }
                    }
                }
            }
//            Log.i(TAG, "Download progress : " + progress);
        }
        sink.flush();
        sink.close();
        source.close();
        downloadCallback.callback(String.valueOf("100"));
        Log.i(TAG, "Download completed. Apk saved at: " + destFile.getAbsolutePath());
        return true;
    }
}
