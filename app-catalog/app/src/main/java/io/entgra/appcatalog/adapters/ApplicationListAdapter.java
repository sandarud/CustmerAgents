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

package io.entgra.appcatalog.adapters;

import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.android.volley.Request;
import com.google.android.material.snackbar.Snackbar;
import com.squareup.picasso.Picasso;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import io.entgra.appcatalog.R;
import io.entgra.appcatalog.SingleApplicationActivity;
import io.entgra.appcatalog.beans.Application;
import io.entgra.appcatalog.exceptions.AppCatalogException;
import io.entgra.appcatalog.utils.CommonUtils;
import io.entgra.appcatalog.utils.Constants;
import io.entgra.appcatalog.utils.Preference;
import io.entgra.appcatalog.utils.VolleyResponseListener;

public class ApplicationListAdapter extends RecyclerView.Adapter<ApplicationListAdapter.ViewHolder> {

    private static final String TAG = ApplicationListAdapter.class.getSimpleName();
    List<Application> applicationList;
    List<String> installedApplications;
    Context context;

    public ApplicationListAdapter(List<Application> applicationList, List<String> installedApplications) {
        this.applicationList = applicationList;
        this.installedApplications = installedApplications;
    }

    public void setInstalledApplications(List<String> installedApplications) {
        this.installedApplications = installedApplications;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(ViewGroup parent, int viewType) {
        LayoutInflater layoutInflater = LayoutInflater.from(parent.getContext());
        View listItem = layoutInflater.inflate(R.layout.application_item, parent, false);
        context = parent.getContext();
        return new ViewHolder(listItem);
    }

    @Override
    public void onBindViewHolder(final ViewHolder holder, final int position) {
        Picasso.get()
                .load(Uri.parse(applicationList
                        .get(position)
                        .getApplicationReleases()
                        .get(0)
                        .getIconPath()
                        .replace(
                                "http://localhost:9763",
                                Preference.getString(context, "SERVER_URL")
                                        .replace("8280", "9763")))).into(holder.app_icon);
        holder.textView_name.setText(applicationList.get(position).getName());
        holder.textView_description.setText(applicationList.get(position).getType());

        if (this.installedApplications.contains(applicationList.get(position).getPackageName())) {
            holder.app_install_button.setText(Constants.UNINSTALL);
            holder.app_install_button.setBackgroundColor(Color.RED);
            holder.app_install_button.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(final View view) {
                    holder.app_install_button.setText(Constants.PENDING);
                    holder.app_install_button.setBackgroundColor(Color.BLUE);
                    Map<String, String> payload = new HashMap<String, String>();
                    payload.put("id", Preference.getString(view.getContext(), Constants.DEVICE_ID));
                    payload.put("type", "android");
                    List<Map<String, String>> payloadArray = new ArrayList<>();
                    payloadArray.add(payload);

                    try {
                        CommonUtils.makeAPIRequest(
                                view.getContext(),
                                Request.Method.POST,
                                Preference.getString(view.getContext(), Constants.SERVER_URL) + Constants.API_PATH +
                                        "/subscription/" +
                                        applicationList.get(position).getApplicationReleases().get(0).getUuid() +
                                        "/devices/uninstall",
                                Preference.getString(view.getContext(), Constants.API_TOKEN),
                                payloadArray,
                                new VolleyResponseListener() {
                                    @Override
                                    public void onError(String message) {
                                        Log.d("REDDIT", "install failed");
                                        Log.d("REDDIT", message);
                                        holder.app_install_button.setText(Constants.UNINSTALL);
                                        holder.app_install_button.setBackgroundColor(Color.RED);
                                        Snackbar snackbar = Snackbar.make(
                                                view,
                                                "App uninstallation request failed, please retry",
                                                Snackbar.LENGTH_LONG
                                        );
                                        snackbar.show();
                                    }

                                    @Override
                                    public void onResponse(JSONObject response) {
                                        Log.d("REDDIT", "installed");
                                        holder.app_install_button.setText(Constants.UNINSTALL);
                                        holder.app_install_button.setBackgroundColor(Color.RED);
                                        Snackbar snackbar = Snackbar.make(
                                                view,
                                                "App uninstallation request sent, please wait for" +
                                                        " the notification from server",
                                                Snackbar.LENGTH_LONG
                                        );
                                        snackbar.show();
                                    }
                                });
                    } catch (AppCatalogException e) {
                        Log.e(TAG, "Error occured while trying to uninstall the application with package name: "
                                + applicationList.get(position).getPackageName(), e);
                    }
                }
            });
        } else {
            holder.app_install_button.setText(Constants.INSTALL);
            holder.app_install_button.setBackgroundColor(ContextCompat.getColor(context, R.color.installButtonColor));
            holder.app_install_button.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(final View view) {
                    holder.app_install_button.setText(Constants.PENDING);
                    holder.app_install_button.setBackgroundColor(Color.BLUE);
                    Log.d("REDDIT", "Clicked");
                    Map<String, String> payload = new HashMap<String, String>();
                    payload.put("id", Preference.getString(view.getContext(), Constants.DEVICE_ID));
                    // volley will escape this for you
                    payload.put("type", "android");
                    List<Map<String, String>> payloadArray = new ArrayList<>();
                    payloadArray.add(payload);

                    try {
                        CommonUtils.makeAPIRequest(
                                view.getContext(),
                                Request.Method.POST,
                                Preference.getString(view.getContext(), Constants.SERVER_URL) + Constants.API_PATH +
                                        "/subscription/" +
                                        applicationList.get(position).getApplicationReleases().get(0).getUuid() +
                                        "/devices/install",
                                Preference.getString(view.getContext(), Constants.API_TOKEN),
                                payloadArray,
                                new VolleyResponseListener() {
                                    @Override
                                    public void onError(String message) {
                                        holder.app_install_button.setText(Constants.INSTALL);
                                        holder.app_install_button
                                                .setBackgroundColor(
                                                        ContextCompat.getColor(context, R.color.installButtonColor));
                                        Snackbar snackbar = Snackbar.make(
                                                view,
                                                "App installation request failed, please retry",
                                                Snackbar.LENGTH_LONG
                                        );
                                        snackbar.show();
                                    }

                                    @Override
                                    public void onResponse(JSONObject response) {
                                        holder.app_install_button.setText(Constants.INSTALL);
                                        holder.app_install_button
                                                .setBackgroundColor(ContextCompat
                                                        .getColor(context, R.color.installButtonColor));
                                        Snackbar snackbar = Snackbar.make(
                                                view,
                                                "App installation request sent, " +
                                                        "please wait for the notification from server",
                                                Snackbar.LENGTH_LONG
                                        );
                                        snackbar.show();
                                    }
                                });
                    } catch (AppCatalogException e) {
                        Log.e(TAG, "Error occurred while trying to install the application with package name: "
                                + applicationList.get(position).getPackageName(), e);
                    }
                }
            });
        }

        holder.app_icon.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                Intent intent = new Intent(view.getContext(), SingleApplicationActivity.class);
                intent.putExtra(Constants.APPLICATION_DATA, applicationList.get(position));
                view.getContext().startActivity(intent);
            }
        });

    }


    @Override
    public int getItemCount() {
        return applicationList.size();
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        public ImageView app_icon;
        public TextView textView_name;
        public TextView textView_description;
        public Button app_install_button;

        public ViewHolder(View itemView) {
            super(itemView);
            this.app_icon = (ImageView) itemView.findViewById(R.id.app_icon);
            this.textView_name = (TextView) itemView.findViewById(R.id.application_name);
            this.textView_description = (TextView) itemView.findViewById(R.id.application_description);
            this.app_install_button = (Button) itemView.findViewById(R.id.app_install_button);
        }
    }
}