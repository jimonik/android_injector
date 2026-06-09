package com.jimo.app.connect;

import android.content.Context;

import com.jimo.api.ApiConstant;
import com.jimo.app.settings.AppPrefs;

public final class InjectConnectMode {

    private InjectConnectMode() {
    }

    public static String serviceClassName(Context context) {
        return AppPrefs.isConnectViaCommandService(context)
                ? ApiConstant.CommandServiceName
                : ApiConstant.HostServiceName;
    }

    public static String displayLabel(Context context) {
        return AppPrefs.isConnectViaCommandService(context)
                ? "子进程 CommandService"
                : "主进程 HostService";
    }
}
