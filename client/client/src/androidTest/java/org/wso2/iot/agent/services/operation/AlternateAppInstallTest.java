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
package org.wso2.iot.agent.services.operation;

import android.content.Context;

import androidx.test.internal.runner.junit4.AndroidJUnit4ClassRunner;
import androidx.test.platform.app.InstrumentationRegistry;

import com.google.gson.JsonObject;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import static com.google.common.truth.Truth.assertThat;

import org.wso2.iot.agent.beans.AlternateAppInstall;
import org.wso2.iot.agent.beans.Operation;
import org.wso2.iot.agent.services.operation.util.AlternateAppInstaller;
import org.wso2.iot.agent.utils.Constants;

@RunWith(AndroidJUnit4ClassRunner.class)
public class AlternateAppInstallTest {
    Context context;
    AlternateAppInstall alternateAppInstall1 = new AlternateAppInstall();
    AlternateAppInstall alternateAppInstall2 = new AlternateAppInstall();

    @Before
    public void setUp() {
        context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        alternateAppInstall1.setId(1);
        alternateAppInstall1.setPackageName("com.google.android.gm");
        alternateAppInstall1.setUrl("https://play.google.com/store/apps/details?id=com.google.android.gm&hl=en&gl=US");

        alternateAppInstall2.setId(2);
        alternateAppInstall2.setPackageName("com.whatsapp");
        alternateAppInstall2.setUrl("https://play.google.com/store/apps/details?id=com.google.android.gm&hl=en&gl=US");
    }

    private Operation getTestOperation() {
        Operation operation1 = new Operation();
        operation1.setId(1);
        JsonObject jsonObject1 = new JsonObject();
        JsonObject jsonObjectProperties = new JsonObject();
        jsonObject1.add("properties", jsonObjectProperties);
        jsonObject1.addProperty(Constants.EXTRA_TYPE, Constants.INTENT_EXTRA_ENTERPRISE);
        jsonObject1.addProperty(Constants.EXTRA_URL, "https://play.google.com/store/apps/details?id=com.google.android.gm&hl=en&gl=US");
        jsonObject1.addProperty(Constants.APP_IDENTIFIER, "com.google.android.gm");
        operation1.setPayLoad(jsonObject1.toString());
        return operation1;
    }

    @Test
    public void stage01_putAlternateAppInstall() {
        AlternateAppInstaller.putAlternateAppInstall(alternateAppInstall1, context);
        AlternateAppInstaller.putAlternateAppInstall(alternateAppInstall2, context);
        assertThat(AlternateAppInstaller
                .isPackageAlreadyInQueue(context, "com.google.android.gm")).isTrue();
        assertThat(AlternateAppInstaller
                .isPackageAlreadyInQueue(context, "com.whatsapp")).isTrue();

    }

    @Test
    public void stage02_putExistingAppInstall() {
        assertThat(AlternateAppInstaller.putAlternateAppInstall(alternateAppInstall1, context)).isFalse();
    }

    @Test
    public void stage03_getAppById() {
        assertThat(AlternateAppInstaller.isIdAlreadyInQueue(context, "2")).isTrue();
    }

    @Test
    public void stage04_getNonExistentAppById() {
        assertThat(AlternateAppInstaller.isIdAlreadyInQueue(context, "200")).isFalse();
    }

    @Test
    public void stage05_getNonExistentPackage() {
        assertThat(AlternateAppInstaller.isPackageAlreadyInQueue(context, "abc")).isFalse();
    }

    @Test
    public void stage06_getValidPackage() {
        assertThat(AlternateAppInstaller.isPackageAlreadyInQueue(context, "com.google.android.gm")).isTrue();
    }

    @Test
    public void stage07_getValidAppInstallPayload() {
        AlternateAppInstall appInstallPayload = AlternateAppInstaller.getAppInstallPayload(getTestOperation());
        assertThat(appInstallPayload.getOperationErrorText()).isNull();
        assertThat(appInstallPayload.getPackageName()).isEqualTo("com.google.android.gm");
        assertThat(appInstallPayload.getUrl()).isEqualTo("https://play.google.com/store/apps/details?id=com.google.android.gm&hl=en&gl=US");
        assertThat(appInstallPayload.getId()).isEqualTo(1);
    }

    @Test
    public void stage09_updateProgress() {
        AlternateAppInstall appInstallPayload = AlternateAppInstaller.getByID(context, "1");
        assertThat(appInstallPayload).isNotNull();

        appInstallPayload.setProgress("10% downloaded");
        AlternateAppInstaller.updateProgress(context, appInstallPayload);

        AlternateAppInstall byID = AlternateAppInstaller.getByID(context, "1");
        assertThat(byID).isNotNull();
        assertThat(byID.getProgress()).isEqualTo("10% downloaded");
    }

    @Test
    public void stage10_remove() {
        AlternateAppInstall appInstallPayload = AlternateAppInstaller.getByID(context, "1");
        assertThat(appInstallPayload).isNotNull();

        boolean result = AlternateAppInstaller.removeByID(context, "1");
        assertThat(result).isTrue();

        result = AlternateAppInstaller.removeByID(context, "100");
        assertThat(result).isFalse();

        appInstallPayload = AlternateAppInstaller.getByID(context, "1");
        assertThat(appInstallPayload).isNull();
    }
}
