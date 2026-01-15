package com.jimo.app.script;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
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
import androidx.recyclerview.widget.RecyclerView;

import com.jimo.app.LuaEditorActivity;
import com.jimo.app.ScriptActivity;
import com.jimo.app.databinding.FragmentScriptListBinding;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class ScriptListFragment extends Fragment {

    private static final String TAG = "ScriptListFragment";
    private FragmentScriptListBinding bind;
    private ScriptAdapter adapter;
    private File scriptDir;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        bind = FragmentScriptListBinding.inflate(inflater, container, false);
        return bind.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        // 初始化脚本目录（与 LuaEditorActivity 保持一致）
        scriptDir = new File(requireContext().getFilesDir(), "scripts");
        if (!scriptDir.exists()) {
            scriptDir.mkdirs();
        }

        // 初始化 RecyclerView
        bind.recyclerView.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new ScriptAdapter(new ArrayList<>(), new ScriptAdapter.OnScriptActionListener() {
            @Override
            public void onLoad(File scriptFile) {
                // 启动独立编辑器界面
                Intent intent = new Intent(requireContext(), LuaEditorActivity.class);
                intent.putExtra(LuaEditorActivity.EXTRA_SCRIPT_FILE, scriptFile.getAbsolutePath());
                startActivity(intent);
            }

            @Override
            public void onRun(File scriptFile) {
                runScript(scriptFile);
            }

            @Override
            public void onDelete(File scriptFile) {
                if (scriptFile.delete()) {
                    Toast.makeText(requireContext(), "已删除", Toast.LENGTH_SHORT).show();
                    refreshScriptList();
                } else {
                    Toast.makeText(requireContext(), "删除失败", Toast.LENGTH_SHORT).show();
                }
            }
        });
        bind.recyclerView.setAdapter(adapter);

        // 新建脚本按钮
        bind.btnNewScript.setOnClickListener(v -> showNewScriptDialog());

        // 刷新按钮
        bind.btnRefresh.setOnClickListener(v -> refreshScriptList());

        // 初始加载脚本列表
        refreshScriptList();
    }

    private void showNewScriptDialog() {
        EditText input = new EditText(requireContext());
        input.setHint("输入脚本名称（如 test.lua）");

        new AlertDialog.Builder(requireContext())
                .setTitle("新建脚本")
                .setView(input)
                .setPositiveButton("创建", (dialog, which) -> {
                    String name = input.getText().toString().trim();
                    if (name.isEmpty()) {
                        Toast.makeText(requireContext(), "名称不能为空", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    if (!name.endsWith(".lua")) {
                        name += ".lua";
                    }
                    
                    // 启动独立编辑器界面，传递脚本名称
                    Intent intent = new Intent(requireContext(), LuaEditorActivity.class);
                    intent.putExtra(LuaEditorActivity.EXTRA_SCRIPT_NAME, name);
                    startActivity(intent);
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void refreshScriptList() {
        File[] files = scriptDir.listFiles((dir, name) -> name.endsWith(".lua"));
        List<File> scriptFiles = new ArrayList<>();
        if (files != null) {
            Collections.addAll(scriptFiles, files);
            // 按修改时间倒序排序（最新的在前面）
            scriptFiles.sort((f1, f2) -> Long.compare(f2.lastModified(), f1.lastModified()));
        }
        adapter.updateScripts(scriptFiles);
        Log.d(TAG, "刷新脚本列表，共 " + scriptFiles.size() + " 个脚本");
    }

    private void runScript(File scriptFile) {
        if (getActivity() instanceof ScriptActivity) {
            ScriptActivity activity = (ScriptActivity) getActivity();

            try {
                String code = ScriptManager.readFile(scriptFile);
                Log.i(TAG, "开始执行脚本: " + scriptFile.getName());
                ScriptManager.runScript(code, activity, message -> {
                    requireActivity().runOnUiThread(() -> 
                        Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show()
                    );
                });
                Toast.makeText(requireContext(), "脚本执行完成", Toast.LENGTH_SHORT).show();
                Log.i(TAG, "脚本执行完成: " + scriptFile.getName());
            } catch (Exception e) {
                Log.e(TAG, "脚本执行失败: " + scriptFile.getName(), e);
                Toast.makeText(requireContext(), "执行失败: " + e.getMessage(), Toast.LENGTH_LONG).show();
            }
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        // 从编辑器返回时自动刷新列表
        refreshScriptList();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        bind = null;
    }
}
