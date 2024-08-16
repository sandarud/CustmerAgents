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

package org.wso2.iot.agent.services.secure.folder;

import android.content.Context;
import android.content.res.AssetManager;
import android.util.Log;

import androidx.test.internal.runner.junit4.AndroidJUnit4ClassRunner;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Before;
import org.junit.FixMethodOrder;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.MethodSorters;
import org.wso2.iot.agent.beans.Operation;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.file.secure.folder.*;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;

@RunWith(AndroidJUnit4ClassRunner.class)
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
public class FolderManagerTest {
//    private final OperationManager operationManager;
    Context context;
    Operation operation;
    SecureFolderManager secureFolderManager;

    @Before
    public void setUp() throws KeyStoreManagerException, IOException {
        context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        secureFolderManager = new SecureFolderManager(context, Constants.SecureFolder.FOLDER_NAME);
        StorageHelper.deleteAppPrivateFolder(context, Constants.SecureFolder.FOLDER_NAME); // delete the cache folder first
    }

    @Test
    public void test1_createFolder() {
//        // Verify that the folder does not exist initially
//        File folder = StorageHelper.getAppPrivateFolder(context, Constants.SecureFolder.FOLDER_NAME);
//        assertEquals("Folder should not exist", null, folder);

        // Create the folder
        File appPrivateFolder = StorageHelper.createAppPrivateFolder(context, Constants.SecureFolder.FOLDER_NAME);
        assertNotEquals("Folder should exist", null, appPrivateFolder);

        // Verify that the folder was created
        File folder = StorageHelper.getAppPrivateFolder(context, Constants.SecureFolder.FOLDER_NAME);
        assertNotEquals("Folder should exist", null, folder);
    }


}
