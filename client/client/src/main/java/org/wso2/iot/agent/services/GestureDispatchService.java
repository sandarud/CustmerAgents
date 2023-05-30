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

package org.wso2.iot.agent.services;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.content.Context;
import android.graphics.Path;
import android.os.Build;
import android.util.Log;
import android.view.accessibility.AccessibilityEvent;

import androidx.annotation.RequiresApi;

import org.wso2.iot.agent.utils.Constants;

@RequiresApi(api = Build.VERSION_CODES.N)
public class GestureDispatchService extends AccessibilityService {

    private static final String TAG = GestureDispatchService.class.getName();

    private static AccessibilityService instance;
    Context context;

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        if (Constants.DEBUG_MODE_ENABLED) {
            Log.d(TAG, "Entgra IOT remote touch accessibility service has connected");
        }
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
    }

    @Override
    public void onInterrupt() {
        if (Constants.DEBUG_MODE_ENABLED) {
            Log.d(TAG, "Entgra IOT remote touch accessibility service has interrupted");
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        if (Constants.DEBUG_MODE_ENABLED) {
            Log.d(TAG, "Entgra IOT remote touch accessibility service has created");
        }
        instance = this;
    }

    public static void dismissNotificationShade() {
        try {
            if (Build.VERSION.SDK_INT >= 31 && instance != null) {
                instance.performGlobalAction(GLOBAL_ACTION_DISMISS_NOTIFICATION_SHADE);
            }
        } catch (Exception e) {
            Log.e(TAG, "Error white trying to close system dialogs : " + e.getMessage() );
        }
    }

    /**
     * Initiate swipe gesture using dispatchGesture
     * @param xStart x coordinate of starting point
     * @param yStart y coordinate of starting point
     * @param xEnd x coordinate of ending point
     * @param yEnd y coordinate of ending point
     * @param duration duration of swipe
     */
    public static void swipe(float xStart, float yStart, float xEnd, float yEnd, int duration) {
        instance.dispatchGesture(
                doSwipe(xStart, yStart, xEnd, yEnd, duration),
                null,
                null
        );
    }

    /**
     * This method creates a GestureDescription with coordinates and duration
     * @param xStart x coordinate of starting point
     * @param yStart y coordinate of starting point
     * @param xEnd x coordinate of ending point
     * @param yEnd y coordinate of ending point
     * @param duration duration of swipe
     * @return {@link GestureDescription}
     */
    private static GestureDescription doSwipe(
            float xStart,
            float yStart,
            float xEnd,
            float yEnd,
            int duration) {
        Path swipePath = new Path();
        swipePath.moveTo(xStart, yStart);
        swipePath.lineTo(xEnd, yEnd);
        GestureDescription.Builder gestureBuilder = new GestureDescription.Builder();
        gestureBuilder.addStroke(new GestureDescription
                .StrokeDescription(swipePath, 0, duration));
        return gestureBuilder.build();
    }
}