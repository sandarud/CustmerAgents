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

package org.wso2.iot.agent.adapters;

import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import org.wso2.iot.agent.R;
import org.wso2.iot.agent.activities.DeviceDataLocal;
import org.wso2.iot.agent.activities.DisplayDeviceInfoActivity;
import org.wso2.iot.agent.beans.DeviceInfoHolder;
import org.wso2.iot.agent.utils.Constants;

import java.util.List;

/**
 * This class represents the adapter of the recycle view
 * which is use in displayDeviceInfoActivity
 */
public class DeviceInfoRecycleViewAdapter
        extends RecyclerView.Adapter<DeviceInfoRecycleViewAdapter.ViewHolder> {
    private final List<DeviceInfoHolder> mData;
    private final LayoutInflater mInflater;
    private final Context context;
    private Bundle extras;
    private Boolean isFromUserInformation = false;

    public DeviceInfoRecycleViewAdapter(Context context, List<DeviceInfoHolder> data) {
        this.mInflater = LayoutInflater.from(context);
        this.mData = data;
        this.context = context;
    }

    public DeviceInfoRecycleViewAdapter(Context context, List<DeviceInfoHolder> data,Boolean isFromUserInformation) {
        this.mInflater = LayoutInflater.from(context);
        this.mData = data;
        this.context = context;
        this.isFromUserInformation = isFromUserInformation;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = mInflater.inflate(R.layout.fragment_info_feed_raw, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        DeviceInfoHolder deviceInfoHolder = mData.get(position);
        holder.iconImage.setImageResource(deviceInfoHolder.getIconId());
        holder.titleText.setText(deviceInfoHolder.getTitle());
        holder.descriptionText.setText(deviceInfoHolder.getDescription());
    }

    @Override
    public int getItemCount() {
        return mData.size();
    }

    public class ViewHolder extends RecyclerView.ViewHolder implements View.OnClickListener {

        final ImageView iconImage;
        final TextView titleText;
        final TextView descriptionText;

        ViewHolder(View itemView) {
            super(itemView);
            iconImage = itemView.findViewById(R.id.iconImage);
            //change the icon color
            int color = Color.parseColor("#" +
                    Integer.toHexString(ContextCompat.getColor(context, R.color.icon_color)));
            iconImage.setColorFilter(color);
            titleText = itemView.findViewById(R.id.titleText);
            descriptionText = itemView.findViewById(R.id.descriptionText);

            if (!isFromUserInformation) {
                itemView.setOnClickListener(this);
            }
        }

        @Override
        public void onClick(View view) {
            int itemPosition = this.getLayoutPosition();
            if (itemPosition == getItemCount()-1) {//assume last item always be advance info
                Intent intentDeviceInfo = new Intent(context, DeviceDataLocal.class);
                if (extras!=null) {
                    String intentData = extras.getString(Constants.COSUProfilePolicy.KIOSK_DEVICE_INFO);
                    if (intentData != null && intentData.equals(DisplayDeviceInfoActivity.class.getSimpleName())) {
                        intentDeviceInfo.putExtra(Constants.COSUProfilePolicy.KIOSK_DEVICE_INFO, DeviceDataLocal.class.getSimpleName());
                    }
                }
                context.startActivity(intentDeviceInfo);
            }
        }
    }

    public void setExtraBundle(Bundle bundle){
        extras = bundle;
    }

}
