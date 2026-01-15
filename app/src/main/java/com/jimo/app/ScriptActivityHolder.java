package com.jimo.app;

import java.lang.ref.WeakReference;

/**
 * ScriptActivity 持有者
 * 用于在 LuaEditorActivity 中访问 ScriptActivity 的服务连接
 */
public class ScriptActivityHolder {
    private static WeakReference<ScriptActivity> instance;

    public static void setInstance(ScriptActivity activity) {
        instance = new WeakReference<>(activity);
    }

    public static ScriptActivity getInstance() {
        return instance != null ? instance.get() : null;
    }

    public static void clear() {
        instance = null;
    }
}
