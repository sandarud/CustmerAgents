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
package org.wso2.iot.agent.file.browser;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.Filter;
import android.widget.Filterable;
import android.widget.ImageView;
import android.widget.ListView;
import android.widget.RelativeLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.FileProvider;

import org.java_websocket.client.WebSocketClient;
import org.java_websocket.handshake.ServerHandshake;
import org.json.JSONArray;
import org.wso2.iot.agent.R;
import org.wso2.iot.agent.utils.Constants;

import java.io.File;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.ArrayList;

public class FileBrowserActivity extends AppCompatActivity {

    private MyAdapter adapter;
    private FileBrowserRules browserRules;


    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_file_browser);
        Intent passedData = getIntent();
        browserRules = (FileBrowserRules) passedData
                .getSerializableExtra(Constants.FILE_BROWSER.FILE_BROWSER_DATA);
        initialize();
    }

    private void displayFile(File outputFile) {
        String packageName = null;
        if (browserRules != null && browserRules.getFileExtensionOpeningPackages() != null
                && !browserRules.getFileExtensionOpeningPackages().isEmpty()) {
            String extention = outputFile.getName()
                    .substring(outputFile.getName().lastIndexOf(".") + 1);
            packageName = browserRules.getFileExtensionOpeningPackages().get(extention);
        }
        Intent intent = new Intent();
//        packageName = "com.google.android.apps.docs";
        if (packageName != null) {
            intent.setPackage(packageName);
        } else {
            intent.setAction(Intent.ACTION_VIEW);
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            Uri apkURI = FileProvider.getUriForFile(this,
                    Constants.AGENT_PACKAGE + ".provider", outputFile);
            intent.setData(apkURI);
            intent.setFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                    | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
            startActivity(intent);
        } else {
            Uri fileUri = Uri.fromFile(outputFile);
            intent.setData(fileUri);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
        }
    }



    private void initialize() {
        EditText etSearch = findViewById(R.id.etSearch);
        ListView lvProducts = findViewById(R.id.lvProducts);

        ArrayList<FileListItem> mFileListItemArrayList = FileBrowserUtils
                .getFileAndFolders(FileBrowserUtils.getBaseSecureFolderPath(this));
        adapter = new MyAdapter(FileBrowserActivity.this, mFileListItemArrayList);
        lvProducts.setAdapter(adapter);

        // Add Text Change Listener to EditText
        etSearch.addTextChangedListener(new TextWatcher() {

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                // Call back the Adapter with current character to Filter
                adapter.getFilter().filter(s.toString());
            }

            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });
    }

    class MyAdapter extends BaseAdapter implements Filterable {

        private ArrayList<FileListItem> originalValues; // Original Values
        private ArrayList<FileListItem> displayedValues; // Values to be displayed
        final LayoutInflater inflater;
        final Context context;

        private MyAdapter(Context context, ArrayList<FileListItem> mFileListItemArrayList) {
            this.originalValues = mFileListItemArrayList;
            this.displayedValues = mFileListItemArrayList;
            inflater = LayoutInflater.from(context);
            this.context = context;
        }

        @Override
        public int getCount() {
            return displayedValues.size();
        }

        @Override
        public Object getItem(int position) {
            return position;
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        private class ViewHolder {
            RelativeLayout llContainer;
            TextView tvName, tvDetails;
            ImageView ivExtension;
        }

        @Override
        public View getView(final int position, View convertView, ViewGroup parent) {

            ViewHolder holder;
            String fileName = displayedValues.get(position).getFileName();
            String drawalbleName = "fileextention_" + fileName.substring(fileName.lastIndexOf(".") + 1);


            int resID = getResources().getIdentifier(drawalbleName, "drawable", getPackageName());
            if (convertView == null) {

                holder = new ViewHolder();
                convertView = inflater.inflate(R.layout.file_browser_row, null);
                holder.llContainer = convertView.findViewById(R.id.llContainer);
                holder.tvName = convertView.findViewById(R.id.tvName);
                holder.ivExtension = convertView.findViewById(R.id.ivExtention);
                holder.tvDetails = convertView.findViewById(R.id.tvDetails);
                convertView.setTag(holder);
            } else {
                holder = (ViewHolder) convertView.getTag();
            }
            if (resID != 0) {
                holder.ivExtension.setBackgroundResource(resID);
            }
            holder.tvName.setText(displayedValues.get(position).getFileName());
            String descriptionText = String.format(
                    getResources().getString(R.string.txt_file_info),
                    displayedValues.get(position).getSize(),
                    displayedValues.get(position).getLastModified()
            );
            holder.tvDetails.setText(descriptionText);

            holder.llContainer.setOnClickListener(v -> {
                File targetFile = new File(FileBrowserUtils.getBaseSecureFolderPath(context)
                        + File.separator + displayedValues.get(position).getFileName());
                displayFile(targetFile);
            });

            return convertView;
        }

        @Override
        public Filter getFilter() {
            return new Filter() {

                @SuppressWarnings("unchecked")
                @Override
                protected void publishResults(CharSequence constraint, FilterResults results) {

                    displayedValues = (ArrayList<FileListItem>) results.values; // has the filtered values
                    notifyDataSetChanged();  // notifies the data with new filtered values
                }

                @Override
                protected FilterResults performFiltering(CharSequence constraint) {
                    FilterResults results = new FilterResults();        // Holds the results of a filtering operation in values
                    ArrayList<FileListItem> FilteredArrList = new ArrayList<>();

                    if (originalValues == null) {
                        originalValues = new ArrayList<>(displayedValues); // saves the original data in originalValues
                    }

                    //If constraint(CharSequence that is received) is null returns the
                    // originalValues(Original) values else does the Filtering and
                    // returns FilteredArrList(Filtered)
                    if (constraint == null || constraint.length() == 0) {
                        // set the Original result to return
                        results.count = originalValues.size();
                        results.values = originalValues;
                    } else {
                        constraint = constraint.toString().toLowerCase();
                        for (int i = 0; i < originalValues.size(); i++) {
                            FileListItem fileListItem = originalValues.get(i);
                            String data = fileListItem.getFileName();
                            if (data.toLowerCase().startsWith(constraint.toString())) {
                                FilteredArrList.add(new FileListItem(fileListItem.getFileName(),
                                        fileListItem.getType(),
                                        fileListItem.getSize(),
                                        fileListItem.getLastModified()));
                            }
                        }
                        // set the Filtered result to return
                        results.count = FilteredArrList.size();
                        results.values = FilteredArrList;
                    }
                    return results;
                }
            };
        }
    }
}


