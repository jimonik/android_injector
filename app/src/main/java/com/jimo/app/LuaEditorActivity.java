package com.jimo.app;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Log;
import android.view.View;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.jimo.app.databinding.ActivityLuaEditorBinding;
import com.jimo.app.script.ScriptManager;

import org.luaj.vm2.Globals;
import org.luaj.vm2.LuaError;
import org.luaj.vm2.lib.jse.JsePlatform;

import java.io.File;

/**
 * Lua 脚本编辑器 Activity
 * 独立的编辑器界面，支持新建和编辑脚本
 */
public class LuaEditorActivity extends AppCompatActivity {

    private static final String TAG = "LuaEditorActivity";
    public static final String EXTRA_SCRIPT_FILE = "script_file";
    public static final String EXTRA_SCRIPT_NAME = "script_name";

    private ActivityLuaEditorBinding binding;
    private File currentScriptFile;
    private ScriptActivity scriptActivity;
    
    // 自动保存 Runnable
    private final Runnable autoSaveRunnable = this::saveScriptSilently;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        binding = ActivityLuaEditorBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        
        // 处理状态栏和导航栏的 padding
        ViewCompat.setOnApplyWindowInsetsListener(binding.getRoot(), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        setupButtons();
        setupFileNameWatcher();
        setupBackPressHandler();
        loadScriptFromIntent();
    }

    private void setupButtons() {
        // 撤销
        binding.btnUndo.setOnClickListener(v -> {
            if (binding.luaEditor.canUndo()) {
                binding.luaEditor.performUndo();
            }
        });

        // 重做
        binding.btnRedo.setOnClickListener(v -> {
            if (binding.luaEditor.canRedo()) {
                binding.luaEditor.performRedo();
            }
        });

        // 保存
        binding.btnSave.setOnClickListener(v -> saveScript());

        // 运行
        binding.btnRun.setOnClickListener(v -> runScript());

        // 关闭（校验并保存后关闭）
        binding.btnClose.setOnClickListener(v -> closeWithSave());

        // 悬浮按钮 - 切换输出窗口显示/隐藏
        binding.fabToggleOutput.setOnClickListener(v -> toggleOutputWindow());

        // 最小化按钮
        binding.btnMinimizeOutput.setOnClickListener(v -> hideOutputWindow());

        // 清空输出按钮
        binding.btnClearOutput.setOnClickListener(v -> {
            binding.tvOutput.setText("输出：\n");
        });
    }

    /**
     * 显示输出窗口
     */
    private void showOutputWindow() {
        binding.outputContainer.setVisibility(View.VISIBLE);
    }

    /**
     * 隐藏输出窗口
     */
    private void hideOutputWindow() {
        binding.outputContainer.setVisibility(View.GONE);
    }

    /**
     * 切换输出窗口显示状态
     */
    private void toggleOutputWindow() {
        if (binding.outputContainer.getVisibility() == View.VISIBLE) {
            hideOutputWindow();
        } else {
            showOutputWindow();
        }
    }

