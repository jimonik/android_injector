package com.jimo.app.connect;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.jimo.app.R;
import com.jimo.app.script.ScriptPickerEntry;

import java.util.ArrayList;
import java.util.List;

public class FloatingScriptAdapter extends RecyclerView.Adapter<FloatingScriptAdapter.ViewHolder> {

    public interface OnScriptClickListener {
        void onClick(ScriptPickerEntry entry);
    }

    private final List<ScriptPickerEntry> entries = new ArrayList<>();
    private final OnScriptClickListener listener;

    public FloatingScriptAdapter(OnScriptClickListener listener) {
        this.listener = listener;
    }

    public void submitList(List<ScriptPickerEntry> newEntries) {
        entries.clear();
        entries.addAll(newEntries);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_float_script, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        ScriptPickerEntry entry = entries.get(position);
        holder.tvScriptName.setText(entry.displayName());
        holder.itemView.setOnClickListener(v -> listener.onClick(entry));
    }

    @Override
    public int getItemCount() {
        return entries.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvScriptName;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvScriptName = itemView.findViewById(R.id.tvScriptName);
        }
    }
}
