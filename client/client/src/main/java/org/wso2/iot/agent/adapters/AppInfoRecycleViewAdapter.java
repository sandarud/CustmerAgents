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
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import org.wso2.iot.agent.R;
import org.wso2.iot.agent.beans.DataUsageHistory;
import org.wso2.iot.agent.beans.DeviceAppInfoHolder;
import org.wso2.iot.agent.utils.UnitConversionUtil;

import java.util.List;

/**
 * This class represents the adapter of the recycle view
 * which is use in displayDeviceInfoActivity
 */
public class AppInfoRecycleViewAdapter
        extends RecyclerView.Adapter<AppInfoRecycleViewAdapter.ViewHolder> {
    private final List<DeviceAppInfoHolder> mData;
    private final LayoutInflater mInflater;
    private final Context context;
    private static final String TAG = AppInfoRecycleViewAdapter.class.getName();

    public AppInfoRecycleViewAdapter(Context context, List<DeviceAppInfoHolder> data) {
        this.mInflater = LayoutInflater.from(context);
        this.mData = data;
        this.context = context;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = mInflater.inflate(R.layout.fragment_app_feed_raw, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        DeviceAppInfoHolder deviceInfoHolder = mData.get(position);
        try {
            holder.iconImage.setImageDrawable(context.getPackageManager()
                    .getApplicationIcon(deviceInfoHolder.getDeviceAppInfo().getPackagename()));
        } catch (PackageManager.NameNotFoundException e) {
            Log.e(TAG, "Cud not fetch icon for package"
                    + deviceInfoHolder.getDeviceAppInfo().getAppname());
        }
        holder.appName.setText(deviceInfoHolder.getDeviceAppInfo().getAppname());
        DataUsageHistory dataUsageHistory = deviceInfoHolder.getDataUsageHistory();
        if (dataUsageHistory == null) {
            holder.wifiUsage.setText(context.getResources().getString(R.string.txt_0_mb));
            holder.mobileUsage.setText(context.getResources().getString(R.string.txt_0_mb));
        } else {
            String wifi = new StringBuilder().append(" d: ")
                    .append(UnitConversionUtil.formatSizeInMbOrGB(dataUsageHistory.getWifiDailyTotal()))
                    .append(", w: ")
                    .append(UnitConversionUtil.formatSizeInMbOrGB(dataUsageHistory.getWifiWeeklyTotal()))
                    .append(", m: ")
                    .append(UnitConversionUtil.formatSizeInMbOrGB(dataUsageHistory.getWifiMonthlyTotal()))
                    .append(", c: ")
                    .append(UnitConversionUtil.formatSizeInMbOrGB(dataUsageHistory
                            .getWifiCustomRangeTotal())).toString();

            String mobile = new StringBuilder().append(" d: ")
                    .append(UnitConversionUtil.formatSizeInMbOrGB(dataUsageHistory.getMobileDailyTotal()))
                    .append(", w: ")
                    .append(UnitConversionUtil.formatSizeInMbOrGB(dataUsageHistory.getMobileWeeklyTotal()))
                    .append(", m: ")
                    .append(UnitConversionUtil.formatSizeInMbOrGB(dataUsageHistory.getMobileMonthlyTotal()))
                    .append(", c: ")
                    .append(UnitConversionUtil.formatSizeInMbOrGB(dataUsageHistory
                            .getMobileCustomRangeTotal())).toString();

            holder.wifiUsage.setText(wifi);
            holder.mobileUsage.setText(mobile);

        }
    }

    @Override
    public int getItemCount() {
        return mData.size();
    }

    public class ViewHolder extends RecyclerView.ViewHolder implements View.OnClickListener {

        final ImageView iconImage;
        final TextView appName;
        final TextView wifiUsage;
        final TextView mobileUsage;

        ViewHolder(View itemView) {
            super(itemView);
            iconImage = itemView.findViewById(R.id.iconImage);
            //change the icon color
//            int color = Color.parseColor("#" +
//                    Integer.toHexString(ContextCompat.getColor(context, R.color.icon_color)));
//            iconImage.setColorFilter(color);
            appName = itemView.findViewById(R.id.titleText);
            wifiUsage = itemView.findViewById(R.id.wifiUsage);
            mobileUsage = itemView.findViewById(R.id.mobileUsage);
            itemView.setOnClickListener(this);
        }

        @Override
        public void onClick(View view) {
        }
    }

}
