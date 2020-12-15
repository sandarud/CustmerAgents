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
package org.wso2.iot.agent.utils;

 import android.os.Build;

 import androidx.annotation.RequiresApi;

 import org.threeten.bp.Instant;
 import org.threeten.bp.ZoneId;
 import org.threeten.bp.ZonedDateTime;
 import org.threeten.bp.temporal.WeekFields;

 import java.time.LocalDate;
 import java.util.Calendar;
 import java.util.Date;

 public class DateUtils {

     public static boolean isTimestampsWithinSameHour(long start, long end) {
         Instant timestampStart = Instant.ofEpochMilli(start);
         ZonedDateTime startTime = timestampStart.atZone(ZoneId.systemDefault());
         Instant timestampEnd = Instant.ofEpochMilli(end);
         ZonedDateTime endTime = timestampEnd.atZone(ZoneId.systemDefault());
         if (startTime.getYear() == endTime.getYear()
                 && startTime.getMonth() == endTime.getMonth()
                 && startTime.getDayOfMonth() == endTime.getDayOfMonth()
                 && startTime.getHour() == endTime.getHour()) {
             return true;
         }
         return false;
     }

     public static boolean isTimestampsWithinSameDay(long start, long end) {
         Instant timestampStart = Instant.ofEpochMilli(start);
         ZonedDateTime startTime = timestampStart.atZone(ZoneId.systemDefault());
         Instant timestampEnd = Instant.ofEpochMilli(end);
         ZonedDateTime endTime = timestampEnd.atZone(ZoneId.systemDefault());
         if (startTime.getYear() == endTime.getYear()
                 && startTime.getMonth() == endTime.getMonth()
                 && startTime.getDayOfMonth() == endTime.getDayOfMonth()) {
             return true;
         }
         return false;
     }

     public static boolean isTimestampsWithinSameWeek(long start, long end) {
         Instant timestampStart = Instant.ofEpochMilli(start);
         ZonedDateTime startTime = timestampStart.atZone(ZoneId.systemDefault());
         Instant timestampEnd = Instant.ofEpochMilli(end);
         ZonedDateTime endTime = timestampEnd.atZone(ZoneId.systemDefault());
         if (startTime.getYear() == endTime.getYear()
                 && startTime.getMonth() == endTime.getMonth()) {
             int startWeek = startTime.get(WeekFields.ISO.weekOfYear()); // ISO to avoid start of
             int endWeek = endTime.get(WeekFields.ISO.weekOfYear()); // week as sunday in some countries
             if (startWeek == endWeek) {
                 return true;
             }
         }
         return false;
     }

     public static boolean isTimestampsWithinSameMonth(long start, long end) {
         Instant timestampStart = Instant.ofEpochMilli(start);
         ZonedDateTime startTime = timestampStart.atZone(ZoneId.systemDefault());
         Instant timestampEnd = Instant.ofEpochMilli(end);
         ZonedDateTime endTime = timestampEnd.atZone(ZoneId.systemDefault());
         if (startTime.getYear() == endTime.getYear()
                 && startTime.getMonth() == endTime.getMonth()) {
             return true;
         }
         return false;
     }

     public static boolean isTimestampsWithinLastBillingCycle(
             long lastTimestamp, long newTimestamp, int billingStartDay) {
         Instant timestampStart = Instant.ofEpochMilli(lastTimestamp);
         ZonedDateTime lastTimestampZoned = timestampStart.atZone(ZoneId.systemDefault());

         ZonedDateTime billingStart;
         ZonedDateTime billingEnd;
         if (lastTimestampZoned.getDayOfMonth() < billingStartDay) {
             ZonedDateTime billingDate = lastTimestampZoned.withDayOfMonth(billingStartDay);
             billingEnd = billingDate.minusDays(1);
             billingStart = billingDate.minusMonths(1);
         } else {
             billingStart = lastTimestampZoned.withDayOfMonth(billingStartDay);
             billingEnd = billingStart.minusDays(1).plusMonths(1);
         }

         billingStart = billingStart.withHour(0).withMinute(0).withSecond(0);
         billingEnd = billingEnd.withHour(23).withMinute(59).withSecond(59);

         Instant newTimestampStart = Instant.ofEpochMilli(newTimestamp);
         ZonedDateTime newTimestampZoned = newTimestampStart.atZone(ZoneId.systemDefault());

         if (newTimestampZoned.isAfter(billingStart) && newTimestampZoned.isBefore(billingEnd)) {
             return true;
         }
         return false;
     }

    public static long getLastHourMinute(int minutes, int seconds) {
        Calendar calendar = Calendar.getInstance();
        calendar.setTimeInMillis(new Date().getTime());
        calendar.add(Calendar.HOUR, -1);
        calendar.set(Calendar.MINUTE, minutes);
        calendar.set(Calendar.SECOND, seconds);
        calendar.set(Calendar.MILLISECOND, 0);
        return calendar.getTime().getTime();
    }


     public static long getMinuteOfADay(int daysToChange, int hour, int minutes, int seconds) {
         Calendar calendar = Calendar.getInstance();
         calendar.setTimeInMillis(new Date().getTime());
         calendar.add(Calendar.DATE, daysToChange);
         calendar.set(Calendar.HOUR_OF_DAY, hour);
         calendar.set(Calendar.MINUTE, minutes);
         calendar.set(Calendar.SECOND, seconds);
         calendar.set(Calendar.MILLISECOND, 0);
         return calendar.getTime().getTime();
     }

     @RequiresApi(api = Build.VERSION_CODES.O)
     public static LocalDate clone(LocalDate date) {
        return date.plusDays(1).minusDays(1);
     }
}
