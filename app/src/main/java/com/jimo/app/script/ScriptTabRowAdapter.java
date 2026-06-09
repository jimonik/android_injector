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
import java.util.ArrayList;
import java.util.List;

public class ScriptTabRowAdapter extends RecyclerView.Adapter<ScriptTabRowAdapter.ViewHolder> {

    public interface Listener {
        void onViewDefault(DefaultScriptItem item);

        void onEditUser(File file);

        void onDeleteUser(File file);
    }

    public enum Mode {
        DEFAULT,
        USER
    }

    private final Mode mode;
    private final Listener listener;
    private final List<DefaultScriptItem> defaultItems = new ArrayList<>();
    private final List<File> userFiles = new ArrayList<>();

    public ScriptTabRowAdapter(Mode mode, Listener listener) {
        this.mode = mode;
        this.listener = listener;
    }

    public void submitDefault(List<DefaultScriptItem> items) {
        defaultItems.clear();
        defaultItems.addAll(items);
        notifyDataSetChanged();
    }

    public void submitUser(List<File> files) {
        userFiles.clear();
        userFiles.addAll(files);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_script_tab_row, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        if (mode == Mode.DEFAULT) {
            DefaultScriptItem item = defaultItems.get(position);
            holder.tvTitle.setText(item.title);
            holder.tvDesc.setText(item.description);
            holder.btnView.setVisibility(View.VISIBLE);
            holder.btnView.setText("编辑");
            holder.btnEdit.setVisibility(View.GONE);
            holder.btnDelete.setVisibility(View.GONE);
            holder.btnView.setOnClickListener(v -> listener.onViewDefault(item));
            holder.itemView.setOnClickListener(v -> listener.onViewDefault(item));
            return;
        }
        File file = userFiles.get(position);
        holder.tvTitle.setText(file.getName());
        holder.tvDesc.setText("用户脚本");
        holder.btnView.setVisibility(View.GONE);
        holder.btnEdit.setVisibility(View.VISIBLE);
        holder.btnDelete.setVisibility(View.VISIBLE);
        holder.btnEdit.setOnClickListener(v -> listener.onEditUser(file));
        holder.btnDelete.setOnClickListener(v -> listener.onDeleteUser(file));
        holder.itemView.setOnClickListener(v -> listener.onEditUser(file));
    }

    @Override
    public int getItemCount() {
        return mode == Mode.DEFAULT ? defaultItems.size() : userFiles.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvTitle;
        TextView tvDesc;
        Button btnView;
        Button btnEdit;
        Button btnDelete;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvTitle = itemView.findViewById(R.id.tvTitle);
            tvDesc = itemView.findViewById(R.id.tvDesc);
            btnView = itemView.findViewById(R.id.btnView);
            btnEdit = itemView.findViewById(R.id.btnEdit);
            btnDelete = itemView.findViewById(R.id.btnDelete);
        }
    }
}