    /**
     * 设置文件名监听器，修改文件名时自动保存
     */
    private void setupFileNameWatcher() {
        binding.etScriptName.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {}

            @Override
            public void afterTextChanged(Editable s) {
                // 文件名改变时自动保存
                String name = s.toString().trim();
                if (!name.isEmpty()) {
                    // 延迟保存，避免频繁IO
                    binding.etScriptName.removeCallbacks(autoSaveRunnable);
                    binding.etScriptName.postDelayed(autoSaveRunnable, 500);
                }
            }
        });
    }

    /**
     * 设置返回键处理，关闭前保存
     */
    private void setupBackPressHandler() {
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                closeWithSave();
            }
        });
    }

    /**
     * 关闭前校验语法并保存
     */
    private void closeWithSave() {
        String code = binding.luaEditor.getTextContent();
        
        // 校验语法
        String syntaxError = checkLuaSyntax(code);
        if (syntaxError != null) {
            showOutputWindow();
            appendOutput("✗ 语法错误: " + syntaxError + "\n");
            
            // 提示用户是否仍要关闭
            new androidx.appcompat.app.AlertDialog.Builder(this)
                    .setTitle("语法错误")
                    .setMessage("脚本存在语法错误，是否仍要保存并关闭？\n\n错误：" + syntaxError)
                    .setPositiveButton("保存并关闭", (dialog, which) -> {
                        saveScript();
                        finish();
                    })
                    .setNegativeButton("继续编辑", null)
                    .show();
            return;
        }
        
        // 语法正确，保存并关闭
        saveScript();
        finish();
    }

    /**
     * 校验 Lua 语法
     * @param code Lua 代码
     * @return 如果有错误返回错误信息，否则返回 null
     */
    private String checkLuaSyntax(String code) {
        try {
            Globals globals = JsePlatform.standardGlobals();
            globals.load(code);
            return null; // 语法正确
        } catch (LuaError e) {
            return e.getMessage();
        } catch (Exception e) {
            return "未知错误: " + e.getMessage();
        }
    }

    /**
     * 静默保存（不显示 Toast）
     */
    private void saveScriptSilently() {
        String name = binding.etScriptName.getText().toString().trim();
        if (name.isEmpty()) {
            return;
        }

        if (!name.endsWith(".lua")) {
            name += ".lua";
        }

        File scriptDir = new File(getFilesDir(), "scripts");
        if (!scriptDir.exists()) {
            scriptDir.mkdirs();
        }

        File scriptFile = new File(scriptDir, name);
        
        // 静默保存时，如果是不同的已存在文件，不覆盖
        if (scriptFile.exists() && !scriptFile.equals(currentScriptFile)) {
            Log.w(TAG, "文件已存在，取消自动保存: " + name);
            return;
        }
        
        String code = binding.luaEditor.getTextContent();

        try {
            ScriptManager.writeFile(scriptFile, code);
            currentScriptFile = scriptFile;
            Log.d(TAG, "自动保存成功: " + name);
        } catch (Exception e) {
            Log.e(TAG, "自动保存失败", e);
        }
    }

    private void loadScriptFromIntent() {
        Intent intent = getIntent();
        
        // 检查是否是编辑现有脚本
        String scriptPath = intent.getStringExtra(EXTRA_SCRIPT_FILE);
        if (scriptPath != null) {
            File scriptFile = new File(scriptPath);
            if (scriptFile.exists()) {
                loadScript(scriptFile);
                return;
            }
        }

        // 检查是否有脚本名称（新建）
        String scriptName = intent.getStringExtra(EXTRA_SCRIPT_NAME);
        if (scriptName != null && !scriptName.isEmpty()) {
            binding.etScriptName.setText(scriptName);
        }

        // 加载默认示例代码
        binding.luaEditor.setTextContent(getDefaultScript());
    }

    private void loadScript(File scriptFile) {
        try {
            String code = ScriptManager.readFile(scriptFile);
            binding.etScriptName.setText(scriptFile.getName());
            
            if (code.trim().isEmpty()) {
                code = getDefaultScript();
            }
            
            binding.luaEditor.setTextContent(code);
            currentScriptFile = scriptFile;
            
            Log.i(TAG, "成功加载脚本: " + scriptFile.getName());
            
        } catch (Exception e) {
            Log.e(TAG, "加载脚本失败", e);
            showOutputWindow();
            appendOutput("✗ 加载失败: " + e.getMessage() + "\n");
        }
    }

    private void saveScript() {
        String name = binding.etScriptName.getText().toString().trim();
        if (name.isEmpty()) {
            showOutputWindow();
            appendOutput("✗ 请输入脚本名称\n");
            return;
        }

        if (!name.endsWith(".lua")) {
            name += ".lua";
            binding.etScriptName.setText(name);
        }

        final String finalName = name; // lambda 需要 final 变量

        File scriptDir = new File(getFilesDir(), "scripts");
        if (!scriptDir.exists()) {
            scriptDir.mkdirs();
        }

        File scriptFile = new File(scriptDir, finalName);
        
        // 检查文件是否已存在（非当前正在编辑的文件）
        if (scriptFile.exists() && !scriptFile.equals(currentScriptFile)) {
            // 文件已存在，询问是否覆盖
            new androidx.appcompat.app.AlertDialog.Builder(this)
                    .setTitle("文件已存在")
                    .setMessage("脚本 \"" + finalName + "\" 已存在，是否覆盖？")
                    .setPositiveButton("覆盖", (dialog, which) -> {
                        performSave(scriptFile, finalName);
                    })
                    .setNegativeButton("取消", null)
                    .show();
            return;
        }
        
        // 文件不存在或是当前编辑的文件，直接保存
        performSave(scriptFile, finalName);
    }
    
    /**
     * 执行保存操作
     */
    private void performSave(File scriptFile, String name) {
        String code = binding.luaEditor.getTextContent();
        try {
            ScriptManager.writeFile(scriptFile, code);
            currentScriptFile = scriptFile;
            Log.i(TAG, "保存成功: " + name);
        } catch (Exception e) {
            showOutputWindow();
            appendOutput("✗ 保存失败: " + e.getMessage() + "\n");
        }
    }

    private void runScript() {
        // 运行时显示输出窗口
        showOutputWindow();
        
        String scriptName = binding.etScriptName.getText().toString().trim();
        if (scriptName.isEmpty()) {
            appendOutput("✗ 请先输入脚本名称并保存\n");
            return;
        }

        // 如果脚本未保存，先保存
        if (currentScriptFile == null || !currentScriptFile.exists()) {
            appendOutput("脚本未保存，正在保存...\n");
            saveScript();
            if (currentScriptFile == null || !currentScriptFile.exists()) {
                appendOutput("✗ 保存失败，无法运行\n");
                return;
            }
        }

        String code = binding.luaEditor.getTextContent();
        appendOutput("========== 开始执行 ==========\n");
        appendOutput("脚本: " + scriptName + "\n");

        new Thread(() -> {
            try {
                // 获取 ScriptActivity 来运行脚本
                ScriptActivity activity = ScriptActivityHolder.getInstance();
                if (activity == null) {
                    runOnUiThread(() -> {
                        appendOutput("✗ 无法连接到服务，请先打开脚本页面\n");
                    });
                    return;
                }

                ScriptManager.runScript(code, activity, message -> {
                    runOnUiThread(() -> appendOutput(message + "\n"));
                });
                
                runOnUiThread(() -> {
                    appendOutput("========== 执行完成 ==========\n");
                });
                
            } catch (Exception e) {
                Log.e(TAG, "脚本执行失败", e);
                runOnUiThread(() -> {
                    appendOutput("✗ 执行失败: " + e.getMessage() + "\n");
                });
            }
        }).start();
    }

    private void appendOutput(String message) {
        if (binding != null) {
            binding.tvOutput.append(message);
            // 自动滚动到底部
            binding.tvOutput.post(() -> {
                int scrollAmount = binding.tvOutput.getLayout().getLineTop(binding.tvOutput.getLineCount()) 
                    - binding.tvOutput.getHeight();
                if (scrollAmount > 0) {
                    binding.tvOutput.scrollTo(0, scrollAmount);
                } else {
                    binding.tvOutput.scrollTo(0, 0);
                }
            });
        }
    }

    private String getDefaultScript() {
        return "-- 连接目标应用（自动复用已有连接）\n" +
                "local conn = connect(\"com.jimo\", 5)\n" +
                "if not conn.success then\n" +
                "    print(\"✗ 连接失败: \" .. (conn.error or \"未知错误\"))\n" +
                "    error(\"连接失败\")\n" +
                "end\n" +
                "print(\"✓ AIDL PID: \" .. conn.aidlPid .. \", 主进程 PID: \" .. conn.mainPid)\n\n" +
                "-- 设置内存区域为 Java 堆\n" +
                "setMemoryArea(AREA.JAVA_HEAP)\n\n" +
                "-- 搜索 DWORD 值 4321\n" +
                "local results = search(\"4321\", TYPE.DWORD)\n" +
                "print(\"找到 \" .. #results .. \" 个结果\")\n\n" +
                "-- 修改所有搜索结果为 1234\n" +
                "if #results > 0 then\n" +
                "    write(\"1234\", TYPE.DWORD, 0)\n" +
                "    print(\"✓ 修改完成！\")\n" +
                "else\n" +
                "    print(\"✗ 没有找到结果\")\n" +
                "end\n";
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (binding != null && binding.etScriptName != null) {
            binding.etScriptName.removeCallbacks(autoSaveRunnable);
        }
        binding = null;
    }
}
