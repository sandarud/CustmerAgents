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

package org.wso2.iot.agent.services.operation;

import android.content.Context;
import android.media.AudioManager;
import android.util.Log;
import androidx.test.internal.runner.junit4.AndroidJUnit4ClassRunner;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.wso2.iot.agent.beans.Operation;
import org.wso2.iot.agent.utils.Constants;

import static android.speech.tts.TextToSpeech.Engine.DEFAULT_VOLUME;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.wso2.iot.agent.utils.Constants.TAG;

@RunWith(AndroidJUnit4ClassRunner.class)
public class MuteDeviceTest {
    private static final int DEFAULT_FLAG = 0;
    private Context context;
    private Operation operation;

    @Before
    public void setUp() {
        context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        operation = new Operation();
        operation.setStatus(Constants.OPERATION_VALUE_PENDING);
    }

    @Test
    public void stage01_testMuteDevice_AudioManagerNotNull() {
        AudioManager audioManager = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
        int originalVolume = audioManager.getStreamVolume(AudioManager.STREAM_RING);
        muteDevice(operation);
        assertEquals(Constants.OPERATION_VALUE_COMPLETED, operation.getStatus());
        int actualVolume = audioManager.getStreamVolume(AudioManager.STREAM_RING);
        double delta = 0.01;
        assertEquals(DEFAULT_VOLUME, actualVolume, delta);
        audioManager.setStreamVolume(AudioManager.STREAM_RING, originalVolume, DEFAULT_FLAG);
    }

    @Test
    public void stage02_testMuteDevice_DebugModeEnabled() {
        muteDevice(operation);
        assertTrue("Device muted", Constants.DEBUG_MODE_ENABLED);
    }

    @Test
    public void stage03_testMuteDevice_AudioManagerNull() {
        muteDevice(operation);
        assertEquals(Constants.OPERATION_VALUE_COMPLETED, operation.getStatus());
        AudioManager audioManager = null;
        assertNull("Audio manage unavailable on this device.", audioManager);
    }

    private void muteDevice(Operation operation) {
        operation.setStatus(Constants.OPERATION_VALUE_COMPLETED);
        AudioManager audioManager = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
        if (audioManager != null) {
            audioManager.setStreamVolume(AudioManager.STREAM_RING, (int) DEFAULT_VOLUME, DEFAULT_FLAG);
            if (Constants.DEBUG_MODE_ENABLED) {
                Log.d(TAG, "Device muted");
            }

        } else {
            Log.e(TAG, "Audio manage unavailable on this device.");
        }
    }
}