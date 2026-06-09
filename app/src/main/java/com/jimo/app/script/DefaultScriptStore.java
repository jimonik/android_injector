package com.jimo.app.script;

import android.content.Context;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public final class DefaultScriptStore {

    private static final String DIR = "scripts/default";

    private DefaultScriptStore() {
    }

    public static File getDir(Context context) {
        File dir = new File(context.getFilesDir(), DIR);
        if (!dir.exists()) {
            dir.mkdirs();
        }
        return dir;
    }

    public static File getScriptFile(Context context, String id) {
        File file = new File(getDir(context), id + ".lua");
        if (!file.exists()) {
            DefaultScriptItem template = ScriptTestCatalog.findById(id);
            if (template != null) {
                try {
                    ScriptManager.writeFile(file, template.code);
                } catch (IOException ignored) {
                }
            }
        }
        return file;
    }

    public static void ensureAllSynced(Context context) {
        for (DefaultScriptItem item : ScriptTestCatalog.all()) {
            getScriptFile(context, item.id);
        }
    }

    public static String getCode(Context context, String id) {
        try {
            return ScriptManager.readFile(getScriptFile(context, id));
        } catch (IOException e) {
            DefaultScriptItem template = ScriptTestCatalog.findById(id);
            return template != null ? template.code : "";
        }
    }

    public static List<DefaultScriptItem> listItems(Context context) {
        ensureAllSynced(context);
        List<DefaultScriptItem> items = new ArrayList<>();
        for (DefaultScriptItem template : ScriptTestCatalog.all()) {
            String code = getCode(context, template.id);
            items.add(new DefaultScriptItem(template.id, template.title, template.description, code));
        }
        return items;
    }

    public static void resetToTemplate(Context context, String id) throws IOException {
        DefaultScriptItem template = ScriptTestCatalog.findById(id);
        if (template == null) {
            return;
        }
        ScriptManager.writeFile(getScriptFile(context, id), template.code);
    }
}
