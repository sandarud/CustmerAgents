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

import android.app.AlertDialog;
import android.app.NotificationManager;
import android.app.ProgressDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.DialogInterface.OnCancelListener;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.text.Html;
import android.util.Log;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import org.wso2.iot.agent.R;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.Map;

/**
 * The CommonDialogUtils class contains the all dialog templates.
 */
public abstract class CommonDialogUtils {
	private static NotificationManager notifyManager;
	private static final String TAG = CommonDialogUtils.class.getSimpleName();

	/**
	 * Return an Alert Dialog with one button.
	 * @param context              - The Activity which needs this alert dialog.
	 * @param message              - The message in the alert.
	 * @param positiveBtnLabel     - The label of the positive button.
	 * @param positiveClickListener- The onClickListener of the positive button.
	 * @return - The generated Alert Dialog.
	 */
	public static AlertDialog.Builder getAlertDialogWithOneButton(Context context,
                                      String message,
                                      String positiveBtnLabel,
                                      DialogInterface.OnClickListener positiveClickListener) {

		AlertDialog.Builder builder = new AlertDialog.Builder(context);
		builder.setMessage(message).setPositiveButton(positiveBtnLabel, positiveClickListener);

		return builder;
	}

	/**
	 * Return an Alert Dialog with one button where the content is html.
	 * @param context              - The Activity which needs this alert dialog.
	 * @param resourceId           - The html file name in raw folder.
	 * @param placeholders         - The placeholders and values to replace in the html
	 * @param positiveBtnLabel     - The label of the positive button.
	 * @param positiveClickListener- The onClickListener of the positive button.
	 * @return - The generated Alert Dialog.
	 */
	public static AlertDialog.Builder getAlertWebViewWithOneButton(Context context,
																   int resourceId,
																   Map<String, String> placeholders,
																   String positiveBtnLabel,
																   DialogInterface.OnClickListener positiveClickListener) {
		StringBuilder htmlContent = new StringBuilder();

		try {
			InputStream inputStream = context.getResources().openRawResource(resourceId);
			BufferedReader reader = new BufferedReader(new InputStreamReader(inputStream));

			String line;
			while ((line = reader.readLine()) != null) {
				htmlContent.append(line);
			}

			reader.close();
		} catch (IOException e) {
			Log.e(TAG, "Error opening the html file. " + e.getMessage());
		}

		String message = htmlContent.toString();
		for (Map.Entry<String, String> entry : placeholders.entrySet()) {
			String placeholder = entry.getKey();
			String replacement = entry.getValue();
			message = message.replace(placeholder, replacement);
		}

		// Inflate the custom layout containing WebView
		LayoutInflater inflater = LayoutInflater.from(context);
		FrameLayout layout = (FrameLayout) inflater.inflate(R.layout.dialog_webview, null);

		// Initialize the WebView
		WebView webView = layout.findViewById(R.id.webview);

		// Configure the WebView settings
		WebSettings webSettings = webView.getSettings();
		webSettings.setJavaScriptEnabled(true); // Enable JavaScript if needed
		webSettings.setBuiltInZoomControls(true); // Enable zoom if needed
		webSettings.setDisplayZoomControls(false); // Hide zoom controls

		// Set a WebViewClient to handle page navigation
		webView.setWebViewClient(new WebViewClient());

		// Load the HTML content into the WebView
		if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
			webView.loadDataWithBaseURL(null, message, "text/html", "utf-8", null);
		} else {
			webView.loadData(message, "text/html", "utf-8");
		}

		// Build the AlertDialog
		AlertDialog.Builder builder = new AlertDialog.Builder(context);
		builder.setView(layout)  // Set the WebView layout as the content
				.setPositiveButton(positiveBtnLabel, positiveClickListener);

