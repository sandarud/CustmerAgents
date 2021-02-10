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

public class ScreenUsagePolicyControl {
    boolean isSameDay;
    boolean isSameHour;
    boolean isSameWeek;
    boolean isSameMonth;
    boolean isSameCustomPeriod;

    public boolean isSameDay() {
        return isSameDay;
    }

    public void setSameDay(boolean sameDay) {
        isSameDay = sameDay;
    }

    public boolean isSameHour() {
        return isSameHour;
    }

    public void setSameHour(boolean sameHour) {
        isSameHour = sameHour;
    }

    public boolean isSameWeek() {
        return isSameWeek;
    }

    public void setSameWeek(boolean sameWeek) {
        isSameWeek = sameWeek;
    }

    public boolean isSameMonth() {
        return isSameMonth;
    }

    public void setSameMonth(boolean sameMonth) {
        isSameMonth = sameMonth;
    }

    public boolean isSameCustomPeriod() {
        return isSameCustomPeriod;
    }

    public void setSameCustomPeriod(boolean sameCustomPeriod) {
        isSameCustomPeriod = sameCustomPeriod;
    }

}
