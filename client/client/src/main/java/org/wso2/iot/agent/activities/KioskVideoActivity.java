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
package org.wso2.iot.agent.activities;

import android.content.Context;
import android.content.Intent;
import android.graphics.BitmapFactory;
import android.os.Bundle;
import android.util.Log;
import android.view.WindowManager;
import android.widget.ImageView;
import android.widget.VideoView;

import androidx.appcompat.app.AppCompatActivity;

import org.apache.commons.io.FilenameUtils;
import org.wso2.iot.agent.R;
import org.wso2.iot.agent.utils.Constants;

import java.io.File;

public class KioskVideoActivity extends AppCompatActivity {
    private final String TAG = KioskVideoActivity.class.getSimpleName();
    private Context context;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_kiosk_video);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        context = this.getApplicationContext();
        checkMedia();
    }

    /***
     * Close activity on user interaction
     */
    public void onUserInteraction() {
        super.onUserInteraction();
        finish();
        String ks_app_package = (String) getIntent().getSerializableExtra(Constants.KIOSK.KIOSK_APP_PACKAGE_NAME);
        Intent AppLaunchIntent = getApplicationContext().getPackageManager()
                .getLaunchIntentForPackage(ks_app_package);
        if (ks_app_package != null) {
            if (AppLaunchIntent != null) {
                AppLaunchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                getApplicationContext().startActivity(AppLaunchIntent);
            } else {
                Log.e(TAG,"App launch intent is null");
            }
        }
    }

    /***
     * Check the media file directory and call the relevant method to run the media file
     */
    private void checkMedia() {
        File directory = new File(context.getFilesDir().getAbsolutePath() +
                File.separator + Constants.KIOSK_MEDIA_DOWNLOAD_DIRECTORY + File.separator);
        for (File file : directory.listFiles()) {
            if (file.isFile()) {
                switch (FilenameUtils.getExtension(file.getName())) {
                    case "jpg":
                        playImage(file.getName());
                        break;
                    case "jpeg":
                        playImage(file.getName());
                        break;
                    case "png":
                        playImage(file.getName());
                        break;
                    case "mp4":
                        playVideo(file.getName());
                        break;
                    case "3gp":
                        playVideo(file.getName());
                        break;
                    case "wmv":
                        playVideo(file.getName());
                        break;
                    case "mkv":
                        playVideo(file.getName());
                        break;
                    default:
                        Log.i(TAG, "Media Format not supported");
                }
            }
        }

    }


    /***
     * Play video when the device is in idle
     * @param name video name
     */
    private void playVideo(String name) {
        final VideoView videoView = findViewById(R.id.playvideo);
        videoView.setVideoPath(context.getFilesDir().getAbsolutePath() +
                File.separator + Constants.KIOSK_MEDIA_DOWNLOAD_DIRECTORY + File.separator + name);
        videoView.start();
        videoView.setOnCompletionListener(mp -> videoView.start());
    }

    /***
     * Play image when the device is in idle
     * @param name image name
     */
    private void playImage(String name) {
        ImageView imageView = findViewById(R.id.viewImage);
        imageView.setImageBitmap(BitmapFactory.decodeFile(context.getFilesDir().
                getAbsolutePath() + File.separator + Constants.KIOSK_MEDIA_DOWNLOAD_DIRECTORY + File.separator + name));
    }
}

