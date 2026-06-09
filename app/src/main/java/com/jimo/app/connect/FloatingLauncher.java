package com.jimo.app.connect;

import static android.Manifest.permission.POST_NOTIFICATIONS;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.widget.Toast;

import androidx.core.content.ContextCompat;

public final class FloatingLauncher {

    public interface PermissionCallback {
        void onNeedOverlayPermission();

        void onNeedNotificationPermission();
    }

    private FloatingLauncher() {
    }

    public static boolean canDrawOverlays(Context context) {
        return Settings.canDrawOverlays(context);
    }

    public static void requestOverlayPermission(Context context) {
        Intent intent = new Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:" + context.getPackageName())
        );
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        context.startActivity(intent);
    }

    public static boolean hasNotificationPermission(Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            return true;
        }
        return ContextCompat.checkSelfPermission(context, POST_NOTIFICATIONS)
                == PackageManager.PERMISSION_GRANTED;
    }

    public static boolean tryStart(Context context, PermissionCallback callback) {
        if (!canDrawOverlays(context)) {
            if (callback != null) {
                callback.onNeedOverlayPermission();
            } else {
                Toast.makeText(context, "请开启悬浮窗权限", Toast.LENGTH_LONG).show();
                requestOverlayPermission(context);
            }
            return false;
        }
        if (!hasNotificationPermission(context)) {
            if (callback != null) {
                callback.onNeedNotificationPermission();
            }
            return false;
        }
        FloatingConnectService.start(context);
        Toast.makeText(context, "悬浮窗已启动", Toast.LENGTH_SHORT).show();
        return true;
    }

    public static void stop(Context context) {
        FloatingConnectService.stop(context);
        Toast.makeText(context, "悬浮窗已关闭", Toast.LENGTH_SHORT).show();
    }
}
