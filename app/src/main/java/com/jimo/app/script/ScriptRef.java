package com.jimo.app.script;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.io.File;

public final class ScriptRef {

    private static final String PREFIX_CATALOG = "catalog:";
    private static final String PREFIX_USER = "user:";

    private ScriptRef() {
    }

    @NonNull
    public static String catalog(@NonNull String id) {
        return PREFIX_CATALOG + id;
    }

    @NonNull
    public static String user(@NonNull File file) {
        return PREFIX_USER + file.getAbsolutePath();
    }

    public static boolean isCatalog(@Nullable String ref) {
        return ref != null && ref.startsWith(PREFIX_CATALOG);
    }

    public static boolean isUser(@Nullable String ref) {
        return ref != null && ref.startsWith(PREFIX_USER);
    }

    @Nullable
    public static String catalogId(@Nullable String ref) {
        if (!isCatalog(ref)) {
            return null;
        }
        return ref.substring(PREFIX_CATALOG.length());
    }

    @Nullable
    public static File userFile(@Nullable String ref) {
        if (!isUser(ref)) {
            return null;
        }
        return new File(ref.substring(PREFIX_USER.length()));
    }

    /** 兼容旧版仅存绝对路径的配置 */
    @NonNull
    public static String normalizeLegacy(@Nullable String ref) {
        if (ref == null || ref.isEmpty()) {
            return "";
        }
        if (isCatalog(ref) || isUser(ref)) {
            return ref;
        }
        return PREFIX_USER + ref;
    }
}
