package org.wso2.iot.agent.adapters;

import android.content.Context;
import android.support.v7.widget.RecyclerView;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import org.wso2.iot.agent.R;
import org.wso2.iot.agent.beans.DeviceInfoHolder;

import java.util.List;

public class DeviceInfoRecycleViewAdapter extends RecyclerView.Adapter<DeviceInfoRecycleViewAdapter.ViewHolder> {
    private List<DeviceInfoHolder> mData;
    private LayoutInflater mInflater;
    private ItemClickListener mClickListener;

    // data is passed into the constructor
    public DeviceInfoRecycleViewAdapter(Context context, List<DeviceInfoHolder> data) {
        this.mInflater = LayoutInflater.from(context);
        this.mData = data;
    }

    // inflates the row layout from xml when needed
    @Override
    public ViewHolder onCreateViewHolder(ViewGroup parent, int viewType) {
        View view = mInflater.inflate(R.layout.fragment_info_feed_raw, parent, false);
        return new ViewHolder(view);
    }

    // binds the data to the TextView in each row
    @Override
    public void onBindViewHolder(ViewHolder holder, int position) {
        DeviceInfoHolder deviceInfoHolder = mData.get(position);
        holder.iconImage.setImageResource(deviceInfoHolder.getIconId());
        holder.titleText.setText(deviceInfoHolder.getTitle());
        holder.descriptionText.setText(deviceInfoHolder.getDescription());
    }

    // total number of rows
    @Override
    public int getItemCount() {
        return mData.size();
    }


    // stores and recycles views as they are scrolled off screen
    public class ViewHolder extends RecyclerView.ViewHolder implements View.OnClickListener {

        ImageView iconImage;
        TextView titleText;
        TextView descriptionText;

        ViewHolder(View itemView) {
            super(itemView);
            iconImage = (ImageView) itemView.findViewById(R.id.iconImage);
            titleText= (TextView) itemView.findViewById(R.id.titleText);
            descriptionText=(TextView)itemView.findViewById(R.id.descriptionText);
            Log.i("TAG1","RUN");
            itemView.setOnClickListener(this);
        }

        @Override
        public void onClick(View view) {
            if (mClickListener != null) mClickListener.onItemClick(view, getAdapterPosition());
        }
    }

    // convenience method for getting data at click position
    public DeviceInfoHolder getItem(int id) {
        return mData.get(id);
    }

    // allows clicks events to be caught
    public void setClickListener(ItemClickListener itemClickListener) {
        this.mClickListener = itemClickListener;
    }

    // parent activity will implement this method to respond to click events
    public interface ItemClickListener {
        void onItemClick(View view, int position);
    }

    @Override
    public void onAttachedToRecyclerView(RecyclerView recyclerView) {
        super.onAttachedToRecyclerView(recyclerView);
    }
}
