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