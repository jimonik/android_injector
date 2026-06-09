package com.jimo.app.script;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.jimo.app.LuaEditorActivity;
import com.jimo.app.databinding.FragmentUserScriptsBinding;

import java.io.File;
import java.util.List;

public class UserScriptsFragment extends Fragment {

    private FragmentUserScriptsBinding bind;
    private ScriptTabRowAdapter adapter;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        bind = FragmentUserScriptsBinding.inflate(inflater, container, false);
        return bind.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        adapter = new ScriptTabRowAdapter(ScriptTabRowAdapter.Mode.USER, new ScriptTabRowAdapter.Listener() {
            @Override
            public void onViewDefault(DefaultScriptItem item) {
            }

            @Override
            public void onEditUser(File file) {
                openEditor(file.getAbsolutePath(), null);
            }

            @Override
            public void onDeleteUser(File file) {
                new AlertDialog.Builder(requireContext())
                        .setTitle("删除脚本")
                        .setMessage("确定删除 " + file.getName() + "？")
                        .setPositiveButton("删除", (d, w) -> {
                            if (file.delete()) {
                                refreshList();
                            } else {
                                Toast.makeText(requireContext(), "删除失败", Toast.LENGTH_SHORT).show();
                            }
                        })
                        .setNegativeButton("取消", null)
                        .show();
            }
        });
        bind.recyclerView.setLayoutManager(new LinearLayoutManager(requireContext()));
        bind.recyclerView.setAdapter(adapter);
        bind.fabAdd.setOnClickListener(v -> showNewScriptDialog());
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
        if (bind == null || adapter == null) {
            return;
        }
        List<File> files = ScriptRepository.listUserScripts(requireContext());
        adapter.submitUser(files);
        boolean empty = files.isEmpty();
        bind.tvEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
        bind.recyclerView.setVisibility(empty ? View.GONE : View.VISIBLE);
    }

    private void showNewScriptDialog() {
        EditText input = new EditText(requireContext());
        input.setHint("脚本名称，如 my.lua");
        new AlertDialog.Builder(requireContext())
                .setTitle("新建用户脚本")
                .setView(input)
                .setPositiveButton("创建", (d, w) -> {
                    String name = input.getText().toString().trim();
                    if (name.isEmpty()) {
                        Toast.makeText(requireContext(), "名称不能为空", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    if (!name.endsWith(".lua")) {
                        name += ".lua";
                    }
                    openEditor(null, name);
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void openEditor(@Nullable String filePath, @Nullable String scriptName) {
        Intent intent = new Intent(requireContext(), LuaEditorActivity.class);
        if (filePath != null) {
            intent.putExtra(LuaEditorActivity.EXTRA_SCRIPT_FILE, filePath);
        }
        if (scriptName != null) {
            intent.putExtra(LuaEditorActivity.EXTRA_SCRIPT_NAME, scriptName);
        }
        startActivity(intent);
    }
}
