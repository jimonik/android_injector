package com.jimo.app.script;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.jimo.app.R;

import java.io.File;
import java.util.List;

public class ScriptAdapter extends RecyclerView.Adapter<ScriptAdapter.ViewHolder> {

    private List<File> scripts;
    private final OnScriptActionListener listener;

    public interface OnScriptActionListener {
        void onLoad(File scriptFile);
        void onRun(File scriptFile);
        void onDelete(File scriptFile);
    }

    public ScriptAdapter(List<File> scripts, OnScriptActionListener listener) {
        this.scripts = scripts;
        this.listener = listener;
    }

    public void updateScripts(List<File> newScripts) {
        this.scripts = newScripts;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_script, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        File script = scripts.get(position);
        holder.tvScriptName.setText(script.getName());

        holder.btnLoad.setOnClickListener(v -> {
            if (listener != null) {
                listener.onLoad(script);
            }
        });

        holder.btnRun.setOnClickListener(v -> {
            if (listener != null) {
                listener.onRun(script);
            }
        });

        holder.btnDelete.setOnClickListener(v -> {
            if (listener != null) {
                listener.onDelete(script);
            }
        });
    }

    @Override
    public int getItemCount() {
        return scripts.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvScriptName;
        Button btnLoad;
        Button btnRun;
        Button btnDelete;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvScriptName = itemView.findViewById(R.id.tvScriptName);
            btnLoad = itemView.findViewById(R.id.btnLoad);
            btnRun = itemView.findViewById(R.id.btnRun);
            btnDelete = itemView.findViewById(R.id.btnDelete);
        }
    }
}