		return builder;
	}

	/**
	 * Return an Alert Dialog with two buttons.
	 * @param context              - The Activity which needs this alert dialog.
	 * @param message              - The message in the alert.
	 * @param positiveBtnLabel     - The label of the positive button.
	 * @param negetiveBtnLabel     - The label of the negative button.
	 * @param positiveClickListener- The onClickListener of the positive button.
	 * @param negativeClickListener- The onClickListener of the negative button.
	 * @return - The generated Alert Dialog.
	 */
	public static AlertDialog.Builder getAlertDialogWithTwoButton(Context context,
                                      String message,
                                      String positiveBtnLabel,
                                      String negetiveBtnLabel,
                                      DialogInterface.OnClickListener positiveClickListener,
                                      DialogInterface.OnClickListener negativeClickListener) {

		AlertDialog.Builder builder = new AlertDialog.Builder(context);
		builder.setMessage(message).setPositiveButton(positiveBtnLabel, positiveClickListener)
		       .setNegativeButton(negetiveBtnLabel, negativeClickListener);

		return builder;
	}

	/**
	 * Shows the Network unavailable message.
	 * @param context - The Activity where checking the network availability.
	 */
	public static void showNetworkUnavailableMessage(Context context) {
		final AlertDialog.Builder builder =
				CommonDialogUtils.getAlertDialogWithOneButton(context,
                                  context.getResources()
                                         .getString(
                                                 R.string.error_network_unavailable),
                                  context.getResources()
                                         .getString(R.string.button_ok),
                                  null
				);
		new Handler(Looper.getMainLooper()).post(builder::show);
	}

	/**
	 * Return an Alert Dialog with two buttons and a title.
	 * @param context              - The Activity which needs this alert dialog.
	 * @param title                - The title of the message.
	 * @param message              - The message in the alert.
	 * @param positiveBtnLabel     - The label of the positive button.
	 * @param negetiveBtnLabel     - The label of the negative button.
	 * @param positiveClickListener- The onClickListener of the positive button.
	 * @param negativeClickListener- The onClickListener of the negative button.
	 * @return - The generated Alert Dialog.
	 */
	public static AlertDialog.Builder getAlertDialogWithTwoButtonAndTitle(Context context,
                                      String title,
                                      String message,
                                      String positiveBtnLabel,
                                      String negetiveBtnLabel,
                                      DialogInterface.OnClickListener positiveClickListener,
                                      DialogInterface.OnClickListener negativeClickListener) {

		AlertDialog.Builder builder = new AlertDialog.Builder(context);
		builder.setTitle(title);
		builder.setMessage(message).setPositiveButton(positiveBtnLabel, positiveClickListener)
		       .setNegativeButton(negetiveBtnLabel, negativeClickListener);

		return builder;
	}

	/**
	 * Returns an Alert Dialog with one button and title.
	 * @param context               -The activity which need this alert.
	 * @param title                 -The alert title.
	 * @param message               -The alert message.
	 * @param positiveBtnLabel      -The positive button label.
	 * @param positiveClickListener -The positive button listener.
	 * @return - An alert dialog.
	 */
	public static AlertDialog.Builder getAlertDialogWithOneButtonAndTitle(Context context,
                                      String title,
                                      String message,
                                      String positiveBtnLabel,
                                      DialogInterface.OnClickListener positiveClickListener) {

		final AlertDialog.Builder builder = new AlertDialog.Builder(context);
		builder.setTitle(title);
		builder.setCancelable(false);
		builder.setMessage(message).setPositiveButton(positiveBtnLabel, positiveClickListener);
		new Handler(Looper.getMainLooper()).post(builder::show);
		return builder;
	}

	/**
	 * Returns an Alert Dialog with OK button and title.
	 * @param context               -The activity which need this alert.
	 * @param title                 -The alert title.
	 * @param message               -The alert message.
	 * @param neutralBtnLabel       -The Neutral button label.
	 * @param neutralClickListener  -The neutral button listener.
	 * @return - An alert dialog.
	 */
	public static AlertDialog.Builder getAlertDialogWithNeutralButtonAndTitle(Context context,
																		  String title,
																		  String message,
																		  String neutralBtnLabel,
																		  DialogInterface.OnClickListener
																					  neutralClickListener) {

		AlertDialog.Builder builder = new AlertDialog.Builder(context);
		builder.setTitle(title);
		builder.setMessage(message).setNeutralButton(neutralBtnLabel, neutralClickListener);
		return builder;
	}


	/**
	 * Shows the ProgressDialog.
	 *
	 * @param context        -The Activity which needs the ProgressDialog.
	 * @param title          -The title.
	 * @param message        -The message.
	 * @param cancelListener -The OnCancelListener.
	 * @return - A progress dialog.
	 */
	public static ProgressDialog showProgressDialog(Context context, String title, String message,
	                                                OnCancelListener cancelListener) {
		ProgressDialog progressDialog = ProgressDialog.show(context, title, message, true);
		progressDialog.setCancelable(true);
		progressDialog.setOnCancelListener(cancelListener);

		return progressDialog;
	}

	/**
	 * Stops progressDialog.
	 * @param progressDialog -Progress dialog which needs to be stopped.
	 */
	public static void stopProgressDialog(ProgressDialog progressDialog) {
		if (progressDialog != null && progressDialog.isShowing()) {
			progressDialog.dismiss();
		}
	}

	public static void setTextAsHtml(TextView textView, String text) {
		if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
			textView.setText(Html.fromHtml(text, Html.FROM_HTML_MODE_COMPACT));
		} else {
			textView.setText(Html.fromHtml(text));
		}
	}

	/**
	 * 
	 * Return an Alert Dialog with two buttons and a title.
	 * @param context              - The Activity which needs this alert dialog.
	 * @param message              - The message in the alert.
	 * @param positiveBtnLabel     - The label of the positive button.
	 * @param negetiveBtnLabel     - The label of the negative button.
	 * @param positiveClickListener- The onClickListener of the positive button.
	 * @param negativeClickListener- The onClickListener of the negative button.
	 * @param input                - Edit text input.
	 * @return - The generated Alert Dialog.
	 */
	public static AlertDialog.Builder getAlertDialogWithTwoButtonAndEditView(Context context,
                                     String message,
                                     String positiveBtnLabel,
                                     String negetiveBtnLabel,
                                     DialogInterface.OnClickListener positiveClickListener,
                                     DialogInterface.OnClickListener negativeClickListener,
                                     EditText input) {

		AlertDialog.Builder builder = new AlertDialog.Builder(context);
		builder.setMessage(message).setPositiveButton(positiveBtnLabel, positiveClickListener)
		       .setNegativeButton(negetiveBtnLabel, negativeClickListener);

		LinearLayout.LayoutParams params =
				new LinearLayout.LayoutParams(
						LinearLayout.LayoutParams.MATCH_PARENT,
						LinearLayout.LayoutParams.MATCH_PARENT);
		input.setLayoutParams(params);
		builder.setView(input);

		return builder;
	}

	/**
	 *
	 * Return an Alert Dialog with two buttons and a title.
	 * @param context              - The Activity which needs this alert dialog.
	 * @param message              - The message in the alert.
	 * @param positiveBtnLabel     - The label of the positive button.
	 * @param positiveClickListener- The onClickListener of the positive button.
	 * @param input                - Edit text input.
	 * @return - The generated Alert Dialog.
	 */
	public static AlertDialog.Builder getAlertDialogWithOneButtonAndEditView(Context context,
																			 String message,
																			 String positiveBtnLabel,
																			 DialogInterface.OnClickListener positiveClickListener,
																			 EditText input) {

		AlertDialog.Builder builder = new AlertDialog.Builder(context);
		builder.setMessage(message).setPositiveButton(positiveBtnLabel, positiveClickListener);

		LinearLayout.LayoutParams params =
				new LinearLayout.LayoutParams(
						LinearLayout.LayoutParams.MATCH_PARENT,
						LinearLayout.LayoutParams.MATCH_PARENT);
		input.setGravity(Gravity.CENTER);
		input.setLayoutParams(params);
		builder.setView(input);

		return builder;
	}

	/**
	 * Return an Alert Dialog Single choice list and a title.
	 *
	 * @param context         - The Activity which needs this alert dialog.
	 * @param title           - The message title the alert.
	 * @param items           - List of items should show in the choice list
	 * @param onClickListener - The onClickListener of choice item.
	 * @return - The generated Alert Dialog.
	 */
	public static AlertDialog.Builder getAlertDialogWithSingleChoices(Context context,
																	  String title,
																	  String[] items,
																	  DialogInterface.OnClickListener
																			  onClickListener) {
		AlertDialog.Builder builder = new AlertDialog.Builder(context);
		builder.setTitle(title);
		builder.setSingleChoiceItems(items, -1, onClickListener);
		return builder;
	}

}
