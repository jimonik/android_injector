package com.jimo.app.script;

import android.util.Log;

import com.bytecat.algui.ICommandService;
import com.jimo.app.ScriptActivity;

import org.luaj.vm2.Globals;
import org.luaj.vm2.LuaValue;
import org.luaj.vm2.lib.jse.JsePlatform;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;

/**
 * 脚本管理工具类
 */
public class ScriptManager {
    
    private static final String TAG = "ScriptManager";

    /**
     * 读取脚本文件内容
     */
    public static String readFile(File file) throws IOException {
        StringBuilder sb = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line).append("\n");
            }
        }
        return sb.toString();
    }

    /**
     * 写入脚本文件内容
     */
    public static void writeFile(File file, String content) throws IOException {
        try (FileWriter writer = new FileWriter(file)) {
            writer.write(content);
        }
    }

    /**
     * 执行 Lua 脚本
     */
    public static void runScript(String code, ScriptActivity activity, LuaBridge.OutputCallback outputCallback) throws Exception {
        try {
            Log.d(TAG, "开始执行 Lua 脚本");
            
            // 创建 Lua 全局环境
            Globals globals = JsePlatform.standardGlobals();
            Log.d(TAG, "Lua 全局环境创建成功");

            // 注册桥接 API
            ICommandService service = activity != null ? activity.getService() : null;
            Log.d(TAG, "Service 状态: " + (service != null ? "已连接" : "未连接"));
            
            LuaBridge bridge = new LuaBridge(service, activity, outputCallback);
            bridge.register(globals);
            Log.d(TAG, "Lua Bridge 注册成功");

            // 执行脚本
            LuaValue chunk = globals.load(code);
            Log.d(TAG, "脚本加载成功，开始执行");
            chunk.call();
            Log.d(TAG, "脚本执行完成");
        } catch (Exception e) {
            Log.e(TAG, "脚本执行失败", e);
            Log.e(TAG, "错误类型: " + e.getClass().getName());
            Log.e(TAG, "错误信息: " + e.getMessage());
            if (e.getCause() != null) {
                Log.e(TAG, "原因: " + e.getCause().getMessage());
            }
            throw e;
        }
    }
}
