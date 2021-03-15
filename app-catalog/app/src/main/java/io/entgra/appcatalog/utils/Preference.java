/*
 * Copyright (C) 2021. Entgra (Pvt) Ltd, https://entgra.io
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

package io.entgra.appcatalog.utils;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

public class Preference {
    private static final int DEFAULT_INDEX = 0;

    /**
     * Put string data to shared preferences in private mode.
     * @param context - The context of activity which is requesting to put data.
     * @param key     - Used to identify the value.
     * @param value   - The actual value to be saved.
     */
    public static void putString(Context context, String key, String value) {
        SharedPreferences mainPref =
                context.getSharedPreferences(Constants.AGENT_PACKAGE, Context.MODE_PRIVATE);
        SharedPreferences.Editor editor = mainPref.edit();
        editor.putString(key, value);
        editor.apply();
    }

    /**
     * Retrieve string data from shared preferences in private mode.
     * @param context - The context of activity which is requesting to put data.
     * @param key     - Used to identify the value to to be retrieved.
     */
    public static String getString(Context context, String key) {
        SharedPreferences mainPref =
                context.getSharedPreferences(Constants.AGENT_PACKAGE, Context.MODE_PRIVATE);
        return mainPref.getString(key, null);
    }

    /**
     * Put integer data to shared preferences in private mode.
     * @param context - The context of activity which is requesting to put data.
     * @param key     - Used to identify the value.
     * @param value   - The actual value to be saved.
     */
    public static void putInt(Context context, String key, int value) {
        SharedPreferences mainPref =
                context.getSharedPreferences(Constants.AGENT_PACKAGE, Context.MODE_PRIVATE);
        SharedPreferences.Editor editor = mainPref.edit();
        editor.putInt(key, value);
        editor.apply();
    }

    /**
     * Retrieve integer data from shared preferences in private mode.
     * @param context - The context of activity which is requesting to put data.
     * @param key     - Used to identify the value to to be retrieved.
     */
    public static int getInt(Context context, String key) {
        SharedPreferences mainPref =
                context.getSharedPreferences(Constants.AGENT_PACKAGE, Context.MODE_PRIVATE);
        return mainPref.getInt(key, DEFAULT_INDEX);
    }

    /**
     * Put long data to shared preferences in private mode.
     * @param context - The context of activity which is requesting to put data.
     * @param key     - Used to identify the value.
     * @param value   - The actual value to be saved.
     */
    public static void putLong(Context context, String key, long value) {
        SharedPreferences mainPref =
                context.getSharedPreferences(Constants.AGENT_PACKAGE, Context.MODE_PRIVATE);
        SharedPreferences.Editor editor = mainPref.edit();
        editor.putLong(key, value);
        editor.apply();
    }

    /**
     * Retrieve long data from shared preferences in private mode.
     * @param context - The context of activity which is requesting to put data.
     * @param key     - Used to identify the value to to be retrieved.
     */
    public static long getLong(Context context, String key) {
        SharedPreferences mainPref =
                context.getSharedPreferences(Constants.AGENT_PACKAGE, Context.MODE_PRIVATE);
        return mainPref.getLong(key, DEFAULT_INDEX);
    }

    /**
     * Put boolean data to shared preferences in private mode.
     * @param context - The context of activity which is requesting to put data.
     * @param key     - Used to identify the value.
     * @param value   - The actual value to be saved.
     */
    public static void putBoolean(Context context, String key, boolean value) {
        SharedPreferences mainPref =
                context.getSharedPreferences(Constants.AGENT_PACKAGE, Context.MODE_PRIVATE);
        SharedPreferences.Editor editor = mainPref.edit();
        editor.putBoolean(key, value);
        editor.apply();
    }

    /**
     * Retrieve boolean data from shared preferences in private mode.
     * @param context - The context of activity which is requesting to put data.
     * @param key     - Used to identify the value to to be retrieved.
     */
    public static boolean getBoolean(Context context, String key) {
        SharedPreferences mainPref =
                context.getSharedPreferences(Constants.AGENT_PACKAGE, Context.MODE_PRIVATE);
        return mainPref.getBoolean(key, false);
    }

    /**
     * Put String Set to shared preferences in private mode.
     * @param context - The context of activity which is requesting to put data.
     * @param key     - Used to identify the value.
     * @param value   - The actual value to be saved.
     */
    public static void putStringSet(Context context, String key, Set<String> value) {
        SharedPreferences mainPref =
                context.getSharedPreferences(Constants.AGENT_PACKAGE, Context.MODE_PRIVATE);
        SharedPreferences.Editor editor = mainPref.edit();
        editor.putStringSet(key, value);
        editor.apply();
    }

    /**
     * Insert or update string set
     * @param context - The context of activity which is requesting to put data.
     * @param preferenceKey     - Used to identify the set.
     * @param value   - The actual value to be saved.
     */
    public static void upsertStringSet(Context context, String preferenceKey, String value) {
        Set<String> savedSet = getStringSet(context, preferenceKey);
        if (savedSet == null) {
            Set<String> set = new HashSet<>(Collections.singletonList(value));
            putStringSet(context, preferenceKey, set);
        } else {
            if (savedSet.add(value)) {
                putStringSet(context, preferenceKey, savedSet);
            }
        }
    }

    /**
     * Remove from string set
     * @param context - The context of activity which is requesting to remove data.
     * @param preferenceKey     - Used to identify the set.
     * @param value   - The actual value to be removed.
     */
    public static void removeFromStringSet(Context context, String preferenceKey, String value) {
        Set<String> savedSet = getStringSet(context, preferenceKey);
        if (savedSet != null) {
            if (savedSet.remove(value)) {
                putStringSet(context, preferenceKey, savedSet);
            }
        }
    }

    /**
     * Retrieve String Set data from shared preferences
     * @param context - The context of activity which is requesting to put data.
     * @param key     - Used to identify the set to be checked.
     * @param value   - Used to identify the value to to be retrieved.
     */
    public static boolean isValueInStringSet(Context context, String key, String value) {
        SharedPreferences mainPref =
                context.getSharedPreferences(Constants.AGENT_PACKAGE, Context.MODE_PRIVATE);
        Set<String> set = mainPref.getStringSet(key, null);
        return set != null && set.contains(value);
    }

    /**
     * Retrieve String Set data from shared preferences in private mode.
     * @param context - The context of activity which is requesting to put data.
     * @param key     - Used to identify the value to to be retrieved.
     */
    public static Set<String> getStringSet(Context context, String key) {
        SharedPreferences mainPref =
                context.getSharedPreferences(Constants.AGENT_PACKAGE, Context.MODE_PRIVATE);
        return mainPref.getStringSet(key, null);
    }

    /**
     * Put String Map to shared preferences in private mode.
     * @param context - The context of activity which is requesting to put data.
     * @param key     - Used to identify the value.
     * @param value   - The actual value to be saved.
     */
    public static void putStringMap(Context context, String key, Map<String, String> value) {
        SharedPreferences mainPref =
                context.getSharedPreferences(Constants.AGENT_PACKAGE, Context.MODE_PRIVATE);
        String mapStringValue = new Gson().toJson(value);
        SharedPreferences.Editor editor = mainPref.edit();
        editor.putString(key, mapStringValue);
        editor.apply();
    }

    /**
     * Retrieve String Map data from shared preferences in private mode.
     * @param context - The context of activity which is requesting to put data.
     * @param key     - Used to identify the value to to be retrieved.
     */
    public static Map<String, String> getStringMap(Context context, String key) {
        SharedPreferences mainPref =
                context.getSharedPreferences(Constants.AGENT_PACKAGE, Context.MODE_PRIVATE);
        String mapStringValue = mainPref.getString(key, null);
        Map<String, String> value = new HashMap<>();
        if (mapStringValue != null) {
            value = new Gson().fromJson(mapStringValue, new TypeToken<HashMap<String,
                                String>>(){}.getType());
        }
        return value;
    }

    /**
     * Clear data saved in app local shared preferences.
     * @param context - The context of activity which is requesting to put data.
     */
    public static void clearPreferences(Context context) {
        SharedPreferences mainPref =
                context.getSharedPreferences(Constants.AGENT_PACKAGE, Context.MODE_PRIVATE);
        mainPref.edit().clear().apply();
    }

    public static boolean hasPreferenceKey(Context context, String key){
        SharedPreferences mainPref =
                context.getSharedPreferences(Constants.AGENT_PACKAGE, Context.MODE_PRIVATE);
        return mainPref.contains(key);
    }

    public static void removePreference(Context context, String key){
        SharedPreferences mainPref =
                context.getSharedPreferences(Constants.AGENT_PACKAGE, Context.MODE_PRIVATE);
        if (mainPref.contains(key)) {
            SharedPreferences.Editor editor = mainPref.edit();
            editor.remove(key);
            editor.apply();
        }
    }

    public static void registerPreference(Context context, SharedPreferences.OnSharedPreferenceChangeListener sharedPreferenceChangeListener){
        SharedPreferences mainPref = context.getSharedPreferences(Constants.AGENT_PACKAGE, Context.MODE_PRIVATE);
        mainPref.registerOnSharedPreferenceChangeListener(sharedPreferenceChangeListener);
    }

    public static void unRegisterPreference(Context context, SharedPreferences.OnSharedPreferenceChangeListener sharedPreferenceChangeListener){
        SharedPreferences mainPref = context.getSharedPreferences(Constants.AGENT_PACKAGE, Context.MODE_PRIVATE);
        mainPref.unregisterOnSharedPreferenceChangeListener(sharedPreferenceChangeListener);
    }

}
