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

package org.wso2.iot.agent.services.screenshare;

import android.app.Service;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.res.AssetFileDescriptor;
import android.content.res.AssetManager;
import android.content.res.Configuration;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.media.projection.IMediaProjection;
import android.media.projection.IMediaProjectionManager;
import android.media.projection.MediaProjection;
import android.media.projection.MediaProjectionManager;
import android.os.Build;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.RemoteException;
import android.os.ServiceManager;
import android.os.SystemClock;
import android.provider.Settings;
import android.util.Log;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;

import androidx.annotation.RequiresApi;

import org.apache.commons.lang3.RandomStringUtils;
import org.wso2.iot.agent.transport.websocket.WebSocketSessionHandler;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;

import java.io.FileInputStream;
import java.io.IOException;
import java.util.Timer;
import java.util.TimerTask;

import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

/**
 * Class for service which used to share the android screen
 */

@RequiresApi(api = Build.VERSION_CODES.LOLLIPOP)
public class ScreenSharingService extends Service {

    private static final String TAG = ScreenSharingService.class.getSimpleName();

    public static final String EXTRA_RESULT_CODE = "resultCode";
    public static final String EXTRA_RESULT_INTENT = "resultIntent";
    private static final int VIRTUAL_DISPLAY_FLAGS = DisplayManager.VIRTUAL_DISPLAY_FLAG_OWN_CONTENT_ONLY |
            DisplayManager.VIRTUAL_DISPLAY_FLAG_PUBLIC;
    private MediaProjection projection = null;
    private VirtualDisplay vDisplay;
    private final HandlerThread handlerThread = new HandlerThread(getClass().getSimpleName(),
            android.os.Process.THREAD_PRIORITY_BACKGROUND);
    private Handler handler;
    private MediaProjectionManager mediaProjectionManager;
    private WindowManager windowManager;
    private ScreenImageReader screenImageReader;
    private int maxWidth = 0;
    private int maxHeight = 0;
    public static boolean isScreenShared = false;
    private int screenAllowance = Constants.SCREEN_SHARING_RATE_IMAGES;
    private static long screenLastCheck = SystemClock.uptimeMillis();
    private static long sizeLastCheck = SystemClock.uptimeMillis();
    private byte[] lastImage = new byte[0];
    private Timer timer = null;
    private AssetManager assetManager;

    @Override
    public void onCreate() {
        super.onCreate();
        assetManager = getAssets();
        mediaProjectionManager = (MediaProjectionManager) getSystemService(MEDIA_PROJECTION_SERVICE);
        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
        handlerThread.start();
        handler = new Handler(handlerThread.getLooper());
        if (Constants.SAMPLE_FILE_UPLOAD_EP != null) {
            timer = new Timer();
            timer.schedule(uploadSpeedCheck, 0, 20000);
        }
    }

    @Override
    public int onStartCommand(Intent i, int flags, int startId) {
        if (Constants.SYSTEM_APP_ENABLED || !Constants.REQUIRE_CONSENT_FOR_SCREEN_SHARE) {
            IBinder b = ServiceManager.getService(MEDIA_PROJECTION_SERVICE);
            IMediaProjectionManager mService = IMediaProjectionManager.Stub.asInterface(b);
            PackageManager packageManager = getBaseContext().getPackageManager();
            try {
                ApplicationInfo aInfo = packageManager.getApplicationInfo(getBaseContext().getBasePackageName(), 0);
                IMediaProjection iMediaProjection = mService.createProjection(aInfo.uid,
                        getBaseContext().getBasePackageName(), MediaProjectionManager.TYPE_SCREEN_CAPTURE, true);
                //noinspection deprecation as there is no any alternative way to do this.
                Intent intent = new Intent().putExtra(MediaProjectionManager.EXTRA_MEDIA_PROJECTION,
                        iMediaProjection.asBinder());
                projection = mediaProjectionManager.getMediaProjection(i.getIntExtra(EXTRA_RESULT_CODE, -1), intent);
            } catch (RemoteException | PackageManager.NameNotFoundException e) {
                Log.e(TAG, "Error occurred while starting screen capture " + e.getMessage(), e);
                return START_NOT_STICKY;
            }
        } else {
            projection = mediaProjectionManager.getMediaProjection(i.getIntExtra(EXTRA_RESULT_CODE, -1),
                    i.getParcelableExtra(EXTRA_RESULT_INTENT));
        }
        this.maxWidth = i.getIntExtra(Constants.MAX_WIDTH, Constants.DEFAULT_SCREEN_CAPTURE_IMAGE_WIDTH);
        this.maxHeight = i.getIntExtra(Constants.MAX_HEIGHT, Constants.DEFAULT_SCREEN_CAPTURE_IMAGE_HEIGHT);
        screenImageReader = new ScreenImageReader(this, maxWidth, maxHeight);

        MediaProjection.Callback cb = new MediaProjection.Callback() {
            @Override
            public void onStop() {
                vDisplay.release();
            }
        };

        vDisplay = projection.createVirtualDisplay(Constants.TAG,
                screenImageReader.getWidth(), screenImageReader.getHeight(),
                getResources().getDisplayMetrics().densityDpi,
                VIRTUAL_DISPLAY_FLAGS, screenImageReader.getSurface(), null, handler);
        projection.registerCallback(cb, handler);
        isScreenShared = true;
        return START_NOT_STICKY;
    }

