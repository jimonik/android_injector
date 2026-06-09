package com.jimo.app.script;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.jimo.app.LuaEditorActivity;
import com.jimo.app.databinding.FragmentDefaultScriptsBinding;

public class DefaultScriptsFragment extends Fragment {

    private FragmentDefaultScriptsBinding bind;
    private ScriptTabRowAdapter adapter;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        bind = FragmentDefaultScriptsBinding.inflate(inflater, container, false);
        return bind.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        adapter = new ScriptTabRowAdapter(ScriptTabRowAdapter.Mode.DEFAULT, new ScriptTabRowAdapter.Listener() {
            @Override
            public void onViewDefault(DefaultScriptItem item) {
                Intent intent = new Intent(requireContext(), LuaEditorActivity.class);
                intent.putExtra(LuaEditorActivity.EXTRA_DEFAULT_SCRIPT_ID, item.id);
                intent.putExtra(LuaEditorActivity.EXTRA_SCRIPT_TITLE, item.title);
                startActivity(intent);
            }

            @Override
            public void onEditUser(java.io.File file) {
            }

            @Override
            public void onDeleteUser(java.io.File file) {
            }
        });
        bind.recyclerView.setLayoutManager(new LinearLayoutManager(requireContext()));
        bind.recyclerView.setAdapter(adapter);
        refreshList();
    }

    @Override
    public void onResume() {
        super.onResume();
        refreshList();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        bind = null;
    }

    private void refreshList() {
        if (adapter != null) {
            adapter.submitDefault(DefaultScriptStore.listItems(requireContext()));
        }
    }
}
