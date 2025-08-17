package com.jimo.app.adp;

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
import com.jimo.app.util.OnBack;

import java.util.ArrayList;
import java.util.List;
public class AppListAdapter extends RecyclerView.Adapter<AppListAdapter.ViewHolder> {
    private final List<PackageInfo> apps ;
    private final PackageManager pm;
    private final OnBack l;

    public AppListAdapter(PackageManager pm, ArrayList<PackageInfo> apps, OnBack l) {
        this.pm = pm;
        this.apps = apps;
        this.l=l;
    }


    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_app, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        PackageInfo app = apps.get(position);
        holder.appName.setText(pm.getApplicationLabel(app.applicationInfo));
        holder.appPackage.setText(app.packageName);
        holder.appIcon.setImageDrawable(pm.getApplicationIcon(app.applicationInfo));
        holder.view.setOnClickListener(v -> l.onBack(app));
    }

    @Override
    public int getItemCount() {
        return apps.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        ImageView appIcon;
        TextView appName;
        TextView appPackage;
        View view;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            view = itemView;
            appIcon = itemView.findViewById(R.id.app_icon);
            appName = itemView.findViewById(R.id.app_name);
            appPackage = itemView.findViewById(R.id.app_package);
        }
    }
}
