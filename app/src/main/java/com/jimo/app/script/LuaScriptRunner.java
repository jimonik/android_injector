package com.jimo.app.script;

import android.content.Context;
import android.util.Log;

import androidx.annotation.Nullable;

import com.bytecat.algui.ICommandService;
import com.jimo.api.ConnectLog;
import com.jimo.app.settings.AppPrefs;

import java.io.File;

public final class LuaScriptRunner {

    private static final String TAG = ConnectLog.TAG;

    public interface Callback {
        void onLog(String message);

        void onFinished(boolean success, @Nullable String error);
    }

    private LuaScriptRunner() {
    }

    public static void runDefaultScriptIfAny(Context context,
                                             @Nullable ICommandService service,
                                             String packageName) {
        String ref = AppPrefs.getDefaultScriptRef(context);
        if (ref == null || ref.isEmpty()) {
            return;
        }
        runByRef(context, service, ref, packageName, new Callback() {
            @Override
            public void onLog(String message) {
                Log.i(TAG, "[默认脚本] " + message);
            }

            @Override
            public void onFinished(boolean success, @Nullable String error) {
                if (!success) {
                    Log.e(TAG, "默认脚本执行失败: " + error);
                }
            }
        });
    }

    public static void runByRef(Context context,
                                @Nullable ICommandService service,
                                @Nullable String ref,
                                @Nullable String packageName,
                                @Nullable Callback callback) {
        if (ref == null || ref.isEmpty()) {
            if (callback != null) {
                callback.onFinished(false, "未选择脚本");
            }
            return;
        }
        if (ScriptRef.isCatalog(ref)) {
            String id = ScriptRef.catalogId(ref);
            DefaultScriptItem item = ScriptTestCatalog.findById(id);
            if (item == null) {
                if (callback != null) {
                    callback.onFinished(false, "测试脚本不存在");
                }
                return;
            }
            String code = DefaultScriptStore.getCode(context, id);
            runScriptCode(context, service, item.title, code, packageName, callback);
            return;
        }
        File file = ScriptRef.isUser(ref) ? ScriptRef.userFile(ref) : new File(ref);
        runScriptFile(context, service, file, packageName, callback);
    }

    public static void runScriptCode(Context context,
                                     @Nullable ICommandService service,
                                     String name,
                                     String code,
                                     @Nullable String packageName,
                                     @Nullable Callback callback) {
        if (service == null) {
            if (callback != null) {
                callback.onFinished(false, "未连接目标服务");
            }
            return;
        }
        new Thread(() -> {
            LuaConnectionHelper helper = new LuaConnectionHelper(context);
            helper.setService(service);
            try {
                Log.i(TAG, "执行脚本: " + name
                        + (packageName != null ? " @ " + packageName : ""));
                if (callback != null) {
                    callback.onLog("▶ " + name);
                }
                ScriptManager.runScript(code, helper, msg -> {
                    if (callback != null) {
                        callback.onLog(msg);
                    }
                });
                if (callback != null) {
                    callback.onFinished(true, null);
                }
            } catch (Exception e) {
                Log.e(TAG, "脚本执行失败", e);
                if (callback != null) {
                    callback.onFinished(false, e.getMessage());
                }
            }
        }, "lua-script").start();
    }

    public static void runScriptFile(Context context,
                                     @Nullable ICommandService service,
                                     File file,
                                     @Nullable String packageName,
                                     @Nullable Callback callback) {
        if (service == null) {
            if (callback != null) {
                callback.onFinished(false, "未连接目标服务");
            }
            return;
        }
        if (file == null || !file.exists()) {
            if (callback != null) {
                callback.onFinished(false, "脚本文件不存在");
            }
            return;
        }
        new Thread(() -> {
            try {
                String code = ScriptManager.readFile(file);
                runScriptCode(context, service, file.getName(), code, packageName, callback);
            } catch (Exception e) {
                if (callback != null) {
                    callback.onFinished(false, e.getMessage());
                }
            }
        }, "lua-script-read").start();
    }
}
