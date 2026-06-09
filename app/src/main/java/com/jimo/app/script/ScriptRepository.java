package com.jimo.app.script;

import android.content.Context;

import com.jimo.app.settings.AppPrefs;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class ScriptRepository {

    private static final String ROOT_DIR = "scripts";
    private static final String USER_SUBDIR = "user";
    private static boolean migrated;

    private ScriptRepository() {
    }

    public static File getUserScriptDir(Context context) {
        File root = new File(context.getFilesDir(), ROOT_DIR);
        File userDir = new File(root, USER_SUBDIR);
        if (!userDir.exists()) {
            userDir.mkdirs();
        }
        migrateLegacyScripts(context, root, userDir);
        ensureSampleUserScript(context, userDir);
        return userDir;
    }

    private static void ensureSampleUserScript(Context context, File userDir) {
        File sample = new File(userDir, "example.lua");
        if (sample.exists()) {
            return;
        }
        try (java.io.InputStream in = context.getAssets().open("scripts/example.lua")) {
            java.nio.file.Files.copy(in, sample.toPath());
        } catch (java.io.IOException ignored) {
        }
    }

    private static void migrateLegacyScripts(Context context, File root, File userDir) {
        if (migrated) {
            return;
        }
        migrated = true;
        File[] legacy = root.listFiles((dir, name) -> name.endsWith(".lua"));
        if (legacy == null) {
            return;
        }
        for (File file : legacy) {
            File target = new File(userDir, file.getName());
            if (!target.exists()) {
                file.renameTo(target);
            }
        }
        String legacyRef = AppPrefs.getDefaultScriptRef(context);
        if (legacyRef != null && !legacyRef.isEmpty()
                && !ScriptRef.isCatalog(legacyRef) && !ScriptRef.isUser(legacyRef)) {
            AppPrefs.setDefaultScriptRef(context, ScriptRef.normalizeLegacy(legacyRef));
        }
    }

    public static List<File> listUserScripts(Context context) {
        File[] files = getUserScriptDir(context).listFiles((dir, name) -> name.endsWith(".lua"));
        List<File> list = new ArrayList<>();
        if (files != null) {
            Collections.addAll(list, files);
            list.sort((a, b) -> Long.compare(b.lastModified(), a.lastModified()));
        }
        return list;
    }

    public static List<ScriptPickerEntry> listDefaultPickerEntries(Context context) {
        List<ScriptPickerEntry> entries = new ArrayList<>();
        for (DefaultScriptItem item : DefaultScriptStore.listItems(context)) {
            entries.add(ScriptPickerEntry.fromDefault(item));
        }
        return entries;
    }

    public static List<ScriptPickerEntry> listUserPickerEntries(Context context) {
        List<ScriptPickerEntry> entries = new ArrayList<>();
        for (File file : listUserScripts(context)) {
            entries.add(ScriptPickerEntry.fromUser(file));
        }
        return entries;
    }

    public static List<ScriptPickerEntry> listPickerEntries(Context context) {
        List<ScriptPickerEntry> entries = new ArrayList<>();
        entries.addAll(listDefaultPickerEntries(context));
        entries.addAll(listUserPickerEntries(context));
        return entries;
    }
}
