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
package org.wso2.iot.agent.beans;

import android.app.usage.UsageEvents;
import android.os.Build;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;

public class ScreenUsageStatus {
    public static int NO_STATE_DETAILS = -1;

    String packageName;
    long lastCycleTime;
    int lastCycleState; // UsageEvents.Event.MOVE_TO_FOREGROUND or UsageEvents.Event.MOVE_TO_BACKGROUND
    long lastForegroundEventTime;
    int usageThisCycle;

    long usageDaily;
    long usageHourly;
    long usageMonthly;
    long usageWeekly;
    long usageCustom;

    ArrayList<UsageEvents.Event> events;

    public ScreenUsageStatus(String packageName) {
        this.packageName = packageName;
        usageDaily = 0;
        usageThisCycle = 0;
        lastForegroundEventTime = 0;
        lastCycleState = NO_STATE_DETAILS;
    }

    public long getUsageDaily() {
        return usageDaily;
    }

    public void setUsageDaily(long usageDaily) {
        this.usageDaily = usageDaily;
    }

    public long getUsageHourly() {
        return usageHourly;
    }

    public void setUsageHourly(long usageHourly) {
        this.usageHourly = usageHourly;
    }

    public long getUsageMonthly() {
        return usageMonthly;
    }

    public void setUsageMonthly(long usageMonthly) {
        this.usageMonthly = usageMonthly;
    }

    public long getUsageWeekly() {
        return usageWeekly;
    }

    public void setUsageWeekly(long usageWeekly) {
        this.usageWeekly = usageWeekly;
    }

    public long getUsageCustom() {
        return usageCustom;
    }

    public void setUsageCustom(long usageCustom) {
        this.usageCustom = usageCustom;
    }

    public String getPackageName() {
        return packageName;
    }

    public void setPackageName(String packageName) {
        this.packageName = packageName;
    }

    public long getLastCycleTime() {
        return lastCycleTime;
    }

    public void setLastCycleTime(long lastCycleTime) {
        this.lastCycleTime = lastCycleTime;
    }

    public int getLastCycleState() {
        return lastCycleState;
    }

    public void setLastCycleState(int lastCycleState) {
        this.lastCycleState = lastCycleState;
    }

    public long getLastForegroundEventTime() {
        return lastForegroundEventTime;
    }

    public void setLastForegroundEventTime(long lastForegroundEventTime) {
        this.lastForegroundEventTime = lastForegroundEventTime;
    }

    public int getUsageThisCycle() {
        return usageThisCycle;
    }

    public void setUsageThisCycle(int usageThisCycle) {
        this.usageThisCycle = usageThisCycle;
    }

    public ArrayList<UsageEvents.Event> getEvents() {
        return events;
    }

    public void setEvents(ArrayList<UsageEvents.Event> events) {
        this.events = events;
    }

    public void addEvent(UsageEvents.Event event, long currentTime, ScreenUsagePolicyControl policyControl) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP_MR1) {
            if (lastCycleState != NO_STATE_DETAILS) {
                if (lastCycleState == UsageEvents.Event.MOVE_TO_FOREGROUND) {
                    if (event.getEventType() == UsageEvents.Event.MOVE_TO_BACKGROUND) {
                        // App was in foreground and in new event it has gone to background.
                        // This is a screen time usage
                        long usedTime = event.getTimeStamp() - lastForegroundEventTime;
                        usageThisCycle += usedTime;
                    }
                }
            }

            lastCycleState = event.getEventType();
            lastCycleTime = currentTime;
            if (UsageEvents.Event.MOVE_TO_FOREGROUND == event.getEventType()) {
                lastForegroundEventTime = event.getTimeStamp();
            }

            if (events == null) {
                events = new ArrayList<>();
            }
            events.add(event);
        }
    }

    // Had to override as GSON cannot pretty print Event object
    @Override
    public String toString() {
        SimpleDateFormat dateFormat = new SimpleDateFormat("dd-MM-yyyy HH:mm:ss");
        String lastCycleTimeFormatted  = dateFormat.format(new Date(lastCycleTime));
        String lastForegroundEventTimeFormatted  = dateFormat.format(new Date(lastForegroundEventTime));
        return "{" +
                "\"lastCycleState\":\"" + lastCycleState +
                "\", \"lastCycleTime\":\"" + lastCycleTimeFormatted +
                "\", \"lastForegroundEventTime\":\"" + lastForegroundEventTimeFormatted +
                "\", \"usageThisCycle\":\"" + usageThisCycle +
                "\", \"usageDaily\":\"" + usageDaily +
                "\", \"events\":" + eventsToString() +
                ", \"packageName\":\"" + packageName +"\"}";
    }

    private String eventsToString() {
        String x = "[";
        int y;
        for (int i = 0; i < events.size(); i++) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                String eventType = "Foreground";
                if (events.get(i).getEventType() == UsageEvents.Event.MOVE_TO_BACKGROUND) {
                    eventType = "Background";
                }
                if (i > 0) {
                    x += ",";
                }
                SimpleDateFormat dateFormat = new SimpleDateFormat("dd-MM-yyyy HH:mm:ss");
                String time  = dateFormat.format(new Date(events.get(i).getTimeStamp()));
                x += "{\"eventType\":\"" + eventType + "\", \"eventTime\": \"" +
                        time+ "\"}";
            }
        }
        x += "]";
        return x;
    }
}
