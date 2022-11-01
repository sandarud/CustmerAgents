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

import org.wso2.iot.agent.beans.AlternateAppInstall;

import java.io.File;
import java.lang.ref.WeakReference;

public class FileDownloader extends AsyncTask<String, String, String> {
    private static final String TAG = FileDownloader.class.getSimpleName();
    private WeakReference<Context> contextRef;
    private AlternateAppInstall appInstall;
    private DownloadTaskCallback downloadCallback;

    public FileDownloader(Context context, AlternateAppInstall appInstall,
                          DownloadTaskCallback downloadCallback) {
        this.contextRef = new WeakReference<>(context);
        this.appInstall = appInstall;
        this.downloadCallback = downloadCallback;
    }

    @Override
    protected String doInBackground(String... params) {
        String url = appInstall.getUrl();
        File file = new File(contextRef.get().getCacheDir(), appInstall.getPackageName() + ".apk");
        if (file.exists() && file.length() > 0) {
            file.delete();
        }

//        try {
//            CommonUtils.download(url, file, progress -> {
//                Log.i(TAG, "Download Status: " + progress);
//                AlternateAppInstaller.updateProgress(contextRef
//                        .get(), appInstall.getId(), progress, Constants.AppState.DOWNLOADING);
//            });
//        } catch (IOException e) {
//            AlternateAppInstaller.updateProgress(contextRef.get(), appInstall.getId(), "Error: "
//                    + e.getMessage(), Constants.AppState.DOWNLOAD_FAILED);
//            Log.e(TAG, e.getMessage());
//        }
        return url;
    }

    @Override
    protected void onPostExecute(String s) {
//        AlternateAppInstaller.updateProgress(contextRef.get(), appInstall.getId(), Constants
//                .FULL_COMPLETE_PERCENTAGE, Constants.AppState.DOWNLOAD_COMPLETED);
//
//        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
//            File file = new File(contextRef.get().getCacheDir(), appInstall.getPackageName() + ".apk");
//            AlternateAppInstaller.triggerAlternateAppInstall(appInstall.getId(), file, appInstall.getPackageName(), contextRef.get());
//        }
        super.onPostExecute(s);
    }
}
