/*
 * Copyright (c) 2019, Entgra (pvt) Ltd. (http://entgra.io) All Rights Reserved.
 *
 * Entgra (pvt) Ltd. licenses this file to you under the Apache License,
 * Version 2.0 (the "License"); you may not use this file except
 * in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied.  See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */

package org.wso2.iot.agent.activities;

import android.app.Activity;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.util.Log;
import android.widget.VideoView;

import com.google.gson.Gson;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.wso2.iot.agent.R;
import org.wso2.iot.agent.beans.Operation;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;

import java.io.UnsupportedEncodingException;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedList;
import java.util.List;
import java.util.Queue;
import java.util.Timer;
import java.util.TimerTask;

/**
 * This activity play video from remote url or from youtube link
 */
public class VideoActivity extends Activity {

    private static final String TAG = VideoActivity.class.getSimpleName();

    private final Queue<String> playlist = new LinkedList<>();
    private final List<String> urlList = new ArrayList<>();
    private boolean isLooped = false;
    private boolean lockTaskMode = false; //TODO: Implement lock task mode
    private boolean shuffle = false;

    private VideoView videoView;
    private final Handler handler = new Handler();
    private Timer timer = null;

    // this will run when timer elapses
    private final TimerTask videoStopTimerTask = new TimerTask() {
        @Override
        public void run() {
            // post a runnable to the handler
            handler.post(new Runnable() {
                @Override
                public void run() {
                    timer = null;
                    if (videoView != null && videoView.isPlaying()) {
                        videoView.stopPlayback();
                        stopPlayback("Video playback completed", Constants.OPERATION_VALUE_COMPLETED);
                    }
                }
            });
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_video);
        videoView = findViewById(R.id.videoView);

        JSONObject payload;
        try {
            payload = new JSONObject(getIntent().getStringExtra(Constants.VIDEO_PLAYBACK_PAYLOAD));
            JSONArray urls = payload.getJSONArray("urls");
            shuffle = payload.getBoolean("shuffle");
            isLooped = payload.getBoolean("loop");
            lockTaskMode = payload.getBoolean("lockTaskMode");
            int duration = payload.getInt("duration");
            for (int i = 0; i < urls.length(); i++) {
                urlList.add(urls.getString(i));
            }
            if (shuffle) {
                Collections.shuffle(urlList);
            }
            for (String url : urlList) {
                playlist.offer(url);
            }
            if (duration > 0) {
                timer = new Timer();
                timer.schedule(videoStopTimerTask, duration * 1000);
            }
        } catch (JSONException e) {
            stopPlayback("Video playback failed due to " + e.getMessage(), Constants.OPERATION_VALUE_ERROR);
        }
        playVideo(playlist.poll());
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (timer != null) {
            timer.cancel();
        }
    }

    private void playVideo(final String url) {
        try {
            videoView.setVideoURI(Uri.parse(URLDecoder.decode(url, StandardCharsets.UTF_8.name())));
        } catch (UnsupportedEncodingException e) {
            Log.e(TAG, "Unable to play media url: " + url, e);
            stopPlayback("Video playback failed due to " + e.getMessage(), Constants.OPERATION_VALUE_ERROR);
        }

        videoView.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
            public void onCompletion(MediaPlayer mp) {
                prepareNextVideo();
            }
        });
        videoView.setOnErrorListener(new MediaPlayer.OnErrorListener() {
            @Override
            public boolean onError(MediaPlayer mp, int what, int extra) {
                String message = "Video playback failed. Url: " + url;
                Log.e(TAG, message);
                stopPlayback(message, Constants.OPERATION_VALUE_ERROR);
                return true;
            }
        });
        videoView.start();
    }

    private void prepareNextVideo() {
        if (isLooped || !playlist.isEmpty()) {
            if (playlist.isEmpty()) {
                if (shuffle) {
                    Collections.shuffle(urlList);
                }
                for (String url : urlList) {
                    playlist.offer(url);
                }
            }
            playVideo(playlist.poll());
        } else {
            stopPlayback("Video playback completed", Constants.OPERATION_VALUE_COMPLETED);
        }
    }

    private void stopPlayback(String message, String status) {
        Gson gson = new Gson();
        Operation videoPlayOperation = gson.fromJson(Preference.getString(VideoActivity.this,
                Constants.PreferenceFlag.VIDEO_PLAY_OPERATION), Operation.class);
        videoPlayOperation.setOperationResponse(message);
        videoPlayOperation.setStatus(status);
        Preference.putString(VideoActivity.this, Constants.PreferenceFlag.VIDEO_PLAY_OPERATION,
                gson.toJson(videoPlayOperation));
        finish();
    }

}
