package com.jimo.app.inject;

import android.content.ContentResolver;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.OpenableColumns;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

public final class ApkFileHelper {

    private ApkFileHelper() {
    }

    public static String copyUriToCache(Context context, Uri uri) throws IOException {
        String displayName = queryDisplayName(context.getContentResolver(), uri);
        if (displayName == null || displayName.isEmpty()) {
            displayName = "picked.apk";
        }
        if (!displayName.toLowerCase().endsWith(".apk")) {
            displayName = displayName + ".apk";
        }
        File out = new File(context.getExternalCacheDir(), "picked_" + System.currentTimeMillis() + "_" + displayName);
        try (InputStream in = context.getContentResolver().openInputStream(uri);
             OutputStream os = new FileOutputStream(out)) {
            if (in == null) {
                throw new IOException("无法读取所选文件");
            }
            byte[] buffer = new byte[8192];
            int read;
            while ((read = in.read(buffer)) != -1) {
                os.write(buffer, 0, read);
            }
        }
        return out.getAbsolutePath();
    }

    private static String queryDisplayName(ContentResolver resolver, Uri uri) {
        try (Cursor cursor = resolver.query(uri, new String[]{OpenableColumns.DISPLAY_NAME},
                null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                int index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (index >= 0) {
                    return cursor.getString(index);
                }
            }
        } catch (Exception ignored) {
        }
        return null;
    }
}