    @Override
    public void onDestroy() {
        isScreenShared = false;
        if (Constants.SAMPLE_FILE_UPLOAD_EP != null) {
            timer.cancel();
        }
        if (projection != null) {
            projection.stop();
        }
        if (Preference.getBoolean(this, Constants.REMOTE_KEYBOARD_ENABLE)) {
            String defaultKeyboard = Settings.Secure.getString(this.getContentResolver(),
                                                               Settings.Secure.DEFAULT_INPUT_METHOD);
            String packageLocal = this.getPackageName();
            String[] currentKeyboardPackageName = defaultKeyboard.split("/");
            if (currentKeyboardPackageName[0].equals(packageLocal)) {
                InputMethodManager imeManager = (InputMethodManager)
                        this.getApplicationContext().getSystemService(INPUT_METHOD_SERVICE);
                imeManager.showInputMethodPicker();
            }
        }
        super.onDestroy();
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);

        ScreenImageReader newIt = new ScreenImageReader(this, maxWidth, maxHeight);

        if (newIt.getWidth() != screenImageReader.getWidth() ||
                newIt.getHeight() != screenImageReader.getHeight()) {
            ScreenImageReader oldIt = screenImageReader;
            screenImageReader = newIt;
            vDisplay.resize(screenImageReader.getWidth(), screenImageReader.getHeight(),
                    getResources().getDisplayMetrics().densityDpi);
            vDisplay.setSurface(screenImageReader.getSurface());
            oldIt.close();
        }
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    WindowManager getWindowManager() {
        return windowManager;
    }

    Handler getHandler() {
        return handler;
    }

    void updateImage(byte[] image, int sizeDiff) {
        long currentTime = SystemClock.uptimeMillis();
        double screenSharingRate = (double) Constants.SCREEN_SHARING_RATE_IMAGES / Constants.SCREEN_SHARING_RATE_MILLISECONDS;
        screenAllowance += (currentTime - screenLastCheck) * screenSharingRate;
        if (screenAllowance > Constants.SCREEN_SHARING_RATE_IMAGES) {
            screenAllowance = Constants.SCREEN_SHARING_RATE_IMAGES;
        }
        if (screenAllowance >= 1 && lastImage.length != image.length) {
            screenLastCheck = currentTime;
            lastImage = image;
            WebSocketSessionHandler.getInstance(getBaseContext()).sendMessage(image);
            if (sizeDiff > 1 && (currentTime - sizeLastCheck) > Constants.SCREEN_SHARING_RATE_MILLISECONDS) {
                sizeLastCheck = currentTime;
                screenAllowance -= sizeDiff;
                if (screenAllowance < 0) {
                    screenAllowance = 0;
                }
            } else {
                screenAllowance -= 1;
            }
        } else {
            if (Constants.DEBUG_MODE_ENABLED) {
                Log.d(TAG, "Screens shared per second exceeded.");
            }
        }
    }
    final TimerTask uploadSpeedCheck = new TimerTask() {
        @Override
        public void run() {
            handler.post(() -> {
                long spendTime = fileUploadTime();
                Preference.putLong(ScreenSharingService.this, Constants.SAMPLE_UPLOAD_SPEND_TIME, spendTime);
            });
        }
    };

    long fileUploadTime() {
        try {
            long startTime;
            String randomName = RandomStringUtils.random(5, true, true);
            String serverUrl = Constants.SAMPLE_FILE_UPLOAD_EP;
            AssetFileDescriptor fileDescriptor = assetManager.openFd("uploadTest.jpg");
            FileInputStream fileInputStream = fileDescriptor.createInputStream();
            OkHttpClient client = new OkHttpClient();

            RequestBody requestBody = new MultipartBody.Builder()
                    .setType(MultipartBody.FORM)
                    .addFormDataPart("files", randomName + ".jpg",
                            RequestBody.create(MediaType.parse("application/octet-stream"), fileInputStream.toString()))
                    .build();

            Request request = new Request.Builder()
                    .url(serverUrl)
                    .post(requestBody)
                    .build();

            startTime = System.currentTimeMillis();
            try (Response response = client.newCall(request).execute()) {
                if (!response.isSuccessful()) {
                    Log.e(TAG, "Unexpected response code: " + response);
                }
                long endTime = System.currentTimeMillis();
                long spendTime = endTime - startTime;
                return spendTime;
            }
        } catch (IOException e) {
            Log.e(TAG, "Error Sample file upload" + e);
            return 0;
        }
    }
}

