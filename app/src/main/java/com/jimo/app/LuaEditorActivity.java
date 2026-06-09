package com.jimo.app;

import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.jimo.app.databinding.ActivityLuaEditorBinding;
import com.jimo.app.script.DefaultScriptStore;
import com.jimo.app.script.LuaConnectionHelper;
import com.jimo.app.script.ScriptManager;
import com.jimo.app.script.ScriptRepository;

import java.io.File;

public class LuaEditorActivity extends AppCompatActivity {

    public static final String EXTRA_SCRIPT_FILE = "script_file";
    public static final String EXTRA_SCRIPT_NAME = "script_name";
    public static final String EXTRA_SCRIPT_CONTENT = "script_content";
    public static final String EXTRA_SCRIPT_TITLE = "script_title";
    public static final String EXTRA_DEFAULT_SCRIPT_ID = "default_script_id";
    public static final String EXTRA_READONLY = "readonly";

    private ActivityLuaEditorBinding binding;
    private File currentScriptFile;
    private String defaultScriptId;
    private boolean readOnly;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        binding = ActivityLuaEditorBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        ViewCompat.setOnApplyWindowInsetsListener(binding.getRoot(), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        readOnly = getIntent().getBooleanExtra(EXTRA_READONLY, false);
        defaultScriptId = getIntent().getStringExtra(EXTRA_DEFAULT_SCRIPT_ID);
        binding.btnSave.setOnClickListener(v -> saveScript());
        binding.btnRun.setOnClickListener(v -> runScript());
        binding.btnResetTemplate.setOnClickListener(v -> resetTemplate());
        loadScriptFromIntent();
    }

    private void loadScriptFromIntent() {
        String content = getIntent().getStringExtra(EXTRA_SCRIPT_CONTENT);
        String title = getIntent().getStringExtra(EXTRA_SCRIPT_TITLE);
        String filePath = getIntent().getStringExtra(EXTRA_SCRIPT_FILE);
        String scriptName = getIntent().getStringExtra(EXTRA_SCRIPT_NAME);

        if (defaultScriptId != null && !defaultScriptId.isEmpty()) {
            currentScriptFile = DefaultScriptStore.getScriptFile(this, defaultScriptId);
            binding.btnResetTemplate.setVisibility(View.VISIBLE);
            title = title != null ? title : defaultScriptId;
        } else if (filePath != null) {
            currentScriptFile = new File(filePath);
        } else if (scriptName != null) {
            currentScriptFile = new File(ScriptRepository.getUserScriptDir(this), scriptName);
        }

        if (content != null) {
            binding.etScript.setText(content);
        } else if (currentScriptFile != null && currentScriptFile.exists()) {
            try {
                binding.etScript.setText(ScriptManager.readFile(currentScriptFile));
            } catch (Exception e) {
                Toast.makeText(this, "读取失败: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            }
        }

        if (title != null) {
            setTitle(title);
        } else if (currentScriptFile != null) {
            setTitle(currentScriptFile.getName());
        } else {
            setTitle("Lua 编辑器");
        }

        if (readOnly) {
            binding.etScript.setEnabled(false);
            binding.btnSave.setEnabled(false);
        }
    }

    private void saveScript() {
        if (readOnly) {
            return;
        }
        if (currentScriptFile == null) {
            Toast.makeText(this, "无效脚本文件", Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            ScriptManager.writeFile(currentScriptFile, binding.etScript.getText().toString());
            Toast.makeText(this, "已保存", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this, "保存失败: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private void resetTemplate() {
        if (defaultScriptId == null || defaultScriptId.isEmpty()) {
            return;
        }
        try {
            DefaultScriptStore.resetToTemplate(this, defaultScriptId);
            binding.etScript.setText(ScriptManager.readFile(DefaultScriptStore.getScriptFile(this, defaultScriptId)));
            Toast.makeText(this, "已恢复模板", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this, "恢复失败: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private void runScript() {
        String code = binding.etScript.getText().toString();
        LuaConnectionHelper helper = new LuaConnectionHelper(this);
        new Thread(() -> {
            try {
                ScriptManager.runScript(code, helper, msg -> runOnUiThread(() ->
                        binding.tvOutput.append(msg + "\n")));
                runOnUiThread(() -> Toast.makeText(this, "执行完成", Toast.LENGTH_SHORT).show());
            } catch (Exception e) {
                runOnUiThread(() -> {
                    binding.tvOutput.append("错误: " + e.getMessage() + "\n");
                    Toast.makeText(this, "执行失败", Toast.LENGTH_SHORT).show();
                });
            } finally {
                helper.disconnect();
            }
        }).start();
    }
}
