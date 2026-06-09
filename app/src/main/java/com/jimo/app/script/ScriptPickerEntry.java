package com.jimo.app.script;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.io.File;

public class ScriptPickerEntry {

    public enum Type {
        DEFAULT,
        USER
    }

    public final Type type;
    @Nullable
    public final DefaultScriptItem defaultItem;
    @Nullable
    public final File userFile;

    private ScriptPickerEntry(Type type, @Nullable DefaultScriptItem defaultItem, @Nullable File userFile) {
        this.type = type;
        this.defaultItem = defaultItem;
        this.userFile = userFile;
    }

    public static ScriptPickerEntry fromDefault(@NonNull DefaultScriptItem item) {
        return new ScriptPickerEntry(Type.DEFAULT, item, null);
    }

    public static ScriptPickerEntry fromUser(@NonNull File file) {
        return new ScriptPickerEntry(Type.USER, null, file);
    }

    @NonNull
    public String displayName() {
        if (type == Type.DEFAULT && defaultItem != null) {
            return defaultItem.title;
        }
        if (userFile != null) {
            return userFile.getName();
        }
        return "unknown";
    }

    @NonNull
    public String scriptRef() {
        if (type == Type.DEFAULT && defaultItem != null) {
            return defaultItem.catalogRef();
        }
        if (userFile != null) {
            return ScriptRef.user(userFile);
        }
        return "";
    }
}
