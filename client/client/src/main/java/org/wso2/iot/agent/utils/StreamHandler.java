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

import android.util.Log;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/**
 * This class handles the closure of all the stream types.
 */
public class StreamHandler {

	/**
	 * Close a ByteArrayOutputStream passed in.
	 * 
	 * @param stream ByteArrayOutputStream to be closed.
	 */
	public static void closeOutputStream(OutputStream stream, String tag) {
		if (stream != null) {
			try {
				stream.close();
			} catch (IOException e) {
				Log.e(tag, "Exception occurred when closing ByteArrayOutputStream." + e);
			}
		}
	}

	/**
	 * Close a InputStream passed in.
	 * 
	 * @param stream InputStream to be closed.
	 */
	public static void closeInputStream(InputStream stream, String tag) {
		if (stream != null) {
			try {
				stream.close();
			} catch (IOException e) {
				Log.e(tag, "Exception occured when closing InputStream", e);
			}
		}
	}

	/**
	 * Close a InputStream passed in.
	 * 
	 * @param stream InputStream to be closed.
	 */
	public static void closeBufferedReader(BufferedReader stream, String tag) {
		if (stream != null) {
			try {
				stream.close();
			} catch (IOException e) {
				Log.e(tag, "Exception occured when closing BufferedReader", e);
			}
		}
	}

}
