package com.jimo.app.connect;

import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.jimo.app.R;

import java.util.ArrayList;
import java.util.List;

public class FloatingInjectedAppAdapter extends RecyclerView.Adapter<FloatingInjectedAppAdapter.ViewHolder> {

    public interface OnAppClickListener {
        void onClick(PackageInfo app);
    }

    private final PackageManager pm;
    private final List<PackageInfo> apps = new ArrayList<>();
    private final OnAppClickListener listener;

    public FloatingInjectedAppAdapter(PackageManager pm, OnAppClickListener listener) {
        this.pm = pm;
        this.listener = listener;
    }

    public void submitList(List<PackageInfo> newApps) {
        apps.clear();
        apps.addAll(newApps);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_float_app, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        PackageInfo app = apps.get(position);
        holder.appName.setText(pm.getApplicationLabel(app.applicationInfo));
        holder.appPackage.setText(app.packageName);
        holder.appIcon.setImageDrawable(pm.getApplicationIcon(app.applicationInfo));
        holder.itemView.setOnClickListener(v -> listener.onClick(app));
    }

    @Override
    public int getItemCount() {
        return apps.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        ImageView appIcon;
        TextView appName;
        TextView appPackage;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            appIcon = itemView.findViewById(R.id.app_icon);
            appName = itemView.findViewById(R.id.app_name);
            appPackage = itemView.findViewById(R.id.app_package);
        }
    }
}
