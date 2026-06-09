package com.jimo.app.settings;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.Nullable;

import com.jimo.app.script.ScriptRef;

public final class AppPrefs {

    private static final String NAME = "app_settings";
    private static final String KEY_AUTO_START_FLOATING = "auto_start_floating";
    private static final String KEY_CONNECT_VIA_COMMAND = "connect_via_command_service";
    private static final String KEY_DEFAULT_SCRIPT = "default_script_path";
    private static final String KEY_DEFAULT_SCRIPT_REF = "default_script_ref";

    private AppPrefs() {
    }

    private static SharedPreferences prefs(Context context) {
        return context.getApplicationContext().getSharedPreferences(NAME, Context.MODE_PRIVATE);
    }

    public static boolean isAutoStartFloating(Context context) {
        return prefs(context).getBoolean(KEY_AUTO_START_FLOATING, false);
    }

    public static void setAutoStartFloating(Context context, boolean enabled) {
        prefs(context).edit().putBoolean(KEY_AUTO_START_FLOATING, enabled).apply();
    }

    /** false=主进程 HostService（默认），true=子进程 CommandService */
    public static boolean isConnectViaCommandService(Context context) {
        return prefs(context).getBoolean(KEY_CONNECT_VIA_COMMAND, false);
    }

    public static void setConnectViaCommandService(Context context, boolean viaCommand) {
        prefs(context).edit().putBoolean(KEY_CONNECT_VIA_COMMAND, viaCommand).apply();
    }

    @Nullable
    public static String getDefaultScriptRef(Context context) {
        SharedPreferences p = prefs(context);
        String ref = p.getString(KEY_DEFAULT_SCRIPT_REF, null);
        if (ref != null && !ref.isEmpty()) {
            return ref;
        }
        String legacy = p.getString(KEY_DEFAULT_SCRIPT, null);
        if (legacy == null || legacy.isEmpty()) {
            return null;
        }
        return ScriptRef.normalizeLegacy(legacy);
    }

    public static void setDefaultScriptRef(Context context, @Nullable String ref) {
        prefs(context).edit()
                .putString(KEY_DEFAULT_SCRIPT_REF, ref)
                .remove(KEY_DEFAULT_SCRIPT)
                .apply();
    }

    /** @deprecated 使用 {@link #getDefaultScriptRef} */
    @Nullable
    @Deprecated
    public static String getDefaultScriptPath(Context context) {
        String ref = getDefaultScriptRef(context);
        if (ScriptRef.isUser(ref)) {
            return ScriptRef.userFile(ref).getAbsolutePath();
        }
        return null;
    }

    /** @deprecated 使用 {@link #setDefaultScriptRef} */
    @Deprecated
    public static void setDefaultScriptPath(Context context, @Nullable String path) {
        if (path == null || path.isEmpty()) {
            setDefaultScriptRef(context, null);
        } else {
            setDefaultScriptRef(context, ScriptRef.normalizeLegacy(path));
        }
    }
}
