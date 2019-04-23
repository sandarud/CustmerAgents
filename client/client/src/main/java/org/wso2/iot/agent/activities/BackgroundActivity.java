package org.wso2.iot.agent.activities;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.support.v4.content.FileProvider;
import android.util.Log;

import org.wso2.iot.agent.utils.CommonUtils;
import org.wso2.iot.agent.utils.Constants;
import org.wso2.iot.agent.utils.Preference;

import java.io.File;

public class BackgroundActivity extends Activity {

    private static final String TAG = BackgroundActivity.class.getSimpleName();
    private static final int APP_INSTALL_REQUEST = 1;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        String appUri = getIntent().getStringExtra(Constants.APP_INSTALL_URI);
        Uri apkURI = FileProvider.getUriForFile(this,
                Constants.AGENT_PACKAGE + ".provider", new File(appUri));

        Intent installIntent = new Intent(Intent.ACTION_INSTALL_PACKAGE);
        installIntent.setDataAndType(apkURI, Constants.APPLICATION_MGR_MIME);
        installIntent.putExtra(Intent.EXTRA_NOT_UNKNOWN_SOURCE, true);
        installIntent.putExtra(Intent.EXTRA_RETURN_RESULT, true);
        installIntent.setFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        startActivityForResult(installIntent, APP_INSTALL_REQUEST);
    }

    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        switch (requestCode) {
            case APP_INSTALL_REQUEST:
                if (resultCode == RESULT_OK) {
                    Log.i(TAG, "Package Installation Success");
                    Preference.putString(this, Constants.PreferenceFlag.APP_INSTALL_STATUS,
                            Constants.AppState.INSTALLED);
                } else if (resultCode == RESULT_FIRST_USER) {
                    String message = "Package Installation Cancelled by USER";
                    Log.w(TAG, message);
                    Preference.putString(this, Constants.PreferenceFlag.APP_INSTALL_STATUS,
                            Constants.AppState.INSTALL_FAILED);
                    Preference.putString(this, Constants.PreferenceFlag.APP_INSTALL_FAILED_MESSAGE, message);
                } else {
                    String message = "Error in Package Installation";
                    Log.e(TAG, message);
                    Preference.putString(this, Constants.PreferenceFlag.APP_INSTALL_STATUS,
                            Constants.AppState.INSTALL_FAILED);
                    Preference.putString(this, Constants.PreferenceFlag.APP_INSTALL_FAILED_MESSAGE, message);
                }
                if (Preference.getBoolean(this,
                        Constants.PreferenceFlag.DISALLOW_UNKNOWN_SOURCES)) {
                    CommonUtils.allowUnknownSourcesForProfile(this, false);
                }
                finish();
        }
    }
}
