package com.jimo.app.script;

import android.util.Log;

import com.jimo.api.ConnectLog;

import org.luaj.vm2.Globals;
import org.luaj.vm2.LuaValue;
import org.luaj.vm2.lib.jse.JsePlatform;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;

public final class ScriptManager {

    private static final String TAG = ConnectLog.TAG;

    private ScriptManager() {
    }

    public static String readFile(File file) throws IOException {
        StringBuilder sb = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line).append('\n');
            }
        }
        return sb.toString();
    }

    public static void writeFile(File file, String content) throws IOException {
        try (FileWriter writer = new FileWriter(file)) {
            writer.write(content);
        }
    }

    public static void runScript(String code, LuaServiceProvider provider, LuaBridge.OutputCallback callback)
            throws Exception {
        Globals globals = JsePlatform.standardGlobals();
        LuaBridge bridge = new LuaBridge(provider, callback);
        bridge.register(globals);
        Log.i(TAG, "开始执行 Lua 脚本");
        LuaValue chunk = globals.load(code, "script");
        chunk.call();
        Log.i(TAG, "Lua 脚本执行完成");
    }
}
